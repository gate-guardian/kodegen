# Contributing to kodegen

Thanks for contributing to **kodegen**!

## Development Environment

- **JDK**: Build targets Java 17 bytecode (`--release 17`). CI and the repository dev shell run on **JDK 25**.
- **Nix / direnv** (recommended locally):
  - With `direnv` enabled, `direnv exec . <cmd>` (or entering the directory) automatically loads the Nix dev shell defined in `flake.nix`.
  - Without `direnv`, enter the shell with `nix develop` or install JDK 25 locally.
  - To include external compilers (`kotlinc`, `clang`, `clang++`, `rustc`, `zig`) for full cross-language compiler verification tests:

    ```bash
    nix develop .#compilers --command ./gradlew check
    ```

## Code Quality, Formatting & Coverage

All code adheres to strict Spotless (`ktlint_official`, max line length `120` in `.editorconfig`), Detekt strict rules (`config/detekt/detekt.yml`, zero baseline, no blanket `@Suppress`), and compiler `-Werror` when warnings-as-errors is enabled.

Common Gradle tasks:

```bash
# Auto-format Kotlin and Gradle Kotlin DSL files
./gradlew spotlessApply

# Full verification (Spotless check, Detekt, unit tests, compiler verification)
./gradlew check -PwarningsAsErrors=true

# Generate aggregated Kover XML, HTML, and console coverage reports
./gradlew koverXmlReport koverHtmlReport koverLog

# Publish all modules + BOM to ~/.m2/repository for local testing
./gradlew publishToMavenLocal
```

## Commit Messages & Releases

This repository uses [Release Please](https://github.com/googleapis/release-please) and expects [Conventional Commits](https://www.conventionalcommits.org/):

- `feat: ...` (or `feat(scope): ...`) -> minor release bump
- `fix: ...` (or `fix(scope): ...`) -> patch release bump
- `feat!: ...` / `BREAKING CHANGE:` -> major release bump (minor bump while the project is pre-1.0)
- `chore:`, `docs:`, `refactor:`, `test:`, `ci:`, `build:` -> non-release commits (unless breaking)

Release Please manages `gradle.properties` (`version`), `.release-please-manifest.json`, and `CHANGELOG.md` via automated Release PRs. Do not manually edit release tags.

## Publishing & GitHub Secrets

When Release Please creates a GitHub Release (or when triggering the **Release Please** workflow manually via `workflow_dispatch`), CI publishes all modules and `kodegen-bom` to `https://repo.morphismmc.net/releases` using these repository secrets:

| Secret | Description |
| :--- | :--- |
| `MORPHISMMC_MAVEN_USERNAME` | HTTP Basic auth username |
| `MORPHISMMC_MAVEN_PASSWORD` | HTTP Basic auth password / token |
| `RELEASE_PLEASE_TOKEN` | Optional PAT if PRs created by Release Please must trigger CI checks |
