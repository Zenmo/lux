plugins {
    id("java-library")
    id("com.diffplug.spotless") version "8.9.0"
}

repositories {
    mavenCentral()
}

dependencies {
    // api: the catalog/effects/serializer signatures take EnergyModel and GridConnection.
    api(project(":Engine"))
    // implementation: loader types are used internally (ProjectConfig, HeadlessLoader in
    // CatalogServer's dataset build), not handed back to callers.
    implementation(project(":Loader"))

    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.1")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

spotless {
    java {
        princeOfSpace()
        target("src/**/*.java")
    }
}

tasks.test {
    useJUnitPlatform()
    // The catalog/scenario tests build full demo models, same as the anchor gate. Inherited from
    // merged's single test task, which gave every test class this heap and its own JVM.
    maxHeapSize = "6g"
    setForkEvery(1)
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
