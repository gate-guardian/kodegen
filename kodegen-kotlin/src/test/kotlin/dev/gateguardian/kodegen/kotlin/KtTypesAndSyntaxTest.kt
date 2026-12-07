package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.jvm.JvmType
import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.nio.ByteBuffer
import java.nio.file.Path

class KtTypesAndSyntaxTest {
    @Nested
    inner class TypeCoercion {
        @Test
        fun `maps Kotlin type names KClasses and bracket generics to Kotlin types`() {
            assertEquals(KtTypes.INT, KtTypes.parse("Int"))
            assertEquals(KtTypes.INT_ARRAY, KtTypes.parse("IntArray"))
            assertEquals(JvmType.ArrayType(KtTypes.STRING), KtTypes.coerce(Array<String>::class.java))
            assertEquals(KtTypes.COLLECTION, KtTypes.of(Collection::class))
            assertEquals(
                JvmType.ClassName("java.nio.file", "Path").nullable,
                ktType<Path?>(),
            )
            assertEquals(
                JvmType.Parameterized(
                    KtTypes.LIST,
                    listOf(JvmType.ClassName("java.nio", "ByteBuffer")),
                ),
                KtTypes.parameterized(KtTypes.LIST, KtTypes.of(ByteBuffer::class)),
            )
        }

        @Test
        fun `captures reified Kotlin types including nullability arrays and projections`() {
            assertEquals(KtTypes.INT, ktType<Int>())
            assertEquals(KtTypes.INT.nullable, ktType<Int?>())
            assertEquals(KtTypes.INT_ARRAY, ktType<IntArray>())
            assertEquals(JvmType.ArrayType(KtTypes.STRING), ktType<Array<String>>())
            assertEquals(
                JvmType.Parameterized(
                    KtTypes.ARRAY,
                    listOf(JvmType.Wildcard.Out(KtTypes.NUMBER)),
                ),
                ktType<Array<out Number>>(),
            )
            assertEquals(
                JvmType.Parameterized(
                    KtTypes.LIST,
                    listOf(JvmType.ClassName("java.nio.file", "Path").nullable),
                ),
                ktType<List<Path?>>(),
            )
            assertEquals(
                JvmType.Parameterized(KtTypes.LIST, listOf(JvmType.Wildcard.Star)),
                ktType<List<*>>(),
            )
            assertEquals(
                JvmType.Parameterized(
                    KtTypes.MAP,
                    listOf(
                        KtTypes.STRING,
                        JvmType.ClassName("java.nio.file", "Path").nullable,
                    ),
                ),
                ktType<Map<String, Path?>>(),
            )
        }

        @Test
        fun `rejects generic angle brackets and Java primitive array syntax in parse`() {
            assertThrows<IllegalArgumentException> {
                KtTypes.parse("kotlin.collections.List<String>")
            }
            assertThrows<IllegalArgumentException> {
                KtTypes.parse("int[]")
            }
        }
    }

    @Nested
    inner class SyntaxEscaping {
        @ParameterizedTest(name = "[{index}] {0} -> {1}")
        @CsvSource(
            "in, `in`",
            "object, `object`",
            "val, `val`",
            "normal, normal",
        )
        fun `escapes Kotlin hard keywords with backticks`(
            input: String,
            expected: String,
        ) {
            assertEquals(expected, KtSyntax.escapeIdent(input))
        }

        @Test
        fun `escapes dollars templates and control chars in string literals`() {
            assertEquals(
                """"Outer\${'$'}Inner\${'$'}{x}\b\u000c\u0000"""",
                KtEmitter("dev.gateguardian.demo").format("%S", "Outer\$Inner\${x}\b\u000c\u0000"),
            )
        }
    }
}
