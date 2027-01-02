package com.github.ezplugins.ezbounty.storage.migration;

/** Migration identifiers, which Jaloquent records in one table shared by every prefix. */
final class MigrationIds {

    private MigrationIds() {
    }

    /** The default prefix keeps the original ids, so existing databases are not migrated twice. */
    static String of(String id, String prefix) {
        return prefix.equals("ezbounty_") ? id : id + "_" + prefix;
    }
}
