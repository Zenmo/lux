plugins {
    id("java-library")
}

dependencies {
    // api: the export takes an EnergyModel
    api(project(":Engine"))

    // TNO's ESDL classes (ESDL v2605) and the EMF library they are built on. TNO publishes them on its own server, see
    // build-logic/src/main/kotlin/energy.lux.repositories.settings.gradle.kts
    implementation("nl.tno.esdl:esdl:2.26.5")
    implementation("org.eclipse.emf:org.eclipse.emf.common:2.45.0")
    implementation("org.eclipse.emf:org.eclipse.emf.ecore:2.42.0")
    implementation("org.eclipse.emf:org.eclipse.emf.ecore.xmi:2.40.0")
}
