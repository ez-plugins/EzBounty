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

---

## Usage example

```text
Active bounties: %ezbounty_active_count%
Top hunter: %ezbounty_top_1_name% (%ezbounty_top_1_amount%)
```
