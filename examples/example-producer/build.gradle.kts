import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("application")
}

kotlin {
    jvmToolchain(25)
}

dependencies {
    implementation(platform("io.github.jsenml:jsenml-spring-boot-bom:0.2.0"))

    implementation("io.github.jsenml:jsenml-json-jackson")
    implementation("io.github.jsenml:jsenml-cbor-jackson")
    implementation(kotlin("stdlib"))

    testImplementation(platform("org.junit:junit-bom:6.1.3"))

    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation(kotlin("test"))

    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "com.example.producer.ProducerKt"
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()

    testLogging {
        events(TestLogEvent.FAILED, TestLogEvent.PASSED, TestLogEvent.SKIPPED)
        exceptionFormat = TestExceptionFormat.SHORT
    }
}

tasks.named<Task>("build") {
    dependsOn(tasks.named("installDist"))
}

tasks.register<JavaExec>("runJson") {
    group = ApplicationPlugin.APPLICATION_GROUP
    description = "Sends packs of random measurements in SenML JSON to http://localhost:8080/packs."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = application.mainClass
    args("json", "--count=1")
}

tasks.register<JavaExec>("runCbor") {
    group = ApplicationPlugin.APPLICATION_GROUP
    description = "Sends packs of random measurements in SenML CBOR to http://localhost:8080/packs."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = application.mainClass
    args("cbor", "--count=1")
}
