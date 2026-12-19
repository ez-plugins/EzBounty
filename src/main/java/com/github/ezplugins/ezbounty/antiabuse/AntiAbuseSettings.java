package com.github.ezplugins.ezbounty.antiabuse;

import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable snapshot of the {@code anti-abuse} section of {@code config.yml}.
 *
 * @param enabled              master switch; when {@code false} every claim is allowed
 * @param blockSameIp          deny claims where killer and victim share an IP address
 * @param blockContributors    deny claims by a player who funded the bounty (refund loop)
 * @param repeatKillCooldown   seconds before the same killer may claim on the same victim again; {@code 0} = off
 * @param maxClaimsPerHour     max bounty claims per killer in a rolling hour; {@code 0} = unlimited
 */
public record AntiAbuseSettings(
        boolean enabled,
        boolean blockSameIp,
        boolean blockContributors,
        long repeatKillCooldown,
        int maxClaimsPerHour) {

    /** Defaults used when the config section is missing. */
    public static AntiAbuseSettings defaults() {
        return new AntiAbuseSettings(true, true, true, 3600L, 5);
    }

    /** Reads settings from {@code section}, falling back to {@link #defaults()} per key. */
    public static AntiAbuseSettings from(ConfigurationSection section) {
        AntiAbuseSettings d = defaults();
        if (section == null) {
            return d;
        }
        return new AntiAbuseSettings(
                section.getBoolean("enabled", d.enabled()),
                section.getBoolean("block-same-ip", d.blockSameIp()),
                section.getBoolean("block-contributor-claim", d.blockContributors()),
                Math.max(0L, section.getLong("repeat-kill-cooldown", d.repeatKillCooldown())),
                Math.max(0, section.getInt("max-claims-per-hour", d.maxClaimsPerHour())));
    }
}
