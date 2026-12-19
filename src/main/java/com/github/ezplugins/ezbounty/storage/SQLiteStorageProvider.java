package com.github.ezplugins.ezbounty.storage;

import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.model.PayoutRecord;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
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
 * SQLite-based storage provider.
 * Uses a single connection (SQLite does not benefit from pooling in this context).
 */
public class SQLiteStorageProvider implements StorageProvider {
    private final Plugin plugin;
    private final File dbFile;
    private Connection connection;

    public SQLiteStorageProvider(Plugin plugin) {
        this.plugin = plugin;
        this.dbFile = new File(plugin.getDataFolder(), "bounties.db");
    }

    @Override
    public boolean init() {
        try {
            Class.forName("org.sqlite.JDBC");
            if (!dbFile.exists()) {
                dbFile.getParentFile().mkdirs();
                dbFile.createNewFile();
            }
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
            createTables();
            return true;
        } catch (ClassNotFoundException | SQLException | IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to initialize SQLite storage", e);
            return false;
        }
    }

    private void createTables() throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(
                "CREATE TABLE IF NOT EXISTS bounties (" +
                "target_uuid TEXT PRIMARY KEY, " +
                "created_time INTEGER NOT NULL, " +
                "expiry_time INTEGER NOT NULL DEFAULT 0)");

            stmt.execute(
                "CREATE TABLE IF NOT EXISTS contributors (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "target_uuid TEXT NOT NULL, " +
                "contributor_uuid TEXT NOT NULL, " +
                "amount REAL NOT NULL, " +
                "FOREIGN KEY (target_uuid) REFERENCES bounties(target_uuid) ON DELETE CASCADE, " +
                "UNIQUE (target_uuid, contributor_uuid))");

            stmt.execute(
                "CREATE TABLE IF NOT EXISTS payouts (" +
                "player_uuid TEXT PRIMARY KEY, " +
                "total REAL NOT NULL)");

            stmt.execute(
                "CREATE TABLE IF NOT EXISTS payouts_history (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "player_uuid TEXT NOT NULL, " +
                "target_uuid TEXT NOT NULL, " +
                "amount REAL NOT NULL, " +
                "time INTEGER NOT NULL, " +
                "FOREIGN KEY (player_uuid) REFERENCES payouts(player_uuid) ON DELETE CASCADE)");

            stmt.execute(
                "CREATE TABLE IF NOT EXISTS player_stats (" +
                "player_uuid TEXT PRIMARY KEY, " +
                "bounties_placed INTEGER NOT NULL DEFAULT 0, " +
                "total_spent_bits INTEGER NOT NULL DEFAULT 0)");
        }
    }

    private synchronized Connection getConn() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
        }
        return connection;
    }

    @Override
    public CompletableFuture<Collection<Bounty>> loadBounties() {
        return CompletableFuture.supplyAsync(() -> {
            List<Bounty> bounties = new ArrayList<>();
            try (Connection conn = getConn();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(
                     "SELECT b.target_uuid, b.created_time, b.expiry_time, " +
                     "c.contributor_uuid, c.amount " +
                     "FROM bounties b LEFT JOIN contributors c ON b.target_uuid = c.target_uuid")) {
                Map<UUID, Bounty> bountyMap = new HashMap<>();
                while (rs.next()) {
                    UUID target = UUID.fromString(rs.getString("target_uuid"));
                    long created = rs.getLong("created_time");
                    long expiry = rs.getLong("expiry_time");
                    bountyMap.computeIfAbsent(target, k -> new Bounty(k, new HashMap<>(), created, expiry));
                    String cUuid = rs.getString("contributor_uuid");
                    if (cUuid != null) {
                        bountyMap.get(target).addContribution(UUID.fromString(cUuid), rs.getDouble("amount"));
                    }
                }
                bounties.addAll(bountyMap.values());
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load bounties from SQLite", e);
            }
            return bounties;
        });
    }

    @Override
    public CompletableFuture<Void> saveBounty(Bounty bounty) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = getConn()) {
                conn.setAutoCommit(false);
                try {
                    try (PreparedStatement stmt = conn.prepareStatement(
                        "INSERT OR REPLACE INTO bounties (target_uuid, created_time, expiry_time) VALUES (?, ?, ?)")) {
                        stmt.setString(1, bounty.getTargetUuid().toString());
                        stmt.setLong(2, bounty.getCreatedTime());
                        stmt.setLong(3, bounty.getExpiryTime());
                        stmt.executeUpdate();
                    }
                    try (PreparedStatement stmt = conn.prepareStatement(
                        "DELETE FROM contributors WHERE target_uuid = ?")) {
                        stmt.setString(1, bounty.getTargetUuid().toString());
                        stmt.executeUpdate();
                    }
                    try (PreparedStatement stmt = conn.prepareStatement(
                        "INSERT INTO contributors (target_uuid, contributor_uuid, amount) VALUES (?, ?, ?)")) {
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
                plugin.getLogger().log(Level.SEVERE, "Failed to save bounty to SQLite", e);
            }
        });
    }

    @Override
    public CompletableFuture<Void> removeBounty(UUID targetUuid) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = getConn();
                 PreparedStatement stmt = conn.prepareStatement(
                     "DELETE FROM bounties WHERE target_uuid = ?")) {
                stmt.setString(1, targetUuid.toString());
                stmt.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to remove bounty from SQLite", e);
            }
        });
    }

    @Override
    public CompletableFuture<Void> saveAll(Collection<Bounty> bounties) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = getConn()) {
                conn.setAutoCommit(false);
                try {
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute("DELETE FROM contributors");
                        stmt.execute("DELETE FROM bounties");
                    }
                    try (PreparedStatement bstmt = conn.prepareStatement(
                             "INSERT INTO bounties (target_uuid, created_time, expiry_time) VALUES (?, ?, ?)");
                         PreparedStatement cstmt = conn.prepareStatement(
                             "INSERT INTO contributors (target_uuid, contributor_uuid, amount) VALUES (?, ?, ?)")) {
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
                plugin.getLogger().log(Level.SEVERE, "Failed to save all bounties to SQLite", e);
            }
        });
    }

    @Override
    public CompletableFuture<Map<UUID, Double>> loadPaidOuts() {
        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, Double> map = new HashMap<>();
            try (Connection conn = getConn();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT player_uuid, total FROM payouts")) {
                while (rs.next()) {
                    map.put(UUID.fromString(rs.getString("player_uuid")), rs.getDouble("total"));
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load payouts from SQLite", e);
            }
            return map;
        });
    }

    @Override
    public CompletableFuture<Void> savePaidOuts(Map<UUID, Double> paidOuts) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = getConn()) {
                conn.setAutoCommit(false);
                try {
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute("DELETE FROM payouts");
                    }
                    try (PreparedStatement stmt = conn.prepareStatement(
                        "INSERT INTO payouts (player_uuid, total) VALUES (?, ?)")) {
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
                plugin.getLogger().log(Level.SEVERE, "Failed to save payouts to SQLite", e);
            }
        });
    }

    @Override
    public CompletableFuture<Map<UUID, List<PayoutRecord>>> loadPayoutHistory() {
        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, List<PayoutRecord>> map = new HashMap<>();
            try (Connection conn = getConn();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(
                     "SELECT player_uuid, target_uuid, amount, time FROM payouts_history ORDER BY time ASC")) {
                while (rs.next()) {
                    UUID player = UUID.fromString(rs.getString("player_uuid"));
                    map.computeIfAbsent(player, k -> new ArrayList<>())
                        .add(new PayoutRecord(UUID.fromString(rs.getString("target_uuid")),
                            rs.getDouble("amount"), rs.getLong("time")));
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load payout history from SQLite", e);
            }
            return map;
        });
    }

    @Override
    public CompletableFuture<Void> savePayoutHistory(Map<UUID, List<PayoutRecord>> history) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = getConn()) {
                conn.setAutoCommit(false);
                try {
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute("DELETE FROM payouts_history");
                    }
                    try (PreparedStatement stmt = conn.prepareStatement(
                        "INSERT INTO payouts_history (player_uuid, target_uuid, amount, time) VALUES (?, ?, ?, ?)")) {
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
                plugin.getLogger().log(Level.SEVERE, "Failed to save payout history to SQLite", e);
            }
        });
    }

    @Override
    public CompletableFuture<Map<UUID, long[]>> loadPlayerStats() {
        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, long[]> map = new HashMap<>();
            try (Connection conn = getConn();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(
                     "SELECT player_uuid, bounties_placed, total_spent_bits FROM player_stats")) {
                while (rs.next()) {
                    UUID uuid = UUID.fromString(rs.getString("player_uuid"));
                    map.put(uuid, new long[]{rs.getLong("bounties_placed"), rs.getLong("total_spent_bits")});
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load player stats from SQLite", e);
            }
            return map;
        });
    }

    @Override
    public CompletableFuture<Void> savePlayerStats(Map<UUID, long[]> stats) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = getConn()) {
                conn.setAutoCommit(false);
                try {
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute("DELETE FROM player_stats");
                    }
                    try (PreparedStatement stmt = conn.prepareStatement(
                        "INSERT INTO player_stats (player_uuid, bounties_placed, total_spent_bits) VALUES (?, ?, ?)")) {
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
                plugin.getLogger().log(Level.SEVERE, "Failed to save player stats to SQLite", e);
            }
        });
    }

    @Override
    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to close SQLite connection", e);
        }
    }
}
