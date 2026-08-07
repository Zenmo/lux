rootProject.name = "lux-demo"

include(":Engine", ":Loader", ":UIService", ":anylogicstub")

project(":Engine").projectDir = file("../../backend/Engine")
project(":Loader").projectDir = file("../../backend/Loader")
project(":UIService").projectDir = file("../../backend/UIService")
project(":anylogicstub").projectDir = file("../../backend/anylogicstub")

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
