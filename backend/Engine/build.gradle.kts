plugins {
    id("java-library")
    id("com.diffplug.spotless") version "8.9.0"
}

repositories {
    mavenCentral()
}

dependencies {
    api(project(":anylogicstub"))
    api("org.apache.commons:commons-lang3:3.12.0")

    // Only used inside engine (Jackson annotations); consumers that need Jackson declare it themselves.
    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.1")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

spotless {
    java {
        // enable this to sort methods and properties
        //eclipse()
        // .sortMembersEnabled(true).sortMembersDoNotSortFields(false)

        // Our agreed format
        princeOfSpace()

        target("src/**/*.java")
    }
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
