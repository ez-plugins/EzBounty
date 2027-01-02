package com.github.ezplugins.ezbounty.storage;

import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.model.PayoutRecord;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * YAML-based storage provider for bounties.
 *
 * <p>A file that cannot be read or parsed is never overwritten: {@link #init()} or the load
 * fails instead, and the plugin stays disabled until the file is repaired.</p>
 */
public class YamlStorageProvider extends SerialStorageProvider {
    private final Plugin plugin;
    private final File dataFile;
    private final YamlConfiguration config = new YamlConfiguration();

    public YamlStorageProvider(Plugin plugin) {
        super(plugin.getLogger());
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
            config.load(dataFile);
            return true;
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().log(Level.SEVERE,
                "Could not read bounties.yml. It has not been changed; repair it and restart.", e);
            return false;
        }
    }

    @Override
    void release() {
        // Nothing to close for YAML
    }

    @Override
    Collection<Bounty> doLoadBounties() {
        List<Bounty> bounties = new ArrayList<>();
        ConfigurationSection section = config.getConfigurationSection("bounties");
        if (section == null) {
            return bounties;
        }

        for (String targetKey : section.getKeys(false)) {
            ConfigurationSection bountySection = requireSection(section, targetKey);
            UUID target = UUID.fromString(targetKey);
            Map<UUID, Double> contributors = new HashMap<>();

            ConfigurationSection contributorsSection = bountySection.getConfigurationSection("contributors");
            if (contributorsSection != null) {
                for (String contributorKey : contributorsSection.getKeys(false)) {
                    double amount = requireNumber(contributorsSection, contributorKey);
                    if (isUsableAmount(amount, "bounty on " + targetKey)) {
                        contributors.put(UUID.fromString(contributorKey), amount);
                    }
                }
            }

            if (!contributors.isEmpty()) {
                bounties.add(new Bounty(target, contributors,
                    bountySection.getLong("created", System.currentTimeMillis()),
                    bountySection.getLong("expiry", 0L)));
            }
        }
        return bounties;
    }

    @Override
    void doSaveBounty(Bounty bounty) throws IOException {
        writeBounty(bounty);
        save();
    }

    @Override
    void doRemoveBounty(UUID targetUuid) throws IOException {
        config.set("bounties." + targetUuid, null);
        save();
    }

    @Override
    void doSaveAll(Collection<Bounty> bounties) throws IOException {
        config.set("bounties", null);
        bounties.forEach(this::writeBounty);
        save();
    }

    @Override
    Map<UUID, Double> doLoadPaidOuts() {
        Map<UUID, Double> map = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("paid_outs");
        if (section == null) {
            return map;
        }
        for (String key : section.getKeys(false)) {
            double amount = requireNumber(section, key);
            if (isUsableAmount(amount, "payout total of " + key)) {
                map.put(UUID.fromString(key), amount);
            }
        }
        return map;
    }

    @Override
    void doSavePaidOuts(Map<UUID, Double> paidOuts) throws IOException {
        config.set("paid_outs", null);
        paidOuts.forEach((player, total) -> config.set("paid_outs." + player, total));
        save();
    }

    @Override
    Map<UUID, List<PayoutRecord>> doLoadPayoutHistory() {
        Map<UUID, List<PayoutRecord>> map = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("payout_history");
        if (section == null) {
            return map;
        }

        for (String playerKey : section.getKeys(false)) {
            ConfigurationSection listSection = requireSection(section, playerKey);
            List<PayoutRecord> list = new ArrayList<>();
            for (String key : listSection.getKeys(false)) {
                ConfigurationSection item = requireSection(listSection, key);
                String target = item.getString("target");
                if (target == null) {
                    throw invalid(item.getCurrentPath() + ".target");
                }
                double amount = requireNumber(item, "amount");
                if (isUsableAmount(amount, "payout history of " + playerKey)) {
                    list.add(new PayoutRecord(UUID.fromString(target), amount,
                        item.getLong("time", System.currentTimeMillis())));
                }
            }
            map.put(UUID.fromString(playerKey), list);
        }
        return map;
    }

    @Override
    void doSavePayoutHistory(Map<UUID, List<PayoutRecord>> history) throws IOException {
        config.set("payout_history", null);
        history.forEach((player, records) -> {
            for (int i = 0; i < records.size(); i++) {
                writeRecord("payout_history." + player + "." + i, records.get(i));
            }
        });
        save();
    }

    @Override
    void doAddPayout(UUID player, PayoutRecord record, double newTotal) throws IOException {
        config.set("paid_outs." + player, newTotal);
        ConfigurationSection list = config.getConfigurationSection("payout_history." + player);
        int index = list == null ? 0 : list.getKeys(false).size();
        while (list != null && list.contains(String.valueOf(index))) {
            index++;
        }
        writeRecord("payout_history." + player + "." + index, record);
        save();
    }

    @Override
    Map<UUID, long[]> doLoadPlayerStats() {
        Map<UUID, long[]> map = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("player_stats");
        if (section == null) {
            return map;
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection stats = requireSection(section, key);
            map.put(UUID.fromString(key),
                new long[]{stats.getLong("placed", 0), stats.getLong("spent_bits", 0)});
        }
        return map;
    }

    @Override
    void doSavePlayerStats(Map<UUID, long[]> stats) throws IOException {
        config.set("player_stats", null);
        stats.forEach((player, values) -> {
            config.set("player_stats." + player + ".placed", values[0]);
            config.set("player_stats." + player + ".spent_bits", values[1]);
        });
        save();
    }

    private void writeBounty(Bounty bounty) {
        String path = "bounties." + bounty.getTargetUuid();
        config.set(path, null);
        config.set(path + ".created", bounty.getCreatedTime());
        config.set(path + ".expiry", bounty.getExpiryTime());
        bounty.getContributors().forEach((contributor, amount) ->
            config.set(path + ".contributors." + contributor, amount));
    }

    private void writeRecord(String path, PayoutRecord record) {
        config.set(path + ".target", record.getTargetUuid().toString());
        config.set(path + ".amount", record.getAmount());
        config.set(path + ".time", record.getTime());
    }

    private ConfigurationSection requireSection(ConfigurationSection parent, String key) {
        ConfigurationSection section = parent.getConfigurationSection(key);
        if (section == null) {
            throw invalid(parent.getCurrentPath() + "." + key);
        }
        return section;
    }

    private double requireNumber(ConfigurationSection parent, String key) {
        if (parent.get(key) instanceof Number number) {
            return number.doubleValue();
        }
        throw invalid(parent.getCurrentPath() + "." + key);
    }

    private static IllegalStateException invalid(String path) {
        return new IllegalStateException("Invalid entry in bounties.yml: " + path);
    }

    private boolean isUsableAmount(double amount, String where) {
        if (Double.isFinite(amount) && amount >= 0) {
            return true;
        }
        plugin.getLogger().warning("Ignoring invalid amount " + amount + " in the " + where);
        return false;
    }

    /** Writes to a temporary file first, so a crash cannot leave a half-written data file. */
    private void save() throws IOException {
        Path target = dataFile.toPath();
        Path temporary = target.resolveSibling(dataFile.getName() + ".tmp");
        Files.writeString(temporary, config.saveToString(), StandardCharsets.UTF_8);
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
