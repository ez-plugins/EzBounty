package com.github.ezplugins.ezbounty.util;

import org.bukkit.configuration.ConfigurationSection;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/**
 * Utility class for formatting currency amounts.
 */
public class CurrencyUtil {
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private static final List<String> DEFAULT_SUFFIXES = List.of("k", "m", "b", "t");

    private String symbol;
    private int decimalPlaces;
    private boolean symbolBefore;
    private DecimalFormat format;
    private boolean compact;
    private double compactThreshold;
    private int compactDecimalPlaces;
    private List<String> suffixes;
    private DecimalFormat compactFormat;

    public CurrencyUtil(ConfigurationSection config) {
        reload(config);
    }

    /**
     * Re-read the {@code currency} section of the config.
     */
    public void reload(ConfigurationSection config) {
        symbol = config.getString("symbol", "$");
        symbolBefore = config.getString("symbol-position", "before").equalsIgnoreCase("before");

        String thousandsSep = config.getString("thousands-separator", ",");
        String decimalSep = config.getString("decimal-separator", ".");

        decimalPlaces = Math.max(0, config.getInt("decimal-places", 2));
        format = createFormat(thousandsSep, decimalSep);
        format.setMinimumFractionDigits(decimalPlaces);
        format.setMaximumFractionDigits(decimalPlaces);

        compact = config.getBoolean("compact.enabled", false);
        compactThreshold = config.getDouble("compact.threshold", 1000);
        compactDecimalPlaces = Math.max(0, config.getInt("compact.decimal-places", 1));
        suffixes = config.contains("compact.suffixes")
            ? config.getStringList("compact.suffixes") : DEFAULT_SUFFIXES;
        compactFormat = createFormat(thousandsSep, decimalSep);
        compactFormat.setMaximumFractionDigits(compactDecimalPlaces);
    }

    private static DecimalFormat createFormat(String thousandsSep, String decimalSep) {
        // Separators are set as symbols: inside a pattern, "," and "." have fixed meanings.
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
        if (!thousandsSep.isEmpty()) {
            symbols.setGroupingSeparator(thousandsSep.charAt(0));
        }
        if (!decimalSep.isEmpty()) {
            symbols.setDecimalSeparator(decimalSep.charAt(0));
        }
        DecimalFormat result = new DecimalFormat("#,##0", symbols);
        result.setGroupingUsed(!thousandsSep.isEmpty());
        return result;
    }

    /** The configured number of decimals, which typed amounts are rounded to. */
    public int getDecimalPlaces() {
        return decimalPlaces;
    }

    /**
     * Format an amount as currency.
     */
    public String format(double amount) {
        String formatted = compact ? formatCompact(amount) : format.format(amount);
        return symbolBefore ? symbol + formatted : formatted + symbol;
    }

    /** Shortens large amounts, e.g. 3000 to "3k". Smaller amounts keep the full format. */
    private String formatCompact(double amount) {
        if (!Double.isFinite(amount) || Math.abs(amount) < compactThreshold) {
            return format.format(amount);
        }

        BigDecimal value = BigDecimal.valueOf(amount);
        int tier = 0;
        while (tier < suffixes.size() && value.abs().compareTo(THOUSAND) >= 0) {
            value = value.movePointLeft(3);
            tier++;
        }
        if (tier == 0) {
            return format.format(amount);
        }

        BigDecimal rounded = value.setScale(compactDecimalPlaces, RoundingMode.HALF_UP);
        // Rounding can reach the next tier: 999,999 is "1m", not "1,000k".
        if (rounded.abs().compareTo(THOUSAND) >= 0 && tier < suffixes.size()) {
            rounded = rounded.movePointLeft(3);
            tier++;
        }
        return compactFormat.format(rounded) + suffixes.get(tier - 1);
    }
}
