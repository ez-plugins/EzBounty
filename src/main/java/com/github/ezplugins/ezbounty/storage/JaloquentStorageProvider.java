package com.github.ezplugins.ezbounty.storage;

import com.github.ezframework.jaloquent.migration.Migration;
import com.github.ezframework.jaloquent.migration.MigrationRunner;
import com.github.ezframework.jaloquent.store.sql.DataSourceJdbcStore;
import com.github.ezframework.javaquerybuilder.query.sql.SqlDialect;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.model.PayoutRecord;
import com.github.ezplugins.ezbounty.storage.migration.M001CreateBountiesTable;
import com.github.ezplugins.ezbounty.storage.migration.M002CreateContributorsTable;
import com.github.ezplugins.ezbounty.storage.migration.M003CreatePayoutsTable;
import com.github.ezplugins.ezbounty.storage.migration.M004CreatePayoutHistoryTable;
import com.github.ezplugins.ezbounty.storage.migration.M005CreatePlayerStatsTable;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * SQL {@link StorageProvider} supporting MySQL and SQLite, on Jaloquent's JDBC store and
 * migrations. Every change that spans several statements runs in one transaction.
 */
public class JaloquentStorageProvider extends SerialStorageProvider {

    private static final Pattern PREFIX_PATTERN = Pattern.compile("[A-Za-z0-9_]{0,40}");
    private static final Set<String> SSL_MODES =
        Set.of("DISABLED", "PREFERRED", "REQUIRED", "VERIFY_CA", "VERIFY_IDENTITY");
    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "::1", "[::1]");

    private final Plugin plugin;
    private final ConfigurationSection config;
    private final boolean isMysql;

    private HikariDataSource hikariDataSource;
    private DataSourceJdbcStore store;

    private String bounties;
    private String contributors;
    private String payouts;
    private String payoutHistory;
    private String playerStats;

    /**
     * @param plugin  owning plugin (used for logger and data-folder resolution)
     * @param config  {@code storage.mysql} config section, or {@code null} for SQLite
     * @param isMysql {@code true} for MySQL, {@code false} for SQLite
     */
    public JaloquentStorageProvider(Plugin plugin, ConfigurationSection config, boolean isMysql) {
        super(plugin.getLogger());
        this.plugin = plugin;
        this.config = config;
        this.isMysql = isMysql;
    }

    @Override
    public boolean init() {
        try {
            String prefix = isMysql ? config.getString("table-prefix", "ezbounty_") : "ezbounty_";
            if (!PREFIX_PATTERN.matcher(prefix).matches()) {
                throw new IllegalArgumentException(
                    "storage.mysql.table-prefix may only contain letters, digits and underscores");
            }
            bounties = prefix + "bounties";
            contributors = prefix + "contributors";
            payouts = prefix + "payouts";
            payoutHistory = prefix + "payout_history";
            playerStats = prefix + "player_stats";

            store = isMysql ? buildMysqlStore() : buildSqliteStore();
            runMigrations(isMysql ? SqlDialect.MYSQL : SqlDialect.SQLITE, prefix);
            verifySchema();

            plugin.getLogger().info("Jaloquent storage initialised (" + (isMysql ? "MySQL" : "SQLite") + ").");
            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to initialise Jaloquent storage", e);
            release();
            return false;
        }
    }

    @Override
    void release() {
        if (hikariDataSource != null && !hikariDataSource.isClosed()) {
            hikariDataSource.close();
        }
    }

    // ── bounties ──────────────────────────────────────────────────────────────

    @Override
    Collection<Bounty> doLoadBounties() throws Exception {
        Map<String, Map<UUID, Double>> stakes = new HashMap<>();
        for (Map<String, Object> row : select("target_uuid, contributor_uuid, amount", contributors)) {
            double amount = number(row, "amount").doubleValue();
            if (Double.isFinite(amount) && amount >= 0) {
                stakes.computeIfAbsent(text(row, "target_uuid"), key -> new HashMap<>())
                    .put(UUID.fromString(text(row, "contributor_uuid")), amount);
            }
        }

        List<Bounty> result = new ArrayList<>();
        for (Map<String, Object> row : select("id, created_time, expiry_time", bounties)) {
            Map<UUID, Double> contributions = stakes.get(text(row, "id"));
            if (contributions != null) {
                result.add(new Bounty(UUID.fromString(text(row, "id")), contributions,
                    number(row, "created_time").longValue(), number(row, "expiry_time").longValue()));
            }
        }
        return result;
    }

    @Override
    void doSaveBounty(Bounty bounty) throws Exception {
        inTransaction(() -> {
            deleteBounty(bounty.getTargetUuid().toString());
            insertBounty(bounty);
        });
    }

    @Override
    void doRemoveBounty(UUID targetUuid) throws Exception {
        inTransaction(() -> deleteBounty(targetUuid.toString()));
    }

    @Override
    void doSaveAll(Collection<Bounty> all) throws Exception {
        inTransaction(() -> {
            update("DELETE FROM " + contributors);
            update("DELETE FROM " + bounties);
            for (Bounty bounty : all) {
                insertBounty(bounty);
            }
        });
    }

    private void deleteBounty(String targetId) throws Exception {
        update("DELETE FROM " + contributors + " WHERE target_uuid = ?", targetId);
        update("DELETE FROM " + bounties + " WHERE id = ?", targetId);
    }

    private void insertBounty(Bounty bounty) throws Exception {
        String targetId = bounty.getTargetUuid().toString();
        update("INSERT INTO " + bounties + " (id, created_time, expiry_time) VALUES (?, ?, ?)",
            targetId, bounty.getCreatedTime(), bounty.getExpiryTime());
        for (Map.Entry<UUID, Double> entry : bounty.getContributors().entrySet()) {
            update("INSERT INTO " + contributors + " (id, target_uuid, contributor_uuid, amount) VALUES (?, ?, ?, ?)",
                UUID.randomUUID().toString(), targetId, entry.getKey().toString(), entry.getValue());
        }
    }

    // ── payouts ───────────────────────────────────────────────────────────────

    @Override
    Map<UUID, Double> doLoadPaidOuts() throws Exception {
        Map<UUID, Double> result = new HashMap<>();
        for (Map<String, Object> row : select("id, total", payouts)) {
            result.put(UUID.fromString(text(row, "id")), number(row, "total").doubleValue());
        }
        return result;
    }

    @Override
    void doSavePaidOuts(Map<UUID, Double> paidOuts) throws Exception {
        inTransaction(() -> {
            update("DELETE FROM " + payouts);
            for (Map.Entry<UUID, Double> entry : paidOuts.entrySet()) {
                insertTotal(entry.getKey(), entry.getValue());
            }
        });
    }

    @Override
    Map<UUID, List<PayoutRecord>> doLoadPayoutHistory() throws Exception {
        Map<UUID, List<PayoutRecord>> result = new LinkedHashMap<>();
        for (Map<String, Object> row : store.query(
                "SELECT player_uuid, target_uuid, amount, time FROM " + payoutHistory + " ORDER BY time",
                List.of())) {
            result.computeIfAbsent(UUID.fromString(text(row, "player_uuid")), key -> new ArrayList<>())
                .add(new PayoutRecord(UUID.fromString(text(row, "target_uuid")),
                    number(row, "amount").doubleValue(), number(row, "time").longValue()));
        }
        return result;
    }

    @Override
    void doSavePayoutHistory(Map<UUID, List<PayoutRecord>> history) throws Exception {
        inTransaction(() -> {
            update("DELETE FROM " + payoutHistory);
            for (Map.Entry<UUID, List<PayoutRecord>> entry : history.entrySet()) {
                for (PayoutRecord record : entry.getValue()) {
                    insertRecord(entry.getKey(), record);
                }
            }
        });
    }

    @Override
    void doAddPayout(UUID player, PayoutRecord record, double newTotal) throws Exception {
        inTransaction(() -> {
            update("DELETE FROM " + payouts + " WHERE id = ?", player.toString());
            insertTotal(player, newTotal);
            insertRecord(player, record);
        });
    }

    private void insertTotal(UUID player, double total) throws Exception {
        update("INSERT INTO " + payouts + " (id, total) VALUES (?, ?)", player.toString(), total);
    }

    private void insertRecord(UUID player, PayoutRecord record) throws Exception {
        update("INSERT INTO " + payoutHistory + " (id, player_uuid, target_uuid, amount, time) VALUES (?, ?, ?, ?, ?)",
            UUID.randomUUID().toString(), player.toString(), record.getTargetUuid().toString(),
            record.getAmount(), record.getTime());
    }

    // ── player stats ──────────────────────────────────────────────────────────

    @Override
    Map<UUID, long[]> doLoadPlayerStats() throws Exception {
        Map<UUID, long[]> result = new HashMap<>();
        for (Map<String, Object> row : select("id, bounties_placed, total_spent_bits", playerStats)) {
            result.put(UUID.fromString(text(row, "id")), new long[]{
                number(row, "bounties_placed").longValue(), number(row, "total_spent_bits").longValue()});
        }
        return result;
    }

    @Override
    void doSavePlayerStats(Map<UUID, long[]> stats) throws Exception {
        inTransaction(() -> {
            update("DELETE FROM " + playerStats);
            for (Map.Entry<UUID, long[]> entry : stats.entrySet()) {
                update("INSERT INTO " + playerStats + " (id, bounties_placed, total_spent_bits) VALUES (?, ?, ?)",
                    entry.getKey().toString(), entry.getValue()[0], entry.getValue()[1]);
            }
        });
    }

    // ── SQL helpers ───────────────────────────────────────────────────────────

    private List<Map<String, Object>> select(String columns, String table) throws Exception {
        return store.query("SELECT " + columns + " FROM " + table, List.of());
    }

    private void update(String sql, Object... parameters) throws Exception {
        store.executeUpdate(sql, List.of(parameters));
    }

    private void inTransaction(Write action) throws Exception {
        store.beginTransaction();
        try {
            action.run();
            store.commitTransaction();
        } catch (Exception e) {
            try {
                store.rollbackTransaction();
            } catch (Exception rollbackFailure) {
                e.addSuppressed(rollbackFailure);
            }
            throw e;
        }
    }

    private static String text(Map<String, Object> row, String column) {
        Object value = row.get(column);
        if (value == null) {
            throw new IllegalStateException("Missing value in column " + column);
        }
        return value.toString();
    }

    /** Drivers differ in the number type they return: SQLite gives small values as {@code Integer}. */
    private static Number number(Map<String, Object> row, String column) {
        if (row.get(column) instanceof Number number) {
            return number;
        }
        throw new IllegalStateException("Missing number in column " + column);
    }

    // ── setup ─────────────────────────────────────────────────────────────────

    private DataSourceJdbcStore buildMysqlStore() {
        String host     = config.getString("host", "localhost");
        int    port     = config.getInt("port", 3306);
        String database = config.getString("database", "minecraft");
        String sslMode  = config.getString("ssl-mode", "PREFERRED").toUpperCase(Locale.ROOT);
        // Defaults to true so that existing servers keep connecting; new config files turn it off.
        boolean keyRetrieval = config.getBoolean("allow-public-key-retrieval", true);

        if (!SSL_MODES.contains(sslMode)) {
            throw new IllegalArgumentException("storage.mysql.ssl-mode must be one of " + SSL_MODES);
        }
        boolean verified = sslMode.startsWith("VERIFY_");
        if (!LOCAL_HOSTS.contains(host.toLowerCase(Locale.ROOT)) && !verified
                && (keyRetrieval || !sslMode.equals("REQUIRED"))) {
            plugin.getLogger().warning("The MySQL server is not on this machine and the connection can be "
                + "intercepted. Set storage.mysql.ssl-mode to VERIFY_IDENTITY, or at least REQUIRED with "
                + "allow-public-key-retrieval: false.");
        }

        ConfigurationSection pool = config.getConfigurationSection("pool");

        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database
            + "?sslMode=" + sslMode + "&allowPublicKeyRetrieval=" + keyRetrieval + "&serverTimezone=UTC");
        hikari.setUsername(config.getString("username", "root"));
        hikari.setPassword(config.getString("password", ""));
        hikari.setMaximumPoolSize(pool != null ? pool.getInt("maximum-pool-size", 10) : 10);
        hikari.setMinimumIdle(pool != null ? pool.getInt("minimum-idle", 2) : 2);
        hikari.setConnectionTimeout(pool != null ? pool.getLong("connection-timeout", 30_000) : 30_000L);
        hikari.setIdleTimeout(pool != null ? pool.getLong("idle-timeout", 600_000) : 600_000L);
        hikari.setMaxLifetime(pool != null ? pool.getLong("max-lifetime", 1_800_000) : 1_800_000L);
        hikari.setPoolName("EzBounty-MySQL");
        hikari.addDataSourceProperty("cachePrepStmts", "true");
        hikari.addDataSourceProperty("prepStmtCacheSize", "250");
        hikari.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

        hikariDataSource = new HikariDataSource(hikari);
        return new DataSourceJdbcStore(hikariDataSource);
    }

    /** One pooled connection: SQLite allows a single writer. */
    private DataSourceJdbcStore buildSqliteStore() {
        plugin.getDataFolder().mkdirs();
        File dbFile = new File(plugin.getDataFolder(), "data.db");

        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
        hikari.setDriverClassName("org.sqlite.JDBC");
        hikari.setMaximumPoolSize(1);
        hikari.setPoolName("EzBounty-SQLite");

        hikariDataSource = new HikariDataSource(hikari);
        return new DataSourceJdbcStore(hikariDataSource);
    }

    private void runMigrations(SqlDialect dialect, String prefix) throws Exception {
        List<Migration> migrations = List.of(
            new M001CreateBountiesTable(prefix),
            new M002CreateContributorsTable(prefix),
            new M003CreatePayoutsTable(prefix),
            new M004CreatePayoutHistoryTable(prefix),
            new M005CreatePlayerStatsTable(prefix)
        );
        new MigrationRunner(store, dialect, migrations).run();
    }

    /**
     * Fails early when a table of the same name has another layout, which the migrations
     * would silently keep.
     */
    private void verifySchema() throws Exception {
        verify("id, created_time, expiry_time", bounties);
        verify("id, target_uuid, contributor_uuid, amount", contributors);
        verify("id, total", payouts);
        verify("id, player_uuid, target_uuid, amount, time", payoutHistory);
        verify("id, bounties_placed, total_spent_bits", playerStats);
    }

    private void verify(String columns, String table) throws Exception {
        try {
            store.query("SELECT " + columns + " FROM " + table + " WHERE 1 = 0", List.of());
        } catch (Exception e) {
            throw new IllegalStateException("Table " + table + " does not have the expected columns ("
                + columns + "). Rename it or set another storage.mysql.table-prefix.", e);
        }
    }
}
