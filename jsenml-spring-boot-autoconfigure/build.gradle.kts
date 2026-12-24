plugins {
    id("internal.errorprone-convention")
    id("internal.java-library-convention")
    id("internal.kover-convention")
    id("internal.publishing-convention")
}

dependencies {
    api(libs.jsenml.api)

    compileOnly(libs.jsenml.json.gson)
    compileOnly(libs.jsenml.cbor.jackson)
    compileOnly(libs.jsenml.json.jackson)

    compileOnly(platform(libs.spring.boot.dependencies))
    compileOnly(platform(libs.springdoc.openapi.bom))
    compileOnly(libs.spring.boot.autoconfigure)
    compileOnly(libs.spring.boot.gson)
    compileOnly(libs.spring.boot.http.converter)
    compileOnly(libs.spring.boot.jackson)
    compileOnly(libs.spring.boot.webflux)
    compileOnly(libs.springdoc.openapi.starter.common)

    annotationProcessor(platform(libs.spring.boot.dependencies))
    annotationProcessor(libs.spring.boot.autoconfigure.processor)
    annotationProcessor(libs.spring.boot.configuration.processor)

    testImplementation(libs.jsenml.cbor.jackson)
    testImplementation(libs.jsenml.json.gson)
    testImplementation(libs.jsenml.json.jackson)

    testImplementation(platform(libs.spring.boot.dependencies))
    testImplementation(platform(libs.springdoc.openapi.bom))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.spring.boot.starter.webflux.test)
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.boot.gson)
    testImplementation(libs.spring.boot.jackson)
    testImplementation(libs.spring.boot.restclient.test)
    testImplementation(libs.springdoc.openapi.starter.webmvc.api)
    testRuntimeOnly(libs.junit.platform.launcher)

    errorprone(libs.errorprone.core)
    errorprone(libs.nullaway)
}

// see build-logic/src/main/kotlin/internal.publishing-convention.gradle.kts
internalBuild {
    displayName = "JSenML Spring Boot"
    description = "Spring Boot autoconfiguration of SenML (RFC 8428) library for Java"
}

// Spring Boot provides no module descriptors, so this module is an automatic module.
tasks.named<Jar>("jar") {
    manifest {
        attributes["Automatic-Module-Name"] = "io.github.jsenml.spring.boot.autoconfigure"
    }
}
