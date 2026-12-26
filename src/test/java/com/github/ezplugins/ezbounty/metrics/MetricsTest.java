package com.github.ezplugins.ezbounty.metrics;

import com.github.ezplugins.ezbounty.antiabuse.AntiAbuseSettings;
import com.github.ezplugins.ezbounty.antiabuse.ClaimVerdict;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MetricsTest {

    @Test
    void drainingResetsCounters() {
        ActivityStats stats = new ActivityStats();
        stats.bountyPlaced();
        stats.bountyPlaced();
        stats.bountyClaimed();
        assertEquals(2, stats.drainPlaced());
        assertEquals(1, stats.drainClaimed());
        assertEquals(0, stats.drainPlaced());
        assertEquals(0, stats.drainClaimed());
    }

    @Test
    void deniedClaimsAreGroupedByReason() {
        ActivityStats stats = new ActivityStats();
        stats.claimDenied(ClaimVerdict.SAME_IP);
        stats.claimDenied(ClaimVerdict.SAME_IP);
        stats.claimDenied(ClaimVerdict.CLAIM_LIMIT);
        stats.claimDenied(ClaimVerdict.ALLOWED);
        assertEquals(Map.of("Same IP", 2, "Hourly limit", 1), stats.drainDenied());
        assertEquals(Map.of(), stats.drainDenied());
    }

    @Test
    void protectionsListsOnlyActiveRules() {
        assertEquals(Map.of("Same IP", 1, "Repeat kill", 1),
            MetricsCharts.protections(new AntiAbuseSettings(true, true, false, 60, 0)));
        assertEquals(Map.of("Disabled", 1),
            MetricsCharts.protections(new AntiAbuseSettings(false, true, true, 60, 5)));
        assertEquals(Map.of("Disabled", 1),
            MetricsCharts.protections(new AntiAbuseSettings(true, false, false, 0, 0)));
    }
}
