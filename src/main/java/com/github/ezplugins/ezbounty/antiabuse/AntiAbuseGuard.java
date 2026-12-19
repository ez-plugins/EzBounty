package com.github.ezplugins.ezbounty.antiabuse;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Decides whether a bounty claim looks like boosting (farming a friend or alt).
 *
 * <p>Pure Java with no Bukkit dependency apart from {@link AntiAbuseSettings#from}, so it is
 * unit-testable. Claim history is kept in memory only: it resets on restart, which is
 * acceptable because every limit is time-boxed to an hour or less by default.
 * Thread-safe, as Folia delivers death events on region threads.</p>
 */
public class AntiAbuseGuard {

    private static final long HOUR_MS = 3_600_000L;

    private final Supplier<AntiAbuseSettings> settings;
    /** Last claim time per killer/victim pair. */
    private final Map<String, Long> lastPairClaim = new ConcurrentHashMap<>();
    /** Recent claim timestamps per killer, oldest first. */
    private final Map<UUID, Deque<Long>> recentClaims = new ConcurrentHashMap<>();

    /** @param settings supplier re-read on every check so {@code /bounty reload} takes effect */
    public AntiAbuseGuard(Supplier<AntiAbuseSettings> settings) {
        this.settings = settings;
    }

    /**
     * Checks a prospective claim. Does not record anything; call {@link #recordClaim} once paid.
     *
     * @param killerIp      killer's IP, or {@code null} if unknown
     * @param victimIp      victim's IP, or {@code null} if unknown
     * @param contributors  players who funded the victim's bounty
     * @param nowMs         current time in epoch millis
     */
    public ClaimVerdict check(UUID killer, UUID victim, String killerIp, String victimIp,
                              Set<UUID> contributors, long nowMs) {
        AntiAbuseSettings s = settings.get();
        if (!s.enabled()) {
            return ClaimVerdict.ALLOWED;
        }
        if (s.blockSameIp() && killerIp != null && killerIp.equals(victimIp)) {
            return ClaimVerdict.SAME_IP;
        }
        if (s.blockContributors() && contributors.contains(killer)) {
            return ClaimVerdict.CONTRIBUTOR;
        }
        if (s.repeatKillCooldown() > 0) {
            Long last = lastPairClaim.get(pairKey(killer, victim));
            if (last != null && nowMs - last < s.repeatKillCooldown() * 1000L) {
                return ClaimVerdict.REPEAT_KILL;
            }
        }
        if (s.maxClaimsPerHour() > 0 && claimsInLastHour(killer, nowMs) >= s.maxClaimsPerHour()) {
            return ClaimVerdict.CLAIM_LIMIT;
        }
        return ClaimVerdict.ALLOWED;
    }

    /** Records a successful payout so later checks see it. */
    public void recordClaim(UUID killer, UUID victim, long nowMs) {
        lastPairClaim.put(pairKey(killer, victim), nowMs);
        Deque<Long> deque = recentClaims.computeIfAbsent(killer, k -> new ArrayDeque<>());
        synchronized (deque) {
            deque.addLast(nowMs);
            prune(deque, nowMs);
        }
    }

    private int claimsInLastHour(UUID killer, long nowMs) {
        Deque<Long> deque = recentClaims.get(killer);
        if (deque == null) {
            return 0;
        }
        synchronized (deque) {
            prune(deque, nowMs);
            return deque.size();
        }
    }

    private static void prune(Deque<Long> deque, long nowMs) {
        while (!deque.isEmpty() && nowMs - deque.peekFirst() >= HOUR_MS) {
            deque.removeFirst();
        }
    }

    private static String pairKey(UUID killer, UUID victim) {
        return killer + ":" + victim;
    }
}
