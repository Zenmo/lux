rootProject.name = "lux"

pluginManagement {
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
    // To download JDK versions if the developer does not have the right version installed
    id("org.gradle.toolchains.foojay-resolver-convention").version("1.0.0")
}

// Shared with project repos that include this build, see gradle/repositories.settings.gradle.kts
apply(from = "gradle/repositories.settings.gradle.kts")

// Default lux packages
include(":Loader")
include(":UIService")
include(":Engine")
include(":InspectorGadget")
include(":shared")
include(":DataAssembler")

// Temporary anylogic port modules -> Will be cleaned up and removed after the port is complete.
include(":anylogicstub")
