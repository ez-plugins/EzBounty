package com.github.ezplugins.ezbounty.manager;

import com.github.ezplugins.ezbounty.config.BountyConfig;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.model.PayoutRecord;
import com.github.ezplugins.ezbounty.storage.StorageProvider;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link BountyManager}.
 *
 * <p>Uses a fully in-memory {@link StorageProvider} so tests run as plain JUnit
 * with no Bukkit server or MockBukkit required.</p>
 */
public class BountyManagerTest {

    private BountyManager manager;
    private InMemoryStorageProvider storage;
    private UUID playerA;
    private UUID playerB;

    @BeforeEach
    public void setUp() {
        storage = new InMemoryStorageProvider();
        YamlConfiguration cfg = new YamlConfiguration(); // all keys fall back to defaults
        BountyConfig config = new BountyConfig(cfg);
        manager = new BountyManager(Logger.getLogger("BountyManagerTest"), config, storage);
        manager.init().join();
        playerA = UUID.randomUUID();
        playerB = UUID.randomUUID();
    }

    // ── Bounty creation ───────────────────────────────────────────────────────

    @Test
    public void testCreateBountyWhenNoneExists() {
        manager.createOrAddBounty(playerB, playerA, 100.0).join();

        assertTrue(manager.hasBounty(playerB));
        assertEquals(100.0, manager.getTotalBounty(playerB), 0.001);
    }

    @Test
    public void testAddToBountyIncreasesTotal() {
        manager.createOrAddBounty(playerB, playerA, 100.0).join();
        manager.createOrAddBounty(playerB, playerA, 50.0).join();

        assertEquals(150.0, manager.getTotalBounty(playerB), 0.001);
    }

    @Test
    public void testMultipleContributorsToSameBounty() {
        UUID c2 = UUID.randomUUID();
        manager.createOrAddBounty(playerB, playerA, 100.0).join();
        manager.createOrAddBounty(playerB, c2, 200.0).join();

        assertEquals(300.0, manager.getTotalBounty(playerB), 0.001);
        assertEquals(2, manager.getBounty(playerB).map(Bounty::getContributorCount).orElse(0));
    }

    // ── Bounty removal ────────────────────────────────────────────────────────

    @Test
    public void testRemoveBountyMakesItInactive() {
        manager.createOrAddBounty(playerB, playerA, 100.0).join();
        manager.removeBounty(playerB).join();

        assertFalse(manager.hasBounty(playerB));
        assertEquals(0.0, manager.getTotalBounty(playerB), 0.001);
    }

    @Test
    public void testRemoveNonExistentBountyReturnsFalse() {
        CompletableFuture<Boolean> result = manager.removeBounty(UUID.randomUUID());
        assertFalse(result.join());
    }

    // ── Contribution withdrawal ───────────────────────────────────────────────

    @Test
    public void testWithdrawOnlyContributorRemovesBounty() {
        manager.createOrAddBounty(playerB, playerA, 100.0).join();
        double refund = manager.withdrawContribution(playerB, playerA, 10.0); // 10 % fee

        assertEquals(90.0, refund, 0.001);
        assertFalse(manager.hasBounty(playerB)); // bounty deleted when no contributors remain
    }

    @Test
    public void testWithdrawOneOfTwoContributorsKeepsBounty() {
        UUID c2 = UUID.randomUUID();
        manager.createOrAddBounty(playerB, playerA, 100.0).join();
        manager.createOrAddBounty(playerB, c2, 50.0).join();
        manager.withdrawContribution(playerB, playerA, 0.0);

        assertTrue(manager.hasBounty(playerB));
        assertEquals(50.0, manager.getTotalBounty(playerB), 0.001);
    }

    @Test
    public void testWithdrawFromNonExistentBountyReturnsNegativeOne() {
        double refund = manager.withdrawContribution(UUID.randomUUID(), playerA, 0.0);
        assertEquals(-1.0, refund, 0.001);
    }

    @Test
    public void testWithdrawFromBountyWhenNotContributorReturnsNegativeOne() {
        manager.createOrAddBounty(playerB, playerA, 100.0).join();
        double refund = manager.withdrawContribution(playerB, UUID.randomUUID(), 0.0);
        assertEquals(-1.0, refund, 0.001);
    }

    // ── Cooldown ──────────────────────────────────────────────────────────────

    @Test
    public void testCooldownNotActiveBeforeFirstCreate() {
        assertFalse(manager.isOnCooldown(playerA, 60));
    }

    @Test
    public void testCooldownActiveImmediatelyAfterSet() {
        manager.setCooldown(playerA);

        assertTrue(manager.isOnCooldown(playerA, 60));
        assertTrue(manager.getRemainingCooldown(playerA, 60) > 0);
    }

    @Test
    public void testZeroCooldownAlwaysReturnsNotOnCooldown() {
        manager.setCooldown(playerA);
        assertFalse(manager.isOnCooldown(playerA, 0));
    }

    // ── Payout history ────────────────────────────────────────────────────────

    @Test
    public void testRecordPayoutAccumulatesTotal() {
        manager.recordPayout(playerA, playerB, 100.0);
        manager.recordPayout(playerA, playerB, 150.0);

        assertEquals(250.0, manager.getTotalPaidOut(playerA), 0.001);
        assertEquals(2, manager.getPayoutHistorySize(playerA));
    }

    @Test
    public void testGetPayoutHistoryPageReturnsCorrectSlice() {
        for (int i = 1; i <= 15; i++) {
            manager.recordPayout(playerA, playerB, i * 10.0);
        }

        List<PayoutRecord> page1 = manager.getPayoutHistoryPage(playerA, 1, 10);
        List<PayoutRecord> page2 = manager.getPayoutHistoryPage(playerA, 2, 10);

        assertEquals(10, page1.size());
        assertEquals(5, page2.size());
    }

    @Test
    public void testGetPayoutHistoryPageBeyondEndReturnsEmpty() {
        manager.recordPayout(playerA, playerB, 100.0);

        List<PayoutRecord> page = manager.getPayoutHistoryPage(playerA, 99, 10);
        assertTrue(page.isEmpty());
    }

    // ── Leaderboard ───────────────────────────────────────────────────────────

    @Test
    public void testGetTopPaidOutsSortedDescending() {
        UUID c = UUID.randomUUID();
        manager.recordPayout(playerA, playerB, 300.0);
        manager.recordPayout(c, playerB, 100.0);

        List<Map.Entry<UUID, Double>> top = manager.getTopPaidOuts(2);

        assertEquals(2, top.size());
        assertEquals(playerA, top.get(0).getKey()); // highest earner first
        assertEquals(300.0, top.get(0).getValue(), 0.001);
    }

    // ── Expiry ────────────────────────────────────────────────────────────────

    @Test
    public void testGetExpiredBountiesReturnsContributorsToRefund() {
        // Pre-seed the storage with an already-expired bounty so the manager loads it on init
        Bounty expiredBounty = new Bounty(
            playerB,
            Map.of(playerA, 100.0),
            System.currentTimeMillis() - 10_000,
            System.currentTimeMillis() - 5_000  // expired 5 seconds ago
        );
        InMemoryStorageProvider seedStorage = new InMemoryStorageProvider();
        seedStorage.preload(expiredBounty);

        BountyManager freshManager = new BountyManager(
            Logger.getLogger("BountyManagerTest"),
            new BountyConfig(new YamlConfiguration()),
            seedStorage
        );
        freshManager.init().join();

        assertTrue(freshManager.hasBounty(playerB));

        List<Bounty> expired = freshManager.getExpiredBounties();

        assertEquals(1, expired.size());
        assertEquals(playerB, expired.get(0).getTargetUuid());
        assertEquals(100.0, expired.get(0).getContribution(playerA), 0.001);
        // Stays until its contributors have been refunded
        assertTrue(freshManager.hasBounty(playerB));
    }

    @Test
    public void testGetExpiredBountiesLeavesActiveBountiesOut() {
        manager.createOrAddBounty(playerB, playerA, 100.0).join(); // no expiry (expiryTime = 0)

        List<Bounty> expired = manager.getExpiredBounties();

        assertTrue(expired.isEmpty());
        assertTrue(manager.hasBounty(playerB));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Fully in-memory {@link StorageProvider}.
     *
     * <p>All operations complete immediately on the calling thread,
     * making tests deterministic and fast.</p>
     */
    static class InMemoryStorageProvider implements StorageProvider {
        private final Map<UUID, Bounty> bounties = new HashMap<>();
        private Map<UUID, Double> paidOuts = new HashMap<>();
        private Map<UUID, List<PayoutRecord>> history = new HashMap<>();
        private Map<UUID, long[]> stats = new HashMap<>();

        void preload(Bounty bounty) {
            bounties.put(bounty.getTargetUuid(), bounty);
        }

        @Override
        public boolean init() {
            return true;
        }

        @Override
        public void close() {
        }

        @Override
        public CompletableFuture<Collection<Bounty>> loadBounties() {
            return CompletableFuture.completedFuture(new ArrayList<>(bounties.values()));
        }

        @Override
        public CompletableFuture<Void> saveBounty(Bounty bounty) {
            bounties.put(bounty.getTargetUuid(), bounty);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Void> removeBounty(UUID targetUuid) {
            bounties.remove(targetUuid);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Void> saveAll(Collection<Bounty> bs) {
            bs.forEach(b -> bounties.put(b.getTargetUuid(), b));
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Map<UUID, Double>> loadPaidOuts() {
            return CompletableFuture.completedFuture(new HashMap<>(paidOuts));
        }

        @Override
        public CompletableFuture<Void> savePaidOuts(Map<UUID, Double> po) {
            this.paidOuts = new HashMap<>(po);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Map<UUID, List<PayoutRecord>>> loadPayoutHistory() {
            return CompletableFuture.completedFuture(new HashMap<>(history));
        }

        @Override
        public CompletableFuture<Void> savePayoutHistory(Map<UUID, List<PayoutRecord>> h) {
            this.history = new HashMap<>(h);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Void> addPayout(UUID player, PayoutRecord record, double newTotal) {
            paidOuts.put(player, newTotal);
            history.computeIfAbsent(player, k -> new ArrayList<>()).add(record);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Map<UUID, long[]>> loadPlayerStats() {
            return CompletableFuture.completedFuture(new HashMap<>(stats));
        }

        @Override
        public CompletableFuture<Void> savePlayerStats(Map<UUID, long[]> s) {
            this.stats = new HashMap<>(s);
            return CompletableFuture.completedFuture(null);
        }
    }
}
