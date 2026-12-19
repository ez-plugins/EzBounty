# Changelog

## 2.0.0

- GUI-driven bounty management (list, create, info, payout history, leaderboard).
- Multi-contributor bounties with withdraw (optional fee) and auto-expiry refunds.
- Player statistics and PlaceholderAPI placeholders.
- YAML, SQLite and MySQL storage via Jaloquent.
- Folia support via `SchedulerCompat`; developer API and events.

## Unreleased

- Anti-abuse guard (same-IP, contributor, repeat-kill and hourly claim limit) under `anti-abuse` in config.
- Added CI, release (tag `v*`), CodeQL and Dependabot workflows.
- Package/groupId renamed to `com.github.ezplugins.ezbounty`.
- Added `paper-26.4` Maven profile and Paper 26.4.1 smoke tests.
