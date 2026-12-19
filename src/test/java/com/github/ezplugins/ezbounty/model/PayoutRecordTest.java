package com.github.ezplugins.ezbounty.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the {@link PayoutRecord} value object.
 */
public class PayoutRecordTest {

    @Test
    public void testPayoutRecordStoresValues() {
        UUID target = UUID.randomUUID();
        double amount = 250.0;
        long time = System.currentTimeMillis();

        PayoutRecord record = new PayoutRecord(target, amount, time);

        assertEquals(target, record.getTargetUuid());
        assertEquals(250.0, record.getAmount(), 0.001);
        assertEquals(time, record.getTime());
    }

    @Test
    public void testTwoRecordsWithDifferentTargetsAreIndependent() {
        UUID t1 = UUID.randomUUID();
        UUID t2 = UUID.randomUUID();
        PayoutRecord r1 = new PayoutRecord(t1, 100.0, 1_000L);
        PayoutRecord r2 = new PayoutRecord(t2, 200.0, 2_000L);

        assertNotEquals(r1.getTargetUuid(), r2.getTargetUuid());
        assertNotEquals(r1.getAmount(), r2.getAmount(), 0.001);
        assertNotEquals(r1.getTime(), r2.getTime());
    }
}
