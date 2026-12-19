package com.github.ezplugins.ezbounty.gui;

import org.mockbukkit.mockbukkit.MockBukkit;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.github.ezplugins.ezbounty.config.BountyConfig;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.storage.YamlStorageProvider;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import com.github.ezplugins.ezbounty.model.Bounty;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class GUITest {
    private JavaPlugin plugin;

    @BeforeEach
    public void setUp() {
        MockBukkit.mock();
        // create a lightweight test plugin to supply to providers
        plugin = MockBukkit.load(TestPlugin.class);
    }

    @AfterEach
    public void tearDown() {
        MockBukkit.unmock();
    }

    public static class TestPlugin extends JavaPlugin { }

    @Test
    public void testListGuiOpensAndHolderIsSet() {
        // Setup storage and managers
        YamlStorageProvider storage = new YamlStorageProvider(plugin);
        assertTrue(storage.init());

        BountyManager manager = new BountyManager(plugin.getLogger(), new BountyConfig(plugin.getConfig()), storage);
        manager.init().join();

        // Minimal messages and currency config
        YamlConfiguration messages = new YamlConfiguration();
        messages.set("gui-info-title", "Bounty Info");
        messages.set("gui-info-contributors", "Contributors");
        messages.set("gui-info-no-contributors", "None");
        messages.set("gui-previous-page", "Back");

        MessageUtil mu = new MessageUtil(messages);

        YamlConfiguration currencyCfg = new YamlConfiguration();
        currencyCfg.set("symbol", "$" );
        currencyCfg.set("symbol-position", "before");
        currencyCfg.set("decimal-places", 2);
        CurrencyUtil cu = new CurrencyUtil(currencyCfg);

        BountyListGUI listGui = new BountyListGUI(plugin, manager, mu, cu);
        BountyInfoGUI infoGui = new BountyInfoGUI(plugin, mu, cu, listGui);
        listGui.setInfoGui(infoGui);

        try {
            Object srv = org.bukkit.Bukkit.getServer();
            Player player = (Player) srv.getClass().getMethod("addPlayer").invoke(srv);

            // Open GUI for player
            listGui.open(player);

            assertNotNull(player.getOpenInventory());
            assertEquals(player.getOpenInventory().getTopInventory().getHolder(), listGui);
        } catch (ReflectiveOperationException ex) {
            fail("Failed to create mock player: " + ex.getMessage());
        }
    }

    @Test
    public void testClickOpensInfoGuiFromList() {
        YamlStorageProvider storage = new YamlStorageProvider(plugin);
        assertTrue(storage.init());

        BountyManager manager = new BountyManager(plugin.getLogger(), new BountyConfig(plugin.getConfig()), storage);
        manager.init().join();

        YamlConfiguration messages = new YamlConfiguration();
        messages.set("gui-info-title", "Bounty Info");
        messages.set("gui-info-contributors", "Contributors");
        messages.set("gui-info-no-contributors", "None");
        messages.set("gui-previous-page", "Back");

        MessageUtil mu = new MessageUtil(messages);

        YamlConfiguration currencyCfg = new YamlConfiguration();
        currencyCfg.set("symbol", "$" );
        currencyCfg.set("symbol-position", "before");
        currencyCfg.set("decimal-places", 2);
        CurrencyUtil cu = new CurrencyUtil(currencyCfg);

        BountyListGUI listGui = new BountyListGUI(plugin, manager, mu, cu);
        BountyInfoGUI infoGui = new BountyInfoGUI(plugin, mu, cu, listGui);
        listGui.setInfoGui(infoGui);

        try {
            Object srv = org.bukkit.Bukkit.getServer();
            Player player = (Player) srv.getClass().getMethod("addPlayer").invoke(srv);

            // Create a bounty and add it
            UUID target = UUID.randomUUID();
            manager.createOrAddBounty(target, player.getUniqueId(), 50.0).join();

            // Open list GUI and click slot 0 where the bounty should appear
            listGui.open(player);
            assertNotNull(player.getOpenInventory());

            // Call handleClick directly to simulate a click on slot 0
            listGui.handleClick(player, 0, player.getOpenInventory().getTopInventory().getItem(0));

            // The BountyInfoGUI opens on the next tick via scheduler; MockBukkit executes tasks synchronously
            assertNotNull(player.getOpenInventory());
            assertEquals(player.getOpenInventory().getTopInventory().getHolder().getClass(), infoGui.getClass());
        } catch (ReflectiveOperationException ex) {
            fail("Failed to create mock player: " + ex.getMessage());
        }
    }
}
