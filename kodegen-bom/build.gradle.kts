plugins {
    id("kodegen.bom")
}

description = "Bill of Materials (BOM) for kodegen modules."

dependencies {
    constraints {
        api(project(":kodegen-core"))
        api(project(":kodegen-jvm"))
        api(project(":kodegen-java"))
        api(project(":kodegen-kotlin"))
        api(project(":kodegen-c"))
        api(project(":kodegen-cpp"))
        api(project(":kodegen-rust"))
        api(project(":kodegen-zig"))
    }
}
