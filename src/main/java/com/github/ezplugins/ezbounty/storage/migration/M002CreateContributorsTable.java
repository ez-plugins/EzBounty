package com.github.ezplugins.ezbounty.storage.migration;

import com.github.ezframework.jaloquent.exception.MigrationException;
import com.github.ezframework.jaloquent.migration.Migration;
import com.github.ezframework.jaloquent.migration.Schema;
import com.github.ezframework.javaquerybuilder.query.builder.ColumnType;

/**
 * Creates the {@code ezbounty_contributors} table.
 *
 * <pre>
 * ezbounty_contributors
 * ─────────────────────────────────────────
 * id                VARCHAR(36)  PRIMARY KEY   ← surrogate UUID
 * target_uuid       VARCHAR(36)  NOT NULL
 * contributor_uuid  VARCHAR(36)  NOT NULL
 * amount            DOUBLE       NOT NULL
 * </pre>
 */
public class M002CreateContributorsTable implements Migration {

    private final String prefix;

    /** @param prefix table name prefix, {@code ezbounty_} by default */
    public M002CreateContributorsTable(String prefix) {
        this.prefix = prefix;
    }

    @Override
    public String getId() {
        return MigrationIds.of("2026_01_01_002_create_contributors_table", prefix);
    }

    @Override
    public void up(Schema schema) throws MigrationException {
        schema.create(prefix + "contributors", t -> t
            .ifNotExists()
            .id()
            .string("target_uuid", 36)
            .string("contributor_uuid", 36)
            .column("amount", ColumnType.DOUBLE.notNull())
        );
    }

    @Override
    public void down(Schema schema) throws MigrationException {
        schema.dropIfExists(prefix + "contributors");
    }
}
