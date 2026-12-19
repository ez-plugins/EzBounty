package com.github.ezplugins.ezbounty.storage;

import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.model.PayoutRecord;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * MySQL-based storage provider using HikariCP connection pooling.
 */
public class MySQLStorageProvider implements StorageProvider {
    private final Plugin plugin;
    private final String host;
    private final int port;
    private final String database;
    private final String username;
    private final String password;
    private final String tablePrefix;
    private final int maxPoolSize;
    private final int minIdle;
    private final long connectionTimeout;
    private final long idleTimeout;
    private final long maxLifetime;
    private HikariDataSource dataSource;

    public MySQLStorageProvider(Plugin plugin, ConfigurationSection config) {
        this.plugin = plugin;
        this.host = config.getString("host", "localhost");
        this.port = config.getInt("port", 3306);
        this.database = config.getString("database", "minecraft");
        this.username = config.getString("username", "root");
        this.password = config.getString("password", "password");
        this.tablePrefix = config.getString("table-prefix", "ezbounty_");
        ConfigurationSection pool = config.getConfigurationSection("pool");
        if (pool != null) {
            this.maxPoolSize = pool.getInt("maximum-pool-size", 10);
            this.minIdle = pool.getInt("minimum-idle", 2);
            this.connectionTimeout = pool.getLong("connection-timeout", 30000);
            this.idleTimeout = pool.getLong("idle-timeout", 600000);
            this.maxLifetime = pool.getLong("max-lifetime", 1800000);
        } else {
            this.maxPoolSize = 10;
            this.minIdle = 2;
            this.connectionTimeout = 30000;
            this.idleTimeout = 600000;
            this.maxLifetime = 1800000;
        }
    }

    @Override
    public boolean init() {
        try {
            HikariConfig hikariConfig = new HikariConfig();
            hikariConfig.setJdbcUrl(String.format(
                "jdbc:mysql://%s:%d/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                host, port, database));
            hikariConfig.setUsername(username);
            hikariConfig.setPassword(password);
            hikariConfig.setMaximumPoolSize(maxPoolSize);
            hikariConfig.setMinimumIdle(minIdle);
            hikariConfig.setConnectionTimeout(connectionTimeout);
            hikariConfig.setIdleTimeout(idleTimeout);
            hikariConfig.setMaxLifetime(maxLifetime);
            hikariConfig.setPoolName("EzBounty-MySQL");
            hikariConfig.addDataSourceProperty("cachePrepStmts", "true");
            hikariConfig.addDataSourceProperty("prepStmtCacheSize", "250");
            hikariConfig.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

            dataSource = new HikariDataSource(hikariConfig);
            createTables();
            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to initialize MySQL storage", e);
            return false;
        }
    }

    private void createTables() throws SQLException {
        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute(String.format(
                "CREATE TABLE IF NOT EXISTS %sbounties (" +
                "target_uuid VARCHAR(36) PRIMARY KEY, " +
                "created_time BIGINT NOT NULL, " +
                "expiry_time BIGINT NOT NULL DEFAULT 0" +
                ")", tablePrefix));

            stmt.execute(String.format(
                "CREATE TABLE IF NOT EXISTS %scontributors (" +
                "id INT AUTO_INCREMENT PRIMARY KEY, " +
                "target_uuid VARCHAR(36) NOT NULL, " +
                "contributor_uuid VARCHAR(36) NOT NULL, " +
                "amount DOUBLE NOT NULL, " +
                "FOREIGN KEY (target_uuid) REFERENCES %sbounties(target_uuid) ON DELETE CASCADE, " +
                "UNIQUE KEY unique_contributor (target_uuid, contributor_uuid)" +
                ")", tablePrefix, tablePrefix));

            stmt.execute(String.format(
                "CREATE TABLE IF NOT EXISTS %spayouts (" +
                "player_uuid VARCHAR(36) PRIMARY KEY, " +
                "total DOUBLE NOT NULL" +
                ")", tablePrefix));

            stmt.execute(String.format(
                "CREATE TABLE IF NOT EXISTS %spayouts_history (" +
                "id INT AUTO_INCREMENT PRIMARY KEY, " +
                "player_uuid VARCHAR(36) NOT NULL, " +
                "target_uuid VARCHAR(36) NOT NULL, " +
                "amount DOUBLE NOT NULL, " +
                "time BIGINT NOT NULL, " +
                "FOREIGN KEY (player_uuid) REFERENCES %spayouts(player_uuid) ON DELETE CASCADE" +
                ")", tablePrefix, tablePrefix));

            stmt.execute(String.format(
                "CREATE TABLE IF NOT EXISTS %splayer_stats (" +
                "player_uuid VARCHAR(36) PRIMARY KEY, " +
                "bounties_placed BIGINT NOT NULL DEFAULT 0, " +
                "total_spent_bits BIGINT NOT NULL DEFAULT 0" +
                ")", tablePrefix));

            // Migrate: add expiry_time column if upgrading from older schema
            try {
                stmt.execute(String.format(
                    "ALTER TABLE %sbounties ADD COLUMN expiry_time BIGINT NOT NULL DEFAULT 0", tablePrefix));
            } catch (SQLException ignored) {
                // Column already exists — safe to ignore
            }
        }
    }

    @Override
    public CompletableFuture<Collection<Bounty>> loadBounties() {
        return CompletableFuture.supplyAsync(() -> {
            List<Bounty> bounties = new ArrayList<>();
            try (Connection conn = dataSource.getConnection()) {
                String query = String.format(
                    "SELECT b.target_uuid, b.created_time, b.expiry_time, " +
                    "c.contributor_uuid, c.amount " +
                    "FROM %sbounties b " +
                    "LEFT JOIN %scontributors c ON b.target_uuid = c.target_uuid",
                    tablePrefix, tablePrefix);
                try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(query)) {
                    Map<UUID, Bounty> bountyMap = new HashMap<>();
                    while (rs.next()) {
                        UUID targetUuid = UUID.fromString(rs.getString("target_uuid"));
                        long createdTime = rs.getLong("created_time");
                        long expiryTime = rs.getLong("expiry_time");

                        bountyMap.computeIfAbsent(targetUuid,
                            k -> new Bounty(k, new HashMap<>(), createdTime, expiryTime));

                        String contributorUuidStr = rs.getString("contributor_uuid");
                        if (contributorUuidStr != null) {
                            bountyMap.get(targetUuid).addContribution(
                                UUID.fromString(contributorUuidStr), rs.getDouble("amount"));
                        }
                    }
                    bounties.addAll(bountyMap.values());
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load bounties from MySQL", e);
            }
            return bounties;
        });
    }

    @Override
    public CompletableFuture<Void> saveBounty(Bounty bounty) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    try (PreparedStatement stmt = conn.prepareStatement(String.format(
                        "INSERT INTO %sbounties (target_uuid, created_time, expiry_time) VALUES (?, ?, ?) " +
                        "ON DUPLICATE KEY UPDATE created_time = VALUES(created_time), expiry_time = VALUES(expiry_time)",
                        tablePrefix))) {
                        stmt.setString(1, bounty.getTargetUuid().toString());
                        stmt.setLong(2, bounty.getCreatedTime());
                        stmt.setLong(3, bounty.getExpiryTime());
                        stmt.executeUpdate();
                    }
                    try (PreparedStatement stmt = conn.prepareStatement(String.format(
                        "DELETE FROM %scontributors WHERE target_uuid = ?", tablePrefix))) {
                        stmt.setString(1, bounty.getTargetUuid().toString());
                        stmt.executeUpdate();
                    }
                    try (PreparedStatement stmt = conn.prepareStatement(String.format(
                        "INSERT INTO %scontributors (target_uuid, contributor_uuid, amount) VALUES (?, ?, ?)",
                        tablePrefix))) {
                        for (Map.Entry<UUID, Double> entry : bounty.getContributors().entrySet()) {
                            stmt.setString(1, bounty.getTargetUuid().toString());
                            stmt.setString(2, entry.getKey().toString());
                            stmt.setDouble(3, entry.getValue());
                            stmt.addBatch();
                        }
                        stmt.executeBatch();
                    }
                    conn.commit();
                } catch (SQLException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save bounty to MySQL", e);
            }
        });
    }

    @Override
    public CompletableFuture<Void> removeBounty(UUID targetUuid) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(String.format(
                     "DELETE FROM %sbounties WHERE target_uuid = ?", tablePrefix))) {
                stmt.setString(1, targetUuid.toString());
                stmt.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to remove bounty from MySQL", e);
            }
        });
    }

    @Override
    public CompletableFuture<Void> saveAll(Collection<Bounty> bounties) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute(String.format("DELETE FROM %scontributors", tablePrefix));
                        stmt.execute(String.format("DELETE FROM %sbounties", tablePrefix));
                    }
                    String insertBounty = String.format(
                        "INSERT INTO %sbounties (target_uuid, created_time, expiry_time) VALUES (?, ?, ?)", tablePrefix);
                    String insertContributor = String.format(
                        "INSERT INTO %scontributors (target_uuid, contributor_uuid, amount) VALUES (?, ?, ?)", tablePrefix);

                    try (PreparedStatement bstmt = conn.prepareStatement(insertBounty);
                         PreparedStatement cstmt = conn.prepareStatement(insertContributor)) {
                        for (Bounty bounty : bounties) {
                            bstmt.setString(1, bounty.getTargetUuid().toString());
                            bstmt.setLong(2, bounty.getCreatedTime());
                            bstmt.setLong(3, bounty.getExpiryTime());
                            bstmt.addBatch();

                            for (Map.Entry<UUID, Double> entry : bounty.getContributors().entrySet()) {
                                cstmt.setString(1, bounty.getTargetUuid().toString());
                                cstmt.setString(2, entry.getKey().toString());
                                cstmt.setDouble(3, entry.getValue());
                                cstmt.addBatch();
                            }
                        }
                        bstmt.executeBatch();
                        cstmt.executeBatch();
                    }
                    conn.commit();
                } catch (SQLException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save all bounties to MySQL", e);
            }
        });
    }

    @Override
    public CompletableFuture<Map<UUID, Double>> loadPaidOuts() {
        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, Double> map = new HashMap<>();
            try (Connection conn = dataSource.getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(String.format(
                     "SELECT player_uuid, total FROM %spayouts", tablePrefix))) {
                while (rs.next()) {
                    map.put(UUID.fromString(rs.getString("player_uuid")), rs.getDouble("total"));
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load payouts from MySQL", e);
            }
            return map;
        });
    }

    @Override
    public CompletableFuture<Void> savePaidOuts(Map<UUID, Double> paidOuts) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute(String.format("DELETE FROM %spayouts", tablePrefix));
                    }
                    try (PreparedStatement stmt = conn.prepareStatement(String.format(
                        "INSERT INTO %spayouts (player_uuid, total) VALUES (?, ?)", tablePrefix))) {
                        for (Map.Entry<UUID, Double> entry : paidOuts.entrySet()) {
                            stmt.setString(1, entry.getKey().toString());
                            stmt.setDouble(2, entry.getValue());
                            stmt.addBatch();
                        }
                        stmt.executeBatch();
                    }
                    conn.commit();
                } catch (SQLException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save payouts to MySQL", e);
            }
        });
    }

    @Override
    public CompletableFuture<Map<UUID, List<PayoutRecord>>> loadPayoutHistory() {
        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, List<PayoutRecord>> map = new HashMap<>();
            try (Connection conn = dataSource.getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(String.format(
                     "SELECT player_uuid, target_uuid, amount, time FROM %spayouts_history ORDER BY time ASC",
                     tablePrefix))) {
                while (rs.next()) {
                    UUID player = UUID.fromString(rs.getString("player_uuid"));
                    UUID target = UUID.fromString(rs.getString("target_uuid"));
                    map.computeIfAbsent(player, k -> new ArrayList<>())
                        .add(new PayoutRecord(target, rs.getDouble("amount"), rs.getLong("time")));
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load payout history from MySQL", e);
            }
            return map;
        });
    }

    @Override
    public CompletableFuture<Void> savePayoutHistory(Map<UUID, List<PayoutRecord>> history) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute(String.format("DELETE FROM %spayouts_history", tablePrefix));
                    }
                    try (PreparedStatement stmt = conn.prepareStatement(String.format(
                        "INSERT INTO %spayouts_history (player_uuid, target_uuid, amount, time) VALUES (?, ?, ?, ?)",
                        tablePrefix))) {
                        for (Map.Entry<UUID, List<PayoutRecord>> e : history.entrySet()) {
                            for (PayoutRecord r : e.getValue()) {
                                stmt.setString(1, e.getKey().toString());
                                stmt.setString(2, r.getTargetUuid().toString());
                                stmt.setDouble(3, r.getAmount());
                                stmt.setLong(4, r.getTime());
                                stmt.addBatch();
                            }
                        }
                        stmt.executeBatch();
                    }
                    conn.commit();
                } catch (SQLException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save payout history to MySQL", e);
            }
        });
    }

    @Override
    public CompletableFuture<Map<UUID, long[]>> loadPlayerStats() {
        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, long[]> map = new HashMap<>();
            try (Connection conn = dataSource.getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(String.format(
                     "SELECT player_uuid, bounties_placed, total_spent_bits FROM %splayer_stats",
                     tablePrefix))) {
                while (rs.next()) {
                    UUID uuid = UUID.fromString(rs.getString("player_uuid"));
                    long placed = rs.getLong("bounties_placed");
                    long spentBits = rs.getLong("total_spent_bits");
                    map.put(uuid, new long[]{placed, spentBits});
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load player stats from MySQL", e);
            }
            return map;
        });
    }

    @Override
    public CompletableFuture<Void> savePlayerStats(Map<UUID, long[]> stats) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute(String.format("DELETE FROM %splayer_stats", tablePrefix));
                    }
                    try (PreparedStatement stmt = conn.prepareStatement(String.format(
                        "INSERT INTO %splayer_stats (player_uuid, bounties_placed, total_spent_bits) VALUES (?, ?, ?)",
                        tablePrefix))) {
                        for (Map.Entry<UUID, long[]> e : stats.entrySet()) {
                            stmt.setString(1, e.getKey().toString());
                            stmt.setLong(2, e.getValue()[0]);
                            stmt.setLong(3, e.getValue()[1]);
                            stmt.addBatch();
                        }
                        stmt.executeBatch();
                    }
                    conn.commit();
                } catch (SQLException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save player stats to MySQL", e);
            }
        });
    }

    @Override
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
