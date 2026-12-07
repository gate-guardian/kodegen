plugins {
    id("kodegen.kotlin-library")
}

description = "Dialect-neutral JVM type AST and two-pass import resolver for kodegen."

dependencies {
    api(project(":kodegen-core"))
}
