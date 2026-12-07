package dev.gateguardian.kodegen.core

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

private data class NamingCase(
    val input: String,
    val camel: String,
    val pascal: String,
    val snake: String,
    val screaming: String,
) {
    override fun toString(): String = input.ifEmpty { "<empty>" }
}

private val namingCases =
    listOf(
        NamingCase("user_profile_id", "userProfileId", "UserProfileId", "user_profile_id", "USER_PROFILE_ID"),
        NamingCase("user-profile-id", "userProfileId", "UserProfileId", "user_profile_id", "USER_PROFILE_ID"),
        NamingCase("HTTPServerURL", "httpServerUrl", "HttpServerUrl", "http_server_url", "HTTP_SERVER_URL"),
        NamingCase("maxRetryCount", "maxRetryCount", "MaxRetryCount", "max_retry_count", "MAX_RETRY_COUNT"),
        NamingCase("", "", "", "", ""),
    )

private val unsafePaths =
    listOf(
        "../a.java",
        "a/../b.java",
        "/abs/a.java",
        "a\\b.java",
        "a//b.java",
        "./a.java",
        "a/./b.java",
        "C:/a.java",
        "a.java/",
        " a.java",
        "a\u0000.java",
    )

class CoreModelTest : FunSpec() {
    init {
        context("SourceFile") {
            test("stores relative path and content") {
                val sf = SourceFile("com/example/Foo.java", "class Foo {}\n")
                sf.relativePath shouldBe "com/example/Foo.java"
                sf.content shouldBe "class Foo {}\n"
            }

            test("rejects blank relative path") {
                shouldThrow<IllegalArgumentException> {
                    SourceFile("   ", "class Foo {}")
                }
            }

            withData(nameFn = { "rejects unsafe or non-normalized relative path: $it" }, unsafePaths) { badPath ->
                shouldThrow<IllegalArgumentException> {
                    SourceFile(badPath, "class Foo {}")
                }
            }
        }

        context("Naming") {
            withData(namingCases) { case ->
                Naming.toCamelCase(case.input) shouldBe case.camel
                Naming.toPascalCase(case.input) shouldBe case.pascal
                Naming.toSnakeCase(case.input) shouldBe case.snake
                Naming.toScreamingSnakeCase(case.input) shouldBe case.screaming
            }
        }
    }
}
