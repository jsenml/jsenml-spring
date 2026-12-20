# JSenML Spring

[![CI](https://github.com/jsenml/jsenml-spring/actions/workflows/ci.yml/badge.svg)](https://github.com/jsenml/jsenml-spring/actions/workflows/ci.yml)

Spring Boot 4 integration of [JSenML](https://github.com/jsenml): SenML support in Boot's mappers, SenML media types in
HTTP bodies and SenML schemas in springdoc-openapi documents. See [`docs/`](docs), published to the
[wiki](https://github.com/jsenml/jsenml-spring/wiki), for Spring MVC, WebFlux and configuration details. Runnable
applications are in [`examples/`](examples).

## `jsenml-spring-boot-autoconfigure`

Autoconfiguration, each part active only when its backend is on the classpath and disabled with `jsenml.enabled=false`:

- SenML support in Boot's Jackson `JsonMapper` and `CBORMapper` and in `Gson`;
- an `application/senml+cbor` HTTP message converter for Spring MVC and `RestClient`, disabled with
  `jsenml.converter.cbor.enabled=false`;
- SenML schemas in `springdoc-openapi` documents.

Every part registers a customizer bean that a bean of the same type replaces. Boot's Jackson 2 support is deprecated
for removal and is not autoconfigured.

## `jsenml-spring-boot-starter`

Autoconfiguration, the Jackson JSON backend (`jsenml-json-jackson`) and `spring-boot-starter-jackson`. Everything
else is optional and picked up at runtime when on the classpath: add `jsenml-cbor-jackson` for CBOR, `jsenml-json-gson`
for Boot's `Gson`.

## Installation

JSenML is published to [GitHub Packages](https://github.com/orgs/jsenml/packages), not to Maven Central. GitHub requires
a personal access token with `read:packages` to download from it, and serves the packages of every repository from its
own URL, so add the repository of the module and of the JSenML modules it builds on:

```kotlin
repositories {
    mavenCentral()
    listOf("jsenml-api", "jsenml-facade", "jsenml-jackson", "jsenml-spring").forEach { repository ->
        maven("https://maven.pkg.github.com/jsenml/$repository") {
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.token").orNull ?: System.getenv("GITHUB_TOKEN")
            }
        }
    }
}

dependencies {
    implementation("io.github.jsenml:jsenml-spring-boot-starter:<version>")
}
```

## Use packs in controllers

```java
@PostMapping(path = "/packs", consumes = SenmlJsonCodec.MEDIA_TYPE)
void add(@RequestBody SenmlPack pack) {
    store.add(pack.resolve());
}
```

## Building

```shell
./gradlew  # spotlessApply build
```

Upstream repositories (`jsenml-api`, `jsenml-facade`, `jsenml-gson`, `jsenml-jackson`) are resolved from the local Maven repository: run `./gradlew publishToMavenLocal` in them first.

Licensed under the [Apache License 2.0](LICENSE).
