# EzBounty

Professional, feature-complete bounty system for Paper, Spigot, and Folia servers.

![EzBounty](https://raw.githubusercontent.com/ez-plugins/EzBounty/main/listings/images/1-hero.png)

## Features

- **Interactive GUI**: Paginated bounty list, creation, info, and history screens
- **Multi-contributor Support**: Multiple players can contribute to the same bounty
- **Bounty Withdraw**: Contributors can reclaim their stake (optional configurable fee)
- **Auto-expiry**: Bounties expire after a set number of hours, with full contributor refunds
- **Payout History**: Paginated history GUI with timestamps
- **Player Statistics**: Lifetime bounties placed, total spent, total earned
- **Leaderboard**: Top bounty earners GUI
- **Short money amounts**: Optionally show 3000 as `$3k` and 6000000 as `$6m`
- **Hunter's Tracker**: Optional and off by default. Pay to point your compass at a player with a bounty
- **Flexible Storage**: YAML, SQLite, or MySQL via [Jaloquent ORM](https://github.com/EzFramework/Jaloquent)
- **Vault Integration**: Works with any Vault-compatible economy plugin
- **PlaceholderAPI**: `%ezbounty_*%` placeholders for scoreboards
- **Folia-compatible**: Safe on threaded-region servers (Folia)
- **Developer API**: Query and remove bounties from other plugins

## Screenshots

![Active bounties](https://raw.githubusercontent.com/ez-plugins/EzBounty/main/listings/images/2-bounty-list.png)

![Bounty details and contributors](https://raw.githubusercontent.com/ez-plugins/EzBounty/main/listings/images/3-bounty-details.png)

![Create a bounty](https://raw.githubusercontent.com/ez-plugins/EzBounty/main/listings/images/4-create-bounty.png)

![Hunter leaderboard](https://raw.githubusercontent.com/ez-plugins/EzBounty/main/listings/images/5-leaderboard.png)

![Player statistics](https://raw.githubusercontent.com/ez-plugins/EzBounty/main/listings/images/6-statistics.png)

![Payout history](https://raw.githubusercontent.com/ez-plugins/EzBounty/main/listings/images/7-payout-history.png)

![Commands and chat feedback](https://raw.githubusercontent.com/ez-plugins/EzBounty/main/listings/images/8-commands-and-chat.png)

## Requirements

- Java **21** or **25**
- Paper / Spigot / Folia **1.21.x, 26.x**
- [Vault](https://www.spigotmc.org/resources/vault.34315/) 1.7.1+
- Any Vault-compatible economy plugin
- On Folia and its forks, [VaultUnlocked](https://modrinth.com/plugin/vaultunlocked) instead of Vault, and an economy plugin that supports Folia
- [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) *(optional)*

## Installation

1. Place `EzBounty-2.2.0.jar` in your `plugins` folder
2. Ensure Vault and an economy plugin are installed
3. Restart the server
4. Configure `plugins/EzBounty/config.yml` as needed
5. Run `/bounty reload` to apply config changes without a full restart

## Storage

### YAML (default, no database required)

```yaml
storage:
  type: yaml
```

### SQLite (embedded, no server required)

```yaml
storage:
  type: sqlite
```

The database file is created automatically at `plugins/EzBounty/data.db`.

### MySQL

```yaml
storage:
  type: mysql
  mysql:
    host: localhost
    port: 3306
    database: minecraft
    username: root
    password: secret
    pool:
      maximum-pool-size: 10
      minimum-idle: 2
```

Both `sqlite` and `mysql` use Jaloquent ORM with automatic schema migrations.

## Commands

| Command | Description | Permission |
|---------|-------------|------------|
| `/bounty` | Open the bounty list GUI | `ezbounty.use` |
| `/bounty list` | List active bounties in chat | `ezbounty.use` |
| `/bounty create <player> <amount>` | Place a new bounty | `ezbounty.create` |
| `/bounty add <player> <amount>` | Add to an existing bounty | `ezbounty.create` |
| `/bounty info <player>` | View bounty details | `ezbounty.use` |
| `/bounty withdraw <player>` | Withdraw your contribution | `ezbounty.withdraw` |
| `/bounty track <player\|stop>` | Track a bounty target (if enabled) | `ezbounty.track` |
| `/bounty stats [player]` | View player statistics | `ezbounty.stats` |
| `/bounty leaderboard` | View top earners | `ezbounty.use` |
| `/bounty history [player] [page]` | Browse payout history | `ezbounty.use` |
| `/bounty setamount <player> <amount>` | Admin: override total | `ezbounty.admin.setamount` |
| `/bounty remove <player>` | Admin: remove a bounty | `ezbounty.admin.remove` |
| `/bounty reload` | Admin: reload config | `ezbounty.admin` |

Aliases: `/bounties`, `/b`

## Permissions

| Node | Default | Description |
|------|---------|-------------|
| `ezbounty.use` | true | View bounties and open GUI |
| `ezbounty.create` | true | Place and contribute to bounties |
| `ezbounty.claim` | true | Claim bounty rewards on kill |
| `ezbounty.withdraw` | true | Withdraw own contributions |
| `ezbounty.stats` | true | View bounty statistics |
| `ezbounty.track` | true | Use the hunter's tracker (if enabled) |
| `ezbounty.history.others` | op | View other players' payout history |
| `ezbounty.exempt` | false | Prevent bounties being placed on this player |
| `ezbounty.admin` | op | Admin commands and reload |
| `ezbounty.admin.remove` | op | Force-remove bounties |
| `ezbounty.admin.setamount` | op | Override bounty totals |

## PlaceholderAPI

| Placeholder | Description |
|-------------|-------------|
| `%ezbounty_active_count%` | Number of active bounties |
| `%ezbounty_target_bounty_<player>%` | Bounty on a player |
| `%ezbounty_stats_earned_<player>%` | Total a player has earned from claims |
| `%ezbounty_top_1_name%` to `%ezbounty_top_10_name%` | Leaderboard name |
| `%ezbounty_top_1_amount%` to `%ezbounty_top_10_amount%` | Leaderboard amount |

[![Try the other Minecraft plugins in the EzPlugins series](https://i.ibb.co/PzfjNjh0/ezplugins-try-other-plugins.png)](https://modrinth.com/collection/Q98Ov6dA)
