# `jsenml-spring` - Agent Instructions

Spring Boot integration of JSenML: `jsenml-spring-boot-autoconfigure`, `jsenml-spring-boot-starter` and runnable
`examples/`.

## Design Rules

- Backends (`jsenml-jackson`, `jsenml-gson`) are optional dependencies (`compileOnly`) of the autoconfiguration, each
  part active only when its backend is on the classpath. Never make an autoconfiguration require a specific backend.
- Examples are a separate Gradle build in `examples/` with its own wrapper, no version catalog and no AssertJ. They are
  not published, are written in Kotlin and may use newer Java APIs.
- No Java records in public API.

## Documentation

- `README.md` stays short: overview, installation and a few minimal use cases.
- Full documentation is in `docs/`, published to the GitHub wiki (`.github/workflows/wiki.yml`). Update the affected
  pages in the same change as the behavior they describe; link pages as `./Page.md`, pages of other repositories as
  `https://github.com/jsenml/<repository>/wiki/<Page>` and files outside `docs/` with absolute GitHub URLs.

## Build

```shell
./gradlew  # default: spotlessApply build (preferred)
```

Upstream versions are in `gradle/libs.versions.toml`; to build against local changes of an upstream repository, see
[Development](docs/Development.md).

Let `spotlessApply` handle all formatting - never format manually.

## Coding Rules

- Always use braces for `if`/`for`/`while`, even for single statements.
- No self-explaining comments - only add comments for non-obvious context.

## Test Conventions

- No `// given`, `// when`, `// then` section comments.
- Cover both positive and negative cases.
