---
layout: default
title: Configuration
nav_order: 3
---

# Configuration
{: .no_toc }

The main configuration file is generated at `plugins/EzBounty/config.yml` on first run.

## Table of contents
{: .no_toc .text-delta }

1. TOC
{:toc}

---

## Storage

```yaml
storage:
  type: yaml   # yaml | sqlite | mysql
```

| Key | Values | Description |
|-----|--------|-------------|
| `storage.type` | `yaml`, `sqlite`, `mysql` | Selects the storage backend |

See [Storage](storage.md) for backend-specific configuration.

Typed amounts are rounded down to `currency.decimal-places`.

---

## Bounty

| Key | Default | Description |
|-----|---------|-------------|
| `bounty.min-amount` | `100.0` | Minimum amount that can be placed per bounty |
| `bounty.max-amount` | `1000000.0` | Maximum amount per bounty (`-1` = unlimited) |
| `bounty.max-total-per-player` | `5000000.0` | Max cumulative bounty on one player (`-1` = unlimited) |
| `bounty.allow-self-bounty` | `false` | Allow players to place bounties on themselves |
| `bounty.create-cooldown` | `60` | Seconds between a player's bounty creations (`0` = disabled) |
| `bounty.add-cooldown` | `30` | Seconds between a player's additions with `/bounty add` (`0` = disabled) |
| `bounty.withdraw-cooldown` | `30` | Seconds between a player's withdrawals (`0` = disabled) |
| `bounty.tax-percentage` | `0.0` | Tax (0 to 100) deducted from the reward on collection |
| `bounty.announce-create` | `true` | Broadcast bounty creation server-wide |
| `bounty.announce-collect` | `true` | Broadcast bounty collection server-wide |
| `bounty.refund-on-ban` | `true` | Refund contributors if the target is on the server's ban list, checked on kick and every minute |
| `bounty.min-add-amount` | `50.0` | Minimum contribution when adding to an existing bounty |
| `bounty.expiry-hours` | `0` | Hours until a bounty auto-expires and is refunded (`0` = never) |
| `bounty.blacklisted-worlds` | `[]` | Worlds where bounties cannot be placed or claimed |
| `bounty.withdraw-fee-percentage` | `0.0` | Fee deducted when a contributor withdraws their stake |
| `bounty.per-player-limit` | `0` | Max bounties a player may have money on at once (`0` = unlimited) |

---

## Hunter's tracker

Players pay to point their compass at a player who has a bounty. The feature is off until you enable it.

| Key | Default | Description |
|-----|---------|-------------|
| `tracker.enabled` | `false` | Turns the tracker on |
| `tracker.price` | `500.0` | Vault price per session (`0` = free) |
| `tracker.duration-seconds` | `300` | How long a session lasts |
| `tracker.update-interval-seconds` | `30` | How often the target's position is updated (minimum `1`) |
| `tracker.cooldown-seconds` | `60` | Wait between starting sessions (`0` = off) |
| `tracker.notify-target` | `true` | Warn the target, without naming the hunter |
| `tracker.show-direction` | `true` | Show a compass direction above the hotbar on each update |
| `tracker.give-compass` | `true` | Give the hunter a compass if they carry none |

Players are not charged if the target is offline, hidden from them, in another world, in a
blacklisted world or has `ezbounty.exempt`. If that happens during a session, the compass keeps the
last known position. Sessions are not refunded and do not survive a relog or restart.

Vanilla compasses spin in the Nether and the End, so only `show-direction` helps there.

---

## Notifications

| Key | Default | Description |
|-----|---------|-------------|
| `notification.type` | `CHAT` | Delivery method: `CHAT`, `ACTIONBAR`, `TITLE`, or `BOSSBAR` |
| `notification.title.fade-in` | `10` | Fade-in duration in ticks (TITLE only) |
| `notification.title.stay` | `60` | Display duration in ticks (TITLE only) |
| `notification.title.fade-out` | `10` | Fade-out duration in ticks (TITLE only) |
| `notification.bossbar.duration` | `5` | Seconds the bossbar stays visible (BOSSBAR only) |

---

## GUI

| Key | Default | Description |
|-----|---------|-------------|
| `gui.list.title` | `&6&lActive Bounties` | Title of the bounty list inventory |
| `gui.list.size` | `54` | Inventory size (must be a multiple of 9) |
| `gui.list.items-per-page` | `45` | Bounty slots per page |
| `gui.create.title` | `&6&lCreate Bounty` | Title of the creation inventory |
| `gui.info.title` | `&6&lBounty Info` | Title of the info inventory |
| `gui.history.title` | `&6&lPayout History` | Title of the history inventory |
| `gui.history.items-per-page` | `45` | History entries per page |
| `gui.history.date-format` | `yyyy-MM-dd HH:mm` | Java `SimpleDateFormat` pattern for history timestamps |

---

## Currency

| Key | Default | Description |
|-----|---------|-------------|
| `currency.symbol` | `$` | Symbol prepended or appended to amounts |
| `currency.symbol-position` | `before` | `before` or `after` the number |
| `currency.decimal-places` | `2` | Digits after the decimal point |
| `currency.thousands-separator` | `,` | Character used as thousands separator |
| `currency.decimal-separator` | `.` | Character used as decimal separator |
| `currency.compact.enabled` | `false` | Show large amounts in short form |
| `currency.compact.threshold` | `1000` | Amounts below this are shown in full |
| `currency.compact.decimal-places` | `1` | Most decimals in short form; trailing zeros are dropped |
| `currency.compact.suffixes` | `["k", "m", "b", "t"]` | Suffixes for thousands, millions, billions and trillions |

### Short amounts

```yaml
currency:
  compact:
    enabled: true
```

| Amount | Shown as |
|--------|----------|
| 500 | `$500.00` |
| 3000 | `$3k` |
| 1250 | `$1.3k` |
| 6000000 | `$6m` |

The setting applies to menus, chat messages and placeholders. It only changes what is displayed:
stored values are exact, and players still type full numbers in commands. Short amounts are rounded,
so raise `decimal-places` if players need more detail.

---

## Performance

| Key | Default | Description |
|-----|---------|-------------|
| `performance.save-interval` | `6000` | Ticks between async auto-saves (20 ticks = 1 s, `6000` = 5 min) |

## Anti-abuse

Prevents farming bounties with friends or alt accounts. A denied claim leaves the bounty on the target
and tells the killer why (`claim-blocked-*` messages).

| Key | Default | Description |
|-----|---------|-------------|
| `anti-abuse.enabled` | `true` | Master switch |
| `anti-abuse.block-same-ip` | `true` | Deny claims when killer and victim share an IP |
| `anti-abuse.block-contributor-claim` | `true` | Deny claims by a contributor to that bounty |
| `anti-abuse.repeat-kill-cooldown` | `3600` | Seconds before the same killer can claim on the same victim again (`0` = off) |
| `anti-abuse.max-claims-per-hour` | `5` | Max claims per killer per rolling hour (`0` = unlimited) |

Claim history is kept in memory and resets on restart.
