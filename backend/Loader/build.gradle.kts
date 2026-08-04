plugins {
    id("java-library")
    id("com.diffplug.spotless") version "8.9.0"
}

repositories {
    mavenCentral()
}

dependencies {
    // api: the loader hands back engine types (EnergyModel from loadAndBuild), so consumers
    // need engine on their compile classpath.
    api(project(":Engine"))

    // com.zenmo.zummon.companysurvey, used by the survey path in HeadlessLoader/SurveyProvider.
    implementation(files("libs/vallum-main-863-c779e37-all.jar"))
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
    // RunTest/IngestTest load the full BUSINESSPARK database; they passed on the default heap but
    // only just. Same settings merged used for every test class.
    maxHeapSize = "6g"
    setForkEvery(1)
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
