package com.github.ezplugins.ezbounty.gui;

import com.github.ezplugins.ezbounty.config.BountyConfig;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.storage.YamlStorageProvider;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MenuStateTest {

    public static class TestPlugin extends JavaPlugin { }

    private ServerMock server;
    private JavaPlugin plugin;
    private YamlStorageProvider storage;
    private BountyManager bounties;
    private final MessageUtil messages = new MessageUtil(new YamlConfiguration());
    private final CurrencyUtil currency = new CurrencyUtil(new YamlConfiguration());

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(TestPlugin.class);
        storage = new YamlStorageProvider(plugin);
        storage.init();
        bounties = new BountyManager(plugin.getLogger(), new BountyConfig(plugin.getConfig()), storage);
        bounties.init().join();
    }

    @AfterEach
    void tearDown() {
        storage.close();
        MockBukkit.unmock();
    }

    @Test
    void bountyStaysClickableAfterTheListIsRedrawn() {
        bounties.createOrAddBounty(UUID.randomUUID(), UUID.randomUUID(), 100).join();
        BountyListGUI list = new BountyListGUI(plugin, bounties, messages, currency);
        BountyInfoGUI info = new BountyInfoGUI(plugin, messages, currency, list);
        list.setInfoGui(info);
        PlayerMock player = server.addPlayer();
        list.open(player);
        list.open(player); // as sorting and paging do

        list.handleClick(player, 0, player.getOpenInventory().getTopInventory().getItem(0));

        assertEquals(info, player.getOpenInventory().getTopInventory().getHolder());
    }

    @Test
    void pagingFollowsThePlayerWhoseHistoryIsShown() {
        UUID other = UUID.randomUUID();
        for (int i = 0; i < 60; i++) {
            bounties.recordPayout(other, UUID.randomUUID(), 1);
        }
        PayoutHistoryGUI history = new PayoutHistoryGUI(plugin, bounties, messages, currency);
        PlayerMock viewer = server.addPlayer();

        history.open(viewer, other, 0);
        assertEquals(45, count(viewer, Material.PLAYER_HEAD), "no entry overwrites another");

        history.handleClick(viewer, 53, viewer.getOpenInventory().getTopInventory().getItem(53));
        assertEquals(15, count(viewer, Material.PLAYER_HEAD));
    }

    private static int count(PlayerMock player, Material type) {
        Inventory inventory = player.getOpenInventory().getTopInventory();
        int found = 0;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (inventory.getItem(slot) != null && inventory.getItem(slot).getType() == type) {
                found++;
            }
        }
        return found;
    }
}
