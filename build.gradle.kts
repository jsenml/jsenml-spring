import com.diffplug.spotless.LineEnding
import org.jetbrains.gradle.ext.Gradle
import org.jetbrains.gradle.ext.JUnit
import org.jetbrains.gradle.ext.runConfigurations
import org.jetbrains.gradle.ext.settings

plugins {
    alias(libs.plugins.idea.ext)
    alias(libs.plugins.kover)
    alias(libs.plugins.spotless)
}

dependencies {
    kover(project(":jsenml-spring-boot-autoconfigure"))
}

idea {
    project {
        settings {
            runConfigurations {
                create<Gradle>("Clean [jsenml-spring]") {
                    taskNames = listOf("clean")
                    projectPath = rootProject.rootDir.absolutePath
                }
                create<Gradle>("Build [jsenml-spring]") {
                    taskNames = listOf("spotlessApply build")
                    projectPath = rootProject.rootDir.absolutePath
                }
                create<Gradle>("Format Code [jsenml-spring]") {
                    taskNames = listOf("spotlessApply")
                    projectPath = rootProject.rootDir.absolutePath
                }
                create<JUnit>("JUnit [jsenml-spring-boot-autoconfigure]") {
                    moduleName = "jsenml-spring.jsenml-spring-boot-autoconfigure.test"
                    workingDirectory = rootProject.rootDir.absolutePath
                    packageName = "io.github.jsenml.spring.boot.autoconfigure"
                }
            }
        }
    }
}

spotless {
    val licenseHeader = "${rootProject.rootDir}/gradle/license-header.txt"

    java {
        target("**/src/**/*.java")
        licenseHeaderFile(licenseHeader)

        googleJavaFormat()
        forbidWildcardImports()
        endWithNewline()
        lineEndings = LineEnding.UNIX
    }
    format("javaMisc") {
        target("**/src/**/package-info.java", "**/src/**/module-info.java")

        // License headers in these files are not formatted with standard java group, so we need to use custom settings.
        // The regex is designed to find out where the code starts in these files, so the license header can be placed
        // before it.
        //
        // The code starts with either:
        //
        // - any annotation (ex. @NullMarked before package declaration),
        // - package, module or import declaration,
        // - "/**" in case of a pre-package (or pre-module) JavaDoc.
        val delimiter = "^(@|package|import|module|/\\*\\*)"

        licenseHeaderFile(licenseHeader, delimiter)
    }
    kotlin {
        target("**/src/**/*.kt")
        targetExclude("build-logic/**", "examples/**")

        ktfmt().metaStyle()
        licenseHeaderFile(licenseHeader)
        endWithNewline()
        lineEndings = LineEnding.UNIX
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**")

        ktlint().editorConfigOverride(mapOf("max_line_length" to "120"))
        endWithNewline()
        lineEndings = LineEnding.UNIX
    }
    format("yaml") {
        target("**/*.yml", "**/*.yaml")

        trimTrailingWhitespace()
        leadingTabsToSpaces(2)
        endWithNewline()
        lineEndings = LineEnding.UNIX
    }
    format("misc") {
        target("**/.gitattributes", "**/.gitignore")

        trimTrailingWhitespace()
        leadingTabsToSpaces(4)
        endWithNewline()
        lineEndings = LineEnding.UNIX
    }
}

// Aggregated coverage of all modules, merged by Kover into `build/reports/kover`.
tasks.named<Task>("check") {
    finalizedBy(tasks.named("koverHtmlReport"), tasks.named("koverXmlReport"))
}

defaultTasks("spotlessApply", "build")
