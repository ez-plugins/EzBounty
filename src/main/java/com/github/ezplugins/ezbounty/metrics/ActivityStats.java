package com.github.ezplugins.ezbounty.metrics;

import com.github.ezplugins.ezbounty.antiabuse.ClaimVerdict;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Counts bounty activity between two bStats submissions.
 *
 * <p>Each {@code drain} method returns the count since the previous call and resets it.
 * Thread-safe, as Folia runs events on region threads and bStats collects off them.</p>
 */
public class ActivityStats {

    private final AtomicInteger placed = new AtomicInteger();
    private final AtomicInteger claimed = new AtomicInteger();
    private final Map<ClaimVerdict, AtomicInteger> denied = new HashMap<>();

    public ActivityStats() {
        for (ClaimVerdict verdict : ClaimVerdict.values()) {
            if (!verdict.isAllowed()) {
                denied.put(verdict, new AtomicInteger());
            }
        }
    }

    /** A player placed a bounty or added to one. */
    public void bountyPlaced() {
        placed.incrementAndGet();
    }

    public void bountyClaimed() {
        claimed.incrementAndGet();
    }

    public void claimDenied(ClaimVerdict verdict) {
        AtomicInteger count = denied.get(verdict);
        if (count != null) {
            count.incrementAndGet();
        }
    }

    public int drainPlaced() {
        return placed.getAndSet(0);
    }

    public int drainClaimed() {
        return claimed.getAndSet(0);
    }

    /** Denied claims by reason; reasons with no denials are left out. */
    public Map<String, Integer> drainDenied() {
        Map<String, Integer> counts = new HashMap<>();
        denied.forEach((verdict, counter) -> {
            int count = counter.getAndSet(0);
            if (count > 0) {
                counts.put(label(verdict), count);
            }
        });
        return counts;
    }

    private static String label(ClaimVerdict verdict) {
        return switch (verdict) {
            case SAME_IP -> "Same IP";
            case CONTRIBUTOR -> "Own contribution";
            case REPEAT_KILL -> "Repeat kill";
            case CLAIM_LIMIT -> "Hourly limit";
            case ALLOWED -> throw new IllegalArgumentException("Not a denial");
        };
    }
}
