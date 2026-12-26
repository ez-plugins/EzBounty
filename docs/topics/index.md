---
layout: home
title: EzBounty
nav_order: 1
permalink: /
---

# EzBounty
{: .fs-9 }

A professional, feature-complete bounty system for Paper, Spigot, and Folia servers.
{: .fs-6 .fw-300 }

[Get started](installation.md){: .btn .btn-primary .fs-5 .mb-4 .mb-md-0 .mr-2 }
[View on GitHub](https://github.com/ez-plugins/EzBounty){: .btn .fs-5 .mb-4 .mb-md-0 }

---

## Features

- **Bounty system**: players place, add to, and withdraw from bounties on each other
- **Hunter's tracker**: optional paid compass tracking of bounty targets ([settings](configuration.md#hunters-tracker))
- **Multi-contributor**: multiple players can contribute to the same bounty
- **GUI-driven**: all interaction happens through polished inventory GUIs
- **Flexible storage**: YAML, SQLite, or MySQL via [Jaloquent ORM](https://github.com/EzFramework/Jaloquent)
- **Auto-expiry**: bounties expire after a configurable number of hours, with full contributor refunds
- **Bounty withdraw**: contributors can withdraw their stake (with optional fee) at any time
- **Leaderboard**: tracks and displays top bounty earners
- **Player stats**: lifetime stats per player (bounties placed, total spent, total earned)
- **Payout history**: paginated history GUI with timestamps
- **PlaceholderAPI**: `%ezbounty_*%` placeholders for scoreboards and other plugins
- **Vault economy**: integrates with any Vault-compatible economy plugin
- **Folia-compatible**: all schedulers routed through `SchedulerCompat` for thread-region safety
- **Developer API**: query and remove bounties from other plugins
- **bStats metrics**: anonymous usage statistics, including storage type, tracker and anti-abuse settings, and counts of bounties placed, claimed and denied claims

---

## Quick navigation

| Page | Description |
|------|-------------|
| [Installation](installation.md) | Requirements and install steps |
| [Configuration](configuration.md) | Full `config.yml` reference |
| [Commands](commands.md) | All player and admin commands |
| [Permissions](permissions.md) | Permission node reference |
| [Storage](storage.md) | YAML / SQLite / MySQL setup and Jaloquent migration overview |
| [Messages](messages.md) | `messages.yml` keys, MiniMessage format and placeholders |
| [PlaceholderAPI](placeholderapi.md) | Available `%ezbounty_*%` placeholders |
| [Developer API](api.md) | Java API usage and event hooks |
