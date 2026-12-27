package com.github.ezplugins.ezbounty.util;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class CurrencyUtilTest {

    @Test
    public void testFormatSymbolBeforeWithThousands() {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("symbol", "$");
        cfg.set("symbol-position", "before");
        cfg.set("decimal-places", 2);
        cfg.set("thousands-separator", ",");
        cfg.set("decimal-separator", ".");

        CurrencyUtil cu = new CurrencyUtil(cfg);
        String out = cu.format(1234.5);
        assertEquals("$1,234.50", out);
    }

    @Test
    public void testFormatSymbolAfterNoDecimals() {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("symbol", "€");
        cfg.set("symbol-position", "after");
        cfg.set("decimal-places", 0);
        cfg.set("thousands-separator", ",");
        cfg.set("decimal-separator", ".");

        CurrencyUtil cu = new CurrencyUtil(cfg);
        String out = cu.format(1234.0);
        assertEquals("1,234€", out);
    }

    private static CurrencyUtil compact() {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("compact.enabled", true);
        return new CurrencyUtil(cfg);
    }

    @Test
    public void testCompactSuffixes() {
        CurrencyUtil cu = compact();
        assertEquals("$3k", cu.format(3000));
        assertEquals("$6m", cu.format(6_000_000));
        assertEquals("$2b", cu.format(2_000_000_000d));
        assertEquals("$1t", cu.format(1e12));
        assertEquals("$5,000t", cu.format(5e15));
        assertEquals("$-3k", cu.format(-3000));
    }

    @Test
    public void testCompactRounding() {
        CurrencyUtil cu = compact();
        assertEquals("$999.00", cu.format(999));
        assertEquals("$1.3k", cu.format(1250));
        assertEquals("$1m", cu.format(999_999));
    }

    @Test
    public void testCompactCustomSettingsAndSeparators() {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("thousands-separator", ".");
        cfg.set("decimal-separator", ",");
        cfg.set("compact.enabled", true);
        cfg.set("compact.threshold", 10000);
        cfg.set("compact.decimal-places", 2);
        cfg.set("compact.suffixes", java.util.List.of("K"));

        CurrencyUtil cu = new CurrencyUtil(cfg);
        assertEquals("$9.999,00", cu.format(9999));
        assertEquals("$12,35K", cu.format(12_345));
        assertEquals("$6.000K", cu.format(6_000_000));
    }

    @Test
    public void testSmallAmountsAndReload() {
        CurrencyUtil cu = compact();
        cu.reload(new YamlConfiguration());
        assertEquals("$0.50", cu.format(0.5));
        assertEquals("$3,000.00", cu.format(3000));
    }
}
