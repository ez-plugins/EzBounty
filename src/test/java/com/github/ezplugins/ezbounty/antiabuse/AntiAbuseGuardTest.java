package com.github.ezplugins.ezbounty.antiabuse;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AntiAbuseGuardTest {

    private static final long T0 = 1_000_000_000L;
    private final UUID killer = UUID.randomUUID();
    private final UUID victim = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    private AntiAbuseGuard guard(AntiAbuseSettings s) {
        return new AntiAbuseGuard(() -> s);
    }

    private ClaimVerdict check(AntiAbuseGuard g, UUID v, String kIp, String vIp, Set<UUID> contrib, long now) {
        return g.check(killer, v, kIp, vIp, contrib, now);
    }

    @Test
    void disabledAllowsEverything() {
        AntiAbuseGuard g = guard(new AntiAbuseSettings(false, true, true, 3600, 1));
        assertEquals(ClaimVerdict.ALLOWED, check(g, victim, "1.1.1.1", "1.1.1.1", Set.of(killer), T0));
    }

    @Test
    void blocksSameIp() {
        AntiAbuseGuard g = guard(AntiAbuseSettings.defaults());
        assertEquals(ClaimVerdict.SAME_IP, check(g, victim, "1.1.1.1", "1.1.1.1", Set.of(), T0));
        assertEquals(ClaimVerdict.ALLOWED, check(g, victim, "1.1.1.1", "2.2.2.2", Set.of(), T0));
        assertEquals(ClaimVerdict.ALLOWED, check(g, victim, null, null, Set.of(), T0));
    }

    @Test
    void blocksContributor() {
        AntiAbuseGuard g = guard(AntiAbuseSettings.defaults());
        assertEquals(ClaimVerdict.CONTRIBUTOR, check(g, victim, "1", "2", Set.of(killer, other), T0));
        assertEquals(ClaimVerdict.ALLOWED, check(g, victim, "1", "2", Set.of(other), T0));
    }

    @Test
    void repeatKillCooldownAppliesPerPairOnly() {
        AntiAbuseGuard g = guard(new AntiAbuseSettings(true, true, true, 60, 0));
        g.recordClaim(killer, victim, T0);
        assertEquals(ClaimVerdict.REPEAT_KILL, check(g, victim, "1", "2", Set.of(), T0 + 59_000));
        assertEquals(ClaimVerdict.ALLOWED, check(g, victim, "1", "2", Set.of(), T0 + 60_000));
        assertEquals(ClaimVerdict.ALLOWED, check(g, other, "1", "2", Set.of(), T0 + 1_000));
    }

    @Test
    void hourlyLimitRollsOver() {
        AntiAbuseGuard g = guard(new AntiAbuseSettings(true, true, true, 0, 2));
        g.recordClaim(killer, UUID.randomUUID(), T0);
        g.recordClaim(killer, UUID.randomUUID(), T0 + 1_000);
        assertEquals(ClaimVerdict.CLAIM_LIMIT, check(g, victim, "1", "2", Set.of(), T0 + 2_000));
        assertEquals(ClaimVerdict.ALLOWED, check(g, victim, "1", "2", Set.of(), T0 + 3_600_000L));
    }

    @Test
    void settingsReReadOnEveryCheck() {
        AntiAbuseSettings[] current = {AntiAbuseSettings.defaults()};
        AntiAbuseGuard g = new AntiAbuseGuard(() -> current[0]);
        assertEquals(ClaimVerdict.SAME_IP, check(g, victim, "1", "1", Set.of(), T0));
        current[0] = new AntiAbuseSettings(true, false, true, 0, 0);
        assertEquals(ClaimVerdict.ALLOWED, check(g, victim, "1", "1", Set.of(), T0));
    }
}
