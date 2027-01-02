package com.github.ezplugins.ezbounty.model;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;

/**
 * Represents a bounty placed on a player.
 */
public class Bounty {
    private final UUID targetUuid;
    private final Map<UUID, Double> contributors; // UUID of contributor -> amount contributed
    private final long createdTime;
    private final long expiryTime; // ms epoch, 0 = never expires

    public Bounty(UUID targetUuid) {
        this.targetUuid = targetUuid;
        this.contributors = new ConcurrentHashMap<>();
        this.createdTime = System.currentTimeMillis();
        this.expiryTime = 0L;
    }

    public Bounty(UUID targetUuid, Map<UUID, Double> contributors, long createdTime) {
        this.targetUuid = targetUuid;
        this.contributors = new ConcurrentHashMap<>(contributors);
        this.createdTime = createdTime;
        this.expiryTime = 0L;
    }

    public Bounty(UUID targetUuid, Map<UUID, Double> contributors, long createdTime, long expiryTime) {
        this.targetUuid = targetUuid;
        this.contributors = new ConcurrentHashMap<>(contributors);
        this.createdTime = createdTime;
        this.expiryTime = expiryTime;
    }

    public UUID getTargetUuid() {
        return targetUuid;
    }

    public Map<UUID, Double> getContributors() {
        return contributors;
    }

    /** Get a snapshot (copy) of the contributors map, safe for external iteration. */
    public Map<UUID, Double> getContributorsSnapshot() {
        return new ConcurrentHashMap<>(contributors);
    }

    /**
     * @throws IllegalArgumentException if the amount is negative, {@code NaN} or infinite
     */
    public void addContribution(UUID contributor, double amount) {
        if (!Double.isFinite(amount) || amount < 0) {
            throw new IllegalArgumentException("Invalid contribution: " + amount);
        }
        contributors.merge(contributor, amount, Double::sum);
    }

    /** An independent copy, safe to hand to another thread. */
    public Bounty copy() {
        return new Bounty(targetUuid, contributors, createdTime, expiryTime);
    }

    public double getTotalAmount() {
        return contributors.values().stream().mapToDouble(Double::doubleValue).sum();
    }

    public long getCreatedTime() {
        return createdTime;
    }

    public long getExpiryTime() {
        return expiryTime;
    }

    /**
     * Returns true if this bounty has an expiry time set and that time has passed.
     */
    public boolean isExpired() {
        return expiryTime > 0 && System.currentTimeMillis() >= expiryTime;
    }

    public int getContributorCount() {
        return contributors.size();
    }

    public boolean hasContributor(UUID uuid) {
        return contributors.containsKey(uuid);
    }

    public double getContribution(UUID uuid) {
        return contributors.getOrDefault(uuid, 0.0);
    }
}
