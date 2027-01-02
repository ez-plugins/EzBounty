package com.github.ezplugins.ezbounty.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.OptionalDouble;

/** Parses the money amounts that players type. */
public final class Amounts {

    private static final int MAX_LENGTH = 32;

    private Amounts() {
    }

    /**
     * Parses a finite, non-negative amount and rounds it down to {@code decimalPlaces}, so nobody
     * is charged more than they typed. Returns empty for anything else, including {@code NaN} and
     * {@code Infinity}, which would pass every minimum and maximum check.
     */
    public static OptionalDouble parse(String text, int decimalPlaces) {
        if (text == null || text.length() > MAX_LENGTH) {
            return OptionalDouble.empty();
        }
        double value;
        try {
            value = new BigDecimal(text.trim()).doubleValue();
        } catch (NumberFormatException e) {
            return OptionalDouble.empty();
        }
        if (!Double.isFinite(value) || value < 0) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(BigDecimal.valueOf(value)
            .setScale(Math.max(0, decimalPlaces), RoundingMode.DOWN).doubleValue());
    }
}
