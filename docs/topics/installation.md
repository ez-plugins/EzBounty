---
layout: default
title: Installation
nav_order: 2
---

# Installation
{: .no_toc }

## Table of contents
{: .no_toc .text-delta }

1. TOC
{:toc}

---

## Requirements

| Requirement | Version |
|-------------|---------|
| Java | **21** or **25** |
| Paper / Spigot / Folia | **1.21.x, 26.x (tested on 26.4.x)** |
| [Vault](https://www.spigotmc.org/resources/vault.34315/) | **1.7.1+** (on Folia and its forks use [VaultUnlocked](https://modrinth.com/plugin/vaultunlocked)) |
| Economy plugin | EzEconomy, EssentialsX, or any Vault-compatible provider |
| [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) | Optional — enables `%ezbounty_*%` placeholders |

---

## Steps

### 1 — Download

Grab the latest `EzBounty-x.y.z.jar` from [Releases](https://github.com/ez-plugins/EzBounty/releases).

### 2 — Place in plugins folder

Copy the JAR into your server's `plugins/` directory.

### 3 — Install dependencies

EzBounty needs **Vault** and an economy plugin, and disables itself without them.
**PlaceholderAPI** is optional.

On Folia and Folia forks every plugin must declare Folia support. Use
[VaultUnlocked](https://modrinth.com/plugin/vaultunlocked) instead of Vault, with an economy plugin
that supports Folia.

### 4 — Start the server

Start (or restart) your server. EzBounty will generate:

```text
plugins/
└── EzBounty/
    ├── config.yml
    └── messages.yml
```

### 5 — Edit config

Open `plugins/EzBounty/config.yml` and adjust settings to your liking.
See [Configuration](configuration.md) for a full reference.

### 6 — Reload (optional)

After editing the config you can reload without a full restart:

```text
/bounty reload
```

> This requires the `ezbounty.admin` permission (default: `op`).

---

## Compatibility matrix

| Server software | Supported | Notes |
|-----------------|-----------|-------|
| **Paper 1.21.x** | ✅ | Full support |
| **Spigot 1.21.x** | ✅ | Full support |
| **Paper / Spigot 26.x** | ✅ | Requires Java 25 |
| **Folia 1.21.x, 26.x** | ✅ | Needs version 2.1.0 or newer |
| **Folia forks** | ✅ | Tested with Canvas and Lophine |

{: .note }
The `folia-supported: true` flag is set in `plugin.yml`. All scheduler calls
are routed through `SchedulerCompat` which automatically selects the appropriate
Folia or Bukkit scheduler at runtime.
