package com.github.ezplugins.ezbounty.tracker;

import com.github.ezplugins.ezbounty.config.BountyConfig;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.storage.YamlStorageProvider;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrackerManagerTest {
    private ServerMock server;
    private JavaPlugin plugin;
    private BountyManager bounties;
    private TrackerManager tracker;
    private PlayerMock hunter;
    private PlayerMock target;
    private final List<Double> charges = new ArrayList<>();
    private long now = 1_000_000L;
    private boolean funds = true;

    public static class TestPlugin extends JavaPlugin { }

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(TestPlugin.class);
        YamlStorageProvider storage = new YamlStorageProvider(plugin);
        assertTrue(storage.init());
        bounties = new BountyManager(plugin.getLogger(), new BountyConfig(plugin.getConfig()), storage);
        bounties.init().join();

        Economy economy = (Economy) Proxy.newProxyInstance(Economy.class.getClassLoader(),
            new Class<?>[] {Economy.class}, (proxy, method, args) -> {
                if (method.getName().equals("has")) {
                    return funds;
                }
                if (method.getName().equals("withdrawPlayer")) {
                    charges.add((Double) args[args.length - 1]);
                    return new EconomyResponse(0, 0, EconomyResponse.ResponseType.SUCCESS, "");
                }
                return null;
            });
        tracker = new TrackerManager(plugin, bounties, economy, new MessageUtil(new YamlConfiguration()),
            new CurrencyUtil(new YamlConfiguration()), () -> now);

        plugin.getConfig().set("tracker.enabled", true);
        plugin.getConfig().set("tracker.price", 250.0);
        plugin.getConfig().set("tracker.update-interval-seconds", 10);

        hunter = server.addPlayer("Hunter");
        target = server.addPlayer("Target");
        hunter.addAttachment(plugin, TrackerManager.PERMISSION, true);
        bounties.createOrAddBounty(target.getUniqueId(), UUID.randomUUID(), 500.0).join();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private void start() {
        tracker.start(hunter, target.getUniqueId(), "Target");
        server.getScheduler().performTicks(5);
    }

    private void tick() {
        tracker.run();
        server.getScheduler().performTicks(5);
    }

    private Location moveTarget(double x, double z) {
        Location location = new Location(hunter.getWorld(), x, 64, z);
        target.teleport(location);
        return location;
    }

    @Test
    void chargesOnceAndPointsCompass() {
        Location spot = moveTarget(100, 200);
        start();
        assertTrue(tracker.isTracking(hunter.getUniqueId()));
        assertEquals(List.of(250.0), charges);
        assertEquals(spot.getBlockX(), hunter.getCompassTarget().getBlockX());
        assertEquals(spot.getBlockZ(), hunter.getCompassTarget().getBlockZ());

        start();
        assertEquals(List.of(250.0), charges);
    }

    @Test
    void positionUpdatesOnlyAfterTheConfiguredInterval() {
        moveTarget(100, 200);
        start();
        moveTarget(300, 400);

        now += 9_000;
        tick();
        assertEquals(100, hunter.getCompassTarget().getBlockX());

        now += 1_000;
        tick();
        assertEquals(300, hunter.getCompassTarget().getBlockX());
    }

    @Test
    void chargesNothingWhenItCannotStart() {
        plugin.getConfig().set("tracker.enabled", false);
        start();
        plugin.getConfig().set("tracker.enabled", true);

        funds = false;
        start();
        funds = true;

        target.addAttachment(plugin, "ezbounty.exempt", true);
        start();

        assertFalse(tracker.isTracking(hunter.getUniqueId()));
        assertTrue(charges.isEmpty());
    }

    @Test
    void freeTrackingSkipsTheEconomy() {
        plugin.getConfig().set("tracker.price", 0.0);
        funds = false;
        start();
        assertTrue(tracker.isTracking(hunter.getUniqueId()));
        assertTrue(charges.isEmpty());
    }

    @Test
    void endsAfterTheDurationAndRestoresTheCompass() {
        Location original = hunter.getCompassTarget();
        moveTarget(100, 200);
        start();

        now += 300_000;
        tick();
        assertFalse(tracker.isTracking(hunter.getUniqueId()));
        assertEquals(original, hunter.getCompassTarget());
    }

    @Test
    void endsWhenTheBountyIsGone() {
        start();
        bounties.removeBounty(target.getUniqueId()).join();
        tick();
        assertFalse(tracker.isTracking(hunter.getUniqueId()));
    }

    @Test
    void cooldownBlocksAnImmediateRestart() {
        start();
        tracker.stop(hunter);
        start();
        assertFalse(tracker.isTracking(hunter.getUniqueId()));

        now += 60_000;
        start();
        assertTrue(tracker.isTracking(hunter.getUniqueId()));
        assertEquals(2, charges.size());
    }

    @Test
    void compassDirections() {
        assertEquals("N", TrackerManager.direction(0, -10));
        assertEquals("E", TrackerManager.direction(10, 0));
        assertEquals("SW", TrackerManager.direction(-10, 10));
        assertEquals("NW", TrackerManager.direction(-10, -10));
    }
}
