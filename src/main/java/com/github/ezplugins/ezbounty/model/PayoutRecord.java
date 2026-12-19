package com.github.ezplugins.ezbounty.model;

import java.util.UUID;

/**
 * Represents a single payout record for a killer.
 */
public class PayoutRecord {
    private final UUID targetUuid;
    private final double amount;
    private final long time;

    public PayoutRecord(UUID targetUuid, double amount, long time) {
        this.targetUuid = targetUuid;
        this.amount = amount;
        this.time = time;
    }

    public UUID getTargetUuid() {
        return targetUuid;
    }

    public double getAmount() {
        return amount;
    }

    public long getTime() {
        return time;
    }
}
