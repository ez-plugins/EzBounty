package com.github.ezplugins.ezbounty.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AmountsTest {

    @Test
    void rejectsValuesThatWouldPassEveryLimitCheck() {
        for (String text : new String[] {"NaN", "Infinity", "-Infinity", "1e400", "-5", "abc", "", "5k",
                "1".repeat(40)}) {
            assertTrue(Amounts.parse(text, 2).isEmpty(), text);
        }
        assertTrue(Amounts.parse(null, 2).isEmpty());
    }

    @Test
    void roundsDownToTheCurrencyDecimals() {
        assertEquals(100.1, Amounts.parse("100.10", 2).getAsDouble());
        assertEquals(100.99, Amounts.parse("100.999", 2).getAsDouble());
        assertEquals(100.0, Amounts.parse("100.9", 0).getAsDouble());
        assertEquals(0.0, Amounts.parse("1e-999999999", 2).getAsDouble());
        assertEquals(1500.0, Amounts.parse("1.5e3", 2).getAsDouble());
    }
}
