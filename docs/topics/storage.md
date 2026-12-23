---
layout: default
title: Storage
nav_order: 6
---

# Storage
{: .no_toc }

EzBounty ships with three storage backends.  
All database backends use **[Jaloquent](https://github.com/EzFramework/Jaloquent)**
with the **[JavaQueryBuilder](https://github.com/EzFramework/JavaQueryBuilder)** ORM.

## Table of contents
{: .no_toc .text-delta }

1. TOC
{:toc}

---

## YAML (default)

Bounties and history are stored as flat YAML files inside `plugins/EzBounty/`.  
No external dependencies required.

```yaml
storage:
  type: yaml
```

{: .note }
YAML storage is suitable for small servers or development.  
For production environments with many bounties consider SQLite or MySQL.

---

## SQLite

SQLite uses an embedded file-based database placed at `plugins/EzBounty/data.db`.  
No server is required because the JDBC driver is bundled inside the plugin JAR.

```yaml
storage:
  type: sqlite
```

No additional configuration keys are needed.

### Schema migrations

On first startup Jaloquent's `MigrationRunner` creates the following tables:

| Table | Purpose |
|-------|---------|
| `ezbounty_bounties` | Active bounty records (one row per target) |
| `ezbounty_contributors` | Contribution rows (one row per contributor per bounty) |
| `ezbounty_payouts` | Running payout totals per killer |
| `ezbounty_payout_history` | Individual payout history entries |
| `ezbounty_player_stats` | Lifetime stats per player (bounties placed, total spent) |
| `jaloquent_migrations` | Migration run log (managed by Jaloquent) |

Migrations are run automatically and are idempotent, so re-running them is safe.

---

## MySQL / MariaDB

For multi-instance or high-traffic servers.  
Connections are pooled via **HikariCP** through Jaloquent's `DataSourceJdbcStore`.

```yaml
storage:
  type: mysql
  mysql:
    host: localhost
    port: 3306
    database: minecraft
    username: root
    password: password
    table-prefix: ezbounty_
    pool:
      maximum-pool-size: 10
      minimum-idle: 2
      connection-timeout: 30000   # ms: fail fast if pool is exhausted
      idle-timeout: 600000        # ms: retire idle connections after 10 min
      max-lifetime: 1800000       # ms: recycle connections after 30 min
```

| Key | Default | Description |
|-----|---------|-------------|
| `host` | `localhost` | MySQL host |
| `port` | `3306` | MySQL port |
| `database` | `minecraft` | Database name |
| `username` | `root` | Database user |
| `password` | `password` | Database password |
| `pool.maximum-pool-size` | `10` | Maximum connections in the pool |
| `pool.minimum-idle` | `2` | Minimum idle connections |
| `pool.connection-timeout` | `30000` | Connection acquisition timeout (ms) |
| `pool.idle-timeout` | `600000` | Idle connection eviction time (ms) |
| `pool.max-lifetime` | `1800000` | Maximum connection lifetime (ms) |

### Schema migrations

Jaloquent uses the same migration classes as SQLite, but emits `MYSQL` dialect SQL.  
The `table-prefix` config key is applied automatically by `JaloquentStorageProvider`.

---

## Jaloquent overview

EzBounty uses Jaloquent's **active-record** pattern:

```java
// Find a bounty by target UUID
Optional<BountyModel> bounty = bountyRepo.findById(targetUuid.toString());

// Create or update
BountyModel model = bounty.orElse(new BountyModel(targetUuid.toString()));
model.set("expiry_time", expiryEpoch);
model.save(bountyRepo);

// Query contributors
List<ContributorModel> contribs = contributorRepo.findAll(
    new QueryBuilder().whereEquals("target_uuid", targetUuid.toString()).build()
);

// Delete
contribs.forEach(c -> c.delete(contributorRepo));
```

Migrations are declared as classes that implement `Migration`:

```java
public class M001CreateBountiesTable implements Migration {
    @Override public String getId() { return "2026_01_01_001_create_bounties_table"; }
    @Override public void up(Schema schema, SqlDialect dialect) {
        schema.create("ezbounty_bounties", table -> table
            .ifNotExists()
            .id()
            .bigInteger("created_time")
            .bigInteger("expiry_time")
        );
    }
    @Override public void down(Schema schema, SqlDialect dialect) {
        schema.dropIfExists("ezbounty_bounties");
    }
}
```

The `MigrationRunner` tracks which migrations have run in the `jaloquent_migrations` table and only runs new ones.
