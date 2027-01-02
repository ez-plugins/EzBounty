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

## Adding EzBounty to your project

EzBounty is available through [JitPack](https://jitpack.io/#ez-plugins/EzBounty), from version 2.1.0.

### Maven

```xml
<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>

<dependency>
  <groupId>com.github.ez-plugins</groupId>
  <artifactId>EzBounty</artifactId>
  <version>v2.2.0</version>
  <scope>provided</scope>
</dependency>
```

### Gradle (Kotlin DSL)

```kotlin
repositories {
    maven("https://jitpack.io")
}

dependencies {
    compileOnly("com.github.ez-plugins:EzBounty:v2.2.0")
}
```

Declare `depend: [EzBounty]` (or `softdepend`) in your `plugin.yml` so EzBounty loads first.

---

## Getting the API instance

```java
import com.github.ezplugins.ezbounty.api.EzBountyAPI;
import org.bukkit.Bukkit;

EzBountyAPI api = Bukkit.getServicesManager().load(EzBountyAPI.class);
```

---

## Methods

| Method | Returns |
|--------|---------|
| `getBounty(UUID target)` | `Optional<Bounty>` with the active bounty |
| `hasBounty(UUID target)` | `boolean` |
| `getTotalBounty(UUID target)` | Total amount on the player |
| `getAllBounties()` | `Collection<Bounty>` of active bounties |
| `removeBounty(UUID target)` | `CompletableFuture<Boolean>`, `true` if a bounty existed. Contributors are **not** refunded |
| `getTotalEarned(UUID player)` | Total earned from claims |
| `getTotalSpent(UUID player)` | Total spent on bounties |
| `getBountiesPlaced(UUID player)` | Number of bounties placed |

```java
api.getBounty(player.getUniqueId()).ifPresent(bounty -> {
    double total = bounty.getTotalAmount();
    int contributors = bounty.getContributorCount();
});
```

Treat a returned `Bounty` as read-only: changing it moves no money and is not saved until the next auto-save.

EzBounty does not currently fire custom Bukkit events.
