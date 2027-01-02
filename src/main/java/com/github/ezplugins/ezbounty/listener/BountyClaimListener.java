package com.github.ezplugins.ezbounty.listener;

import com.github.ezplugins.ezbounty.antiabuse.AntiAbuseGuard;
import com.github.ezplugins.ezbounty.antiabuse.AntiAbuseSettings;
import com.github.ezplugins.ezbounty.config.BountyConfig;
import com.github.ezplugins.ezbounty.service.BountyService;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import com.github.ezplugins.ezbounty.util.SchedulerCompat;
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
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.OptionalDouble;

/**
 * Listens for player deaths and handles bounty payouts.
 * Also handles ban-based refunds.
 */
public class BountyClaimListener implements Listener {
    private final JavaPlugin plugin;
    private final BountyConfig config;
    private final BountyService service;
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final AntiAbuseGuard guard;

    public BountyClaimListener(JavaPlugin plugin, BountyConfig config, BountyService service,
                                MessageUtil messages, CurrencyUtil currency) {
        this.plugin = plugin;
        this.config = config;
        this.service = service;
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
        List<String> blacklistedWorlds = config.getBlacklistedWorlds();
        if (blacklistedWorlds.contains(victim.getWorld().getName())) return;

        // Exempt check
        if (victim.hasPermission("ezbounty.exempt")) return;

        OptionalDouble payout = service.claim(killer, victim, guard);
        if (payout.isEmpty()) return;

        String amount = currency.format(payout.getAsDouble());
        sendNotification(killer, messages.getMessage("bounty-claimed", MessageUtil.placeholders()
            .add("amount", amount)
            .add("target", victim.getName())
            .build()));

        if (plugin.getConfig().getBoolean("bounty.announce-collect", true)) {
            String broadcast = messages.getMessage("bounty-claimed-broadcast", MessageUtil.placeholders()
                .add("killer", killer.getName())
                .add("amount", amount)
                .add("target", victim.getName())
                .build());
            Bukkit.broadcastMessage(broadcast);
        }
    }

    /**
     * Refund bounty contributions when a target is banned (kick by ban).
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerKick(PlayerKickEvent event) {
        if (!config.refundOnBan()) return;
        if (!event.getPlayer().isBanned()) return;

        service.refund(event.getPlayer().getUniqueId(), "bounty-refunded-ban");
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
