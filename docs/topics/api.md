---
layout: default
title: Developer API
nav_order: 9
---

# Developer API
{: .no_toc }

EzBounty exposes a public Java API for other plugins.

## Table of contents
{: .no_toc .text-delta }

1. TOC
{:toc}

---

## Dependency (Maven / Gradle)

Add JitPack to your repositories and declare EzBounty as a compile-time dependency:

### Maven

```xml
<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>

<dependency>
  <groupId>com.github.EzFramework</groupId>
  <artifactId>EzBounty</artifactId>
  <version>2.1.0</version>
  <scope>provided</scope>
</dependency>
```

### Gradle (Kotlin DSL)

```kotlin
repositories {
    maven("https://jitpack.io")
}

dependencies {
    compileOnly("com.github.EzFramework:EzBounty:2.1.0")
}
```

---

## Getting the API instance

```java
import com.github.ezplugins.ezbounty.api.EzBountyAPI;
import org.bukkit.Bukkit;

// Retrieve after your plugin enables (or in onEnable after EzBounty has loaded)
EzBountyAPI api = Bukkit.getServicesManager().load(EzBountyAPI.class);
```

{: .note }
EzBounty registers itself via Bukkit's `ServicesManager` at `ServicePriority.Normal`.
Ensure your `plugin.yml` declares `depend: [EzBounty]` (or `softdepend`) so that EzBounty
has finished loading before your plugin's `onEnable` runs.

---

## BountyManager

```java
import com.github.ezplugins.ezbounty.manager.BountyManager;

BountyManager bm = api.getBountyManager();

// Check if a player has a bounty on them
boolean hasBounty = bm.hasBounty(player.getUniqueId());

// Get total bounty amount
double total = bm.getBountyTotal(player.getUniqueId());

// Get all active bounties (UUID → Bounty)
Map<UUID, Bounty> bounties = bm.getAllBounties();
```

---

## Events

EzBounty fires the following Bukkit events (all cancellable unless noted):

| Event class | Fired when | Cancellable |
|-------------|-----------|-------------|
| `BountyCreateEvent` | A bounty is placed or a contribution is added | ✅ |
| `BountyClaimEvent` | A bounty is collected after a kill | ✅ |
| `BountyExpireEvent` | A bounty expires and contributors are refunded | ✅ |
| `BountyWithdrawEvent` | A contributor withdraws their stake | ✅ |

### Listening to BountyClaimEvent

```java
@EventHandler
public void onClaim(BountyClaimEvent event) {
    Player killer = event.getKiller();
    OfflinePlayer target = event.getTarget();
    double amount = event.getAmount();

    killer.sendMessage("You claimed $" + amount + " on " + target.getName());
}
```
