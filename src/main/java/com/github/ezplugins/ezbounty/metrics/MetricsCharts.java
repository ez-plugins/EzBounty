package com.github.ezplugins.ezbounty.metrics;

import com.github.ezplugins.ezbounty.antiabuse.AntiAbuseSettings;
import com.github.ezplugins.ezbounty.tracker.TrackerSettings;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.AdvancedPie;
import org.bstats.charts.SimplePie;
import org.bstats.charts.SingleLineChart;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registers the custom bStats charts. Every chart ID here must also exist, with the same
 * type, in the plugin's settings on bstats.org or its data is dropped.
 */
public final class MetricsCharts {

    private MetricsCharts() {
    }

    /**
     * @param storageType the storage backend in use since startup
     */
    public static void register(Metrics metrics, JavaPlugin plugin, String storageType, ActivityStats activity) {
        metrics.addCustomChart(new SimplePie("storage_type", () -> storageType));
        metrics.addCustomChart(new SimplePie("tracker_enabled",
            () -> TrackerSettings.from(plugin.getConfig()).enabled() ? "Enabled" : "Disabled"));
        metrics.addCustomChart(new AdvancedPie("anti_abuse", () -> protections(
            AntiAbuseSettings.from(plugin.getConfig().getConfigurationSection("anti-abuse")))));
        metrics.addCustomChart(new SingleLineChart("bounties_placed", activity::drainPlaced));
        metrics.addCustomChart(new SingleLineChart("bounties_claimed", activity::drainClaimed));
        metrics.addCustomChart(new AdvancedPie("claims_denied", activity::drainDenied));
    }

    /** The anti-abuse protections in force, each counted once per server. */
    static Map<String, Integer> protections(AntiAbuseSettings settings) {
        Map<String, Integer> active = new LinkedHashMap<>();
        if (!settings.enabled()) {
            active.put("Disabled", 1);
            return active;
        }
        if (settings.blockSameIp()) {
            active.put("Same IP", 1);
        }
        if (settings.blockContributors()) {
            active.put("Own contribution", 1);
        }
        if (settings.repeatKillCooldown() > 0) {
            active.put("Repeat kill", 1);
        }
        if (settings.maxClaimsPerHour() > 0) {
            active.put("Hourly limit", 1);
        }
        if (active.isEmpty()) {
            active.put("Disabled", 1);
        }
        return active;
    }
}
