plugins {
    id("java")
    id("com.diffplug.spotless") version "8.9.0"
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

spotless {
    java {
        // enable this to sort methods and properties
        //eclipse()
        // .sortMembersEnabled(true).sortMembersDoNotSortFields(false)

        // Our agreed format
        princeOfSpace()

        target(
            // ** matches any nesting depth, so new subpackages under Engine are covered automatically.
            "src/**/engine/**/*.java",
            //"src/**/Engine/J_EAConversionHob.java",
        )
    }
}

tasks.test {
    useJUnitPlatform()
    // The anchor gate loads both demo datasets and runs a full simulated year. 6 GB is the measured floor:
    // the WOONWIJK parity path OOMs at 4 GB in ParityHarness's document build. The tests themselves skip that
    // document, but the heap stays at the CLI's floor so a test that DOES build it cannot fail on memory.
    // RAM is the merge mutex, not time: at 6 GB per run, at most 2 anchor-gated sessions run concurrently.
    maxHeapSize = "6g"
    // ONE JVM PER TEST CLASS. Originally forced by the process-wide random stream in the AnyLogic-compat stub
    // (com.anylogic.engine.Agent.RNG = new Random(20240101L), never reset): a second model built in the same
    // JVM continued that stream and landed on different totals — measured 2026-07-25 on BUSINESSPARK
    // consumed_MWh: 47786.55129723124 fresh, 47665.876366483215 after an earlier BUSINESSPARK build,
    // 47954.4487810076 after an earlier WOONWIJK build. Since 2026-07-25 that stream is reset at every model
    // load (Agent.resetRandomStream(), called from HeadlessLoader.loadAndBuild; proof:
    // energy.lux.parity.RngResetOrderIndependenceTest builds BP+WW+BP in ONE JVM, all three on their anchors),
    // so this is no longer load-bearing for correctness. It stays for two reasons that still hold: heap
    // isolation between classes, and defence in depth if the reset is ever rolled back
    // (Agent.RESET_RNG_PER_MODEL_LOAD = false). Costs ~1 s per class.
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
    mainClass.set("energy.lux.LUX_Demo_Model.RunBusinessparkElectricity")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runResidentialElectricity") {
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.RunResidentialElectricity")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runWoonwijkScenarios") {
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.RunWoonwijkScenarios")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runCatalogServer") {
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.RunCatalogServer")
    classpath = sourceSets["main"].runtimeClasspath
    standardInput = System.`in`
}
