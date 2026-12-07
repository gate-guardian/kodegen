plugins {
    id("kodegen.spotless")
    alias(libs.plugins.kover)
}

spotless {
    kotlin {
        target("build-logic/src/**/*.kt")
    }
    kotlinGradle {
        target("*.gradle.kts", "build-logic/*.gradle.kts", "build-logic/src/**/*.gradle.kts")
    }
}

dependencies {
    kover(project(":kodegen-core"))
    kover(project(":kodegen-jvm"))
    kover(project(":kodegen-java"))
    kover(project(":kodegen-kotlin"))
    kover(project(":kodegen-c"))
    kover(project(":kodegen-rust"))
    kover(project(":kodegen-zig"))
    kover(project(":kodegen-cpp"))
}
