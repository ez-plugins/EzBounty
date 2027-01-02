---
layout: default
title: Storage
nav_order: 6
---

# Storage
{: .no_toc }

EzBounty ships with three storage backends.  
The database backends use **[Jaloquent](https://github.com/EzFramework/Jaloquent)** for connections,
transactions and schema migrations.

## Table of contents
{: .no_toc .text-delta }

1. TOC
{:toc}

---

## YAML (default)

Bounties and history are stored in `plugins/EzBounty/bounties.yml`.  
No external dependencies required. If the file cannot be read, the plugin disables itself and leaves
the file as it is.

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
    ssl-mode: PREFERRED
    allow-public-key-retrieval: false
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
| `table-prefix` | `ezbounty_` | Prefix of every table name (letters, digits and underscores) |
| `ssl-mode` | `PREFERRED` | `DISABLED`, `PREFERRED`, `REQUIRED`, `VERIFY_CA` or `VERIFY_IDENTITY` |
| `allow-public-key-retrieval` | `true` if missing, `false` in new files | Log in without TLS by fetching the server's key |
| `pool.maximum-pool-size` | `10` | Maximum connections in the pool |
| `pool.minimum-idle` | `2` | Minimum idle connections |
| `pool.connection-timeout` | `30000` | Connection acquisition timeout (ms) |
| `pool.idle-timeout` | `600000` | Idle connection eviction time (ms) |
| `pool.max-lifetime` | `1800000` | Maximum connection lifetime (ms) |

### Securing a remote database

`PREFERRED` encrypts when the server offers it, but does not check who answers. If the database is on
another machine, use `VERIFY_IDENTITY`, or `REQUIRED` when the server has no trusted certificate, and
set `allow-public-key-retrieval: false`. The plugin warns at startup otherwise.

### Schema migrations

Jaloquent uses the same migration classes as SQLite, but emits `MYSQL` dialect SQL, with
`table-prefix` in front of each table name. Startup fails if a table of that name already exists with
a different layout. Servers that share a database need different prefixes: each one keeps its
bounties in memory and does not see the others' changes.
