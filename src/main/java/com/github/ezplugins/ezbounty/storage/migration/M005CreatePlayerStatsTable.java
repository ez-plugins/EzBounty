package com.github.ezplugins.ezbounty.storage.migration;

import com.github.ezframework.jaloquent.exception.MigrationException;
import com.github.ezframework.jaloquent.migration.Migration;
import com.github.ezframework.jaloquent.migration.Schema;

/**
 * Creates the {@code ezbounty_player_stats} table.
 *
 * <pre>
 * ezbounty_player_stats
 * ─────────────────────────────────────────
 * id                VARCHAR(36)  PRIMARY KEY   ← player UUID
 * bounties_placed   BIGINT       NOT NULL  DEFAULT 0
 * total_spent_bits  BIGINT       NOT NULL  DEFAULT 0
 * </pre>
 *
 * <p>{@code total_spent_bits} stores the {@link Double#doubleToLongBits double-as-long-bits}
 * of the total amount spent to preserve full floating-point precision without a DECIMAL column.</p>
 */
public class M005CreatePlayerStatsTable implements Migration {

    private final String prefix;

    /** @param prefix table name prefix, {@code ezbounty_} by default */
    public M005CreatePlayerStatsTable(String prefix) {
        this.prefix = prefix;
    }

    @Override
    public String getId() {
        return MigrationIds.of("2026_01_01_005_create_player_stats_table", prefix);
    }

    @Override
    public void up(Schema schema) throws MigrationException {
        schema.create(prefix + "player_stats", t -> t
            .ifNotExists()
            .id()
            .bigInteger("bounties_placed")
            .bigInteger("total_spent_bits")
        );
    }

    @Override
    public void down(Schema schema) throws MigrationException {
        schema.dropIfExists(prefix + "player_stats");
    }
}
