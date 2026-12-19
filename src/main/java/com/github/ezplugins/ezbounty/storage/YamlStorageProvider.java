package com.github.ezplugins.ezbounty.storage;

import com.github.ezplugins.ezbounty.model.Bounty;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * YAML-based storage provider for bounties.
 */
public class YamlStorageProvider implements StorageProvider {
    private final Plugin plugin;
    private final File dataFile;
    private YamlConfiguration config;

    public YamlStorageProvider(Plugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "bounties.yml");
    }

    @Override
    public boolean init() {
        try {
            if (!dataFile.exists()) {
                dataFile.getParentFile().mkdirs();
                dataFile.createNewFile();
            }
            config = YamlConfiguration.loadConfiguration(dataFile);
            return true;
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to initialize YAML storage", e);
            return false;
        }
    }

    @Override
    public void close() {
        // Nothing to close for YAML
    }

    @Override
    public CompletableFuture<Collection<Bounty>> loadBounties() {
        return CompletableFuture.supplyAsync(() -> {
            List<Bounty> bounties = new ArrayList<>();
            ConfigurationSection section = config.getConfigurationSection("bounties");
            
            if (section == null) {
                return bounties;
            }

            for (String uuidStr : section.getKeys(false)) {
                try {
                    UUID targetUuid = UUID.fromString(uuidStr);
                    ConfigurationSection bountySection = section.getConfigurationSection(uuidStr);
                    
                    if (bountySection == null) continue;
                    
                    long createdTime = bountySection.getLong("created", System.currentTimeMillis());
                    long expiryTime = bountySection.getLong("expiry", 0L);
                    Map<UUID, Double> contributors = new HashMap<>();
                    
                    ConfigurationSection contributorsSection = bountySection.getConfigurationSection("contributors");
                    if (contributorsSection != null) {
                        for (String contributorUuidStr : contributorsSection.getKeys(false)) {
                            UUID contributorUuid = UUID.fromString(contributorUuidStr);
                            double amount = contributorsSection.getDouble(contributorUuidStr);
                            contributors.put(contributorUuid, amount);
                        }
                    }
                    
                    bounties.add(new Bounty(targetUuid, contributors, createdTime, expiryTime));
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Invalid UUID in bounties.yml: " + uuidStr);
                }
            }
            
            return bounties;
        });
    }

    @Override
    public CompletableFuture<Void> saveBounty(Bounty bounty) {
        return CompletableFuture.runAsync(() -> {
            String path = "bounties." + bounty.getTargetUuid().toString();
            config.set(path + ".created", bounty.getCreatedTime());
            config.set(path + ".expiry", bounty.getExpiryTime());
            
            // Clear existing contributors
            config.set(path + ".contributors", null);
            
            // Save contributors
            for (Map.Entry<UUID, Double> entry : bounty.getContributors().entrySet()) {
                config.set(path + ".contributors." + entry.getKey().toString(), entry.getValue());
            }
            
            save();
        });
    }

    @Override
    public CompletableFuture<Void> removeBounty(UUID targetUuid) {
        return CompletableFuture.runAsync(() -> {
            config.set("bounties." + targetUuid.toString(), null);
            save();
        });
    }

    @Override
    public CompletableFuture<Void> saveAll(Collection<Bounty> bounties) {
        return CompletableFuture.runAsync(() -> {
            config.set("bounties", null);
            
            for (Bounty bounty : bounties) {
                String path = "bounties." + bounty.getTargetUuid().toString();
                config.set(path + ".created", bounty.getCreatedTime());
                
                for (Map.Entry<UUID, Double> entry : bounty.getContributors().entrySet()) {
                    config.set(path + ".contributors." + entry.getKey().toString(), entry.getValue());
                }
            }
            
            save();
        });
    }

    @Override
    public CompletableFuture<java.util.Map<java.util.UUID, Double>> loadPaidOuts() {
        return CompletableFuture.supplyAsync(() -> {
            java.util.Map<java.util.UUID, Double> map = new java.util.HashMap<>();
            ConfigurationSection section = config.getConfigurationSection("paid_outs");
            if (section == null) return map;

            for (String uuidStr : section.getKeys(false)) {
                try {
                    java.util.UUID uuid = java.util.UUID.fromString(uuidStr);
                    double amount = section.getDouble(uuidStr, 0.0);
                    map.put(uuid, amount);
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Invalid UUID in bounties.yml paid_outs: " + uuidStr);
                }
            }

            return map;
        });
    }

    @Override
    public CompletableFuture<Void> savePaidOuts(java.util.Map<java.util.UUID, Double> paidOuts) {
        return CompletableFuture.runAsync(() -> {
            config.set("paid_outs", null);
            for (java.util.Map.Entry<java.util.UUID, Double> entry : paidOuts.entrySet()) {
                config.set("paid_outs." + entry.getKey().toString(), entry.getValue());
            }
            save();
        });
    }

    @Override
    public CompletableFuture<java.util.Map<java.util.UUID, java.util.List<com.github.ezplugins.ezbounty.model.PayoutRecord>>> loadPayoutHistory() {
        return CompletableFuture.supplyAsync(() -> {
            java.util.Map<java.util.UUID, java.util.List<com.github.ezplugins.ezbounty.model.PayoutRecord>>
                map = new java.util.HashMap<>();

            ConfigurationSection section = config.getConfigurationSection("payout_history");
            if (section == null) return map;

            for (String playerUuidStr : section.getKeys(false)) {
                try {
                    java.util.UUID playerUuid = java.util.UUID.fromString(playerUuidStr);
                    ConfigurationSection listSection = section.getConfigurationSection(playerUuidStr);
                    if (listSection == null) continue;

                    java.util.List<com.github.ezplugins.ezbounty.model.PayoutRecord> list = new java.util.ArrayList<>();
                    for (String key : listSection.getKeys(false)) {
                        ConfigurationSection item = listSection.getConfigurationSection(key);
                        if (item == null) continue;
                        java.util.UUID target = java.util.UUID.fromString(item.getString("target"));
                        double amount = item.getDouble("amount", 0.0);
                        long time = item.getLong("time", System.currentTimeMillis());
                        list.add(new com.github.ezplugins.ezbounty.model.PayoutRecord(target, amount, time));
                    }
                    map.put(playerUuid, list);
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Invalid UUID in bounties.yml payout_history: " + playerUuidStr);
                }
            }

            return map;
        });
    }

    @Override
    public CompletableFuture<Void> savePayoutHistory(java.util.Map<java.util.UUID, java.util.List<com.github.ezplugins.ezbounty.model.PayoutRecord>> history) {
        return CompletableFuture.runAsync(() -> {
            config.set("payout_history", null);
            for (java.util.Map.Entry<java.util.UUID, java.util.List<com.github.ezplugins.ezbounty.model.PayoutRecord>> e : history.entrySet()) {
                String base = "payout_history." + e.getKey().toString();
                int i = 0;
                for (com.github.ezplugins.ezbounty.model.PayoutRecord r : e.getValue()) {
                    String node = base + "." + i;
                    config.set(node + ".target", r.getTargetUuid().toString());
                    config.set(node + ".amount", r.getAmount());
                    config.set(node + ".time", r.getTime());
                    i++;
                }
            }
            save();
        });
    }

    @Override
    public CompletableFuture<java.util.Map<java.util.UUID, long[]>> loadPlayerStats() {
        return CompletableFuture.supplyAsync(() -> {
            java.util.Map<java.util.UUID, long[]> map = new java.util.HashMap<>();
            ConfigurationSection section = config.getConfigurationSection("player_stats");
            if (section == null) return map;
            for (String uuidStr : section.getKeys(false)) {
                try {
                    java.util.UUID uuid = java.util.UUID.fromString(uuidStr);
                    ConfigurationSection s = section.getConfigurationSection(uuidStr);
                    if (s == null) continue;
                    long placed = s.getLong("placed", 0);
                    long spentBits = s.getLong("spent_bits", 0);
                    map.put(uuid, new long[]{placed, spentBits});
                } catch (IllegalArgumentException ignored) {}
            }
            return map;
        });
    }

    @Override
    public CompletableFuture<Void> savePlayerStats(java.util.Map<java.util.UUID, long[]> stats) {
        return CompletableFuture.runAsync(() -> {
            config.set("player_stats", null);
            for (java.util.Map.Entry<java.util.UUID, long[]> e : stats.entrySet()) {
                String base = "player_stats." + e.getKey().toString();
                config.set(base + ".placed", e.getValue()[0]);
                config.set(base + ".spent_bits", e.getValue()[1]);
            }
            save();
        });
    }

    private void save() {
        try {
            config.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save bounties.yml", e);
        }
    }
}
