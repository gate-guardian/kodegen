import org.gradle.api.publish.maven.MavenPublication

plugins {
    `java-platform`
    id("kodegen.spotless")
    id("kodegen.maven-publish")
}

publishing {
    publications {
        register<MavenPublication>("maven") {
            from(components["javaPlatform"])
        }
    }
}
