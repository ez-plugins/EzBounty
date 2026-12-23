# Changelog

## Unreleased

- Added the hunter's tracker: `/bounty track <player>` and a button in the bounty info menu point your compass at a player who has a bounty. Off by default (`tracker.enabled`), with a configurable Vault price, duration, update interval and cooldown, and a new `ezbounty.track` permission.
- Fixed errors on Folia and Folia forks caused by direct Bukkit scheduler calls: menus failed to open or go back, and boss bar notifications were never removed.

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
