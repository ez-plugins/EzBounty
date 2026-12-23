package com.github.ezplugins.ezbounty.tracker;

import org.bukkit.configuration.file.FileConfiguration;

/** Snapshot of the {@code tracker} section of config.yml. */
public record TrackerSettings(boolean enabled, double price, int durationSeconds, int updateIntervalSeconds,
                              int cooldownSeconds, boolean notifyTarget, boolean showDirection,
                              boolean giveCompass) {

    /** Reads the current values, clamping them to usable ranges. */
    public static TrackerSettings from(FileConfiguration config) {
        return new TrackerSettings(
            config.getBoolean("tracker.enabled", false),
            Math.max(0.0, config.getDouble("tracker.price", 500.0)),
            Math.max(1, config.getInt("tracker.duration-seconds", 300)),
            Math.max(1, config.getInt("tracker.update-interval-seconds", 30)),
            Math.max(0, config.getInt("tracker.cooldown-seconds", 60)),
            config.getBoolean("tracker.notify-target", true),
            config.getBoolean("tracker.show-direction", true),
            config.getBoolean("tracker.give-compass", true));
    }
}
