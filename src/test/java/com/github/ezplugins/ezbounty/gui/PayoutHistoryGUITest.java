package com.github.ezplugins.ezbounty.gui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import com.github.ezplugins.ezbounty.config.BountyConfig;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.storage.YamlStorageProvider;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class PayoutHistoryGUITest {
    private JavaPlugin plugin;

    @BeforeEach
    public void setUp() {
        try {
            Class<?> mb = Class.forName("org.mockbukkit.mockbukkit.MockBukkit");
            mb.getMethod("mock").invoke(null);
            plugin = (JavaPlugin) mb.getMethod("load", Class.class).invoke(null, TestPlugin.class);
        } catch (ClassNotFoundException cnfe) {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, "MockBukkit not available");
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException("Failed to initialize MockBukkit", ex);
        }
    }

    @AfterEach
    public void tearDown() {
        try {
            Class<?> mb = Class.forName("org.mockbukkit.mockbukkit.MockBukkit");
            mb.getMethod("unmock").invoke(null);
        } catch (ReflectiveOperationException ex) {
            // ignore
        }
    }

    public static class TestPlugin extends JavaPlugin {}

    @Test
    public void testHistoryClickOpensDetailWhenNoBounty() {
        YamlStorageProvider storage = new YamlStorageProvider(plugin);
        assertTrue(storage.init());

        BountyManager manager = new BountyManager(plugin.getLogger(), new BountyConfig(plugin.getConfig()), storage);
        manager.init().join();

        YamlConfiguration messages = new YamlConfiguration();
        messages.set("gui-info-title", "Bounty Info");
        messages.set("gui-previous-page", "Back");
        MessageUtil mu = new MessageUtil(messages);

        YamlConfiguration currencyCfg = new YamlConfiguration();
        currencyCfg.set("symbol", "$" );
        currencyCfg.set("symbol-position", "before");
        currencyCfg.set("decimal-places", 2);
        CurrencyUtil cu = new CurrencyUtil(currencyCfg);

        PayoutHistoryGUI historyGui = new PayoutHistoryGUI(plugin, manager, mu, cu);
        PayoutDetailGUI detailGui = new PayoutDetailGUI(plugin, mu, cu);
        historyGui.setDetailGui(detailGui);

        try {
            Object srv = org.bukkit.Bukkit.getServer();
            Player player = (Player) srv.getClass().getMethod("addPlayer").invoke(srv);

            // record a payout for the player
            UUID target = UUID.randomUUID();
            manager.recordPayout(player.getUniqueId(), target, 123.45);

            // Open history GUI (page 0)
            historyGui.open(player, 0);
            assertNotNull(player.getOpenInventory());

            // Find the first non-filler slot that contains the history item
            int clickSlot = -1;
            for (int s = 0; s < player.getOpenInventory().getTopInventory().getSize(); s++) {
                org.bukkit.inventory.ItemStack it = player.getOpenInventory().getTopInventory().getItem(s);
                if (it == null) continue;
                if (it.getType() == org.bukkit.Material.GRAY_STAINED_GLASS_PANE) continue;
                clickSlot = s;
                break;
            }
            assertTrue(clickSlot >= 0, "No history item found in inventory");

            // Simulate click by calling handler on the found slot
            historyGui.handleClick(player, clickSlot, player.getOpenInventory().getTopInventory().getItem(clickSlot));

            // After click, detail GUI should be open
            assertNotNull(player.getOpenInventory());
            assertEquals(player.getOpenInventory().getTopInventory().getHolder().getClass(), detailGui.getClass());
        } catch (ReflectiveOperationException ex) {
            fail("Failed to create mock player: " + ex.getMessage());
        }
    }
}
