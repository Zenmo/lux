plugins {
    id("java")
}

group = "energy.lux.engine"
version = "unspecified"

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":anylogicstub"))
    implementation(files("libs/vallum-main-863-c779e37-all.jar"))

    implementation("org.apache.commons:commons-lang3:3.12.0")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.1")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
