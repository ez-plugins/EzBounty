---
layout: default
title: Permissions
nav_order: 5
---

# Permissions
{: .no_toc }

## Table of contents
{: .no_toc .text-delta }

1. TOC
{:toc}

---

## Reference

| Permission node | Description | Default |
|-----------------|-------------|---------|
| `ezbounty.use` | Open the GUI and view bounty information | `true` |
| `ezbounty.create` | Place new bounties and add to existing ones | `true` |
| `ezbounty.claim` | Claim a bounty reward by killing the target | `true` |
| `ezbounty.withdraw` | Withdraw own contributions from a bounty | `true` |
| `ezbounty.track` | Use the hunter's tracker, when enabled | `true` |
| `ezbounty.history.others` | View other players' payout history | `op` |
| `ezbounty.stats` | View bounty statistics | `true` |
| `ezbounty.exempt` | Prevent bounties from being placed on or claimed for this player | `false` |
| `ezbounty.admin` | General admin access (reload, etc.) | `op` |
| `ezbounty.admin.remove` | Forcefully remove any bounty | `op` |
| `ezbounty.admin.setamount` | Override the total of any bounty | `op` |

---

## Vault permission integration

EzBounty delegates all permission checks to Bukkit's built-in permission system.
If you use a Vault-compatible permissions plugin such as **LuckPerms**:

```bash
# Grant all player permissions to the "member" group
lp group member permission set ezbounty.use true
lp group member permission set ezbounty.create true
lp group member permission set ezbounty.claim true
lp group member permission set ezbounty.withdraw true
lp group member permission set ezbounty.track true
lp group member permission set ezbounty.stats true

# Make a player exempt from being bounty-hunted
lp user Steve permission set ezbounty.exempt true
```
