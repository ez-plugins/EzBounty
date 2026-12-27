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

    // Activity since the last bStats submission
    private final ActivityStats activityStats = new ActivityStats();
    /** Contributor under which admin adjustments are booked. */
    private static final UUID SERVER_UUID = new UUID(0, 0);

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
     * Initialize the manager by loading bounties from storage.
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
            payoutHistory.putAll(hist);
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
    public CompletableFuture<Boolean> createOrAddBounty(UUID targetUuid, UUID contributor, double amount) {
        long expiryHours = config.getExpiryHours();
        long expiryTime = expiryHours > 0
            ? System.currentTimeMillis() + expiryHours * 3_600_000L
            : 0L;

        // Admin adjustments are not player activity
        if (amount > 0 && !SERVER_UUID.equals(contributor)) {
            activityStats.bountyPlaced();
        }

        Bounty existing = activeBounties.get(targetUuid);
        if (existing == null) {
            Bounty newBounty = new Bounty(targetUuid, new java.util.HashMap<>(), System.currentTimeMillis(), expiryTime);
            newBounty.addContribution(contributor, amount);
            activeBounties.put(targetUuid, newBounty);
            // Track stats
            bountiesPlaced.merge(contributor, 1, Integer::sum);
            totalSpent.merge(contributor, amount, Double::sum);
            return storage.saveBounty(newBounty).thenApply(v -> true);
        } else {
            existing.addContribution(contributor, amount);
            totalSpent.merge(contributor, amount, Double::sum);
            return storage.saveBounty(existing).thenApply(v -> true);
        }
    }

    /**
     * Remove a bounty.
     */
    public CompletableFuture<Boolean> removeBounty(UUID targetUuid) {
        Bounty removed = activeBounties.remove(targetUuid);
        if (removed == null) {
            return CompletableFuture.completedFuture(false);
        }
        return storage.removeBounty(targetUuid).thenApply(v -> true);
    }

    /**
     * Withdraw a specific contributor's stake from a bounty.
     * Returns the refunded amount (after fee), or -1 if not a contributor.
     */
    public double withdrawContribution(UUID targetUuid, UUID contributor, double feePercent) {
        Bounty bounty = activeBounties.get(targetUuid);
        if (bounty == null || !bounty.hasContributor(contributor)) return -1;

        double stake = bounty.getContribution(contributor);
        double fee = stake * (feePercent / 100.0);
        double refund = stake - fee;

        // Remove contributor from bounty
        bounty.getContributors().remove(contributor);

        if (bounty.getContributors().isEmpty()) {
            // No more contributors, so remove bounty entirely
            activeBounties.remove(targetUuid);
            storage.removeBounty(targetUuid);
        } else {
            storage.saveBounty(bounty);
        }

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
    public CompletableFuture<Void> saveAll() {
        Map<UUID, long[]> statsMap = new ConcurrentHashMap<>();
        for (UUID uuid : bountiesPlaced.keySet()) {
            statsMap.put(uuid, new long[]{bountiesPlaced.getOrDefault(uuid, 0),
                Double.doubleToLongBits(totalSpent.getOrDefault(uuid, 0.0))});
        }
        return storage.saveAll(activeBounties.values())
            .thenCompose(v -> storage.savePaidOuts(paidOuts))
            .thenCompose(v -> storage.savePayoutHistory(payoutHistory))
            .thenCompose(v -> storage.savePlayerStats(statsMap));
    }

    /** Record a payout to a player (killer). */
    public void recordPayout(UUID playerUuid, UUID targetUuid, double amount) {
        paidOuts.merge(playerUuid, amount, Double::sum);
        PayoutRecord record = new PayoutRecord(targetUuid, amount, System.currentTimeMillis());
        payoutHistory.computeIfAbsent(playerUuid, k -> new ArrayList<>()).add(record);
        storage.savePaidOuts(paidOuts);
        storage.savePayoutHistory(payoutHistory);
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
    public int getPayoutHistorySize(UUID playerUuid) {
        return payoutHistory.getOrDefault(playerUuid, Collections.emptyList()).size();
    }

    /** Get a page of payout history for a player (1-based page). */
    public List<PayoutRecord> getPayoutHistoryPage(UUID playerUuid, int page, int pageSize) {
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

    /**
     * Identify and remove all bounties whose expiry time has passed.
     *
     * <p>Returns the expired {@link Bounty} objects so the caller
     * ({@link com.github.ezplugins.ezbounty.task.BountyExpiryTask}) can refund
     * contributors and broadcast expiry messages without the manager
     * needing a reference to the economy layer.</p>
     *
     * @return immutable snapshot of expired bounties (before removal)
     */
    public List<Bounty> processExpiredBounties() {
        List<Bounty> expired = new ArrayList<>();
        for (Bounty bounty : activeBounties.values()) {
            if (bounty.isExpired()) {
                expired.add(bounty);
            }
        }
        for (Bounty bounty : expired) {
            activeBounties.remove(bounty.getTargetUuid());
            storage.removeBounty(bounty.getTargetUuid());
        }
        return expired;
    }
}
