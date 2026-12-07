plugins {
    id("kodegen.kotlin-library")
}

description = "Structured Kotlin source emitter and Kotlin DSL for kodegen."

dependencies {
    api(project(":kodegen-core"))
    api(project(":kodegen-jvm"))
}
