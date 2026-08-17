/**
 * To include this in another subproject add this to build.gradle.kts:
 *
 * plugins {
 *     id("spotless")
 * }
 *
 * This adds usefull tasks like "spotlessJavaCheck" and "spotlessJavaApply"
 *
 * The plugin is not included by default to prevent agents from running the formatter.
 */

plugins {
    id("com.diffplug.spotless")
}

spotless {
    java {
        // enable this to sort methods and properties
        //eclipse()
        // .sortMembersEnabled(true).sortMembersDoNotSortFields(false)

        // Our agreed format
        princeOfSpace()
        // Check everything by default.
        // Uncomment and override to format specific classes.
        target("src/**/*.java")
    }
}
