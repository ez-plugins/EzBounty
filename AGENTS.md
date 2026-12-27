# Agent guidelines for EzBounty

EzBounty is a bounty plugin for Paper, Spigot and Folia servers (Minecraft 1.21.x and 26.x).

## Writing style

This applies to everything in the repository: listings, documentation, `messages.yml`,
`config.yml`, code comments, workflow files, commit messages and release notes.

- Do not use em dashes or en dashes. Use a comma, colon, parentheses or a new sentence.
  Write ranges as "0 to 100".
- Check before committing. This command must print nothing:

  ```bash
  git grep -nE $'\u2013|\u2014|&[mn]dash;'
  ```

## Code

- Java 21. Build and test with `mvn verify` (Maven 3.9 or newer). Checkstyle runs in `validate`.
- Route all scheduler calls through `SchedulerCompat` so the plugin stays Folia-compatible.
- Format money through `CurrencyUtil`, never with your own format string.
- Keep player-facing text in `messages.yml`.
- Existing servers keep their old `config.yml`, so give every new key a default in code.

## Documentation

- Update `docs/topics/` and `CHANGELOG.md` for user-visible changes.
- `listings/markdown.md` and `listings/bbcode.txt` are the store pages. Keep them in step.

## Releasing

1. Set the version in `pom.xml`, the README, both listings and `docs/topics/api.md`.
2. Add a `## x.y.z` section to `CHANGELOG.md`. It becomes the release notes.
3. Merge into `main`, then run the Release workflow. It creates the tag itself.
