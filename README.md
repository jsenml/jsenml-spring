<h1 align="center">JSenML Spring</h1>

<p align="center">
  <a href="https://github.com/jsenml/jsenml-spring/actions/workflows/ci.yml"><img src="https://github.com/jsenml/jsenml-spring/actions/workflows/ci.yml/badge.svg" alt="Build Status"></a>
  <a href="https://central.sonatype.com/artifact/io.github.jsenml/jsenml-spring-boot-starter"><img src="https://img.shields.io/maven-central/v/io.github.jsenml/jsenml-spring-boot-starter" alt="Sonatype"></a>
  <a href="https://github.com/jsenml/jsenml-spring/blob/main/LICENSE"><img src="https://img.shields.io/badge/license-Apache%202.0-green" alt="License"></a>
</p>

Spring Boot integration of SenML ([RFC 8428](https://www.rfc-editor.org/rfc/rfc8428)): SenML support in Boot's
mappers, SenML media types in HTTP bodies and SenML schemas in springdoc-openapi documents.

Full documentation - Spring MVC, WebFlux, configuration, examples and development - lives in [`docs/`](docs) and is
published to the [wiki](https://github.com/jsenml/jsenml-spring/wiki). Runnable applications are in
[`examples/`](examples).

## `jsenml-spring-boot-autoconfigure`

Autoconfiguration, each part active only when its backend is on the classpath and disabled with `jsenml.enabled=false`:

- SenML support in Boot's Jackson `JsonMapper` and `CBORMapper` and in `Gson`;
- `application/senml+json` and `application/senml+cbor` HTTP message converters of `SenmlPack` and `SenmlRecord` for
  Spring MVC and `RestClient`, disabled with `jsenml.converter.json.enabled=false` and
  `jsenml.converter.cbor.enabled=false`;
- SenML schemas in `springdoc-openapi` documents.

Every part registers a customizer bean that a bean of the same type replaces. Boot's Jackson 2 support is deprecated
for removal and is not autoconfigured.

## `jsenml-spring-boot-starter`

Autoconfiguration and the Jackson JSON backend (`jsenml-json-jackson`). It does not bring Spring Boot, so the version
of Boot is the one of your application. Everything else is optional and picked up at runtime when on the classpath: add
`jsenml-cbor-jackson` for CBOR, `jsenml-json-gson` for Boot's `Gson`.

## `jsenml-spring-boot-bom`

Versions of the JSenML modules this release is built with, to add them without versions. It does not manage Spring
Boot.

## Installation

The starter does not bring Spring Boot, so ensure `spring-boot-starter-jackson` yourself, **or any starter that includes
it**, e.g. `spring-boot-starter-webmvc` or `spring-boot-starter-webflux`.

Gradle:

```kotlin
dependencies {
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("io.github.jsenml:jsenml-spring-boot-starter:0.2.0")

    // optional
    implementation("io.github.jsenml:jsenml-cbor-jackson:0.1.0")
}
```

Maven:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-jackson</artifactId>
</dependency>
<dependency>
  <groupId>io.github.jsenml</groupId>
  <artifactId>jsenml-spring-boot-starter</artifactId>
  <version>0.2.0</version>
</dependency>

<!-- optional -->
<dependency>
  <groupId>io.github.jsenml</groupId>
  <artifactId>jsenml-cbor-jackson</artifactId>
  <version>0.1.0</version>
</dependency>
```

To add JSenML modules without versions, import the BOM.

<details>
<summary><b>Expand...</b></summary>

Gradle:

```kotlin
dependencies {
    implementation(platform("io.github.jsenml:jsenml-spring-boot-bom:0.2.0"))
    implementation("io.github.jsenml:jsenml-spring-boot-starter")
    
    // optional
    implementation("io.github.jsenml:jsenml-cbor-jackson")
}
```

Maven:

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>io.github.jsenml</groupId>
      <artifactId>jsenml-spring-boot-bom</artifactId>
      <version>0.2.0</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
<dependencies>
<dependency>
  <groupId>io.github.jsenml</groupId>
  <artifactId>jsenml-spring-boot-starter</artifactId>
</dependency>

<!-- optional -->
<dependency>
  <groupId>io.github.jsenml</groupId>
  <artifactId>jsenml-cbor-jackson</artifactId>
</dependency>
```

</details>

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

See [Development](https://github.com/jsenml/jsenml-spring/blob/main/docs/Development.md) for conventions, CI and
releasing.

Licensed under the [Apache License 2.0](LICENSE).
