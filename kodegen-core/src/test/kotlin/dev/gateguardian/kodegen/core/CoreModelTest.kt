package dev.gateguardian.kodegen.core

import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class CoreModelTest {
    @Nested
    inner class SourceFileTests {
        @Test
        fun `stores relative path and content`() {
            val sf = SourceFile("com/example/Foo.java", "class Foo {}\n")
            assertEquals("com/example/Foo.java", sf.relativePath)
            assertEquals("class Foo {}\n", sf.content)
        }

        @Test
        fun `rejects blank relative path`() {
            assertThrows<IllegalArgumentException> {
                SourceFile("   ", "class Foo {}")
            }
        }

        @ParameterizedTest
        @org.junit.jupiter.params.provider.ValueSource(
            strings = [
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
            ],
        )
        fun `rejects unsafe or non-normalized relative paths`(badPath: String) {
            assertThrows<IllegalArgumentException> {
                SourceFile(badPath, "class Foo {}")
            }
        }
    }

    @Nested
    inner class NamingTests {
        @ParameterizedTest(name = "[{index}] \"{0}\"")
        @CsvSource(
            "user_profile_id, userProfileId, UserProfileId, user_profile_id, USER_PROFILE_ID",
            "user-profile-id, userProfileId, UserProfileId, user_profile_id, USER_PROFILE_ID",
            "HTTPServerURL, httpServerUrl, HttpServerUrl, http_server_url, HTTP_SERVER_URL",
            "maxRetryCount, maxRetryCount, MaxRetryCount, max_retry_count, MAX_RETRY_COUNT",
            "'', '', '', '', ''",
        )
        fun `converts identifier across naming styles`(
            input: String,
            expectedCamel: String,
            expectedPascal: String,
            expectedSnake: String,
            expectedScreaming: String,
        ) {
            assertEquals(expectedCamel, Naming.toCamelCase(input))
            assertEquals(expectedPascal, Naming.toPascalCase(input))
            assertEquals(expectedSnake, Naming.toSnakeCase(input))
            assertEquals(expectedScreaming, Naming.toScreamingSnakeCase(input))
        }
    }
}
