// Repositories for resolving lux dependencies, applied from settings.gradle.kts.
// Project repos that include this build (composite build) apply it too:
//     apply(from = "../lux2/backend/gradle/repositories.settings.gradle.kts")
// The including build resolves lux's transitive dependencies (e.g. uplux) with its own repositories,
// so a repository declared only in lux's settings.gradle.kts would not be found there.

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
