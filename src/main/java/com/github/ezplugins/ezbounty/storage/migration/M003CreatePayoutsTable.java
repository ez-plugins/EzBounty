package com.github.ezplugins.ezbounty.storage.migration;

import com.github.ezframework.jaloquent.exception.MigrationException;
import com.github.ezframework.jaloquent.migration.Migration;
import com.github.ezframework.jaloquent.migration.Schema;
import com.github.ezframework.javaquerybuilder.query.builder.ColumnType;

/**
 * Creates the {@code ezbounty_payouts} table.
 *
 * <pre>
 * ezbounty_payouts
 * ─────────────────────────────────────────
 * id     VARCHAR(36)  PRIMARY KEY   ← killer player UUID
 * total  DOUBLE       NOT NULL
 * </pre>
 */
public class M003CreatePayoutsTable implements Migration {

    @Override
    public String getId() {
        return "2026_01_01_003_create_payouts_table";
    }

    @Override
    public void up(Schema schema) throws MigrationException {
        schema.create("ezbounty_payouts", t -> t
            .ifNotExists()
            .id()
            .column("total", ColumnType.DOUBLE.notNull())
        );
    }

    @Override
    public void down(Schema schema) throws MigrationException {
        schema.dropIfExists("ezbounty_payouts");
    }
}
