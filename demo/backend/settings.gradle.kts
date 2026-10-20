rootProject.name = "lux-demo"

// This creates a composite build
includeBuild("../../backend") {
    dependencySubstitution {
        substitute(module("energy.lux:Engine")).using(project(":Engine"))
        substitute(module("energy.lux:Loader")).using(project(":Loader"))
        substitute(module("energy.lux:UIService")).using(project(":UIService"))
        substitute(module("energy.lux:anylogicstub")).using(project(":anylogicstub"))
        substitute(module("energy.lux:DataAssembler")).using(project(":DataAssembler"))
    }
}

pluginManagement {
    // energy.lux.repositories, see ../../backend/build-logic/src/main/kotlin/energy.lux.repositories.settings.gradle.kts
    includeBuild("../../backend/build-logic")
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("energy.lux.repositories")
    // To download JDK versions if the developer does not have the right version installed
    id("org.gradle.toolchains.foojay-resolver-convention").version("1.0.0")
}

dependencyResolutionManagement {
    // Import the version catalog of the main LUX project.
    // This way we sync the Java version.
    versionCatalogs {
        create("libs") {
            from(files("../../backend/gradle/libs.versions.toml"))
        }
    }
}
