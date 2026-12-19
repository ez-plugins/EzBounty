package com.github.ezplugins.ezbounty.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Utility class for sending MiniMessage-formatted messages to players.
 * Supports MiniMessage tags (<red>, <gold>, <bold>, etc.) and legacy &amp; color
 * codes for backward compatibility.
 */
public class MessageUtil {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private FileConfiguration messages;

    public MessageUtil(FileConfiguration messages) {
        this.messages = messages;
    }

    /**
     * Hot-swap the backing configuration (used by /bounty reload).
     */
    public void update(FileConfiguration newMessages) {
        this.messages = newMessages;
    }

    /**
     * Send a message to a player with placeholder replacements.
     */
    public void send(Player player, String key, Map<String, String> placeholders) {
        String message = getMessage(key, placeholders);
        if (message != null && !message.isEmpty()) {
            player.sendMessage(message);
        }
    }

    /**
     * Send a message to a player.
     */
    public void send(Player player, String key) {
        send(player, key, new HashMap<>());
    }

    /**
     * Get a §-formatted legacy String for use in sendMessage, item display names,
     * boss bar text, title text, etc. Supports both MiniMessage tags and legacy &amp; codes.
     */
    public String getMessage(String key, Map<String, String> placeholders) {
        String raw = messages.getString(key, "");
        if (raw == null || raw.isEmpty()) return "";
        return LEGACY.serialize(parseComponent(raw, placeholders));
    }

    /**
     * Get a formatted message without placeholders.
     */
    public String getMessage(String key) {
        return getMessage(key, new HashMap<>());
    }

    /**
     * Get the parsed Adventure Component for a message key.
     * Useful for action bars and titles via platform-aware sending.
     */
    public Component getComponent(String key, Map<String, String> placeholders) {
        String raw = messages.getString(key, "");
        if (raw == null || raw.isEmpty()) return Component.empty();
        return parseComponent(raw, placeholders);
    }

    /**
     * Get a formatted list of messages with placeholders.
     */
    public List<String> getMessageList(String key, Map<String, String> placeholders) {
        List<String> rawList = messages.getStringList(key);
        if (rawList != null && !rawList.isEmpty()) {
            List<String> result = new ArrayList<>(rawList.size());
            for (String line : rawList) {
                result.add(LEGACY.serialize(parseComponent(line, placeholders)));
            }
            return result;
        }

        String fallback = messages.getString(key, "");
        if (fallback == null || fallback.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> result = new ArrayList<>();
        for (String line : fallback.split("\n")) {
            result.add(LEGACY.serialize(parseComponent(line, placeholders)));
        }
        return result;
    }

    /**
     * Get a formatted list of messages without placeholders.
     */
    public List<String> getMessageList(String key) {
        return getMessageList(key, new HashMap<>());
    }

    /**
     * Create a placeholder map builder.
     */
    public static PlaceholderBuilder placeholders() {
        return new PlaceholderBuilder();
    }

    private Component parseComponent(String message, Map<String, String> placeholders) {
        if (message == null || message.isEmpty()) return Component.empty();

        String formatted = message;

        // Replace custom placeholders
        Map<String, String> safe = placeholders == null ? new HashMap<>() : placeholders;
        for (Map.Entry<String, String> entry : safe.entrySet()) {
            formatted = formatted.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        // Replace {prefix} from messages.yml if not already substituted
        if (formatted.contains("{prefix}")) {
            String prefixRaw = messages.getString("prefix", "");
            formatted = formatted.replace("{prefix}", legacyToMiniMessage(prefixRaw));
        }

        // Convert legacy & codes to MiniMessage tags for backward compat
        formatted = legacyToMiniMessage(formatted);

        return MM.deserialize(formatted);
    }

    /**
     * Converts Minecraft &amp; color/format codes to MiniMessage tag equivalents
     * so that messages.yml entries using legacy codes continue to work.
     */
    static String legacyToMiniMessage(String input) {
        if (input == null) return "";
        return input
            .replace("&0", "<black>")
            .replace("&1", "<dark_blue>")
            .replace("&2", "<dark_green>")
            .replace("&3", "<dark_aqua>")
            .replace("&4", "<dark_red>")
            .replace("&5", "<dark_purple>")
            .replace("&6", "<gold>")
            .replace("&7", "<gray>")
            .replace("&8", "<dark_gray>")
            .replace("&9", "<blue>")
            .replace("&a", "<green>").replace("&A", "<green>")
            .replace("&b", "<aqua>").replace("&B", "<aqua>")
            .replace("&c", "<red>").replace("&C", "<red>")
            .replace("&d", "<light_purple>").replace("&D", "<light_purple>")
            .replace("&e", "<yellow>").replace("&E", "<yellow>")
            .replace("&f", "<white>").replace("&F", "<white>")
            .replace("&k", "<obfuscated>").replace("&K", "<obfuscated>")
            .replace("&l", "<bold>").replace("&L", "<bold>")
            .replace("&m", "<strikethrough>").replace("&M", "<strikethrough>")
            .replace("&n", "<underlined>").replace("&N", "<underlined>")
            .replace("&o", "<italic>").replace("&O", "<italic>")
            .replace("&r", "<reset>").replace("&R", "<reset>");
    }

    public static class PlaceholderBuilder {
        private final Map<String, String> map = new HashMap<>();

        public PlaceholderBuilder add(String key, String value) {
            map.put(key, value);
            return this;
        }

        public Map<String, String> build() {
            return map;
        }
    }
}
