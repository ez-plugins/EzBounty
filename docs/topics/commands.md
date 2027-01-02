---
layout: default
title: Commands
nav_order: 4
---

# Commands
{: .no_toc }

All commands are under the `/bounty` alias tree.  
Aliases: `/bounties`, `/b`

## Table of contents
{: .no_toc .text-delta }

1. TOC
{:toc}

---

## Player commands

| Command | Description | Permission |
|---------|-------------|------------|
| `/bounty` | Open the bounty list GUI | `ezbounty.use` |
| `/bounty list` | List all active bounties in chat | `ezbounty.use` |
| `/bounty create <player> <amount>` | Place a new bounty on a player | `ezbounty.create` |
| `/bounty add <player> <amount>` | Contribute to an existing bounty | `ezbounty.create` |
| `/bounty info <player>` | View bounty details and contributors for a player | `ezbounty.use` |
| `/bounty withdraw <player>` | Withdraw your own contribution from a bounty | `ezbounty.withdraw` |
| `/bounty track <player\|stop>` | Point your compass at a bounty target ([if enabled](configuration.md#hunters-tracker)) | `ezbounty.track` |
| `/bounty stats [player]` | View your own (or another player's) bounty stats | `ezbounty.stats` |
| `/bounty leaderboard` | View the top bounty collectors | `ezbounty.use` |
| `/bounty history [player] [page]` | Browse payout history | `ezbounty.use` |

---

## Admin commands

| Command | Description | Permission |
|---------|-------------|------------|
| `/bounty setamount <player> <amount>` | Override the total bounty amount on a player | `ezbounty.admin.setamount` |
| `/bounty remove <player>` | Forcefully remove a bounty (no refunds) | `ezbounty.admin.remove` |
| `/bounty reload` | Reload `config.yml` and `messages.yml` without restart | `ezbounty.admin` |

---

## Notes

- `<player>` accepts the exact in-game name (case-insensitive).
- `<amount>` accepts plain numbers (`500` or `500.50`). Shorthand such as `5k` is not supported.
- The `/bounty withdraw` command deducts any configured `withdraw-fee-percentage` before refunding.
- `/bounty add` follows the same rules as `create` (self bounty, exempt target, blacklisted world, per-player limit and maximum).
- `/bounty reload` and `/bounty setamount` also work from the console.
- Names are only matched against players who have played on the server.
