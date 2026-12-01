plugins {
    id("java-library")
}

dependencies {
    api(project(":Engine"))

    api("com.zenmo:vallum:no-shadowjar-944-4e04e47")
    implementation("com.zenmo:bag:0.0.2")
    implementation("org.locationtech.jts:jts-core:1.20.0")
    implementation("tools.jackson.core:jackson-databind:${libs.versions.jackson.databind.get()}")
    implementation("org.apache.poi:poi:5.2.5")
    implementation("org.apache.poi:poi-ooxml:5.2.5")

    // Lombok generates the datarecords' builders. It must be on the annotationProcessor path. Compile time only.
    compileOnly("org.projectlombok:lombok:1.18.42")
    annotationProcessor("org.projectlombok:lombok:1.18.42")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // Tests make buildings the way the building service returns them, which takes this map library
    // (the version the building service client brings in).
    testImplementation("org.geotools:gt-main:32.1")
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
