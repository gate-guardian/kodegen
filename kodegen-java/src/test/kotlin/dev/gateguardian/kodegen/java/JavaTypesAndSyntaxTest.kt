package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.jvm.JvmType
import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.nio.ByteBuffer

class JavaTypesAndSyntaxTest {
    @Nested
    inner class TypeParsingAndCoercion {
        @Test
        fun `parses and coerces primitives arrays and nested classes`() {
            assertEquals(JavaTypes.INT, JavaTypes.parse("int"))
            assertEquals(JvmType.ArrayType(JavaTypes.CHAR), JavaTypes.parse("char[]"))
            assertEquals(JvmType.ArrayType(JavaTypes.CHAR), JvmType.of(CharArray::class.java))
            assertEquals(JavaTypes.INT, JavaTypes.of(Int::class))
            assertEquals(JavaTypes.VOID, JavaTypes.of(Unit::class))
            assertEquals(
                JvmType.ClassName("java.lang.foreign", "Linker", "Option"),
                JvmType.parseClassName("java.lang.foreign.Linker.Option"),
            )
            assertEquals(
                JvmType.Parameterized(
                    JvmType.ClassName("java.util", "List"),
                    listOf(JvmType.ClassName("java.nio", "ByteBuffer")),
                ),
                JavaTypes.parameterized(List::class, ByteBuffer::class),
            )
            assertEquals(
                JvmType.Parameterized(
                    JvmType.ClassName("java.util", "List"),
                    listOf(JvmType.ClassName("java.lang", "Integer")),
                ),
                JavaTypes.parameterized(List::class, Int::class),
            )
            assertEquals(
                JvmType.Parameterized(
                    JvmType.ClassName("java.util", "Map"),
                    listOf(
                        JvmType.ClassName("java.lang", "String"),
                        JvmType.ClassName("java.lang", "Long"),
                    ),
                ),
                JavaTypes.parameterized(Map::class, String::class, Long::class),
            )
            assertEquals(
                JvmType.Parameterized(
                    JvmType.ClassName("java.util", "List"),
                    listOf(JvmType.ClassName("java.lang", "Void")),
                ),
                JavaTypes.parameterized(List::class, Unit::class),
            )
            assertEquals(
                JvmType.Parameterized(
                    JvmType.ClassName("java.util", "List"),
                    listOf(JvmType.ArrayType(JavaTypes.INT)),
                ),
                JavaTypes.parameterized(List::class, IntArray::class),
            )
        }

        @Test
        fun `captures reified Kotlin types as Java types without kotlin-reflect`() {
            assertEquals(JavaTypes.VOID, javaType<Unit>())
            assertEquals(JavaTypes.INT, javaType<Int>())
            assertEquals(JvmType.ClassName("java.lang", "Integer"), javaType<Int?>())
            assertEquals(JvmType.ArrayType(JavaTypes.INT), javaType<IntArray>())
            assertEquals(
                JvmType.ArrayType(JvmType.ClassName("java.lang", "String")),
                javaType<Array<String>>(),
            )
            assertEquals(
                JvmType.Parameterized(
                    JvmType.ClassName("java.util", "List"),
                    listOf(JvmType.ClassName("java.lang", "Integer")),
                ),
                javaType<List<Int>>(),
            )
            assertEquals(
                JvmType.Parameterized(
                    JvmType.ClassName("java.util", "Map"),
                    listOf(
                        JvmType.ClassName("java.lang", "String"),
                        JvmType.Wildcard.Out(JvmType.ClassName("java.nio", "ByteBuffer")),
                    ),
                ),
                javaType<MutableMap<String, out ByteBuffer>>(),
            )
            assertEquals(
                JvmType.Parameterized(
                    JvmType.ClassName("java.util", "List"),
                    listOf(JvmType.Wildcard.Star),
                ),
                javaType<List<*>>(),
            )
            assertEquals(
                JvmType.Parameterized(
                    JvmType.ClassName("java.util", "List"),
                    listOf(JvmType.Wildcard.In(JvmType.ClassName("java.lang", "Number"))),
                ),
                javaType<MutableList<in Number>>(),
            )
        }

        @Test
        fun `rejects generic angle brackets and nullable suffix in parse`() {
            assertThrows<IllegalArgumentException> {
                JavaTypes.parse("java.util.List<String>")
            }
            assertThrows<IllegalArgumentException> {
                JavaTypes.parse("String?")
            }
        }
    }

    @Nested
    inner class SyntaxEscaping {
        @ParameterizedTest(name = "[{index}] {0} -> {1}")
        @CsvSource(
            "default, default_",
            "class, class_",
            "_, __",
            "normal, normal",
            "var, var",
            "yield, yield",
            "record, record",
            "sealed, sealed",
            "permits, permits",
        )
        fun `escapes Java keywords with trailing underscore`(
            input: String,
            expected: String,
        ) {
            assertEquals(expected, JavaSyntax.escapeIdent(input))
        }

        @ParameterizedTest(name = "[{index}] type {0} -> {1}")
        @CsvSource(
            "class, class_",
            "_, __",
            "var, var_",
            "yield, yield_",
            "record, record_",
            "sealed, sealed_",
            "permits, permits_",
            "MyType, MyType",
        )
        fun `escapes JLS restricted type identifiers only in escapeTypeIdent`(
            input: String,
            expected: String,
        ) {
            assertEquals(expected, JavaSyntax.escapeTypeIdent(input))
        }

        @Test
        fun `quotes control characters as Java escapes`() {
            assertEquals(
                """"Outer${'$'}Inner\b\f\u0000\u001b"""",
                JavaEmitter("com.example").format("%S", "Outer\$Inner\b\u000c\u0000\u001b"),
            )
        }
    }
}
