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
        mavenCentral()
        mavenLocal()
    }
}

rootProject.name = "examples"

include(":example-webflux")
include(":example-webmvc")
include(":example-kafka")
include(":example-rabbitmq")
include(":example-producer")
