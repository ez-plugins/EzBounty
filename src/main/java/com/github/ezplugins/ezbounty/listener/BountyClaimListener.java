package com.github.ezplugins.ezbounty.listener;

import com.github.ezplugins.ezbounty.util.SchedulerCompat;
import com.github.ezplugins.ezbounty.EzBountyPlugin;
import com.github.ezplugins.ezbounty.antiabuse.AntiAbuseGuard;
import com.github.ezplugins.ezbounty.antiabuse.AntiAbuseSettings;
import com.github.ezplugins.ezbounty.antiabuse.ClaimVerdict;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerKickEvent;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.net.InetSocketAddress;
import java.util.UUID;

/**
 * Listens for player deaths and handles bounty payouts.
 * Also handles ban-based refunds.
 */
public class BountyClaimListener implements Listener {
    private final EzBountyPlugin plugin;
    private final BountyManager bountyManager;
    private final Economy economy;
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final AntiAbuseGuard guard;

    public BountyClaimListener(EzBountyPlugin plugin, BountyManager bountyManager, Economy economy,
                                MessageUtil messages, CurrencyUtil currency) {
        this.plugin = plugin;
        this.bountyManager = bountyManager;
        this.economy = economy;
        this.messages = messages;
        this.currency = currency;
        this.guard = new AntiAbuseGuard(() -> AntiAbuseSettings.from(plugin.getConfig().getConfigurationSection("anti-abuse")));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();

        if (killer == null) return;
        if (!killer.hasPermission("ezbounty.claim")) return;

        // World blacklist check
        List<String> blacklistedWorlds = plugin.getConfig().getStringList("bounty.blacklisted-worlds");
        if (!blacklistedWorlds.isEmpty() && blacklistedWorlds.contains(victim.getWorld().getName())) return;

        // Exempt check
        if (victim.hasPermission("ezbounty.exempt")) return;

        Optional<Bounty> bountyOpt = bountyManager.getBounty(victim.getUniqueId());
        if (!bountyOpt.isPresent()) return;

        Bounty bounty = bountyOpt.get();

        // Anti-abuse: the bounty stays on the target when a claim is denied.
        long now = System.currentTimeMillis();
        ClaimVerdict verdict = guard.check(killer.getUniqueId(), victim.getUniqueId(),
            ipOf(killer), ipOf(victim), bounty.getContributors().keySet(), now);
        if (!verdict.isAllowed()) {
            bountyManager.getActivityStats().claimDenied(verdict);
            messages.send(killer, verdict.messageKey(), MessageUtil.placeholders()
                .add("target", victim.getName())
                .build());
            return;
        }

        double totalAmount = bounty.getTotalAmount();
        double taxPercentage = plugin.getConfig().getDouble("bounty.tax-percentage", 0.0);
        double tax = (totalAmount * taxPercentage) / 100.0;
        double payout = totalAmount - tax;

        economy.depositPlayer(killer, payout);
        bountyManager.recordPayout(killer.getUniqueId(), victim.getUniqueId(), payout);
        bountyManager.removeBounty(victim.getUniqueId());
        guard.recordClaim(killer.getUniqueId(), victim.getUniqueId(), now);
        bountyManager.getActivityStats().bountyClaimed();

        String claimedMsg = messages.getMessage("bounty-claimed", MessageUtil.placeholders()
            .add("amount", currency.format(payout))
            .add("target", victim.getName())
            .build());
        sendNotification(killer, claimedMsg);

        if (plugin.getConfig().getBoolean("bounty.announce-collect", true)) {
            String broadcast = messages.getMessage("bounty-claimed-broadcast", MessageUtil.placeholders()
                .add("killer", killer.getName())
                .add("amount", currency.format(payout))
                .add("target", victim.getName())
                .build());
            Bukkit.broadcastMessage(broadcast);
        }
    }

    /** Returns the player's IP address, or {@code null} when unavailable. */
    private static String ipOf(Player player) {
        InetSocketAddress address = player.getAddress();
        return address == null || address.getAddress() == null ? null : address.getAddress().getHostAddress();
    }

    /**
     * Refund bounty contributions when a target is banned (kick by ban).
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerKick(PlayerKickEvent event) {
        if (!plugin.getConfig().getBoolean("bounty.refund-on-ban", true)) return;
        if (!event.getPlayer().isBanned()) return;

        Player banned = event.getPlayer();
        Optional<Bounty> bountyOpt = bountyManager.getBounty(banned.getUniqueId());
        if (!bountyOpt.isPresent()) return;

        Bounty bounty = bountyOpt.get();
        Map<UUID, Double> contributors = bounty.getContributors();

        for (Map.Entry<UUID, Double> entry : contributors.entrySet()) {
            economy.depositPlayer(Bukkit.getOfflinePlayer(entry.getKey()), entry.getValue());
            Player online = Bukkit.getPlayer(entry.getKey());
            if (online != null) {
                messages.send(online, "bounty-refunded-ban", MessageUtil.placeholders()
                    .add("amount", currency.format(entry.getValue()))
                    .add("target", banned.getName())
                    .build());
            }
        }

        bountyManager.removeBounty(banned.getUniqueId());
    }

    /**
     * Send a notification to a player using the configured notification type.
     * Uses universally-available APIs so it works on Paper, Spigot, Folia, and Purpur.
     */
    private void sendNotification(Player player, String message) {
        String type = plugin.getConfig().getString("notification.type", "CHAT").toUpperCase();
        switch (type) {
            case "ACTIONBAR":
                // BungeeCord action-bar API is available on Spigot, Paper, Folia and Purpur
                player.spigot().sendMessage(
                    net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                    net.md_5.bungee.api.chat.TextComponent.fromLegacyText(message));
                break;
            case "TITLE":
                int fadeIn  = plugin.getConfig().getInt("notification.title.fade-in", 10);
                int stay    = plugin.getConfig().getInt("notification.title.stay", 60);
                int fadeOut = plugin.getConfig().getInt("notification.title.fade-out", 10);
                player.sendTitle(message, "", fadeIn, stay, fadeOut);
                break;
            case "BOSSBAR":
                int durationSecs = plugin.getConfig().getInt("notification.bossbar.duration", 5);
                BossBar bar = Bukkit.createBossBar(message, BarColor.YELLOW, BarStyle.SOLID);
                bar.addPlayer(player);
                SchedulerCompat.runForEntityLater(plugin, player, () -> {
                    bar.removePlayer(player);
                    bar.setVisible(false);
                }, durationSecs * 20L);
                break;
            case "CHAT":
            default:
                player.sendMessage(message);
                break;
        }
    }
}
