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

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

//Project file: To be moved from backend
include(":LUX_Demo")

// Default lux packages
include(":Loader")
include(":UIService")
include(":Engine")
include(":shared")

// Temporary anylogic port modules -> Will be cleaned up and removed after the port is complete.
include(":anylogicstub")
include(":parity")
