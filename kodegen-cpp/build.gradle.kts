plugins {
    id("kodegen.kotlin-library")
}

description = "Structured C++ source and header emitter and Kotlin DSL for kodegen."

dependencies {
    api(project(":kodegen-core"))
}
