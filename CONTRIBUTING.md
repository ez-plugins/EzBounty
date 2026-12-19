# Contributing to EzBounty

Thanks for your interest in contributing! Bug reports, improvements, documentation updates and tests are welcome.

## Getting started

- JDK 21+, Maven 3.6+, Git.

## Build & test

```bash
mvn -U clean test      # run tests (MockBukkit)
mvn clean package      # build the shaded JAR in target/
```

## Workflow

1. Fork the repository and create a branch (`feature/your-feature` or `fix/issue-123`).
2. Make your change and add tests where appropriate.
3. Run `mvn clean test`; Checkstyle runs in the `validate` phase and must pass.
4. Open a pull request describing the change and how to test it.

## Guidelines

- Route all scheduler calls through `SchedulerCompat` so the plugin stays Folia-compatible.
- Keep user-facing text in `messages.yml`, not in code.
- Update `docs/` and `CHANGELOG.md` for user-visible changes.
