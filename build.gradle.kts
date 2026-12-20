import com.diffplug.spotless.LineEnding
import org.jetbrains.changelog.Changelog
import org.jetbrains.changelog.tasks.PatchChangelogTask
import org.jetbrains.gradle.ext.Gradle
import org.jetbrains.gradle.ext.JUnit
import org.jetbrains.gradle.ext.runConfigurations
import org.jetbrains.gradle.ext.settings

plugins {
    alias(libs.plugins.changelog)
    alias(libs.plugins.idea.ext)
    alias(libs.plugins.kover)
    alias(libs.plugins.spotless)
}

dependencies {
    kover(project(":jsenml-spring-boot-autoconfigure"))
}

// Aggregated coverage of all modules, merged by Kover into `build/reports/kover`.
tasks.named<Task>("check") {
    finalizedBy(tasks.named("koverHtmlReport"), tasks.named("koverXmlReport"))
}

// Usage:
//   ./gradlew -Pversion=<version> patchChangelog
//   ./gradlew -Pversion=<version> getChangelog --no-header --console=plain -q
changelog {
    repositoryUrl = "https://github.com/jsenml/jsenml-spring"
}

// patchChangelog skips the release when [Unreleased] has no notes, so a note is supplied for such a release. Notes
// written in [Unreleased] or given with --release-note are never replaced.
tasks.named<PatchChangelogTask>("patchChangelog") {
    val patchTask = this
    doFirst {
        val model = patchTask.changelog.get()
        val unreleased = model.unreleasedItem
        val hasNotes =
            unreleased != null &&
                model.renderItem(
                    unreleased.withHeader(false).withEmptySections(false),
                    Changelog.OutputType.MARKDOWN,
                )
                    .isNotBlank()
        if (!hasNotes && patchTask.releaseNote == null) {
            patchTask.releaseNote = "### Changed\n\n- No notable changes."
        }
    }
}

// Every entry of CHANGELOG.md, possibly wrapped to more lines, starts with a capital letter and ends with a period, an exclamation mark or a question mark.
val verifyChangelog = tasks.register("verifyChangelog") {
    description = "Verifies the format of entries in CHANGELOG.md."
    group = "verification"

    val changelogFile = layout.projectDirectory.file("CHANGELOG.md")
    inputs.file(changelogFile)

    doLast {
        val lines = changelogFile.asFile.readLines()
        val problems = mutableListOf<String>()

        fun verifyEntry(first: Int, last: Int) {
            val text = lines[first].removePrefix("- ")
            if (!text.first().isUpperCase()) {
                problems += "CHANGELOG.md:${first + 1}: entry must start with a capital letter"
            }
            if (!lines[last].trimEnd().last().let { it == '.' || it == '!' || it == '?' }) {
                problems +=
                    "CHANGELOG.md:${last + 1}: entry must end with a period, an exclamation mark or a question mark"
            }
        }

        var first = -1
        for ((index, line) in lines.withIndex()) {
            val continuation = first >= 0 && line.startsWith("  ") && line.isNotBlank()
            if (first >= 0 && !continuation) {
                verifyEntry(first, index - 1)
                first = -1
            }
            if (line.startsWith("- ")) {
                first = index
            }
        }
        if (first >= 0) {
            verifyEntry(first, lines.lastIndex)
        }

        if (problems.isNotEmpty()) {
            throw GradleException("Invalid CHANGELOG.md:\n" + problems.joinToString("\n"))
        }
    }
}

tasks.named<Task>("check") {
    dependsOn(verifyChangelog)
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

defaultTasks("spotlessApply", "build")
