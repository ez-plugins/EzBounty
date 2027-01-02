package com.github.ezplugins.ezbounty.config;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;
import java.util.function.Supplier;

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

    private final Supplier<FileConfiguration> config;

    public BountyConfig(FileConfiguration config) {
        this(() -> config);
    }

    /** @param config supplier re-read on every call, so {@code /bounty reload} takes effect */
    public BountyConfig(Supplier<FileConfiguration> config) {
        this.config = config;
    }

    // ── Expiry ────────────────────────────────────────────────────────────────

    /** Hours until a bounty expires automatically; {@code 0} = never. */
    public long getExpiryHours() {
        return config.get().getLong("bounty.expiry-hours", 0L);
    }

    // ── Amount limits ─────────────────────────────────────────────────────────

    /** Minimum amount to create a new bounty. */
    public double getMinAmount() {
        return config.get().getDouble("bounty.min-amount", 100.0);
    }

    /** Maximum amount per single create/add action; {@code -1} = unlimited. */
    public double getMaxAmount() {
        return config.get().getDouble("bounty.max-amount", -1);
    }

    /** Minimum amount when adding to an existing bounty. */
    public double getMinAddAmount() {
        return config.get().getDouble("bounty.min-add-amount", 50.0);
    }

    /** Maximum cumulative bounty total on a single target; {@code -1} = unlimited. */
    public double getMaxTotalPerPlayer() {
        return config.get().getDouble("bounty.max-total-per-player", -1);
    }

    // ── Cooldown ──────────────────────────────────────────────────────────────

    /** Seconds a player must wait between bounty creations; {@code 0} = no cooldown. */
    public int getCreateCooldown() {
        return config.get().getInt("bounty.create-cooldown", 60);
    }

    // ── Limits ────────────────────────────────────────────────────────────────

    /** Maximum distinct active bounties a single player may have placed; {@code 0} = unlimited. */
    public int getPerPlayerLimit() {
        return config.get().getInt("bounty.per-player-limit", 0);
    }

    // ── Behaviour toggles ─────────────────────────────────────────────────────

    /** Whether a player may place a bounty on themselves. */
    public boolean allowSelfBounty() {
        return config.get().getBoolean("bounty.allow-self-bounty", false);
    }

    /** Whether to broadcast a server-wide message when a bounty is created. */
    public boolean announceCreate() {
        return config.get().getBoolean("bounty.announce-create", true);
    }

    // ── Economy ───────────────────────────────────────────────────────────────

    /** Percentage fee deducted from a contribution when it is withdrawn, from 0 to 100. */
    public double getWithdrawFeePercent() {
        return percent("bounty.withdraw-fee-percentage");
    }

    /** Percentage of a claimed bounty that is not paid to the killer, from 0 to 100. */
    public double getTaxPercent() {
        return percent("bounty.tax-percentage");
    }

    private double percent(String path) {
        double value = config.get().getDouble(path, 0.0);
        return Double.isFinite(value) ? Math.max(0.0, Math.min(100.0, value)) : 0.0;
    }

    /** Seconds a player must wait between additions to bounties; {@code 0} = no cooldown. */
    public int getAddCooldown() {
        return config.get().getInt("bounty.add-cooldown", 30);
    }

    /** Seconds a player must wait between withdrawals; {@code 0} = no cooldown. */
    public int getWithdrawCooldown() {
        return config.get().getInt("bounty.withdraw-cooldown", 30);
    }

    /** Whether bounties on banned players are refunded. */
    public boolean refundOnBan() {
        return config.get().getBoolean("bounty.refund-on-ban", true);
    }

    // ── World restrictions ────────────────────────────────────────────────────

    /** Worlds in which bounty placement and claiming are disabled. */
    public List<String> getBlacklistedWorlds() {
        return config.get().getStringList("bounty.blacklisted-worlds");
    }
}
