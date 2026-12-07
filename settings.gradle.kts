pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "kodegen"

include(
    ":kodegen-bom",
    ":kodegen-core",
    ":kodegen-jvm",
    ":kodegen-java",
    ":kodegen-kotlin",
    ":kodegen-c",
    ":kodegen-rust",
    ":kodegen-zig",
    ":kodegen-cpp",
)
