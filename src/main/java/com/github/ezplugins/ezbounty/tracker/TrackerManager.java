package com.github.ezplugins.ezbounty.tracker;

import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import com.github.ezplugins.ezbounty.util.SchedulerCompat;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * The hunter's tracker: points a player's compass at a player who has a bounty.
 *
 * <p>The target is read on the thread that owns the target and the hunter is changed on the thread
 * that owns the hunter, so that this works when the two are in different Folia regions.</p>
 */
public class TrackerManager implements Runnable {
    /** Permission needed to use the tracker. */
    public static final String PERMISSION = "ezbounty.track";

    private final JavaPlugin plugin;
    private final BountyManager bountyManager;
    private final Economy economy;
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final LongSupplier clock;

    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastStarted = new ConcurrentHashMap<>();
    private final Set<UUID> starting = ConcurrentHashMap.newKeySet();

    public TrackerManager(JavaPlugin plugin, BountyManager bountyManager, Economy economy,
                          MessageUtil messages, CurrencyUtil currency) {
        this(plugin, bountyManager, economy, messages, currency, System::currentTimeMillis);
    }

    TrackerManager(JavaPlugin plugin, BountyManager bountyManager, Economy economy,
                   MessageUtil messages, CurrencyUtil currency, LongSupplier clock) {
        this.plugin = plugin;
        this.bountyManager = bountyManager;
        this.economy = economy;
        this.messages = messages;
        this.currency = currency;
        this.clock = clock;
    }

    public TrackerSettings settings() {
        return TrackerSettings.from(plugin.getConfig());
    }

    public boolean isTracking(UUID hunter) {
        return sessions.containsKey(hunter);
    }

    /**
     * Starts tracking a target, charging the hunter. Must be called on the hunter's thread.
     * Nothing is charged unless the target can be tracked right now.
     */
    public void start(Player hunter, UUID targetId, String targetName) {
        TrackerSettings settings = settings();
        UUID hunterId = hunter.getUniqueId();
        if (!settings.enabled()) {
            messages.send(hunter, "tracker-disabled");
            return;
        }
        if (!hunter.hasPermission(PERMISSION)) {
            messages.send(hunter, "no-permission");
            return;
        }
        if (hunterId.equals(targetId)) {
            messages.send(hunter, "tracker-self");
            return;
        }
        if (!bountyManager.hasBounty(targetId)) {
            messages.send(hunter, "no-active-bounty", target(targetName));
            return;
        }
        Session current = sessions.get(hunterId);
        if (current != null && current.targetId.equals(targetId)) {
            messages.send(hunter, "tracker-already", target(targetName));
            return;
        }
        long wait = lastStarted.getOrDefault(hunterId, 0L) + settings.cooldownSeconds() * 1000L - clock.getAsLong();
        if (wait > 0) {
            messages.send(hunter, "tracker-cooldown", MessageUtil.placeholders()
                .add("time", String.valueOf((wait + 999) / 1000)).build());
            return;
        }
        Player target = Bukkit.getPlayer(targetId);
        if (target == null || !hunter.canSee(target)) {
            messages.send(hunter, "tracker-unavailable", target(targetName));
            return;
        }
        // Ignore repeated clicks while the target is being located.
        if (!starting.add(hunterId)) {
            return;
        }
        locate(target, hunter, location -> {
            starting.remove(hunterId);
            begin(hunter, targetId, targetName, location);
        });
    }

    /** Stops the hunter's session. Must be called on the hunter's thread. */
    public void stop(Player hunter) {
        if (sessions.containsKey(hunter.getUniqueId())) {
            end(hunter, "tracker-stopped");
        } else {
            messages.send(hunter, "tracker-not-tracking");
        }
    }

    /** Drops every session, for plugin shutdown. */
    public void clear() {
        sessions.clear();
        starting.clear();
    }

    /** Expires sessions and refreshes the compasses that are due. Runs once a second. */
    @Override
    public void run() {
        TrackerSettings settings = settings();
        long now = clock.getAsLong();
        for (Map.Entry<UUID, Session> entry : sessions.entrySet()) {
            Player hunter = Bukkit.getPlayer(entry.getKey());
            Session session = entry.getValue();
            if (hunter == null) {
                sessions.remove(entry.getKey());
                continue;
            }
            String endReason = null;
            if (!settings.enabled()) {
                endReason = "tracker-disabled";
            } else if (!bountyManager.hasBounty(session.targetId)) {
                endReason = "tracker-bounty-gone";
            } else if (now >= session.expiresAt) {
                endReason = "tracker-expired";
            }
            if (endReason != null) {
                String reason = endReason;
                SchedulerCompat.runForEntity(plugin, hunter, () -> {
                    if (sessions.get(hunter.getUniqueId()) == session) {
                        end(hunter, reason);
                    }
                });
            } else if (now >= session.nextUpdateAt) {
                session.nextUpdateAt = now + settings.updateIntervalSeconds() * 1000L;
                refresh(hunter, session);
            }
        }
    }

    private void refresh(Player hunter, Session session) {
        Player target = Bukkit.getPlayer(session.targetId);
        if (target == null) {
            SchedulerCompat.runForEntity(plugin, hunter, () -> pause(hunter, session));
            return;
        }
        locate(target, hunter, location -> {
            if (sessions.get(hunter.getUniqueId()) != session) {
                return;
            }
            Player online = Bukkit.getPlayer(session.targetId);
            if (online == null || !hunter.canSee(online) || !trackable(hunter, location)) {
                pause(hunter, session);
            } else {
                point(hunter, session, location);
            }
        });
    }

    /** Reads the target on its own thread, then hands the result to the hunter's thread. */
    private void locate(Player target, Player hunter, Consumer<Location> then) {
        SchedulerCompat.runForEntity(plugin, target, () -> {
            Location location = target.hasPermission("ezbounty.exempt") ? null : target.getLocation();
            SchedulerCompat.runForEntity(plugin, hunter, () -> then.accept(location));
        });
    }

    /** Whether the hunter may be pointed at this location; {@code null} means the target is exempt. */
    private boolean trackable(Player hunter, Location location) {
        return location != null
            && location.getWorld() != null
            && location.getWorld().equals(hunter.getWorld())
            && !plugin.getConfig().getStringList("bounty.blacklisted-worlds")
                .contains(location.getWorld().getName());
    }

    private void begin(Player hunter, UUID targetId, String targetName, Location location) {
        TrackerSettings settings = settings();
        if (!settings.enabled() || !bountyManager.hasBounty(targetId) || !trackable(hunter, location)) {
            messages.send(hunter, "tracker-unavailable", target(targetName));
            return;
        }
        double price = settings.price();
        if (price > 0 && (!economy.has(hunter, price)
                || !economy.withdrawPlayer(hunter, price).transactionSuccess())) {
            messages.send(hunter, "insufficient-funds", MessageUtil.placeholders()
                .add("amount", currency.format(price)).build());
            return;
        }

        long now = clock.getAsLong();
        Session previous = sessions.get(hunter.getUniqueId());
        Location original = previous != null ? previous.originalCompass : hunter.getCompassTarget();
        Session session = new Session(targetId, targetName, original,
            now + settings.durationSeconds() * 1000L, now + settings.updateIntervalSeconds() * 1000L);
        sessions.put(hunter.getUniqueId(), session);
        lastStarted.put(hunter.getUniqueId(), now);

        if (settings.giveCompass() && !hunter.getInventory().contains(Material.COMPASS)
                && !hunter.getInventory().addItem(new ItemStack(Material.COMPASS)).isEmpty()) {
            messages.send(hunter, "tracker-inventory-full");
        }
        messages.send(hunter, "tracker-started", MessageUtil.placeholders()
            .add("target", targetName)
            .add("price", currency.format(price))
            .add("duration", String.valueOf(settings.durationSeconds()))
            .add("interval", String.valueOf(settings.updateIntervalSeconds()))
            .build());
        point(hunter, session, location);

        Player target = Bukkit.getPlayer(targetId);
        if (settings.notifyTarget() && target != null) {
            SchedulerCompat.runForEntity(plugin, target, () -> messages.send(target, "tracker-target-warning"));
        }
    }

    private void point(Player hunter, Session session, Location location) {
        session.paused = false;
        hunter.setCompassTarget(location);
        if (settings().showDirection()) {
            Location from = hunter.getLocation();
            actionBar(hunter, messages.getMessage("tracker-direction", MessageUtil.placeholders()
                .add("target", session.targetName)
                .add("direction", direction(location.getX() - from.getX(), location.getZ() - from.getZ()))
                .build()));
        }
    }

    /** Keeps the last known position and says once that the trail went cold. */
    private void pause(Player hunter, Session session) {
        if (!session.paused) {
            session.paused = true;
            messages.send(hunter, "tracker-paused", target(session.targetName));
        }
    }

    private void end(Player hunter, String messageKey) {
        Session session = sessions.remove(hunter.getUniqueId());
        if (session != null) {
            hunter.setCompassTarget(session.originalCompass);
            messages.send(hunter, messageKey, target(session.targetName));
        }
    }

    private static Map<String, String> target(String name) {
        return MessageUtil.placeholders().add("target", name).build();
    }

    private static void actionBar(Player player, String message) {
        if (!message.isEmpty()) {
            player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(message));
        }
    }

    /** Compass point for an offset; in Minecraft north is -Z and east is +X. */
    static String direction(double dx, double dz) {
        String[] points = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        double degrees = Math.toDegrees(Math.atan2(dx, -dz));
        return points[(int) Math.floorMod(Math.round(degrees / 45.0), 8L)];
    }

    private static final class Session {
        private final UUID targetId;
        private final String targetName;
        private final Location originalCompass;
        private final long expiresAt;
        private volatile long nextUpdateAt;
        private boolean paused;

        private Session(UUID targetId, String targetName, Location originalCompass,
                        long expiresAt, long nextUpdateAt) {
            this.targetId = targetId;
            this.targetName = targetName;
            this.originalCompass = originalCompass;
            this.expiresAt = expiresAt;
            this.nextUpdateAt = nextUpdateAt;
        }
    }
}
