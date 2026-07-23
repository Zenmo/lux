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
