package com.github.ezplugins.ezbounty.storage.migration;

import com.github.ezframework.jaloquent.exception.MigrationException;
import com.github.ezframework.jaloquent.migration.Migration;
import com.github.ezframework.jaloquent.migration.Schema;
import com.github.ezframework.javaquerybuilder.query.builder.ColumnType;

/**
 * Creates the {@code ezbounty_payout_history} table.
 *
 * <pre>
 * ezbounty_payout_history
 * ─────────────────────────────────────────
 * id           VARCHAR(36)  PRIMARY KEY   ← surrogate UUID
 * player_uuid  VARCHAR(36)  NOT NULL
 * target_uuid  VARCHAR(36)  NOT NULL
 * amount       DOUBLE       NOT NULL
 * time         BIGINT       NOT NULL
 * </pre>
 */
public class M004CreatePayoutHistoryTable implements Migration {

    @Override
    public String getId() {
        return "2026_01_01_004_create_payout_history_table";
    }

    @Override
    public void up(Schema schema) throws MigrationException {
        schema.create("ezbounty_payout_history", t -> t
            .ifNotExists()
            .id()
            .string("player_uuid", 36)
            .string("target_uuid", 36)
            .column("amount", ColumnType.DOUBLE.notNull())
            .bigInteger("time")
        );
    }

    @Override
    public void down(Schema schema) throws MigrationException {
        schema.dropIfExists("ezbounty_payout_history");
    }
}
