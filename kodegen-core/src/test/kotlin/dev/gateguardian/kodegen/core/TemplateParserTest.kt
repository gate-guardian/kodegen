package dev.gateguardian.kodegen.core

import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

class TemplateParserTest {
    private class Harness : SourceEmitter<Harness>() {
        override fun quoteStringLiteral(value: String): String = "\"$value\""
    }

    private val formatter = Harness()

    @Nested
    inner class ValidTemplates {
        @Test
        fun `formats plain literal without placeholders`() {
            assertEquals("plain literal", formatter.format("plain literal"))
        }

        @Test
        fun `formats literal string and escaped percent placeholders`() {
            assertEquals("0xdeadbeefL", formatter.format("0x%LL", "deadbeef"))
            assertEquals("rate=100%", formatter.format("rate=%L%%", 100))
            assertEquals("say \"hi\"", formatter.format("say %S", "hi"))
        }

        @Test
        fun `supports positional reuse and reordering`() {
            assertEquals(
                "jsize x_len = x != NULL ? (*env)->GetArrayLength(env, x) : 0",
                formatter.format(
                    "jsize %1L_len = %1L != NULL ? (*env)->GetArrayLength(env, %1L) : 0",
                    "x",
                ),
            )
            assertEquals("swap(b, a)", formatter.format("swap(%2L, %1L)", "a", "b"))
        }
    }

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class InvalidTemplates {
        @ParameterizedTest(name = "{0}")
        @MethodSource("invalidTemplateCases")
        fun `rejects malformed or mismatched templates`(
            template: String,
            args: Array<Any>,
        ) {
            assertThrows<IllegalArgumentException> {
                formatter.format(template, *args)
            }
        }

        @Test
        fun `reports clear errors for unsupported type and unknown placeholders in format`() {
            val typeEx =
                assertThrows<IllegalArgumentException> {
                    formatter.format("%T", "foo")
                }
            org.junit.jupiter.api.Assertions.assertTrue(
                typeEx.message!!.contains("'%T'") && typeEx.message!!.contains("format()"),
            )

            val unknownEx =
                assertThrows<IllegalArgumentException> {
                    formatter.format("%X", 1)
                }
            org.junit.jupiter.api.Assertions.assertTrue(
                unknownEx.message!!.contains("Unknown placeholder '%X'"),
            )
        }

        fun invalidTemplateCases(): Stream<Arguments> =
            Stream.of(
                Arguments.of("%X", arrayOf<Any>(1)),
                Arguments.of("trailing %", emptyArray<Any>()),
                Arguments.of("trailing %1", arrayOf<Any>("a")),
                Arguments.of("%1L %L", arrayOf<Any>("a", "b")),
                Arguments.of("%L %1L", arrayOf<Any>("a", "b")),
                Arguments.of("%L %L", arrayOf<Any>(1)),
                Arguments.of("%L", arrayOf<Any>(1, 2)),
                Arguments.of("%0L", arrayOf<Any>("a")),
                Arguments.of("%2L", arrayOf<Any>("a")),
                Arguments.of("%2L", arrayOf<Any>("a", "b")),
            )
    }
}
