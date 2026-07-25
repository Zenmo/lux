plugins {
    id("java")
}

group = "energy.lux.engine"
version = "unspecified"

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":anylogicstub"))
    implementation(files("libs/vallum-main-863-c779e37-all.jar"))

    implementation("org.apache.commons:commons-lang3:3.12.0")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.1")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    // The anchor gate loads both demo datasets and runs a full simulated year. 6 GB is the measured floor:
    // the WOONWIJK parity path OOMs at 4 GB in ParityHarness's document build. The tests themselves skip that
    // document, but the heap stays at the CLI's floor so a test that DOES build it cannot fail on memory.
    // RAM is the merge mutex, not time: at 6 GB per run, at most 2 anchor-gated sessions run concurrently.
    maxHeapSize = "6g"
    // ONE JVM PER TEST CLASS. The AnyLogic-compat stub holds one process-wide random stream
    // (com.anylogic.engine.Agent.RNG = new Random(20240101L), never reset), which the loader's discrete draws
    // consume, so a second model built in the same JVM lands on different totals. Measured 2026-07-25 on
    // BUSINESSPARK consumed_MWh: 47786.55129723124 fresh, 47665.876366483215 after an earlier BUSINESSPARK
    // build, 47954.4487810076 after an earlier WOONWIJK build. Forking per class costs ~1 s each and makes
    // the gate measure the engine instead of the test order.
    setForkEvery(1)
    // The gate must MEASURE, not remember. The demo databases (backend/merged/data) and the survey fixture
    // (spike/fixtures) are NOT declared inputs of this task, so an UP-TO-DATE or FROM-CACHE result could
    // report green for a data set it never read. Measured 2026-07-25: after reverting an injected regression
    // Gradle returned "BUILD SUCCESSFUL in 5s" without running a single test. ~95 s is the intended gate cost.
    outputs.upToDateWhen { false }
    outputs.cacheIf { false }
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

tasks.register<JavaExec>("runBusinessparkElectricity") {
    group = "application"
    mainClass.set("energy.lux.app.RunBusinessparkElectricity")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runResidentialElectricity") {
    group = "application"
    mainClass.set("energy.lux.app.RunResidentialElectricity")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runWoonwijkScenarios") {
    group = "application"
    mainClass.set("energy.lux.app.RunWoonwijkScenarios")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runCatalogServer") {
    group = "application"
    mainClass.set("energy.lux.app.RunCatalogServer")
    classpath = sourceSets["main"].runtimeClasspath
    standardInput = System.`in`
}
