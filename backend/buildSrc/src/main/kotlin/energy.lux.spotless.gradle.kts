/**
 * To include this in another subproject add this to build.gradle.kts:
 *
 * plugins {
 *     id("energy.lux.spotless")
 * }
 *
 * This adds useful tasks like "spotlessJavaCheck" and "spotlessJavaApply"
 */

plugins {
    id("com.diffplug.spotless")
}

val spotlessPath = providers.gradleProperty("spotlessPath")

spotless {
    java {
        // enable this to sort methods and properties
        //eclipse()
        // .sortMembersEnabled(true).sortMembersDoNotSortFields(false)

        // The agreed format for Java code
        princeOfSpace()

        // Format a specific file or directory with:
        //   ./gradlew spotlessApply -PspotlessPath=/absolute/path/to/file-or-dir
        // Only the module that owns the path formats it; others no-op.
        if (spotlessPath.isPresent) {
            val path = file(spotlessPath.get())
            if (path.absolutePath.startsWith(project.projectDir.absolutePath)) {
                if (path.isDirectory) {
                    target(project.fileTree(path) { include("**/*.java") })
                } else {
                    target(path)
                }
            } else {
                target()
            }
        } else {
            // Check everything by default.
            target("src/**/*.java")
        }
    }
}
