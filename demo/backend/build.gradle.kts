plugins {
    id("java")
    // commented out to prevent the formatter from running accidentally
//    id("com.diffplug.spotless") version "8.9.0"
}

//spotless {
//    java {
//        princeOfSpace()
//        target("src/**/*.java")
//    }
//}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":Engine"))
    implementation(project(":Loader"))
    implementation(project(":UIService"))
}

val repoRoot = projectDir.parentFile.parentFile

tasks.register<JavaExec>("runBusinessparkElectricity") {
    workingDir = repoRoot
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.RunBusinessparkElectricity")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runResidentialElectricity") {
    workingDir = repoRoot
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.RunResidentialElectricity")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runWoonwijkScenarios") {
    workingDir = repoRoot
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.RunWoonwijkScenarios")
    classpath = sourceSets["main"].runtimeClasspath
}

tasks.register<JavaExec>("runCatalogServer") {
    workingDir = repoRoot
    group = "application"
    mainClass.set("energy.lux.LUX_Demo_Model.RunCatalogServer")
    classpath = sourceSets["main"].runtimeClasspath
    standardInput = System.`in`
}
