import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    id("java")
    id("application")
    // commented out to prevent the formatter from running accidentally
//    id("com.diffplug.spotless") version "8.9.0"
}

application {
    mainClass.set("energy.lux.LUX_Demo_Model.RunCatalogServer")
}

//spotless {
//    java {
//        princeOfSpace()
//        target("src/**/*.java")
//    }
//}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.versions.java.get()))
    }
}

dependencies {
    implementation("energy.lux:Engine:local")
    implementation("energy.lux:Loader:local")
    implementation("energy.lux:DataAssembler:local")
    implementation("energy.lux:UIService:local")

    // ZormCompanyBuilderBusinesspark overrides getSurveys, which returns com.zenmo.zummon.companysurvey.Survey.
    // Declared here rather than exported from :Loader as `api` — this is a fat jar bundling kotlinx-serialization,
    // and putting it on UIService's compile classpath breaks its serialization plugin ("core version is unknown").
    implementation("com.zenmo:vallum:main-940-696bd74:all")

    // ParityHarness builds its diff documents with ObjectMapper/ObjectNode directly.
    implementation("tools.jackson.core:jackson-databind:3.2.2")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    // Every data path in the demo is relative to the repo root; the JavaExec tasks below set the same
    // working directory, so a Gradle test run and a `runX` run resolve them identically.
    workingDir = projectDir.parentFile.parentFile
    // The anchor gate loads both demo datasets and runs a full simulated year. 6 GB is the measured floor:
    // the WOONWIJK parity path OOMs at 4 GB in ParityHarness's document build. The tests themselves skip that
    // document, but the heap stays at the CLI's floor so a test that DOES build it cannot fail on memory.
    maxHeapSize = "6g"
    // ONE JVM PER TEST CLASS: heap isolation between classes, and defence in depth if the per-model-load RNG
    // reset is ever rolled back (Agent.RESET_RNG_PER_MODEL_LOAD = false). Costs ~1 s per class.
    setForkEvery(1)
    // The gate must MEASURE, not remember. The demo databases and the survey fixture are NOT declared inputs of
    // this task, so an UP-TO-DATE or FROM-CACHE result could report green for a data set it never read.
    outputs.upToDateWhen { false }
    outputs.cacheIf { false }
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

val repoRoot = projectDir.parentFile.parentFile

// The deployed backend serves the built frontend from its resources (http4k static file server). Vite writes
// the production bundle to demo/frontend/dist; this task copies it under a generated resources source dir so
// it lands in the jar / distribution classpath as `public/`. It no-ops when there is no dist yet, so a plain
// `gradlew runCatalogServer` during frontend development is unaffected.
val syncFrontendDist = tasks.register<Sync>("syncFrontendDist") {
    group = "build"
    description = "Copy demo/frontend/dist into the backend resources so http4k can serve it."
    // Local val, not a top-level script property: the configuration cache cannot serialize a spec
    // that captures the build script object.
    val dist = repoRoot.resolve("demo/frontend/dist")
    from(dist)
    into(layout.buildDirectory.dir("generated/frontend/public"))
    onlyIf { dist.isDirectory }
}

sourceSets {
    main {
        resources {
            srcDir(layout.buildDirectory.dir("generated/frontend"))
        }
    }
}

tasks.named("processResources") {
    dependsOn(syncFrontendDist)
}

tasks.register<JavaExec>("runBusinessparkElectricity") {
    workingDir = repoRoot
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.businesspark.RunBusinessparkElectricity")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runResidentialElectricity") {
    workingDir = repoRoot
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.woonwijk.RunResidentialElectricity")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runWoonwijkScenarios") {
    workingDir = repoRoot
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.woonwijk.RunWoonwijkScenarios")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runDataAssemblerRegionModel") {
    workingDir = repoRoot
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.region.RunDataAssemblerRegionModel")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runDataAssemblerResidentialModel") {
    workingDir = repoRoot
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.woonwijk.RunDataAssemblerResidentialModel")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runDataAssemblerBusinessparkModel") {
    workingDir = repoRoot
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.businesspark.RunDataAssemblerBusinessparkModel")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runCatalogServer") {
    workingDir = repoRoot
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.RunCatalogServer")
    classpath = sourceSets["main"].runtimeClasspath
    standardInput = System.`in`
}

// demo/secrets.env is gitignored and holds the Vallum credentials. Every JavaExec task in this build
// gets its entries as environment variables, so System.getenv("VALLUM_CLIENT_ID") resolves in a plain
// `gradlew runX` without a shell wrapper. Absent file -> empty map, so a checkout without secrets still builds.
val secretsEnv: Map<String, String> = projectDir.parentFile.resolve("secrets.env").let { file ->
    if (!file.exists()) emptyMap() else file.readLines()
        .map { it.trim().removePrefix("export ").trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
        .associate { line -> line.substringBefore('=').trim() to line.substringAfter('=').trim().removeSurrounding("\"").removeSurrounding("'") }
}

// Applied here rather than per task so any JavaExec added later inherits the credentials automatically.
tasks.withType<JavaExec>().configureEach {
    environment(secretsEnv)
}
