import dev.detekt.gradle.Detekt
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.component.AdhocComponentWithVariants
import org.gradle.api.plugins.JavaBasePlugin
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent
import org.jetbrains.dokka.gradle.tasks.DokkaGeneratePublicationTask
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-library`
    id("org.jetbrains.dokka-javadoc")
    id("dev.detekt")
    id("org.jetbrains.kotlinx.kover")
    id("kodegen.spotless")
    id("kodegen.maven-publish")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val junitPlatformLauncher = libs.findLibrary("junit-platform-launcher").orElseThrow()
val kotestRunner = libs.findLibrary("kotest-runner").orElseThrow()
val kotestAssertions = libs.findLibrary("kotest-assertions").orElseThrow()
val kotestProperty = libs.findLibrary("kotest-property").orElseThrow()
val warningsAsErrors =
    providers
        .gradleProperty("warningsAsErrors")
        .map(String::toBoolean)
        .orElse(false)

extensions.configure<KotlinJvmProjectExtension> {
    explicitApi()
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xjdk-release=17")
        allWarningsAsErrors.set(warningsAsErrors)
    }
}

extensions.configure<JavaPluginExtension> {
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
}

pluginManager.withPlugin("java-test-fixtures") {
    dependencies {
        add("testFixturesApi", kotestRunner)
        add("testFixturesApi", kotestAssertions)
        add("testFixturesApi", kotestProperty)
    }
    val javaComponent = components["java"] as AdhocComponentWithVariants
    javaComponent.withVariantsFromConfiguration(configurations["testFixturesApiElements"]) {
        skip()
    }
    javaComponent.withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) {
        skip()
    }
}

dependencies {
    add("testImplementation", kotestRunner)
    add("testImplementation", kotestAssertions)
    add("testImplementation", kotestProperty)
    if (project.path != ":kodegen-core") {
        add("testImplementation", testFixtures(project(":kodegen-core")))
    }
    add("testRuntimeOnly", junitPlatformLauncher)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        events(TestLogEvent.FAILED, TestLogEvent.SKIPPED)
        exceptionFormat = TestExceptionFormat.FULL
        showCauses = true
        showStackTraces = true
    }
}

val javadocJar =
    tasks.register<Jar>("javadocJar") {
        group = JavaBasePlugin.DOCUMENTATION_GROUP
        description = "Assembles a Javadoc JAR from Dokka Javadoc output."
        archiveClassifier.set("javadoc")
        from(
            tasks
                .named<DokkaGeneratePublicationTask>("dokkaGeneratePublicationJavadoc")
                .flatMap { it.outputDirectory },
        )
    }

publishing {
    publications {
        register<MavenPublication>("maven") {
            from(components["java"])
            artifact(javadocJar)
        }
    }
}

kover {
    reports {
        verify {
            rule {
                minBound(70)
            }
        }
    }
}

detekt {
    parallel.set(true)
    buildUponDefaultConfig.set(true)
    config.setFrom(isolated.rootProject.projectDirectory.file("config/detekt/detekt.yml"))
}

tasks.withType<Detekt>().configureEach {
    reports {
        html.required.set(true)
        sarif.required.set(true)
        checkstyle.required.set(true)
    }
}
