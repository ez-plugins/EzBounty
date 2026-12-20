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

Messages use [MiniMessage](https://docs.advntr.dev/minimessage/format.html) — Adventure's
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
message — only the ones that make sense for a given event are provided.

| Token | Description |
|-------|-------------|
| `{prefix}` | The value of `prefix` in `messages.yml` (default: `<gold>[EzBounty]</gold>`) |
| `{player}` | The player who performed the action |
| `{target}` | The player the bounty is placed on |
| `{killer}` | The player who claimed the bounty |
| `{amount}` | A formatted currency amount (e.g. `$1,500.00`) |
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

### Bounty withdrawal

| Key | Description |
|-----|-------------|
| `bounty-withdrawn` | Sent to the withdrawing contributor |
| `bounty-withdrawn-broadcast` | Broadcast to all players |
| `bounty-not-contributor` | Player has not contributed to this bounty |
| `bounty-withdraw-fee` | Fee deduction notice |

### Auto-expiry

| Key | Description |
|-----|-------------|
| `bounty-expired-broadcast` | Broadcast when a bounty expires |
| `bounty-expired-refund` | Sent to each contributor when refunded |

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
