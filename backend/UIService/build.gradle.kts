plugins {
    id("java-library")
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kotlinSerialization)
}

dependencies {
    // api: the catalog/effects/serializer signatures take EnergyModel and GridConnection.
    api(project(":Engine"))
    api(project(":shared"))
    // implementation: loader types are used internally (ProjectConfig, Loader in
    // SessionRegistry's dataset build), not handed back to callers.
    implementation(project(":Loader"))
    // The ESDL export of a model
    implementation(project(":Esdl"))
    implementation("org.apache.poi:poi-ooxml:5.2.5")

    // api, not implementation: `InputCatalog.forProject` takes a UserScenarioRepository, so the type is part
    // of this module's public signature and every consumer needs it on their compile classpath.
    api("energy.lux:uplux:v6")

    implementation("tools.jackson.core:jackson-databind:${libs.versions.jackson.databind.get()}")

    implementation(libs.kotlinx.coroutines.core)

    implementation(platform(libs.http4k.bom))
    implementation(libs.http4k.core)
    implementation(libs.http4k.server.jetty)
    implementation(libs.http4k.realtime.core)
    implementation(libs.http4k.format.kotlinx.serialization)

    compileOnly("org.projectlombok:lombok:1.18.42")
    annotationProcessor("org.projectlombok:lombok:1.18.42")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // Uplux uses these without exposing them. The login tests sign tokens and make a repository with them.
    testImplementation("com.nimbusds:nimbus-jose-jwt:10.5")
    testImplementation("io.minio:minio:8.5.17")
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
