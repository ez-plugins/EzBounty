package com.github.ezplugins.ezbounty.config;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

/**
 * Typed wrapper around the plugin's {@code config.yml}.
 *
 * <p>Centralises every config key and its default value in one place so
 * callers never embed raw strings or guess at defaults. Also decouples
 * business-logic classes ({@link com.github.ezplugins.ezbounty.manager.BountyManager
 * BountyManager}) from the Bukkit {@code Plugin} type, enabling pure-Java
 * unit tests without MockBukkit.</p>
 */
public class BountyConfig {

    private final FileConfiguration config;

    public BountyConfig(FileConfiguration config) {
        this.config = config;
    }

    // ── Expiry ────────────────────────────────────────────────────────────────

    /** Hours until a bounty expires automatically; {@code 0} = never. */
    public long getExpiryHours() {
        return config.getLong("bounty.expiry-hours", 0L);
    }

    // ── Amount limits ─────────────────────────────────────────────────────────

    /** Minimum amount to create a new bounty. */
    public double getMinAmount() {
        return config.getDouble("bounty.min-amount", 100.0);
    }

    /** Maximum amount per single create/add action; {@code -1} = unlimited. */
    public double getMaxAmount() {
        return config.getDouble("bounty.max-amount", -1);
    }

    /** Minimum amount when adding to an existing bounty. */
    public double getMinAddAmount() {
        return config.getDouble("bounty.min-add-amount", 50.0);
    }

    /** Maximum cumulative bounty total on a single target; {@code -1} = unlimited. */
    public double getMaxTotalPerPlayer() {
        return config.getDouble("bounty.max-total-per-player", -1);
    }

    // ── Cooldown ──────────────────────────────────────────────────────────────

    /** Seconds a player must wait between bounty creations; {@code 0} = no cooldown. */
    public int getCreateCooldown() {
        return config.getInt("bounty.create-cooldown", 60);
    }

    // ── Limits ────────────────────────────────────────────────────────────────

    /** Maximum distinct active bounties a single player may have placed; {@code 0} = unlimited. */
    public int getPerPlayerLimit() {
        return config.getInt("bounty.per-player-limit", 0);
    }

    // ── Behaviour toggles ─────────────────────────────────────────────────────

    /** Whether a player may place a bounty on themselves. */
    public boolean allowSelfBounty() {
        return config.getBoolean("bounty.allow-self-bounty", false);
    }

    /** Whether to broadcast a server-wide message when a bounty is created. */
    public boolean announceCreate() {
        return config.getBoolean("bounty.announce-create", true);
    }

    // ── Economy ───────────────────────────────────────────────────────────────

    /** Percentage fee deducted from a contribution when it is withdrawn; {@code 0} = no fee. */
    public double getWithdrawFeePercent() {
        return config.getDouble("bounty.withdraw-fee", 0);
    }

    // ── World restrictions ────────────────────────────────────────────────────

    /** Worlds in which bounty placement and claiming are disabled. */
    public List<String> getBlacklistedWorlds() {
        return config.getStringList("bounty.blacklisted-worlds");
    }
}
