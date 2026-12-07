package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.jvm.JvmType
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe
import java.nio.ByteBuffer

private val identEscapeCases =
    mapOf(
        "default" to "default_",
        "class" to "class_",
        "_" to "__",
        "normal" to "normal",
        "var" to "var",
        "yield" to "yield",
        "record" to "record",
        "sealed" to "sealed",
        "permits" to "permits",
    )

private val typeIdentEscapeCases =
    mapOf(
        "class" to "class_",
        "_" to "__",
        "var" to "var_",
        "yield" to "yield_",
        "record" to "record_",
        "sealed" to "sealed_",
        "permits" to "permits_",
        "MyType" to "MyType",
    )

class JavaTypesAndSyntaxTest : FunSpec() {
    init {
        context("type parsing and coercion") {
            test("parses and coerces primitives arrays and nested classes") {
                JavaTypes.parse("int") shouldBe JavaTypes.INT
                JavaTypes.parse("char[]") shouldBe JvmType.ArrayType(JavaTypes.CHAR)
                JvmType.of(CharArray::class.java) shouldBe JvmType.ArrayType(JavaTypes.CHAR)
                JavaTypes.of(Int::class) shouldBe JavaTypes.INT
                JavaTypes.of(Unit::class) shouldBe JavaTypes.VOID
                JvmType.parseClassName("java.lang.foreign.Linker.Option") shouldBe
                    JvmType.ClassName("java.lang.foreign", "Linker", "Option")
                JavaTypes.parameterized(List::class, ByteBuffer::class) shouldBe
                    JvmType.Parameterized(
                        JvmType.ClassName("java.util", "List"),
                        listOf(JvmType.ClassName("java.nio", "ByteBuffer")),
                    )
                JavaTypes.parameterized(List::class, Int::class) shouldBe
                    JvmType.Parameterized(
                        JvmType.ClassName("java.util", "List"),
                        listOf(JvmType.ClassName("java.lang", "Integer")),
                    )
                JavaTypes.parameterized(Map::class, String::class, Long::class) shouldBe
                    JvmType.Parameterized(
                        JvmType.ClassName("java.util", "Map"),
                        listOf(
                            JvmType.ClassName("java.lang", "String"),
                            JvmType.ClassName("java.lang", "Long"),
                        ),
                    )
                JavaTypes.parameterized(List::class, Unit::class) shouldBe
                    JvmType.Parameterized(
                        JvmType.ClassName("java.util", "List"),
                        listOf(JvmType.ClassName("java.lang", "Void")),
                    )
                JavaTypes.parameterized(List::class, IntArray::class) shouldBe
                    JvmType.Parameterized(
                        JvmType.ClassName("java.util", "List"),
                        listOf(JvmType.ArrayType(JavaTypes.INT)),
                    )
            }

            test("captures reified Kotlin types as Java types without kotlin-reflect") {
                javaType<Unit>() shouldBe JavaTypes.VOID
                javaType<Int>() shouldBe JavaTypes.INT
                javaType<Int?>() shouldBe JvmType.ClassName("java.lang", "Integer")
                javaType<IntArray>() shouldBe JvmType.ArrayType(JavaTypes.INT)
                javaType<Array<String>>() shouldBe
                    JvmType.ArrayType(JvmType.ClassName("java.lang", "String"))
                javaType<List<Int>>() shouldBe
                    JvmType.Parameterized(
                        JvmType.ClassName("java.util", "List"),
                        listOf(JvmType.ClassName("java.lang", "Integer")),
                    )
                javaType<MutableMap<String, out ByteBuffer>>() shouldBe
                    JvmType.Parameterized(
                        JvmType.ClassName("java.util", "Map"),
                        listOf(
                            JvmType.ClassName("java.lang", "String"),
                            JvmType.Wildcard.Out(JvmType.ClassName("java.nio", "ByteBuffer")),
                        ),
                    )
                javaType<List<*>>() shouldBe
                    JvmType.Parameterized(
                        JvmType.ClassName("java.util", "List"),
                        listOf(JvmType.Wildcard.Star),
                    )
                javaType<MutableList<in Number>>() shouldBe
                    JvmType.Parameterized(
                        JvmType.ClassName("java.util", "List"),
                        listOf(JvmType.Wildcard.In(JvmType.ClassName("java.lang", "Number"))),
                    )
            }

            test("rejects generic angle brackets and nullable suffix in parse") {
                shouldThrow<IllegalArgumentException> {
                    JavaTypes.parse("java.util.List<String>")
                }
                shouldThrow<IllegalArgumentException> {
                    JavaTypes.parse("String?")
                }
            }
        }

        context("syntax escaping") {
            withData(nameFn = {
                "escapes Java keyword with trailing underscore: ${it.key} -> ${it.value}"
            }, identEscapeCases.entries.toList()) { case ->
                JavaSyntax.escapeIdent(case.key) shouldBe case.value
            }

            withData(nameFn = {
                "escapes JLS restricted type identifier: ${it.key} -> ${it.value}"
            }, typeIdentEscapeCases.entries.toList()) { case ->
                JavaSyntax.escapeTypeIdent(case.key) shouldBe case.value
            }

            test("quotes control characters as Java escapes") {
                JavaEmitter("com.example").format("%S", "Outer\$Inner\b\u000c\u0000\u001b") shouldBe
                    """"Outer${'$'}Inner\b\f\u0000\u001b""""
            }
        }
    }
}
