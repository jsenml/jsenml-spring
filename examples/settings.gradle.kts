pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        // jsenml-spring is consumed from the local Maven repository: run `./gradlew publishToMavenLocal` in the
        // parent directory first.
        mavenLocal {
            content { includeGroup("io.github.jsenml") }
        }
        mavenCentral()
    }
}

rootProject.name = "jsenml-spring-examples"

include(":example-webflux")
include(":example-webmvc")
include(":example-kafka")
include(":example-rabbitmq")
include(":example-producer")
