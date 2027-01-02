package com.github.ezplugins.ezbounty.util;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds players by name without ever asking Mojang.
 *
 * <p>{@link Bukkit#getOfflinePlayer(String)} can block the thread on a web request for a name the
 * server does not know, which players can trigger at will. This class only knows players who are
 * online, cached by the server or have played here.</p>
 */
public class PlayerLookup implements Listener {

    private final Map<String, UUID> knownNames = new ConcurrentHashMap<>();

    /** Indexes everyone who has played. Reads player data files, so call it off the main thread. */
    public void index() {
        for (OfflinePlayer player : Bukkit.getOfflinePlayers()) {
            String name = player.getName();
            if (name != null) {
                knownNames.merge(key(name), player.getUniqueId(), (current, other) ->
                    Bukkit.getOfflinePlayer(other).getLastPlayed() > Bukkit.getOfflinePlayer(current).getLastPlayed()
                        ? other : current);
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        knownNames.put(key(event.getPlayer().getName()), event.getPlayer().getUniqueId());
    }

    /** The online or previously seen player with this name. */
    public Optional<OfflinePlayer> find(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return Optional.of(online);
        }
        UUID id = knownNames.get(key(name));
        if (id != null) {
            return Optional.of(Bukkit.getOfflinePlayer(id));
        }
        return Optional.ofNullable(cached(name)).filter(OfflinePlayer::hasPlayedBefore);
    }

    private static OfflinePlayer cached(String name) {
        try {
            return Bukkit.getOfflinePlayerIfCached(name);
        } catch (NoSuchMethodError spigotHasNoCacheLookup) {
            return null;
        }
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
