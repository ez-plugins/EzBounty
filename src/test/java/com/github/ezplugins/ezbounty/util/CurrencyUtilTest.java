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
}
