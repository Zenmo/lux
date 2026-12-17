// Settings plugin `energy.lux.repositories`: the repositories lux resolves its dependencies from.
// Applied by lux itself and by every build that includes lux (demo/backend, the project repos), because
// an including build resolves lux's dependencies (e.g. uplux) with its own repositories. Usage:
//     pluginManagement { includeBuild("<path to lux2>/backend/build-logic") }
//     plugins { id("energy.lux.repositories") }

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
        // TNO publishes its ESDL classes on its own server, not on Maven Central
        maven {
            url = uri("https://ci.hesi.energy/artifactory/libs-release-local")
            content { includeGroup("nl.tno.esdl") }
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
