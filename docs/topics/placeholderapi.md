---
layout: default
title: PlaceholderAPI
nav_order: 8
---

# PlaceholderAPI
{: .no_toc }

When [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) is present,
EzBounty registers the `ezbounty` expansion automatically.

## Table of contents
{: .no_toc .text-delta }

1. TOC
{:toc}

---

## Placeholders

| Placeholder | Returns |
|-------------|---------|
| `%ezbounty_active_count%` | Number of active bounties |
| `%ezbounty_target_bounty_<player>%` | Formatted bounty on `<player>` |
| `%ezbounty_stats_earned_<player>%` | Formatted total `<player>` has earned from claims |
| `%ezbounty_top_<n>_name%` | Name of the Nth top earner (`N/A` if there is none) |
| `%ezbounty_top_<n>_amount%` | Formatted earnings of the Nth top earner |

-------------|---------|
| `%ezbounty_has_bounty%` | `true` if the player has an active bounty on them, otherwise `false` |
| `%ezbounty_bounty_amount%` | Formatted total bounty amount on the player (e.g. `$1,500.00`), or empty string |
| `%ezbounty_bounty_contributors%` | Number of contributors to the player's bounty |
| `%ezbounty_total_earned%` | Total lifetime earnings from bounty claims (formatted) |
| `%ezbounty_total_spent%` | Total lifetime amount spent placing bounties (formatted) |
| `%ezbounty_bounties_placed%` | Total number of bounties this player has placed |
| `%ezbounty_top_1_name%` – `%ezbounty_top_10_name%` | Name of the Nth top earner on the leaderboard |
| `%ezbounty_top_1_amount%` – `%ezbounty_top_10_amount%` | Formatted payout of the Nth top earner |

---

## Usage example

```text
Active bounties: %ezbounty_active_count%
Top hunter: %ezbounty_top_1_name% (%ezbounty_top_1_amount%)
```
