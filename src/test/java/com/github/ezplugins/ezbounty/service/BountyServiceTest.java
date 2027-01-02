package com.github.ezplugins.ezbounty.service;

import com.github.ezplugins.ezbounty.antiabuse.AntiAbuseGuard;
import com.github.ezplugins.ezbounty.antiabuse.AntiAbuseSettings;
import com.github.ezplugins.ezbounty.config.BountyConfig;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.storage.YamlStorageProvider;
import com.github.ezplugins.ezbounty.task.BountyExpiryTask;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BountyServiceTest {

    public static class TestPlugin extends JavaPlugin { }

    private ServerMock server;
    private JavaPlugin plugin;
    private YamlConfiguration settings;
    private YamlStorageProvider storage;
    private BountyManager bounties;
    private BountyService service;
    private AntiAbuseGuard guard;
    private PlayerMock alice;
    private PlayerMock bob;

    /** Net money each player has received; negative means they paid. */
    private final Map<UUID, Double> balance = new ConcurrentHashMap<>();
    private final Set<UUID> brokenAccounts = ConcurrentHashMap.newKeySet();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(TestPlugin.class);
        settings = new YamlConfiguration();
        settings.set("bounty.create-cooldown", 0);
        settings.set("bounty.add-cooldown", 0);
        settings.set("bounty.withdraw-cooldown", 0);
        settings.set("bounty.announce-create", false);
        BountyConfig config = new BountyConfig(settings);

        storage = new YamlStorageProvider(plugin);
        assertTrue(storage.init());
        bounties = new BountyManager(Logger.getLogger("test"), config, storage);
        bounties.init().join();

        YamlConfiguration currency = new YamlConfiguration();
        service = new BountyService(Logger.getLogger("test"), config, bounties, economy(),
            new MessageUtil(new YamlConfiguration()), new CurrencyUtil(currency));
        guard = new AntiAbuseGuard(() -> new AntiAbuseSettings(false, false, false, 0, 0));
        alice = player("Alice");
        bob = player("Bob");
    }

    @AfterEach
    void tearDown() {
        storage.close();
        MockBukkit.unmock();
    }

    /** The test plugin has no plugin.yml, so permissions that default to true are granted here. */
    private PlayerMock player(String name) {
        PlayerMock player = server.addPlayer(name);
        player.addAttachment(plugin, "ezbounty.create", true);
        return player;
    }

    private Economy economy() {
        return (Economy) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Economy.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "has" -> true;
                case "withdrawPlayer", "depositPlayer" -> {
                    UUID player = ((OfflinePlayer) args[0]).getUniqueId();
                    double amount = (double) args[1];
                    if (brokenAccounts.contains(player)) {
                        yield new EconomyResponse(0, 0, EconomyResponse.ResponseType.FAILURE, "broken");
                    }
                    balance.merge(player, method.getName().startsWith("deposit") ? amount : -amount, Double::sum);
                    yield new EconomyResponse(amount, 0, EconomyResponse.ResponseType.SUCCESS, null);
                }
                case "hashCode" -> 1;
                case "equals" -> false;
                default -> null;
            });
    }

    private double balance(OfflinePlayer player) {
        return balance.getOrDefault(player.getUniqueId(), 0.0);
    }

    private boolean create(PlayerMock by, OfflinePlayer target, double amount) {
        return service.place(by, target, target.getName(), amount, false);
    }

    private boolean add(PlayerMock by, OfflinePlayer target, double amount) {
        return service.place(by, target, target.getName(), amount, true);
    }

    @Test
    void failedWithdrawalCreatesNothing() {
        brokenAccounts.add(alice.getUniqueId());

        assertFalse(create(alice, bob, 500));
        assertFalse(bounties.hasBounty(bob.getUniqueId()));
    }

    @Test
    void nonFiniteAmountsAreRefused() {
        for (double amount : new double[] {Double.NaN, Double.POSITIVE_INFINITY, -1}) {
            assertFalse(create(alice, bob, amount));
        }
        assertFalse(bounties.hasBounty(bob.getUniqueId()));
        assertEquals(0, balance(alice));
    }

    @Test
    void addFollowsTheSameRulesAsCreate() {
        assertTrue(create(bob, alice, 100));
        assertFalse(add(alice, alice, 100), "self bounty");

        PlayerMock carl = player("Carl");
        assertTrue(create(bob, carl, 100));
        carl.addAttachment(plugin, "ezbounty.exempt", true);
        assertFalse(add(alice, carl, 100), "exempt target");

        settings.set("bounty.blacklisted-worlds", java.util.List.of(alice.getWorld().getName()));
        assertFalse(add(bob, alice, 100), "blacklisted world");
        assertEquals(0, balance(alice));
    }

    @Test
    void perPlayerLimitCountsBountiesJoinedThroughAdd() {
        settings.set("bounty.per-player-limit", 1);
        PlayerMock carl = player("Carl");
        assertTrue(create(alice, bob, 100));
        assertTrue(create(bob, carl, 100));

        assertFalse(add(alice, carl, 100));
        assertTrue(add(alice, bob, 100), "adding to a bounty already joined is not a new one");
    }

    @Test
    void addAndWithdrawHaveCooldowns() {
        settings.set("bounty.add-cooldown", 30);
        settings.set("bounty.withdraw-cooldown", 30);
        assertTrue(create(bob, alice, 100));
        PlayerMock carl = player("Carl");

        assertTrue(add(carl, alice, 100));
        assertFalse(add(carl, alice, 100));

        service.withdraw(carl, alice, "Alice");
        assertTrue(create(carl, alice, 100));
        service.withdraw(carl, alice, "Alice");
        assertEquals(200, bounties.getTotalBounty(alice.getUniqueId()), "second withdrawal had to wait");
    }

    @Test
    void failedDepositKeepsTheStake() {
        assertTrue(create(alice, bob, 100));
        brokenAccounts.add(alice.getUniqueId());

        service.withdraw(alice, bob, "Bob");

        assertEquals(100, bounties.getTotalBounty(bob.getUniqueId()));
    }

    @Test
    void failedPayoutKeepsTheBounty() {
        assertTrue(create(alice, bob, 100));
        PlayerMock carl = player("Carl");
        brokenAccounts.add(carl.getUniqueId());

        assertTrue(service.claim(carl, bob, guard).isEmpty());
        assertTrue(bounties.hasBounty(bob.getUniqueId()));
        assertEquals(0, bounties.getTotalPaidOut(carl.getUniqueId()));
    }

    @Test
    void nobodyClaimsTheirOwnBounty() {
        assertTrue(create(alice, bob, 100));

        assertTrue(service.claim(bob, bob, guard).isEmpty());
        assertTrue(bounties.hasBounty(bob.getUniqueId()));
    }

    @Test
    void refundKeepsOnlyTheStakesItCouldNotPay() {
        PlayerMock carl = player("Carl");
        assertTrue(create(alice, bob, 100));
        assertTrue(create(carl, bob, 200));
        bounties.setTotal(bob.getUniqueId(), 400);
        brokenAccounts.add(carl.getUniqueId());

        assertFalse(service.refund(bob.getUniqueId(), null));

        assertEquals(0, balance(alice));
        assertEquals(Map.of(carl.getUniqueId(), 200.0),
            bounties.getBounty(bob.getUniqueId()).orElseThrow().getContributors());
        assertEquals(0, balance.getOrDefault(BountyManager.SERVER_UUID, 0.0), "the server is never paid");
    }

    @Test
    void bansIssuedWhileOfflineAreRefunded() {
        assertTrue(create(alice, bob, 100));
        bob.disconnect();
        bob.banPlayer("cheating");

        new BountyExpiryTask(new BountyConfig(settings), bounties, service).run();

        assertFalse(bounties.hasBounty(bob.getUniqueId()));
        assertEquals(0, balance(alice));
    }

    @Test
    void simultaneousWithdrawalsPayOnce() throws InterruptedException {
        for (int round = 0; round < 50; round++) {
            assertTrue(create(alice, bob, 100));
            CountDownLatch start = new CountDownLatch(1);
            Thread[] threads = new Thread[4];
            for (int i = 0; i < threads.length; i++) {
                threads[i] = new Thread(() -> {
                    try {
                        start.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    service.withdraw(alice, bob, "Bob");
                });
                threads[i].start();
            }
            start.countDown();
            for (Thread thread : threads) {
                thread.join();
            }
            assertEquals(0, balance(alice), "round " + round);
        }
    }
}
