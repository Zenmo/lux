import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinSerialization) apply false
}

val javaLanguageVersion = JavaLanguageVersion.of(libs.versions.java.get())

subprojects {
    group = "energy.lux"
    // Modules are released together with the same version
    version = "1.0.0"

    pluginManager.withPlugin("java") {
        extensions.configure<JavaPluginExtension> {
            toolchain {
                languageVersion.set(javaLanguageVersion)
            }
        }
        apply(plugin = "energy.lux.spotless")
    }
    // KMP does not apply the Java plugin; pin its JVM target the same way.
    pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
        extensions.configure<KotlinMultiplatformExtension> {
            jvmToolchain {
                languageVersion.set(javaLanguageVersion)
            }
        }
    }
    // Kotlin/JVM modules that also apply java get the Java toolchain above; this covers
    // kotlin-only JVM projects if any appear later.
    pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
        extensions.configure<KotlinJvmExtension> {
            jvmToolchain {
                languageVersion.set(javaLanguageVersion)
            }
        }
    }
}
