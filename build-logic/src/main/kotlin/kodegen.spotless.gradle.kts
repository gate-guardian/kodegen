plugins {
    id("com.diffplug.spotless")
}

val editorConfigFile = isolated.rootProject.projectDirectory.file(".editorconfig")

spotless {
    kotlin {
        target("src/**/*.kt")
        targetExclude("**/build/**")
        ktlint().setEditorConfigPath(editorConfigFile)
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint().setEditorConfigPath(editorConfigFile)
    }
}
