plugins {
    id("java-library")
}

// Diagnostics only, and deliberately dependency-free: every module gets this on its compile classpath
// through Engine, so anything it depended on would land everywhere too.
dependencies {
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
