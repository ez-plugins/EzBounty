# Changelog

## 2.2.0

### Highlights

- Short money amounts: show 3000 as `$3k` and 6000000 as `$6m` in menus, messages and placeholders. Off by default (`currency.compact.enabled`).

### Security

- `NaN` and `Infinity` are no longer accepted as amounts.
- A failed economy withdrawal no longer creates a bounty, and a failed deposit keeps the money on the bounty.
- On Folia, a withdrawal, claim or refund running at the same moment could pay the same money twice.
- `/bounty add` and the create menu now apply the same rules as `/bounty create` (self bounty, exempt target, blacklisted world, per-player limit, maximum amount).
- `/bounty add` and `/bounty withdraw` have cooldowns, so they cannot be used to flood chat.
- Commands and placeholders no longer ask Mojang about unknown names, which could stall the server.
- MySQL connections use TLS when the server offers it.

### Fixes

- **SQLite and MySQL storage saved nothing**, so bounties were lost on restart.
- **YAML storage dropped expiry times** on auto-save, so bounties never expired after a restart.
- A storage file or database that cannot be read now stops the plugin instead of being overwritten.
- Removed bounties could reappear after a restart, and `bounties.yml` is now written safely.
- `storage.mysql.table-prefix` is now used.
- Bans issued while the target is offline are refunded, and enabling expiry no longer needs a restart.
- Menus: bounties stayed unclickable after sorting or changing page, and payout history hid entries and paged with the wrong player's total.
- `/bounty reload` and `/bounty setamount` work from the console.
- A player can no longer claim the bounty on themselves.
- `tax-percentage` and `withdraw-fee-percentage` are limited to 0 to 100.
- `/bounty reload` now applies changes to the `currency` settings.
- A `.` thousands separator with a `,` decimal separator now works.
- Amounts below 1 show a leading zero (`$0.50` instead of `$.50`).

### Upgrade notes

- **SQLite and MySQL users:** nothing from earlier versions was stored, so there is nothing to carry over. Before restarting onto this version, have players use `/bounty withdraw`, or note `/bounty list` and refund by hand.
- **YAML users:** bounties saved by earlier versions have lost their expiry time and will not expire. Withdraw or remove them if that matters.
- New settings `bounty.add-cooldown` and `bounty.withdraw-cooldown` default to 30 seconds. Set them to `0` to turn them off.
- `storage.mysql` has new `ssl-mode` and `allow-public-key-retrieval` settings. Existing configs keep logging in as before.
- Typed amounts are rounded down to `currency.decimal-places`.
- The unused `performance.async-save` and `debug` settings were removed.
- To use short amounts, add a `compact` section under `currency` in your existing `config.yml` (see the [configuration docs](https://github.com/ez-plugins/EzBounty/blob/main/docs/topics/configuration.md#short-amounts)) and set `enabled: true`.

## 2.1.1

### Highlights

- More bStats graphs: storage type, hunter's tracker on or off, active anti-abuse protections, bounties placed, bounties claimed and denied claims by reason. All are anonymous totals and settings, and follow the server's bStats opt-out.

### Fixes

- bStats reported to a placeholder plugin ID, so no usage was recorded.

## 2.1.0

### Highlights

- Hunter's tracker: `/bounty track <player>`, or the compass button in the bounty info menu, points your compass at a player who has a bounty. Off by default (`tracker.enabled`), with a configurable Vault price, duration, update interval and cooldown. The target is warned (configurable).

### Fixes

- Folia and Folia forks: menus failed to open or go back, and boss bar notifications were never removed.
- Messages added by an update were blank when `messages.yml` already existed. Missing keys now come from the bundled file.

### Upgrade notes

- To enable the tracker, add a `tracker` section to your existing `config.yml` (see the [configuration docs](https://github.com/ez-plugins/EzBounty/blob/main/docs/topics/configuration.md#hunters-tracker)) and set `enabled: true`.
- The new `ezbounty.track` permission is granted to everyone by default.

## 2.0.0

### Highlights

- GUI-driven bounty management: bounty list, create, info, payout history and leaderboard menus.
- Multi-contributor bounties: players can add to an existing bounty and withdraw their own contribution (optional withdraw fee). Expired bounties are refunded automatically.
- Anti-abuse protection, configurable under `anti-abuse` in `config.yml` (enabled by default):
  - `block-same-ip`: deny claims when killer and victim share an IP.
  - `block-contributor-claim`: contributors cannot claim their own bounty.
  - `repeat-kill-cooldown`: seconds before the same killer can claim on the same victim again (default 3600).
  - `max-claims-per-hour`: claim limit per player per rolling hour (default 5).
- Player statistics (`/bounty stats`) and PlaceholderAPI placeholders.
- Storage: YAML, SQLite and MySQL.
- Full Folia support, and a developer API with events.
- Works on plain Spigot: Adventure is now bundled and relocated, so the plugin no longer needs Paper's built-in copy (previously it failed to enable on Spigot with `NoClassDefFoundError: net/kyori/adventure/text/Component`).
- Supports Minecraft 1.21+ (Paper, Spigot, Purpur, Folia). Optional integrations: Vault, EzEconomy and PlaceholderAPI.

### Upgrade notes

- The new `anti-abuse` section in `config.yml` is enabled by default; tune the limits to your server. Review it if your players legitimately share an IP (e.g. households or networks).
- Admins can bypass bounty placement and claiming per player with `ezbounty.exempt`.

### Fixes

- Leaderboard entries showed the earned amount wrapped in square brackets (`[Total earned: ...]`).
- Player heads showed a stray "Dynamic" tooltip line on Minecraft 26.x clients, and the claimed-bounties icon in the stats GUI showed vanilla sword attribute lines ("+6 Attack Damage"). Both are now hidden.

### Under the hood

- Package renamed to `com.github.ezplugins.ezbounty` (relevant to API users).
- Added CI, CodeQL, Dependabot and smoke tests on Paper, Spigot and Folia (including Paper 26.4.1).
- Updated build and test dependencies: JUnit Jupiter 5.9.3 → 6.1.3, maven-compiler-plugin 3.12.1 → 3.16.0 and maven-surefire-plugin 3.2.5 → 3.7.0 (building now requires Maven 3.9+).
- Updated CI actions: `actions/checkout` 7, `actions/setup-java` 6, `actions/upload-artifact` 7 and `markdownlint-cli2-action` 25.
- PlaceholderAPI is now resolved through JitPack instead of the extendedclip repository.

## 1.1.0

- Added MySQL storage option (`storage.type: mysql` with a `storage.mysql` section).
- Added "Create Bounty" GUI, opened with `/bounty create`.

## 1.0.1

- Fixed issues in GUIs and in the message prefix.
- Added feature and unit tests.
- Split the command class into one class per subcommand.

## 1.0.0

- First public release.
