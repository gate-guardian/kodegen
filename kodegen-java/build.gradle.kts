plugins {
    id("kodegen.kotlin-library")
}

description = "Structured Java source emitter and Kotlin DSL for kodegen."

dependencies {
    api(project(":kodegen-core"))
    api(project(":kodegen-jvm"))
}
