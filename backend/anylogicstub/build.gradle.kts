plugins {
    id("java-library")
}

group = "com.anylogic.engine"
version = "unspecified"

dependencies {
    api("com.fasterxml.jackson.core:jackson-annotations:${libs.versions.jackson.annotations.get()}")
}
