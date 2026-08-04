plugins {
    id("java")
    id("com.diffplug.spotless") version "8.9.0"
}

repositories {
    mavenCentral()
}

dependencies {
    // Entry points only: this module sequences the others, nothing depends on it,
    // so everything here is implementation.
    implementation(project(":Engine"))
    implementation(project(":Loader"))
    implementation(project(":UIService"))
}

spotless {
    java {
        princeOfSpace()
        target("src/**/*.java")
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
