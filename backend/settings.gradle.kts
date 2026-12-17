rootProject.name = "lux"

pluginManagement {
    // energy.lux.repositories, see build-logic/src/main/kotlin/energy.lux.repositories.settings.gradle.kts
    includeBuild("build-logic")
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

// Default lux packages
include(":Loader")
include(":UIService")
include(":Engine")
include(":InspectorGadget")
include(":shared")
include(":DataAssembler")
include(":Esdl")

// Temporary anylogic port modules -> Will be cleaned up and removed after the port is complete.
include(":anylogicstub")
