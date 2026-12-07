plugins {
    id("kodegen.kotlin-library")
}

description = "Structured Zig source emitter and Kotlin DSL for kodegen."

dependencies {
    api(project(":kodegen-core"))
}
