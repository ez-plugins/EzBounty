# EzBounty

[![Version](https://img.shields.io/badge/version-2.2.0-blue.svg)](https://github.com/ez-plugins/EzBounty/releases)
[![Java](https://img.shields.io/badge/java-21%2B-orange.svg)](https://adoptium.net/)
[![Minecraft](https://img.shields.io/badge/minecraft-1.21.x%20%7C%2026.x-brightgreen.svg)](https://papermc.io/)
[![License](https://img.shields.io/badge/license-MIT-lightgrey.svg)](LICENSE)

A professional, feature-complete bounty system for **Paper**, **Spigot**, and **Folia** servers running Minecraft 1.21.x and 26.x (tested on 26.4.x).

**[Documentation](https://ez-plugins.github.io/EzBounty/)** · [Releases](https://github.com/ez-plugins/EzBounty/releases) · [Modrinth](https://modrinth.com/plugin/ezplugins-ezbounty) · [Changelog](CHANGELOG.md)

---

## Features

- GUI-driven bounty management: list, create, inspect, and manage bounties entirely through inventory GUIs
- Hunter's tracker (optional, off by default): pay to point your compass at a player with a bounty
- Multi-contributor bounties: multiple players can contribute to the same bounty on a target
- Bounty withdraw: contributors can withdraw their stake at any time (optional fee)
- Auto-expiry: bounties expire after a configurable number of hours, automatically refunding contributors
- Payout history: paginated GUI showing past bounty claims with timestamps
- Player statistics: lifetime stats (bounties placed, total spent, total earned)
- Leaderboard: top bounty earners GUI and PlaceholderAPI support
- Anti-abuse: blocks same-IP, contributor, repeat-kill and over-limit claims (see [configuration](docs/topics/configuration.md#anti-abuse))
- Flexible storage: YAML, SQLite, or MySQL via **[Jaloquent ORM](https://github.com/EzFramework/Jaloquent)**
- Vault economy: works with any Vault-compatible economy plugin
- Money formatting: symbol, separators, decimals and optional short amounts such as `$3k` and `$6m` (see [configuration](docs/topics/configuration.md#currency))
- PlaceholderAPI: `%ezbounty_*%` placeholders for scoreboards and other plugins
- Developer API: query and remove bounties from other plugins
- **Folia-compatible**: all scheduler calls are routed through `SchedulerCompat` for region-thread safety
- bStats metrics, including storage type, tracker and anti-abuse settings, and counts of bounties placed, claimed and denied claims

---

## Requirements

| Requirement | Version |
|-------------|---------|
| Java | 21 or 25 |
| Paper / Spigot / Folia | 1.21.x, 26.x |
| [Vault](https://www.spigotmc.org/resources/vault.34315/) | 1.7.1+ |
| Economy plugin | Any Vault-compatible provider |
| [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) | Optional |

On Folia and its forks, use [VaultUnlocked](https://modrinth.com/plugin/vaultunlocked) instead of Vault, with an economy plugin that supports Folia.

---

## Building

Building requires Maven 3.9 or newer.

```bash
mvn clean package -DskipTests
```

The shaded JAR is output to `target/EzBounty-2.2.0.jar`.

---

## Installation

1. Download the latest `EzBounty-x.y.z.jar` from [Releases](https://github.com/ez-plugins/EzBounty/releases).
2. Place the JAR in your server's `plugins/` folder.
3. Install [Vault](https://www.spigotmc.org/resources/vault.34315/) and an economy plugin (required). On Folia, see the note under [Requirements](#requirements).
4. Start (or restart) the server. EzBounty generates `plugins/EzBounty/config.yml` automatically.
5. Edit the config to your liking, then run `/bounty reload`.

See the [configuration reference](docs/topics/configuration.md) for every setting.

---

## Hunter's tracker

Players pay to point their compass at a player who has a bounty. It is off by default:

```yaml
tracker:
  enabled: true
  price: 500.0                 # 0 = free
  update-interval-seconds: 30
```

Use `/bounty track <player>` or the compass button in the bounty info menu. See
[all tracker settings](docs/topics/configuration.md#hunters-tracker).

---

## Commands

| Command | Description | Permission |
|---------|-------------|------------|
| `/bounty` | Open the bounty list GUI | `ezbounty.use` |
| `/bounty list` | List active bounties in chat | `ezbounty.use` |
| `/bounty create <player> <amount>` | Place a new bounty | `ezbounty.create` |
| `/bounty add <player> <amount>` | Add to an existing bounty | `ezbounty.create` |
| `/bounty info <player>` | View bounty details | `ezbounty.use` |
| `/bounty withdraw <player>` | Withdraw your contribution | `ezbounty.withdraw` |
| `/bounty track <player\|stop>` | Track a bounty target (when enabled) | `ezbounty.track` |
| `/bounty stats [player]` | View player statistics | `ezbounty.stats` |
| `/bounty leaderboard` | View top earners | `ezbounty.use` |
| `/bounty history [player] [page]` | Browse payout history | `ezbounty.use` |
| `/bounty setamount <player> <amount>` | Admin: override bounty total | `ezbounty.admin.setamount` |
| `/bounty remove <player>` | Admin: remove a bounty | `ezbounty.admin.remove` |
| `/bounty reload` | Reload config | `ezbounty.admin` |

Aliases: `/bounties`, `/b`

---

## Permissions

| Node | Default | Description |
|------|---------|-------------|
| `ezbounty.use` | `true` | View bounties and open GUI |
| `ezbounty.create` | `true` | Place and contribute to bounties |
| `ezbounty.claim` | `true` | Claim bounty rewards on kill |
| `ezbounty.withdraw` | `true` | Withdraw own contributions |
| `ezbounty.track` | `true` | Use the hunter's tracker (when enabled) |
| `ezbounty.history.others` | `op` | View other players' payout history |
| `ezbounty.stats` | `true` | View bounty statistics |
| `ezbounty.exempt` | `false` | Prevent bounties being placed on this player |
| `ezbounty.admin` | `op` | Admin commands and reload |
| `ezbounty.admin.remove` | `op` | Force-remove bounties |
| `ezbounty.admin.setamount` | `op` | Override bounty totals |

---

## Storage

### YAML (default)
No external dependencies required:

```yaml
storage:
  type: yaml
```

### SQLite
Embedded file-based database at `plugins/EzBounty/data.db`:

```yaml
storage:
  type: sqlite
```

### MySQL

```yaml
storage:
  type: mysql
  mysql:
    host: localhost
    port: 3306
    database: minecraft
    username: root
    password: password
    pool:
      maximum-pool-size: 10
      minimum-idle: 2
```

Both `sqlite` and `mysql` use **[Jaloquent ORM](https://github.com/EzFramework/Jaloquent)** with automatic schema migrations.

---

## PlaceholderAPI

| Placeholder | Description |
|-------------|---------|
| `%ezbounty_active_count%` | Number of active bounties |
| `%ezbounty_target_bounty_<player>%` | Formatted bounty on `<player>` |
| `%ezbounty_stats_earned_<player>%` | Formatted total `<player>` has earned from claims |
| `%ezbounty_top_<n>_name%` | Name of the Nth top earner (`N/A` if there is none) |
| `%ezbounty_top_<n>_amount%` | Formatted earnings of the Nth top earner |

---

## Developer API

```java
EzBountyAPI api = Bukkit.getServicesManager().load(EzBountyAPI.class);

boolean hasBounty = api.hasBounty(player.getUniqueId());
double total      = api.getTotalBounty(player.getUniqueId());
```

EzBounty is available through [JitPack](https://jitpack.io/#ez-plugins/EzBounty) from version 2.1.0.
See the [API documentation](docs/topics/api.md) for setup and all methods.

---

## CI / Smoke tests

These GitHub Actions workflows run on pull requests and on pushes to `main` and `develop`:

| Workflow | Server | Java matrix |
|----------|--------|-------------|
| `smoke-paper.yml` | Paper 1.21.1 | 21, 25 |
| `smoke-spigot.yml` | Spigot 1.21.11, 26.4.1 (BuildTools, with Vault + EssentialsX) | 21, 25 |
| `ci.yml` | Build + tests (1.21, 26.4) | 21, 25 |
| `smoke-folia.yml` | Folia 1.21.11, 26.3 | 21, 25 |

---

## Contributing

1. Fork the repository.
2. Create a feature branch: `git checkout -b feature/my-feature`
3. Commit your changes.
4. Open a Pull Request against `main`.

All PRs must pass `mvn verify` before merging. See [CONTRIBUTING.md](CONTRIBUTING.md).

---

## License

MIT. See [LICENSE](LICENSE) for details.

Part of the [EzPlugins](https://github.com/ez-plugins) series.
