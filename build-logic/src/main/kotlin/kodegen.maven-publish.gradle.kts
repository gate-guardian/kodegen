plugins {
    `maven-publish`
}

publishing {
    publications.withType<MavenPublication>().configureEach {
        pom {
            name.set(project.name)
            description.set(providers.provider { project.description ?: "kodegen module ${project.name}" })
            url.set("https://github.com/gate-guardian/kodegen")
            licenses {
                license {
                    name.set("The Apache License, Version 2.0")
                    url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                    distribution.set("repo")
                }
            }
            developers {
                developer {
                    id.set("gate-guardian")
                    name.set("GateGuardian")
                    url.set("https://gateguardian.dev")
                }
            }
            scm {
                url.set("https://github.com/gate-guardian/kodegen")
                connection.set("scm:git:https://github.com/gate-guardian/kodegen.git")
                developerConnection.set("scm:git:ssh://git@github.com/gate-guardian/kodegen.git")
            }
        }
    }

    repositories {
        val repoUrl =
            providers
                .gradleProperty("mavenRepoUrl")
                .orElse(providers.environmentVariable("MAVEN_REPO_URL"))
                .orNull
                ?.takeIf { it.isNotBlank() }

        if (repoUrl != null) {
            maven {
                name = "privateMaven"
                url = uri(repoUrl)
                val repoUser =
                    providers
                        .gradleProperty("mavenRepoUsername")
                        .orElse(providers.environmentVariable("MAVEN_REPO_USERNAME"))
                        .orNull
                        ?.takeIf { it.isNotBlank() }
                val repoPassword =
                    providers
                        .gradleProperty("mavenRepoPassword")
                        .orElse(providers.environmentVariable("MAVEN_REPO_PASSWORD"))
                        .orNull
                        ?.takeIf { it.isNotBlank() }
                if (repoUser != null && repoPassword != null) {
                    credentials {
                        username = repoUser
                        password = repoPassword
                    }
                }
            }
        }
    }
}
