package com.github.ezplugins.ezbounty.util;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.ChatColor;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.bukkit.entity.Player;
import org.bukkit.ChatColor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class MessageUtilTest {

    @Test
    public void testGetMessageWithPlaceholdersAndPrefix() {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("prefix", "&a[Pref]");
        cfg.set("greeting", "{prefix} Hello {name}");

        MessageUtil mu = new MessageUtil(cfg);

        Map<String, String> ph = new HashMap<>();
        ph.put("name", "Alice");

        String result = mu.getMessage("greeting", ph);
        String stripped = ChatColor.stripColor(result);
        assertEquals("[Pref] Hello Alice", stripped);
    }

    @Test
    public void testGetMessageListFromStringAndList() {
        YamlConfiguration cfg = new YamlConfiguration();
        // as single string with newlines
        cfg.set("multi1", "line1\nline2");
        // as list
        cfg.set("multi2", List.of("a", "b", "c"));

        MessageUtil mu = new MessageUtil(cfg);

        List<String> r1 = mu.getMessageList("multi1");
        assertEquals(2, r1.size());
        assertEquals("line1", ChatColor.stripColor(r1.get(0)));

        List<String> r2 = mu.getMessageList("multi2");
        assertEquals(3, r2.size());
        assertEquals("a", ChatColor.stripColor(r2.get(0)));
    }

    @Test
    public void testSendMessageToPlayer() {
        MockBukkit.mock();
        try {
            Object srv = org.bukkit.Bukkit.getServer();
            Player player = (Player) srv.getClass().getMethod("addPlayer").invoke(srv);

            YamlConfiguration cfg = new YamlConfiguration();
            cfg.set("prefix", "&a[Pref]");
            cfg.set("welcome", "{prefix} Hello {name}");

            MessageUtil mu = new MessageUtil(cfg);

            Map<String, String> ph = new HashMap<>();
            ph.put("name", "Charlie");

            mu.send(player, "welcome", ph);

            // Player is a MockBukkit PlayerMock; use reflection to call nextMessage()
            String sent = (String) player.getClass().getMethod("nextMessage").invoke(player);
            assertEquals("[Pref] Hello Charlie", ChatColor.stripColor(sent));
        } catch (ReflectiveOperationException ex) {
            fail("Reflection error creating mock player: " + ex.getMessage());
        } finally {
            MockBukkit.unmock();
        }
    }
}
