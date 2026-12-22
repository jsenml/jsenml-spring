# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog][keepachangelog], and this project adheres to [Semantic Versioning][semver].

## [Unreleased]

### Added

- Add `jsenml-spring-boot-autoconfigure` with Spring Boot auto-configuration of Jackson mappers and Gson.
- Add `application/senml+json` and `application/senml+cbor` HTTP message converters and codecs of `SenmlPack` and
  `SenmlRecord` for Spring MVC, `RestClient`, Spring WebFlux and `WebClient`.
- Add SenML schemas to `springdoc-openapi` documents.
- Add registration of auto-configuration in Spring Boot test slices.
- Add `jsenml-spring-boot-starter`.
- Add `jsenml-spring-boot-bom`.

[keepachangelog]: https://keepachangelog.com/en/1.1.0/

[semver]: https://semver.org/spec/v2.0.0.html
