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
