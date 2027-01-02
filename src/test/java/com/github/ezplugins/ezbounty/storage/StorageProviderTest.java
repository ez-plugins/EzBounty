package com.github.ezplugins.ezbounty.storage;

import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.model.PayoutRecord;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Round trips through every backend. The MySQL test runs when {@code EZBOUNTY_MYSQL_HOST} is set,
 * with {@code EZBOUNTY_MYSQL_PORT}, {@code EZBOUNTY_MYSQL_USER} and {@code EZBOUNTY_MYSQL_PASSWORD}
 * optional. It needs an empty database called {@code ezbounty_test}.
 */
class StorageProviderTest {

    public static class TestPlugin extends JavaPlugin { }

    private JavaPlugin plugin;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        plugin = MockBukkit.load(TestPlugin.class);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void yamlKeepsEverything() {
        roundTrip(() -> new YamlStorageProvider(plugin));
    }

    @Test
    void sqliteKeepsEverything() {
        roundTrip(() -> new JaloquentStorageProvider(plugin, null, false));
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "EZBOUNTY_MYSQL_HOST", matches = ".+")
    void mysqlKeepsEverything() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("host", System.getenv("EZBOUNTY_MYSQL_HOST"));
        config.set("port", Integer.parseInt(System.getenv().getOrDefault("EZBOUNTY_MYSQL_PORT", "3306")));
        config.set("username", System.getenv().getOrDefault("EZBOUNTY_MYSQL_USER", "root"));
        config.set("password", System.getenv().getOrDefault("EZBOUNTY_MYSQL_PASSWORD", ""));
        config.set("database", "ezbounty_test");

        // A prefix of its own each run, which also covers custom prefixes
        for (String prefix : new String[] {"ezbounty_", "t" + System.nanoTime() + "_"}) {
            config.set("table-prefix", prefix);
            StorageProvider storage = open(() -> new JaloquentStorageProvider(plugin, config, true));
            storage.saveAll(List.of()).join();
            storage.savePaidOuts(Map.of()).join();
            storage.savePayoutHistory(Map.of()).join();
            storage.savePlayerStats(Map.of()).join();
            storage.close();
            roundTrip(() -> new JaloquentStorageProvider(plugin, config, true));
        }
    }

    private static StorageProvider open(Supplier<StorageProvider> factory) {
        StorageProvider storage = factory.get();
        assertTrue(storage.init());
        return storage;
    }

    private void roundTrip(Supplier<StorageProvider> factory) {
        UUID target = UUID.randomUUID();
        UUID contributor = UUID.randomUUID();
        UUID killer = UUID.randomUUID();
        Bounty bounty = new Bounty(target, Map.of(contributor, 100.5), 1_700_000_000_000L, 1_800_000_000_000L);

        StorageProvider storage = open(factory);
        storage.saveBounty(bounty).join();
        assertBounty(bounty, storage.loadBounties().join());

        storage.saveAll(List.of(bounty)).join();
        storage.addPayout(killer, new PayoutRecord(target, 40, 1000L), 40).join();
        storage.addPayout(killer, new PayoutRecord(target, 2.5, 2000L), 42.5).join();
        storage.savePlayerStats(Map.of(contributor, new long[] {3, Double.doubleToLongBits(100.5)})).join();
        storage.close();

        storage = open(factory);
        assertBounty(bounty, storage.loadBounties().join());
        assertEquals(Map.of(killer, 42.5), storage.loadPaidOuts().join());
        List<PayoutRecord> history = storage.loadPayoutHistory().join().get(killer);
        assertEquals(List.of(40.0, 2.5), history.stream().map(PayoutRecord::getAmount).toList());
        long[] stats = storage.loadPlayerStats().join().get(contributor);
        assertEquals(3, stats[0]);
        assertEquals(100.5, Double.longBitsToDouble(stats[1]));

        // Writes happen in the order requested, so a removal is never overtaken by an earlier save
        for (int i = 0; i < 100; i++) {
            Bounty shortLived = new Bounty(UUID.randomUUID(), Map.of(contributor, 1.0), 1L, 0L);
            storage.saveBounty(shortLived);
            storage.removeBounty(shortLived.getTargetUuid());
        }
        storage.removeBounty(target);
        assertTrue(storage.loadBounties().join().isEmpty());
        storage.close();
    }

    private static void assertBounty(Bounty expected, Collection<Bounty> loaded) {
        assertEquals(1, loaded.size());
        Bounty actual = loaded.iterator().next();
        assertEquals(expected.getTargetUuid(), actual.getTargetUuid());
        assertEquals(expected.getContributors(), actual.getContributors());
        assertEquals(expected.getCreatedTime(), actual.getCreatedTime());
        assertEquals(expected.getExpiryTime(), actual.getExpiryTime());
    }

    private File yamlFile(String content) throws IOException {
        File file = new File(plugin.getDataFolder(), "bounties.yml");
        plugin.getDataFolder().mkdirs();
        Files.writeString(file.toPath(), content);
        return file;
    }

    @Test
    void brokenYamlIsLeftAlone() throws IOException {
        File file = yamlFile("bounties: [unclosed\n");

        assertFalse(new YamlStorageProvider(plugin).init());
        assertEquals("bounties: [unclosed\n", Files.readString(file.toPath()));
    }

    @Test
    void invalidYamlEntryFailsTheLoad() throws IOException {
        yamlFile("bounties:\n  not-a-uuid:\n    created: 1\n");
        StorageProvider storage = open(() -> new YamlStorageProvider(plugin));

        assertThrows(CompletionException.class, () -> storage.loadBounties().join());
        storage.close();
    }

    @Test
    void storedNaNAmountsAreIgnored() throws IOException {
        UUID target = UUID.randomUUID();
        UUID good = UUID.randomUUID();
        yamlFile("bounties:\n  " + target + ":\n    contributors:\n      " + good + ": 5.0\n      "
            + UUID.randomUUID() + ": .NaN\n");
        StorageProvider storage = open(() -> new YamlStorageProvider(plugin));

        assertEquals(Map.of(good, 5.0), storage.loadBounties().join().iterator().next().getContributors());
        storage.close();
    }

    @Test
    void sqliteTableWithAnotherLayoutStopsStartup() throws SQLException {
        plugin.getDataFolder().mkdirs();
        try (Connection connection = DriverManager.getConnection(
                "jdbc:sqlite:" + new File(plugin.getDataFolder(), "data.db"));
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE ezbounty_bounties (target_uuid TEXT PRIMARY KEY)");
        }

        assertFalse(new JaloquentStorageProvider(plugin, null, false).init());
    }
}
