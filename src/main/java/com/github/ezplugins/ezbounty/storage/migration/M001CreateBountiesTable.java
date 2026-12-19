package com.github.ezplugins.ezbounty.storage.migration;

import com.github.ezframework.jaloquent.exception.MigrationException;
import com.github.ezframework.jaloquent.migration.Migration;
import com.github.ezframework.jaloquent.migration.Schema;

/**
 * Creates the {@code ezbounty_bounties} table.
 *
 * <pre>
 * ezbounty_bounties
 * ─────────────────────────────────────────
 * id            VARCHAR(36)  PRIMARY KEY    ← target player UUID
 * created_time  BIGINT       NOT NULL
 * expiry_time   BIGINT       NOT NULL  DEFAULT 0
 * </pre>
 */
public class M001CreateBountiesTable implements Migration {

    @Override
    public String getId() {
        return "2026_01_01_001_create_bounties_table";
    }

    @Override
    public void up(Schema schema) throws MigrationException {
        schema.create("ezbounty_bounties", t -> t
            .ifNotExists()
            .id()
            .bigInteger("created_time")
            .bigInteger("expiry_time")
        );
    }

    @Override
    public void down(Schema schema) throws MigrationException {
        schema.dropIfExists("ezbounty_bounties");
    }
}
