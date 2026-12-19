package com.github.ezplugins.ezbounty.model;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the {@link Bounty} domain model.
 *
 * <p>No Bukkit dependency is required here — {@code Bounty} is pure Java.</p>
 */
public class BountyTest {

    @Test
    public void testGetTotalAmountSumsContributors() {
        Bounty bounty = new Bounty(UUID.randomUUID());
        UUID c1 = UUID.randomUUID();
        UUID c2 = UUID.randomUUID();

        bounty.addContribution(c1, 100.0);
        bounty.addContribution(c2, 50.0);

        assertEquals(150.0, bounty.getTotalAmount(), 0.001);
    }

    @Test
    public void testAddContributionMergesExistingContributor() {
        Bounty bounty = new Bounty(UUID.randomUUID());
        UUID c1 = UUID.randomUUID();

        bounty.addContribution(c1, 100.0);
        bounty.addContribution(c1, 50.0);

        assertEquals(150.0, bounty.getContribution(c1), 0.001);
        assertEquals(1, bounty.getContributorCount());
    }

    @Test
    public void testHasContributorBeforeAndAfterAdd() {
        Bounty bounty = new Bounty(UUID.randomUUID());
        UUID c1 = UUID.randomUUID();

        assertFalse(bounty.hasContributor(c1));
        bounty.addContribution(c1, 100.0);
        assertTrue(bounty.hasContributor(c1));
    }

    @Test
    public void testGetContributionReturnsZeroForUnknown() {
        Bounty bounty = new Bounty(UUID.randomUUID());
        assertEquals(0.0, bounty.getContribution(UUID.randomUUID()), 0.001);
    }

    @Test
    public void testIsNotExpiredWhenNoExpirySet() {
        // Default single-arg constructor leaves expiryTime == 0 (never expires)
        Bounty bounty = new Bounty(UUID.randomUUID());
        assertFalse(bounty.isExpired());
    }

    @Test
    public void testIsExpiredWhenExpiryTimePassed() {
        long pastTime = System.currentTimeMillis() - 1_000; // 1 second ago
        Bounty bounty = new Bounty(UUID.randomUUID(), new HashMap<>(), System.currentTimeMillis(), pastTime);
        assertTrue(bounty.isExpired());
    }

    @Test
    public void testIsNotExpiredWhenExpiryTimeInFuture() {
        long futureTime = System.currentTimeMillis() + 3_600_000; // 1 hour from now
        Bounty bounty = new Bounty(UUID.randomUUID(), new HashMap<>(), System.currentTimeMillis(), futureTime);
        assertFalse(bounty.isExpired());
    }

    @Test
    public void testGetContributorsSnapshotIsIndependentCopy() {
        Bounty bounty = new Bounty(UUID.randomUUID());
        UUID c1 = UUID.randomUUID();
        bounty.addContribution(c1, 100.0);

        Map<UUID, Double> snapshot = bounty.getContributorsSnapshot();
        // Mutating the snapshot must not affect the bounty's internal state
        snapshot.put(UUID.randomUUID(), 999.0);

        assertEquals(1, bounty.getContributorCount());
    }
}
