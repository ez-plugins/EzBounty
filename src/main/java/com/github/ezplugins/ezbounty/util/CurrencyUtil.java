package com.github.ezplugins.ezbounty.util;

import org.bukkit.configuration.ConfigurationSection;

import java.text.DecimalFormat;

/**
 * Utility class for formatting currency amounts.
 */
public class CurrencyUtil {
    private final String symbol;
    private final boolean symbolBefore;
    private final DecimalFormat format;

    public CurrencyUtil(ConfigurationSection config) {
        this.symbol = config.getString("symbol", "$");
        this.symbolBefore = config.getString("symbol-position", "before").equalsIgnoreCase("before");
        
        int decimalPlaces = config.getInt("decimal-places", 2);
        String thousandsSep = config.getString("thousands-separator", ",");
        String decimalSep = config.getString("decimal-separator", ".");
        
        StringBuilder pattern = new StringBuilder("#");
        if (!thousandsSep.isEmpty()) {
            pattern.append(thousandsSep).append("###");
        } else {
            pattern.append("###");
        }
        
        if (decimalPlaces > 0) {
            pattern.append(decimalSep);
            pattern.append("0".repeat(decimalPlaces));
        }
        
        format = new DecimalFormat(pattern.toString());
    }

    /**
     * Format an amount as currency.
     */
    public String format(double amount) {
        String formatted = format.format(amount);
        return symbolBefore ? symbol + formatted : formatted + symbol;
    }
}
