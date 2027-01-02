---
layout: default
title: Messages
nav_order: 7
---

# Messages
{: .no_toc }

All player-facing text in EzBounty is configurable in `plugins/EzBounty/messages.yml`.

## Table of contents
{: .no_toc .text-delta }

1. TOC
{:toc}

---

## Format

Messages use [MiniMessage](https://docs.advntr.dev/minimessage/format.html), Adventure's
XML-inspired tag format.

```yaml
bounty-created: "<gold>[EzBounty]</gold> <green>You placed a bounty of <yellow>{amount}</yellow> on <gold>{target}</gold>."
```

Legacy `&` color codes (e.g. `&6`, `&a`) are still accepted and are automatically converted for
backward compatibility.

---

## Available tags (examples)

| Tag | Effect |
|-----|--------|
| `<gold>text</gold>` | Gold text |
| `<green>text</green>` | Green text |
| `<red>text</red>` | Red text |
| `<yellow>text</yellow>` | Yellow text |
| `<gray>text</gray>` | Gray text |
| `<white>text</white>` | White text |
| `<bold>text</bold>` | Bold text |
| `<italic>text</italic>` | Italic text |
| `<#RRGGBB>text</#RRGGBB>` | Hex color |
| `<gradient:gold:yellow>text</gradient>` | Gradient |
| `<rainbow>text</rainbow>` | Rainbow |

Full syntax reference: [https://docs.advntr.dev/minimessage/format.html](https://docs.advntr.dev/minimessage/format.html)

---

## Placeholders

The following `{placeholder}` tokens are replaced at runtime. Not all tokens are available in every
message; only the ones that make sense for a given event are provided.

| Token | Description |
|-------|-------------|
| `{prefix}` | The value of `prefix` in `messages.yml` (default: `<gold>[EzBounty]</gold>`) |
| `{player}` | The player who performed the action |
| `{target}` | The player the bounty is placed on |
| `{killer}` | The player who claimed the bounty |
| `{amount}` | A formatted currency amount (e.g. `$1,500.00`, or `$1.5k` with [short amounts](configuration.md#short-amounts) on) |
| `{total}` | The new total bounty after an addition |
| `{count}` | A numeric count (contributors, history entries, etc.) |
| `{date}` | Formatted timestamp |
| `{min}` | Minimum bounty amount |
| `{max}` | Maximum bounty amount |
| `{time}` | Cooldown seconds remaining |
| `{percent}` | A percentage value |
| `{sort}` | Current sort mode label (GUI) |
| `{rank}` | Leaderboard rank number |

---

## Message keys

### General

| Key | Default |
|-----|---------|
| `prefix` | `<gold>[EzBounty]</gold>` |
| `no-permission` | No permission message |
| `reload-success` | Reload success message |
| `player-not-found` | Unknown player message |
| `player-never-joined` | Player never joined message |
| `insufficient-funds` | Not enough money message |
| `cooldown-active` | Cooldown remaining message |

### Bounty creation

| Key | Description |
|-----|-------------|
| `bounty-created` | Sent to the placer after creating a bounty |
| `bounty-created-broadcast` | Broadcast to all players |
| `bounty-added` | Sent to the contributor after adding to a bounty |
| `bounty-added-broadcast` | Broadcast to all players |
| `bounty-self-not-allowed` | Attempting to bounty yourself |
| `bounty-too-low` | Amount below `bounty.min-amount` |
| `bounty-add-too-low` | Add amount below `bounty.min-add-amount` |
| `bounty-too-high` | Amount above `bounty.max-amount` |
| `bounty-total-too-high` | Total would exceed `bounty.max-total-per-player` |
| `bounty-invalid-amount` | Non-numeric input |
| `bounty-exempt-target` | Target has `ezbounty.exempt` permission |
| `bounty-world-blacklisted` | World is in `bounty.blacklisted-worlds` |
| `bounty-per-player-limit` | Placer has reached `bounty.per-player-limit` |

### Bounty collection & removal

| Key | Description |
|-----|-------------|
| `bounty-claimed` | Sent to the killer |
| `bounty-claimed-broadcast` | Broadcast to all players |
| `bounty-removed` | Confirmation of removal (admin or expiry) |
| `no-active-bounty` | No bounty exists on the target |

### Anti-abuse

| Key | Description |
|-----|-------------|
| `claim-blocked-same-ip` | Killer and victim share an IP |
| `claim-blocked-contributor` | Killer contributed to the bounty |
| `claim-blocked-repeat-kill` | Repeat-kill cooldown is running |
| `claim-blocked-limit` | Hourly claim limit reached |

### Hunter's tracker

| Key | Description |
|-----|-------------|
| `usage-bounty-track` | Command usage |
| `tracker-disabled` | The tracker is turned off |
| `tracker-self` | Attempting to track yourself |
| `tracker-already` | Already tracking that player |
| `tracker-cooldown` | Must wait before tracking again (`{time}`) |
| `tracker-unavailable` | Target cannot be tracked right now |
| `tracker-started` | Session started (`{target}`, `{price}`, `{duration}`, `{interval}`) |
| `tracker-direction` | Action bar text (`{target}`, `{direction}`) |
| `tracker-paused` | Trail lost; last position kept |
| `tracker-stopped` | Hunter stopped tracking |
| `tracker-expired` | Session ran out |
| `tracker-bounty-gone` | The bounty no longer exists |
| `tracker-not-tracking` | Nothing to stop |
| `tracker-inventory-full` | No room for the compass |
| `tracker-target-warning` | Warning sent to the target |
| `gui-info-track` | Button name in the bounty info menu |
| `gui-info-track-price` | Button price line (`{price}`) |

Keys missing from your `messages.yml` use the bundled defaults.

### Bounty withdrawal

| Key | Description |
|-----|-------------|
| `bounty-withdrawn` | Sent to the withdrawing contributor |
| `bounty-withdrawn-broadcast` | Broadcast to all players |
| `bounty-not-contributor` | Player has not contributed to this bounty |
| `bounty-withdraw-fee` | Fee deduction notice |
| `transaction-failed` | The economy plugin rejected a payment |
| `cooldown-active` | A create, add or withdraw cooldown is running (`{time}`) |

### Auto-expiry

| Key | Description |
|-----|-------------|
| `bounty-expired-broadcast` | Broadcast when a bounty expires |
| `bounty-expired-refund` | Sent to each contributor when refunded |
| `bounty-refunded-ban` | Sent to contributors when the target is banned |

### Admin

| Key | Description |
|-----|-------------|
| `bounty-removed-admin` | Admin removed a bounty |
| `bounty-not-exists` | Bounty does not exist (admin context) |
| `bounty-amount-set` | Admin set a bounty amount |

### Stats

| Key | Description |
|-----|-------------|
| `stats-header` | Stats header line |
| `stats-bounties-placed` | Bounties placed count |
| `stats-bounties-claimed` | Bounties claimed count |
| `stats-total-earned` | Total earned from claims |
| `stats-total-spent` | Total spent placing bounties |

---

## Hot-reload

After editing `messages.yml` you can reload without a server restart:

```text
/bounty reload
```

> Requires the `ezbounty.admin` permission (default: `op`).
