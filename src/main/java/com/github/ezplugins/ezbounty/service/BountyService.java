package com.github.ezplugins.ezbounty.service;

import com.github.ezplugins.ezbounty.antiabuse.AntiAbuseGuard;
import com.github.ezplugins.ezbounty.antiabuse.ClaimVerdict;
import com.github.ezplugins.ezbounty.config.BountyConfig;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Every operation that moves money, so that commands, menus, listeners and tasks apply the same
 * rules.
 *
 * <p>Each one holds the {@link BountyManager} monitor from its first check to its last change, so
 * two Folia region threads cannot pay out the same money. A bounty only changes after the economy
 * reports success.</p>
 */
public class BountyService {

    /** How long to leave a bounty alone after one of its refunds failed. */
    private static final long REFUND_RETRY_MS = 3_600_000L;

    private final Logger logger;
    private final BountyConfig config;
    private final BountyManager bountyManager;
    private final Economy economy;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    private final Map<UUID, Long> lastAdd = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastWithdraw = new ConcurrentHashMap<>();
    private final Map<UUID, Long> refundRetryAfter = new ConcurrentHashMap<>();

    public BountyService(Logger logger, BountyConfig config, BountyManager bountyManager, Economy economy,
                         MessageUtil messages, CurrencyUtil currency) {
        this.logger = logger;
        this.config = config;
        this.bountyManager = bountyManager;
        this.economy = economy;
        this.messages = messages;
        this.currency = currency;
    }

    // ── placing ─────────────────────────────────────────────────────────────

    /**
     * Places a bounty or adds to one, charging the player. Tells the player why when it does not.
     *
     * @param addOnly {@code true} for {@code /bounty add}, which needs an existing bounty and uses
     *                its own minimum and cooldown
     * @return whether the money was taken and the bounty changed
     */
    public boolean place(Player player, OfflinePlayer target, String targetName, double amount, boolean addOnly) {
        synchronized (bountyManager) {
            UUID playerId = player.getUniqueId();
            UUID targetId = target.getUniqueId();

            Bounty existing = bountyManager.getBounty(targetId).orElse(null);
            if (existing != null && existing.isExpired()) {
                expire(existing);
                existing = bountyManager.getBounty(targetId).orElse(null);
                if (existing != null) {
                    return refuse(player, "transaction-failed");
                }
            }

            if (!mayPlace(player, target, targetName, existing, addOnly)
                    || !isAllowedAmount(player, amount, existing, addOnly)) {
                return false;
            }

            EconomyResponse charge = economy.has(player, amount) ? economy.withdrawPlayer(player, amount) : null;
            if (charge == null) {
                messages.send(player, "insufficient-funds",
                    MessageUtil.placeholders().add("amount", currency.format(amount)).build());
                return false;
            }
            if (!charge.transactionSuccess()) {
                return refuse(player, "transaction-failed");
            }

            boolean isNew = existing == null;
            bountyManager.createOrAddBounty(targetId, playerId, amount);
            if (addOnly) {
                lastAdd.put(playerId, System.currentTimeMillis());
            } else {
                bountyManager.setCooldown(playerId);
            }
            announcePlaced(player, targetName, amount, bountyManager.getTotalBounty(targetId), isNew);
            return true;
        }
    }

    /** The rules about who may put money on whom. */
    private boolean mayPlace(Player player, OfflinePlayer target, String targetName, Bounty existing, boolean addOnly) {
        if (!player.hasPermission("ezbounty.create")) {
            return refuse(player, "no-permission");
        }
        if (config.getBlacklistedWorlds().contains(player.getWorld().getName())) {
            return refuse(player, "bounty-world-blacklisted");
        }
        if (addOnly && existing == null) {
            messages.send(player, "no-active-bounty", MessageUtil.placeholders().add("target", targetName).build());
            return false;
        }
        if (target.getUniqueId().equals(player.getUniqueId()) && !config.allowSelfBounty()) {
            return refuse(player, "bounty-self-not-allowed");
        }
        // Permissions are only known for online players
        Player online = target.getPlayer();
        if (online != null && online.hasPermission("ezbounty.exempt")) {
            return refuse(player, "bounty-exempt-target");
        }
        int limit = config.getPerPlayerLimit();
        if (limit > 0 && (existing == null || !existing.hasContributor(player.getUniqueId()))) {
            long placed = bountyManager.getAllBounties().stream()
                .filter(bounty -> bounty.hasContributor(player.getUniqueId()))
                .count();
            if (placed >= limit) {
                return refuse(player, "bounty-per-player-limit");
            }
        }
        return true;
    }

    /** Amount limits and cooldowns. */
    private boolean isAllowedAmount(Player player, double amount, Bounty existing, boolean addOnly) {
        double min = addOnly ? config.getMinAddAmount() : config.getMinAmount();
        if (!Double.isFinite(amount) || amount <= 0) {
            return refuse(player, "bounty-invalid-amount");
        }
        if (amount < min) {
            messages.send(player, addOnly ? "bounty-add-too-low" : "bounty-too-low",
                MessageUtil.placeholders().add("min", currency.format(min)).build());
            return false;
        }
        double max = config.getMaxAmount();
        if (max > 0 && amount > max) {
            messages.send(player, "bounty-too-high",
                MessageUtil.placeholders().add("max", currency.format(max)).build());
            return false;
        }
        UUID playerId = player.getUniqueId();
        long wait = addOnly
            ? remaining(lastAdd, playerId, config.getAddCooldown())
            : bountyManager.getRemainingCooldown(playerId, config.getCreateCooldown());
        if (wait > 0) {
            return onCooldown(player, wait);
        }
        double maxTotal = config.getMaxTotalPerPlayer();
        double current = existing == null ? 0.0 : existing.getTotalAmount();
        if (maxTotal > 0 && current + amount > maxTotal) {
            messages.send(player, "bounty-total-too-high",
                MessageUtil.placeholders().add("max", currency.format(maxTotal)).build());
            return false;
        }
        return true;
    }

    private void announcePlaced(Player player, String targetName, double amount, double total, boolean isNew) {
        Map<String, String> placeholders = MessageUtil.placeholders()
            .add("player", player.getName())
            .add("amount", currency.format(amount))
            .add("target", targetName)
            .add("total", currency.format(total))
            .build();
        messages.send(player, isNew ? "bounty-created" : "bounty-added", placeholders);
        if (config.announceCreate()) {
            Bukkit.broadcastMessage(messages.getMessage(
                isNew ? "bounty-created-broadcast" : "bounty-added-broadcast", placeholders));
        }
    }

    // ── withdrawing ─────────────────────────────────────────────────────────

    /** Returns the player's own stake, less the configured fee. */
    public void withdraw(Player player, OfflinePlayer target, String targetName) {
        synchronized (bountyManager) {
            Map<String, String> about = MessageUtil.placeholders().add("target", targetName).build();
            Bounty bounty = bountyManager.getBounty(target.getUniqueId()).orElse(null);
            if (bounty == null) {
                messages.send(player, "no-active-bounty", about);
                return;
            }
            UUID playerId = player.getUniqueId();
            if (!bounty.hasContributor(playerId)) {
                messages.send(player, "bounty-not-contributor", about);
                return;
            }
            long wait = remaining(lastWithdraw, playerId, config.getWithdrawCooldown());
            if (wait > 0) {
                onCooldown(player, wait);
                return;
            }

            double stake = bounty.getContribution(playerId);
            double feePercent = config.getWithdrawFeePercent();
            double refund = stake - stake * (feePercent / 100.0);
            if (!pay(player, refund)) {
                messages.send(player, "transaction-failed");
                return;
            }
            bountyManager.withdrawContribution(target.getUniqueId(), playerId, feePercent);
            lastWithdraw.put(playerId, System.currentTimeMillis());

            if (feePercent > 0) {
                messages.send(player, "bounty-withdraw-fee", MessageUtil.placeholders()
                    .add("amount", currency.format(stake - refund))
                    .add("percent", String.format("%.0f", feePercent))
                    .build());
            }
            messages.send(player, "bounty-withdrawn", MessageUtil.placeholders()
                .add("amount", currency.format(refund))
                .add("target", targetName)
                .build());
            if (config.announceCreate()) {
                Bukkit.broadcastMessage(messages.getMessage("bounty-withdrawn-broadcast", MessageUtil.placeholders()
                    .add("player", player.getName())
                    .add("target", targetName)
                    .build()));
            }
        }
    }

    // ── claiming ────────────────────────────────────────────────────────────

    /**
     * Pays the bounty on {@code victim} to {@code killer}, if the anti-abuse rules allow it.
     *
     * @return the amount paid, or empty when nothing was claimed
     */
    public OptionalDouble claim(Player killer, Player victim, AntiAbuseGuard guard) {
        synchronized (bountyManager) {
            UUID killerId = killer.getUniqueId();
            UUID victimId = victim.getUniqueId();
            Bounty bounty = bountyManager.getBounty(victimId).orElse(null);
            // Nobody collects on themselves, and an expired bounty belongs to its contributors.
            if (bounty == null || killerId.equals(victimId) || bounty.isExpired()) {
                return OptionalDouble.empty();
            }

            // Anti-abuse: the bounty stays on the target when a claim is denied.
            long now = System.currentTimeMillis();
            ClaimVerdict verdict = guard.check(killerId, victimId, ipOf(killer), ipOf(victim),
                bounty.getContributors().keySet(), now);
            if (!verdict.isAllowed()) {
                bountyManager.getActivityStats().claimDenied(verdict);
                messages.send(killer, verdict.messageKey(),
                    MessageUtil.placeholders().add("target", victim.getName()).build());
                return OptionalDouble.empty();
            }

            double total = bounty.getTotalAmount();
            double payout = total - total * (config.getTaxPercent() / 100.0);
            if (!pay(killer, payout)) {
                messages.send(killer, "transaction-failed");
                return OptionalDouble.empty();
            }
            bountyManager.recordPayout(killerId, victimId, payout);
            bountyManager.removeBounty(victimId);
            guard.recordClaim(killerId, victimId, now);
            bountyManager.getActivityStats().bountyClaimed();
            return OptionalDouble.of(payout);
        }
    }

    private static String ipOf(Player player) {
        var address = player.getAddress();
        return address == null || address.getAddress() == null ? null : address.getAddress().getHostAddress();
    }

    // ── refunding ───────────────────────────────────────────────────────────

    /** Refunds an expired bounty and announces it once every contributor has their money. */
    public void expire(Bounty bounty) {
        UUID targetId = bounty.getTargetUuid();
        if (refund(targetId, null)) {
            String name = Bukkit.getOfflinePlayer(targetId).getName();
            Bukkit.broadcastMessage(messages.getMessage("bounty-expired-broadcast", MessageUtil.placeholders()
                .add("target", name != null ? name : targetId.toString().substring(0, 8))
                .build()));
        }
    }

    /**
     * Returns every contributor's stake. A stake that cannot be paid stays on the bounty and is
     * tried again later.
     *
     * @param messageKey sent to online contributors with {@code amount} and {@code target}, or {@code null}
     * @return whether the bounty is now gone
     */
    public boolean refund(UUID targetId, String messageKey) {
        synchronized (bountyManager) {
            Bounty bounty = bountyManager.getBounty(targetId).orElse(null);
            if (bounty == null || System.currentTimeMillis() < refundRetryAfter.getOrDefault(targetId, 0L)) {
                return false;
            }
            String targetName = messageKey == null ? null : Bukkit.getOfflinePlayer(targetId).getName();

            List<UUID> settled = new ArrayList<>();
            boolean failed = false;
            for (Map.Entry<UUID, Double> stake : new HashMap<>(bounty.getContributors()).entrySet()) {
                UUID contributor = stake.getKey();
                // Money an administrator added belongs to nobody
                if (!BountyManager.SERVER_UUID.equals(contributor)) {
                    if (!pay(Bukkit.getOfflinePlayer(contributor), stake.getValue())) {
                        failed = true;
                        continue;
                    }
                    Player online = Bukkit.getPlayer(contributor);
                    if (messageKey != null && online != null) {
                        messages.send(online, messageKey, MessageUtil.placeholders()
                            .add("amount", currency.format(stake.getValue()))
                            .add("target", targetName != null ? targetName : "Unknown")
                            .build());
                    }
                }
                settled.add(contributor);
            }

            if (failed) {
                refundRetryAfter.put(targetId, System.currentTimeMillis() + REFUND_RETRY_MS);
            } else {
                refundRetryAfter.remove(targetId);
            }
            bountyManager.removeStakes(targetId, settled);
            return !bountyManager.hasBounty(targetId);
        }
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    /** Deposits and reports whether it worked. Nothing is sent to the economy for zero. */
    private boolean pay(OfflinePlayer player, double amount) {
        if (amount <= 0) {
            return true;
        }
        EconomyResponse response = economy.depositPlayer(player, amount);
        if (response != null && response.transactionSuccess()) {
            return true;
        }
        logger.warning("Could not pay " + amount + " to " + player.getUniqueId() + ": "
            + (response == null ? "no response" : response.errorMessage));
        return false;
    }

    private static long remaining(Map<UUID, Long> last, UUID player, int cooldownSeconds) {
        Long time = last.get(player);
        if (cooldownSeconds <= 0 || time == null) {
            return 0;
        }
        return Math.max(0, cooldownSeconds - (System.currentTimeMillis() - time) / 1000);
    }

    private boolean onCooldown(Player player, long seconds) {
        messages.send(player, "cooldown-active",
            MessageUtil.placeholders().add("time", String.valueOf(seconds)).build());
        return false;
    }

    private boolean refuse(Player player, String messageKey) {
        messages.send(player, messageKey);
        return false;
    }
}
