package com.github.ezplugins.ezbounty.manager;

import com.github.ezplugins.ezbounty.metrics.ActivityStats;
import com.github.ezplugins.ezbounty.config.BountyConfig;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.model.PayoutRecord;
import com.github.ezplugins.ezbounty.storage.StorageProvider;

import java.util.logging.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Manages all bounty operations and caching.
 *
 * <p>Every method that changes state is synchronized, because Folia calls in from several region
 * threads. A caller that checks a bounty, moves money and then changes the bounty must hold this
 * object's monitor across all three steps.</p>
 */
public class BountyManager {
    private final Logger logger;
    private final BountyConfig config;
    private final StorageProvider storage;
    private final Map<UUID, Bounty> activeBounties;
    private final Map<UUID, Long> cooldowns;
    private final Map<UUID, Double> paidOuts;
    private final Map<UUID, List<PayoutRecord>> payoutHistory;
    // Stats: total amount spent placing bounties per player
    private final Map<UUID, Double> totalSpent;
    // Stats: number of bounties placed by a player (counts individual create calls)
    private final Map<UUID, Integer> bountiesPlaced;

    /** Set when a payout could not be written, so that the next save rewrites them all. */
    private volatile boolean payoutsUnsaved;

    // Activity since the last bStats submission
    private final ActivityStats activityStats = new ActivityStats();
    /** Contributor under which admin adjustments are booked. It is never paid. */
    public static final UUID SERVER_UUID = new UUID(0, 0);

    public BountyManager(Logger logger, BountyConfig config, StorageProvider storage) {
        this.logger = logger;
        this.config = config;
        this.storage = storage;
        this.activeBounties = new ConcurrentHashMap<>();
        this.cooldowns = new ConcurrentHashMap<>();
        this.paidOuts = new ConcurrentHashMap<>();
        this.payoutHistory = new ConcurrentHashMap<>();
        this.totalSpent = new ConcurrentHashMap<>();
        this.bountiesPlaced = new ConcurrentHashMap<>();
    }

    /**
     * Initialize the manager by loading bounties from storage. The future fails if anything
     * cannot be read; do not save anything after that.
     */
    public CompletableFuture<Void> init() {
        return storage.loadBounties().thenAccept(bounties -> {
            for (Bounty bounty : bounties) {
                activeBounties.put(bounty.getTargetUuid(), bounty);
            }
            logger.info("Loaded " + bounties.size() + " bounties from storage");
        }).thenCompose(v -> storage.loadPaidOuts().thenAccept(map -> {
            paidOuts.putAll(map);
            logger.info("Loaded " + paidOuts.size() + " payout records from storage");
        })).thenCompose(v -> storage.loadPayoutHistory().thenAccept(hist -> {
            hist.forEach((player, records) -> payoutHistory.put(player, new ArrayList<>(records)));
            logger.info("Loaded payout history for " + payoutHistory.size() + " players");
        })).thenCompose(v -> storage.loadPlayerStats().thenAccept(stats -> {
            for (Map.Entry<UUID, long[]> e : stats.entrySet()) {
                // long[0] = bountiesPlaced, long[1] = totalSpentBits
                bountiesPlaced.put(e.getKey(), (int) e.getValue()[0]);
                totalSpent.put(e.getKey(), Double.longBitsToDouble(e.getValue()[1]));
            }
        }));
    }

    public ActivityStats getActivityStats() {
        return activityStats;
    }

    /** Get a bounty by target UUID. */
    public Optional<Bounty> getBounty(UUID targetUuid) {
        return Optional.ofNullable(activeBounties.get(targetUuid));
    }

    /** Get all active bounties. */
    public Collection<Bounty> getAllBounties() {
        return new ArrayList<>(activeBounties.values());
    }

    /**
     * Create a new bounty or add to existing one.
     * Expiry is determined by {@code bounty.expiry-hours} config (0 = never).
     */
    public synchronized CompletableFuture<Boolean> createOrAddBounty(UUID targetUuid, UUID contributor, double amount) {
        Bounty bounty = activeBounties.get(targetUuid);
        boolean isNew = bounty == null;
        if (isNew) {
            long expiryHours = config.getExpiryHours();
            long now = System.currentTimeMillis();
            long expiryTime = expiryHours > 0 ? now + expiryHours * 3_600_000L : 0L;
            bounty = new Bounty(targetUuid, new java.util.HashMap<>(), now, expiryTime);
        }
        bounty.addContribution(contributor, amount);
        activeBounties.put(targetUuid, bounty);

        // Admin adjustments are not player activity
        if (!SERVER_UUID.equals(contributor)) {
            if (amount > 0) {
                activityStats.bountyPlaced();
            }
            if (isNew) {
                bountiesPlaced.merge(contributor, 1, Integer::sum);
            }
            totalSpent.merge(contributor, amount, Double::sum);
        }
        return storage.saveBounty(bounty).thenApply(v -> true);
    }

    /**
     * Set a bounty's total on an administrator's behalf. Raising it books the difference to the
     * server; lowering it scales every contribution down.
     */
    public synchronized void setTotal(UUID targetUuid, double total) {
        Bounty bounty = activeBounties.get(targetUuid);
        double current = bounty == null ? 0.0 : bounty.getTotalAmount();
        if (total <= 0) {
            removeBounty(targetUuid);
        } else if (total > current) {
            createOrAddBounty(targetUuid, SERVER_UUID, total - current);
        } else if (total < current) {
            double scale = total / current;
            bounty.getContributors().replaceAll((contributor, stake) -> stake * scale);
            storage.saveBounty(bounty);
        }
    }

    /**
     * Remove a bounty.
     */
    public synchronized CompletableFuture<Boolean> removeBounty(UUID targetUuid) {
        Bounty removed = activeBounties.remove(targetUuid);
        if (removed == null) {
            return CompletableFuture.completedFuture(false);
        }
        return storage.removeBounty(targetUuid).thenApply(v -> true);
    }

    /**
     * Take some contributors' stakes out of a bounty, removing it once none are left.
     * Moves no money.
     */
    public synchronized void removeStakes(UUID targetUuid, Collection<UUID> contributors) {
        Bounty bounty = activeBounties.get(targetUuid);
        if (bounty == null) return;
        bounty.getContributors().keySet().removeAll(contributors);
        if (bounty.getContributors().isEmpty()) {
            removeBounty(targetUuid);
        } else {
            storage.saveBounty(bounty);
        }
    }

    /**
     * Withdraw a specific contributor's stake from a bounty.
     * Returns the refunded amount (after fee), or -1 if not a contributor.
     */
    public synchronized double withdrawContribution(UUID targetUuid, UUID contributor, double feePercent) {
        Bounty bounty = activeBounties.get(targetUuid);
        if (bounty == null || !bounty.hasContributor(contributor)) return -1;

        double stake = bounty.getContribution(contributor);
        double refund = stake - stake * (feePercent / 100.0);

        removeStakes(targetUuid, List.of(contributor));

        // Adjust spent stats
        totalSpent.merge(contributor, -stake, Double::sum);

        return refund;
    }

    /** Check if a player has an active bounty. */
    public boolean hasBounty(UUID targetUuid) {
        return activeBounties.containsKey(targetUuid);
    }

    /** Get total bounty amount for a player. */
    public double getTotalBounty(UUID targetUuid) {
        return getBounty(targetUuid).map(Bounty::getTotalAmount).orElse(0.0);
    }

    /** Save all bounties to storage. */
    public synchronized CompletableFuture<Void> saveAll() {
        Map<UUID, long[]> statsMap = new ConcurrentHashMap<>();
        for (UUID uuid : bountiesPlaced.keySet()) {
            statsMap.put(uuid, new long[]{bountiesPlaced.getOrDefault(uuid, 0),
                Double.doubleToLongBits(totalSpent.getOrDefault(uuid, 0.0))});
        }
        // Everything is queued while the lock is held, so no later change can be overwritten.
        List<CompletableFuture<Void>> writes = new ArrayList<>();
        writes.add(storage.saveAll(activeBounties.values()));
        writes.add(storage.savePlayerStats(statsMap));
        if (payoutsUnsaved) {
            payoutsUnsaved = false;
            writes.add(storage.savePaidOuts(paidOuts).whenComplete(this::noteFailedPayoutWrite));
            writes.add(storage.savePayoutHistory(payoutHistory).whenComplete(this::noteFailedPayoutWrite));
        }
        return CompletableFuture.allOf(writes.toArray(new CompletableFuture<?>[0]));
    }

    /** Record a payout to a player (killer). */
    public synchronized void recordPayout(UUID playerUuid, UUID targetUuid, double amount) {
        double newTotal = paidOuts.merge(playerUuid, amount, Double::sum);
        PayoutRecord record = new PayoutRecord(targetUuid, amount, System.currentTimeMillis());
        payoutHistory.computeIfAbsent(playerUuid, k -> new ArrayList<>()).add(record);
        storage.addPayout(playerUuid, record, newTotal).whenComplete(this::noteFailedPayoutWrite);
    }

    private void noteFailedPayoutWrite(Void ignored, Throwable error) {
        if (error != null) {
            payoutsUnsaved = true;
        }
    }

    /** Get total paid out for a player (killer). */
    public double getTotalPaidOut(UUID playerUuid) {
        return paidOuts.getOrDefault(playerUuid, 0.0);
    }

    /** Get total amount a player has spent placing bounties. */
    public double getTotalSpent(UUID playerUuid) {
        return totalSpent.getOrDefault(playerUuid, 0.0);
    }

    /** Get number of bounties placed by a player. */
    public int getBountiesPlaced(UUID playerUuid) {
        return bountiesPlaced.getOrDefault(playerUuid, 0);
    }

    /** Return top paid-out players sorted desc by amount. */
    public List<Map.Entry<UUID, Double>> getTopPaidOuts(int limit) {
        return paidOuts.entrySet().stream()
            .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
            .limit(limit)
            .collect(Collectors.toList());
    }

    /** Get number of payout history records for a player. */
    public synchronized int getPayoutHistorySize(UUID playerUuid) {
        return payoutHistory.getOrDefault(playerUuid, Collections.emptyList()).size();
    }

    /** Get a page of payout history for a player (1-based page). */
    public synchronized List<PayoutRecord> getPayoutHistoryPage(UUID playerUuid, int page, int pageSize) {
        if (page <= 0) page = 1;
        if (pageSize <= 0) pageSize = 10;
        List<PayoutRecord> list = payoutHistory.getOrDefault(playerUuid, Collections.emptyList());
        int from = (page - 1) * pageSize;
        if (from >= list.size()) return new ArrayList<>();
        int to = Math.min(from + pageSize, list.size());
        return new ArrayList<>(list.subList(from, to));
    }

    /** Check if a player is on cooldown for creating bounties. */
    public boolean isOnCooldown(UUID uuid, int cooldownSeconds) {
        if (cooldownSeconds <= 0) return false;
        Long lastTime = cooldowns.get(uuid);
        if (lastTime == null) return false;
        long elapsed = (System.currentTimeMillis() - lastTime) / 1000;
        return elapsed < cooldownSeconds;
    }

    /** Get remaining cooldown time in seconds. */
    public long getRemainingCooldown(UUID uuid, int cooldownSeconds) {
        if (cooldownSeconds <= 0) return 0;
        Long lastTime = cooldowns.get(uuid);
        if (lastTime == null) return 0;
        long elapsed = (System.currentTimeMillis() - lastTime) / 1000;
        return Math.max(0, cooldownSeconds - elapsed);
    }

    /** Set cooldown for a player. */
    public void setCooldown(UUID uuid) {
        cooldowns.put(uuid, System.currentTimeMillis());
    }

    /** Close the manager and storage. */
    public void close() {
        storage.close();
    }

    /** Bounties whose expiry time has passed and which still need refunding. */
    public List<Bounty> getExpiredBounties() {
        return activeBounties.values().stream()
            .filter(Bounty::isExpired)
            .collect(Collectors.toList());
    }
}
