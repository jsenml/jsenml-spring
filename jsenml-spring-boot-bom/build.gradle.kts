plugins {
    id("java-platform")
    id("internal.publishing-convention")
}

dependencies {
    constraints {
        api(project(":jsenml-spring-boot-autoconfigure"))
        api(project(":jsenml-spring-boot-starter"))

        api(libs.jsenml.api)

        api(libs.jsenml.cbor)
        api(libs.jsenml.json)

        api(libs.jsenml.json.gson)

        api(libs.jsenml.cbor.jackson)
        api(libs.jsenml.json.jackson)
    }
}

// see build-logic/src/main/kotlin/internal.publishing-convention.gradle.kts
internalBuild {
    displayName = "JSenML Spring Boot BOM"
    description = "Bill of Materials of JSenML modules for Spring Boot"
}
