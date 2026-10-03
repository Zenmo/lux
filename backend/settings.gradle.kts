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

        val gitHubPackagesUserName = "erikvv"
        // token with no special privileges, just to read a public package
        val gitHubPackagesToken = listOf(
            "github",
            "pat",
            "11AANKZZI03L0gJOmv0NFP",
            "Zg6LweIfRMLJv7pYkNg1a70F1DHchMLvlftrxpqDp1AB3FULMDL0JvJcZyK",
        ).joinToString("_")

        maven {
            url = uri("https://maven.pkg.github.com/zenmo/lux-data-portal")
            content { includeGroup("com.zenmo") }
            credentials {
                username = gitHubPackagesUserName
                password = gitHubPackagesToken
            }
        }
        maven {
            url = uri("https://maven.pkg.github.com/zenmo/uplux")
            content { includeGroup("energy.lux") }
            credentials {
                username = gitHubPackagesUserName
                password = gitHubPackagesToken
            }
        }
        exclusiveContent {
            forRepository { maven("https://repo.osgeo.org/repository/release/") }
            filter {
                includeGroupAndSubgroups("org.geotools")
                includeGroupAndSubgroups("it.geosolutions")
                includeGroup("javax.media")
            }
        }
    }
}

// Default lux packages
include(":Loader")
include(":UIService")
include(":Engine")
include(":InspectorGadget")
include(":shared")
include(":DataAssembler")

// Temporary anylogic port modules -> Will be cleaned up and removed after the port is complete.
include(":anylogicstub")
