plugins {
    id("java-library")
}

dependencies {
    api(project(":anylogicstub"))
    // api, not implementation: this is what puts the inspector on every module's compile classpath.
    api(project(":InspectorGadget"))
    api("org.apache.commons:commons-lang3:3.12.0")

    api("tools.jackson.core:jackson-databind:${libs.versions.jackson.databind.get()}")
    api("com.fasterxml.jackson.core:jackson-annotations:${libs.versions.jackson.annotations.get()}")

    compileOnly("org.projectlombok:lombok:1.18.42")
    annotationProcessor("org.projectlombok:lombok:1.18.42")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
