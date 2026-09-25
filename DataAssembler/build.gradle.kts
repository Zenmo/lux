import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    id("java-library")
}

group = "energy.lux"
version = "1.0.0"

java {
    // Its own build, so not the backend's version catalog. Keep in step with backend/gradle/libs.versions.toml.
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(26))
    }
}

// Deliberately no dependency on the engine or the loader: this module reads files and writes files, and its
// only contract with the model is the column names it writes.
dependencies {
    compileOnly("org.projectlombok:lombok:1.18.42")
    annotationProcessor("org.projectlombok:lombok:1.18.42")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
