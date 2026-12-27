pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("com.gradleup.nmcp.settings") version "1.6.2"
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

nmcpSettings {
    centralPortal {
        username = System.getenv("PUBLISHING_USERNAME")
        password = System.getenv("PUBLISHING_PASSWORD")
        publishingType = "USER_MANAGED"
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        mavenLocal()
    }
}

rootProject.name = "jsenml-spring"

include(":jsenml-spring-boot-autoconfigure")
include(":jsenml-spring-boot-bom")
include(":jsenml-spring-boot-starter")
