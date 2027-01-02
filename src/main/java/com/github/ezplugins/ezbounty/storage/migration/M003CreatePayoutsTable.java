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

    private final String prefix;

    /** @param prefix table name prefix, {@code ezbounty_} by default */
    public M003CreatePayoutsTable(String prefix) {
        this.prefix = prefix;
    }

    @Override
    public String getId() {
        return MigrationIds.of("2026_01_01_003_create_payouts_table", prefix);
    }

    @Override
    public void up(Schema schema) throws MigrationException {
        schema.create(prefix + "payouts", t -> t
            .ifNotExists()
            .id()
            .column("total", ColumnType.DOUBLE.notNull())
        );
    }

    @Override
    public void down(Schema schema) throws MigrationException {
        schema.dropIfExists(prefix + "payouts");
    }
}
