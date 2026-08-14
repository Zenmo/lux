plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinSerialization) apply false
}

// One place to set the artifact coordinates. Modules are released together, so they stay in
// lockstep: engine 1.4 belongs with loader 1.4, and there is no compatibility matrix to track.
subprojects {
    group = "energy.lux"
    version = "1.0.0"
}
