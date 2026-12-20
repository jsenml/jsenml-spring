# Security Policy

## Supported Versions

Security fixes are released for the latest minor version of the current major version line:

| Version | Supported |
|---------|-----------|
| `1.x`   | yes       |

Pre-release versions (milestones and release candidates) are not supported. When a new major version is released, the
previous one is supported for 6 months, announced in the release notes.

## Reporting a Vulnerability

If you believe you have found a security issue in **`jsenml-spring-boot-autoconfigure`** or
**`jsenml-spring-boot-starter`**, please **do not open a public GitHub Issue**. Report it privately via
[GitHub Security Advisories][advisories] ("Report a vulnerability" on the Security tab).

Please include:

- version of the library and Java runtime, and the Spring Boot version in use,
- sample code or a minimal reproduction, including the request or message that triggers the problem,
- details explaining the vulnerability and its impact.

You can expect an acknowledgement within 7 days. Fixes are prepared privately and released together with a published
advisory that credits the reporter, unless they prefer to stay anonymous.

## Scope

In scope are flaws of the modules in this repository, for example:

- autoconfiguration that makes a pack be read or written differently from its meaning,
- crafted requests or messages that make the autoconfiguration consume unbounded resources.

## Not considered a security issue

- **Parsing of JSON or CBOR.** Issues in Jackson, Gson and Spring belong to those projects.
- Misconfiguration or misuse in applications, e.g. skipping `resolve` for packs received from the network.
- Vulnerabilities in upstream libraries or the Java runtime that are not caused by this project.

[advisories]: https://github.com/jsenml/jsenml-spring/security/advisories/new
