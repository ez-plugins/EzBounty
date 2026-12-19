package com.github.ezplugins.ezbounty.storage;

import com.github.ezframework.jaloquent.config.DatabaseSettings;
import com.github.ezframework.jaloquent.config.JaloquentConfig;
import com.github.ezframework.jaloquent.exception.MigrationException;
import com.github.ezframework.jaloquent.migration.Migration;
import com.github.ezframework.jaloquent.migration.MigrationRunner;
import com.github.ezframework.jaloquent.model.Model;
import com.github.ezframework.jaloquent.model.ModelFactory;
import com.github.ezframework.jaloquent.model.ModelRepository;
import com.github.ezframework.jaloquent.store.sql.DataSourceJdbcStore;
import com.github.ezframework.javaquerybuilder.query.builder.QueryBuilder;
import com.github.ezframework.javaquerybuilder.query.sql.SqlDialect;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.model.PayoutRecord;
import com.github.ezplugins.ezbounty.storage.migration.M001CreateBountiesTable;
import com.github.ezplugins.ezbounty.storage.migration.M002CreateContributorsTable;
import com.github.ezplugins.ezbounty.storage.migration.M003CreatePayoutsTable;
import com.github.ezplugins.ezbounty.storage.migration.M004CreatePayoutHistoryTable;
import com.github.ezplugins.ezbounty.storage.migration.M005CreatePlayerStatsTable;
import com.github.ezplugins.ezbounty.storage.model.BountyModel;
import com.github.ezplugins.ezbounty.storage.model.ContributorModel;
import com.github.ezplugins.ezbounty.storage.model.PayoutHistoryModel;
import com.github.ezplugins.ezbounty.storage.model.PayoutModel;
import com.github.ezplugins.ezbounty.storage.model.PlayerStatsModel;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * Jaloquent-backed {@link StorageProvider} supporting MySQL and SQLite.
 *
 * <h2>MySQL</h2>
 * Uses a HikariCP connection pool wrapped in {@link DataSourceJdbcStore}.
 *
 * <h2>SQLite</h2>
 * Uses a {@link DataSourceJdbcStore} backed by a {@code DriverManagerDataSource} (single connection,
 * no pool required).
 *
 * <p>Schema migrations run automatically on {@link #init()}.</p>
 */
public class JaloquentStorageProvider implements StorageProvider {

    // ── fields ───────────────────────────────────────────────────────────────

    private final Plugin plugin;
    private final ConfigurationSection config;
    private final boolean isMysql;

    private HikariDataSource hikariDataSource;
    private DataSourceJdbcStore store;

    private ModelRepository<BountyModel> bountyRepo;
    private ModelRepository<ContributorModel> contributorRepo;
    private ModelRepository<PayoutModel> payoutRepo;
    private ModelRepository<PayoutHistoryModel> payoutHistoryRepo;
    private ModelRepository<PlayerStatsModel> playerStatsRepo;

    // ── constructor ───────────────────────────────────────────────────────────

    /**
     * @param plugin  owning plugin (used for logger and data-folder resolution)
     * @param config  {@code storage.mysql} or {@code storage.sqlite} config section
     * @param isMysql {@code true} → MySQL, {@code false} → SQLite
     */
    public JaloquentStorageProvider(Plugin plugin, ConfigurationSection config, boolean isMysql) {
        this.plugin = plugin;
        this.config = config;
        this.isMysql = isMysql;
    }

    // ── StorageProvider ───────────────────────────────────────────────────────

    @Override
    public boolean init() {
        try {
            store = isMysql ? buildMysqlStore() : buildSqliteStore();

            SqlDialect dialect = isMysql ? SqlDialect.MYSQL : SqlDialect.SQLITE;
            runMigrations(dialect);

            bountyRepo = buildRepo("ezbounty_bounties",
                (id, data) -> { BountyModel m = new BountyModel(id); m.fromMap(data); return m; });
            contributorRepo = buildRepo("ezbounty_contributors",
                (id, data) -> { ContributorModel m = new ContributorModel(id); m.fromMap(data); return m; });
            payoutRepo = buildRepo("ezbounty_payouts",
                (id, data) -> { PayoutModel m = new PayoutModel(id); m.fromMap(data); return m; });
            payoutHistoryRepo = buildRepo("ezbounty_payout_history",
                (id, data) -> { PayoutHistoryModel m = new PayoutHistoryModel(id); m.fromMap(data); return m; });
            playerStatsRepo = buildRepo("ezbounty_player_stats",
                (id, data) -> { PlayerStatsModel m = new PlayerStatsModel(id); m.fromMap(data); return m; });

            plugin.getLogger().info("Jaloquent storage initialised ("
                + (isMysql ? "MySQL" : "SQLite") + ").");
            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to initialise Jaloquent storage", e);
            return false;
        }
    }

    @Override
    public void close() {
        if (hikariDataSource != null && !hikariDataSource.isClosed()) {
            hikariDataSource.close();
        }
    }

    // ── bounties ──────────────────────────────────────────────────────────────

    @Override
    public CompletableFuture<Collection<Bounty>> loadBounties() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                List<BountyModel> bountyModels = bountyRepo.query(new QueryBuilder().build());
                List<ContributorModel> allContribs = contributorRepo.query(new QueryBuilder().build());

                Map<String, Map<UUID, Double>> contribMap = new HashMap<>();
                for (ContributorModel cm : allContribs) {
                    contribMap
                        .computeIfAbsent(cm.getTargetUuid(), k -> new HashMap<>())
                        .put(UUID.fromString(cm.getContributorUuid()), cm.getAmount());
                }

                List<Bounty> result = new ArrayList<>();
                for (BountyModel bm : bountyModels) {
                    Map<UUID, Double> contributors = contribMap.getOrDefault(bm.getId(), new HashMap<>());
                    result.add(new Bounty(
                        UUID.fromString(bm.getId()),
                        contributors,
                        bm.getCreatedTime(),
                        bm.getExpiryTime()
                    ));
                }
                return result;
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load bounties", e);
                return List.of();
            }
        });
    }

    @Override
    public CompletableFuture<Void> saveBounty(Bounty bounty) {
        return CompletableFuture.runAsync(() -> {
            try {
                String targetId = bounty.getTargetUuid().toString();

                // Upsert bounty row
                BountyModel bm = bountyRepo.find(targetId)
                    .orElse(new BountyModel(targetId));
                bm.setCreatedTime(bounty.getCreatedTime());
                bm.setExpiryTime(bounty.getExpiryTime());
                bm.save(bountyRepo);

                // Replace contributor rows for this target
                deleteContributorsFor(targetId);
                for (Map.Entry<UUID, Double> e : bounty.getContributors().entrySet()) {
                    ContributorModel cm = new ContributorModel(UUID.randomUUID().toString());
                    cm.setTargetUuid(targetId);
                    cm.setContributorUuid(e.getKey().toString());
                    cm.setAmount(e.getValue());
                    cm.save(contributorRepo);
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save bounty " + bounty.getTargetUuid(), e);
            }
        });
    }

    @Override
    public CompletableFuture<Void> removeBounty(UUID targetUuid) {
        return CompletableFuture.runAsync(() -> {
            try {
                String targetId = targetUuid.toString();
                deleteContributorsFor(targetId);
                bountyRepo.delete(targetId);
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to remove bounty " + targetUuid, e);
            }
        });
    }

    @Override
    public CompletableFuture<Void> saveAll(Collection<Bounty> bounties) {
        return CompletableFuture.runAsync(() -> {
            try {
                // Truncate then reinsert (idiomatic save-all)
                for (ContributorModel cm : contributorRepo.query(new QueryBuilder().build())) cm.delete(contributorRepo);
                for (BountyModel bm : bountyRepo.query(new QueryBuilder().build())) bm.delete(bountyRepo);

                for (Bounty bounty : bounties) {
                    String targetId = bounty.getTargetUuid().toString();
                    BountyModel bm = new BountyModel(targetId);
                    bm.setCreatedTime(bounty.getCreatedTime());
                    bm.setExpiryTime(bounty.getExpiryTime());
                    bm.save(bountyRepo);

                    for (Map.Entry<UUID, Double> e : bounty.getContributors().entrySet()) {
                        ContributorModel cm = new ContributorModel(UUID.randomUUID().toString());
                        cm.setTargetUuid(targetId);
                        cm.setContributorUuid(e.getKey().toString());
                        cm.setAmount(e.getValue());
                        cm.save(contributorRepo);
                    }
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save all bounties", e);
            }
        });
    }

    // ── payouts ───────────────────────────────────────────────────────────────

    @Override
    public CompletableFuture<Map<UUID, Double>> loadPaidOuts() {
        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, Double> result = new HashMap<>();
            try {
                for (PayoutModel pm : payoutRepo.query(new QueryBuilder().build())) {
                    result.put(UUID.fromString(pm.getId()), pm.getTotal());
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load payouts", e);
            }
            return result;
        });
    }

    @Override
    public CompletableFuture<Void> savePaidOuts(Map<UUID, Double> paidOuts) {
        return CompletableFuture.runAsync(() -> {
            try {
                for (PayoutModel pm : payoutRepo.query(new QueryBuilder().build())) pm.delete(payoutRepo);
                for (Map.Entry<UUID, Double> e : paidOuts.entrySet()) {
                    PayoutModel pm = new PayoutModel(e.getKey().toString());
                    pm.setTotal(e.getValue());
                    pm.save(payoutRepo);
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save payouts", e);
            }
        });
    }

    // ── payout history ────────────────────────────────────────────────────────

    @Override
    public CompletableFuture<Map<UUID, List<PayoutRecord>>> loadPayoutHistory() {
        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, List<PayoutRecord>> result = new HashMap<>();
            try {
                for (PayoutHistoryModel hm : payoutHistoryRepo.query(new QueryBuilder().build())) {
                    UUID player = UUID.fromString(hm.getPlayerUuid());
                    UUID target = UUID.fromString(hm.getTargetUuid());
                    result.computeIfAbsent(player, k -> new ArrayList<>())
                          .add(new PayoutRecord(target, hm.getAmount(), hm.getTime()));
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load payout history", e);
            }
            return result;
        });
    }

    @Override
    public CompletableFuture<Void> savePayoutHistory(Map<UUID, List<PayoutRecord>> history) {
        return CompletableFuture.runAsync(() -> {
            try {
                for (PayoutHistoryModel hm : payoutHistoryRepo.query(new QueryBuilder().build())) hm.delete(payoutHistoryRepo);
                for (Map.Entry<UUID, List<PayoutRecord>> e : history.entrySet()) {
                    for (PayoutRecord r : e.getValue()) {
                        PayoutHistoryModel hm = new PayoutHistoryModel(UUID.randomUUID().toString());
                        hm.setPlayerUuid(e.getKey().toString());
                        hm.setTargetUuid(r.getTargetUuid().toString());
                        hm.setAmount(r.getAmount());
                        hm.setTime(r.getTime());
                        hm.save(payoutHistoryRepo);
                    }
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save payout history", e);
            }
        });
    }

    // ── player stats ──────────────────────────────────────────────────────────

    @Override
    public CompletableFuture<Map<UUID, long[]>> loadPlayerStats() {
        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, long[]> result = new HashMap<>();
            try {
                for (PlayerStatsModel sm : playerStatsRepo.query(new QueryBuilder().build())) {
                    result.put(UUID.fromString(sm.getId()),
                        new long[]{sm.getBountiesPlaced(), sm.getTotalSpentBits()});
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load player stats", e);
            }
            return result;
        });
    }

    @Override
    public CompletableFuture<Void> savePlayerStats(Map<UUID, long[]> stats) {
        return CompletableFuture.runAsync(() -> {
            try {
                for (PlayerStatsModel sm : playerStatsRepo.query(new QueryBuilder().build())) sm.delete(playerStatsRepo);
                for (Map.Entry<UUID, long[]> e : stats.entrySet()) {
                    PlayerStatsModel sm = new PlayerStatsModel(e.getKey().toString());
                    sm.setBountiesPlaced(e.getValue()[0]);
                    sm.setTotalSpentBits(e.getValue()[1]);
                    sm.save(playerStatsRepo);
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save player stats", e);
            }
        });
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    /** Build a HikariCP-backed {@link DataSourceJdbcStore} for MySQL. */
    private DataSourceJdbcStore buildMysqlStore() {
        String host     = config.getString("host", "localhost");
        int    port     = config.getInt("port", 3306);
        String database = config.getString("database", "minecraft");
        String username = config.getString("username", "root");
        String password = config.getString("password", "");

        ConfigurationSection pool = config.getConfigurationSection("pool");
        int  maxPoolSize       = pool != null ? pool.getInt("maximum-pool-size", 10)        : 10;
        int  minIdle           = pool != null ? pool.getInt("minimum-idle", 2)              : 2;
        long connectionTimeout = pool != null ? pool.getLong("connection-timeout", 30_000)  : 30_000L;
        long idleTimeout       = pool != null ? pool.getLong("idle-timeout", 600_000)       : 600_000L;
        long maxLifetime       = pool != null ? pool.getLong("max-lifetime", 1_800_000)     : 1_800_000L;

        DatabaseSettings settings = DatabaseSettings.builder()
            .url("jdbc:mysql://" + host + ":" + port + "/" + database
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC")
            .username(username)
            .password(password)
            .maximumPoolSize(maxPoolSize)
            .minimumIdle(minIdle)
            .connectionTimeoutMs(connectionTimeout)
            .idleTimeoutMs(idleTimeout)
            .maxLifetimeMs(maxLifetime)
            .build();

        HikariConfig hk = new HikariConfig();
        hk.setJdbcUrl(settings.getUrl());
        hk.setUsername(settings.getUsername());
        hk.setPassword(settings.getPassword());
        hk.setMaximumPoolSize(settings.getMaximumPoolSize());
        hk.setMinimumIdle(settings.getMinimumIdle());
        hk.setConnectionTimeout(settings.getConnectionTimeoutMs());
        hk.setIdleTimeout(settings.getIdleTimeoutMs());
        hk.setMaxLifetime(settings.getMaxLifetimeMs());
        hk.setPoolName("EzBounty-MySQL");
        hk.addDataSourceProperty("cachePrepStmts", "true");
        hk.addDataSourceProperty("prepStmtCacheSize", "250");
        hk.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

        hikariDataSource = new HikariDataSource(hk);
        return new DataSourceJdbcStore(hikariDataSource);
    }

    /** Build a {@link DataSourceJdbcStore} for SQLite (single-connection, no pool required). */
    private DataSourceJdbcStore buildSqliteStore() {
        File dbFile = new File(plugin.getDataFolder(), "data.db");
        plugin.getDataFolder().mkdirs();

        DatabaseSettings settings = DatabaseSettings.builder()
            .url("jdbc:sqlite:" + dbFile.getAbsolutePath())
            .build();

        JaloquentConfig.setDatabaseSettings(settings);
        return JaloquentConfig.buildStore();
    }

    /** Run schema migrations and log any failures without crashing the plugin. */
    private void runMigrations(SqlDialect dialect) {
        List<Migration> migrations = List.of(
            new M001CreateBountiesTable(),
            new M002CreateContributorsTable(),
            new M003CreatePayoutsTable(),
            new M004CreatePayoutHistoryTable(),
            new M005CreatePlayerStatsTable()
        );
        MigrationRunner runner = new MigrationRunner(store, dialect, migrations);
        try {
            runner.run();
        } catch (MigrationException e) {
            plugin.getLogger().log(Level.SEVERE, "Schema migration failed", e);
            throw new RuntimeException("Schema migration failed", e);
        }
    }

    /** Build a typed {@link ModelRepository} against the shared store. */
    private <T extends Model> ModelRepository<T> buildRepo(
            String tableName,
            ModelFactory<T> factory) {
        return new ModelRepository<>(store, tableName, factory);
    }

    /** Delete all contributor rows for a given target UUID. */
    private void deleteContributorsFor(String targetId) throws Exception {
        contributorRepo.deleteWhere("target_uuid", targetId);
    }
}
