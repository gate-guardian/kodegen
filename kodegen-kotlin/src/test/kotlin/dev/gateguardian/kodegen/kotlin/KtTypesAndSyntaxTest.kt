package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.jvm.JvmType
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe
import java.nio.ByteBuffer
import java.nio.file.Path

private val keywordEscapeCases =
    mapOf(
        "in" to "`in`",
        "object" to "`object`",
        "val" to "`val`",
        "normal" to "normal",
    )

class KtTypesAndSyntaxTest : FunSpec() {
    init {
        context("type coercion") {
            test("maps Kotlin type names KClasses and bracket generics to Kotlin types") {
                KtTypes.parse("Int") shouldBe KtTypes.INT
                KtTypes.parse("IntArray") shouldBe KtTypes.INT_ARRAY
                KtTypes.coerce(Array<String>::class.java) shouldBe JvmType.ArrayType(KtTypes.STRING)
                KtTypes.of(Collection::class) shouldBe KtTypes.COLLECTION
                ktType<Path?>() shouldBe JvmType.ClassName("java.nio.file", "Path").nullable
                KtTypes.parameterized(KtTypes.LIST, KtTypes.of(ByteBuffer::class)) shouldBe
                    JvmType.Parameterized(
                        KtTypes.LIST,
                        listOf(JvmType.ClassName("java.nio", "ByteBuffer")),
                    )
            }

            test("captures reified Kotlin types including nullability arrays and projections") {
                ktType<Int>() shouldBe KtTypes.INT
                ktType<Int?>() shouldBe KtTypes.INT.nullable
                ktType<IntArray>() shouldBe KtTypes.INT_ARRAY
                ktType<Array<String>>() shouldBe JvmType.ArrayType(KtTypes.STRING)
                ktType<Array<out Number>>() shouldBe
                    JvmType.Parameterized(
                        KtTypes.ARRAY,
                        listOf(JvmType.Wildcard.Out(KtTypes.NUMBER)),
                    )
                ktType<List<Path?>>() shouldBe
                    JvmType.Parameterized(
                        KtTypes.LIST,
                        listOf(JvmType.ClassName("java.nio.file", "Path").nullable),
                    )
                ktType<List<*>>() shouldBe
                    JvmType.Parameterized(KtTypes.LIST, listOf(JvmType.Wildcard.Star))
                ktType<Map<String, Path?>>() shouldBe
                    JvmType.Parameterized(
                        KtTypes.MAP,
                        listOf(
                            KtTypes.STRING,
                            JvmType.ClassName("java.nio.file", "Path").nullable,
                        ),
                    )
            }

            test("rejects generic angle brackets and Java primitive array syntax in parse") {
                shouldThrow<IllegalArgumentException> {
                    KtTypes.parse("kotlin.collections.List<String>")
                }
                shouldThrow<IllegalArgumentException> {
                    KtTypes.parse("int[]")
                }
            }
        }

        context("syntax escaping") {
            withData(nameFn = {
                "escapes Kotlin hard keyword with backticks: ${it.key} -> ${it.value}"
            }, keywordEscapeCases.entries.toList()) { case ->
                KtSyntax.escapeIdent(case.key) shouldBe case.value
            }

            test("escapes dollars templates and control chars in string literals") {
                KtEmitter("dev.gateguardian.demo").format("%S", "Outer\$Inner\${x}\b\u000c\u0000") shouldBe
                    """"Outer\${'$'}Inner\${'$'}{x}\b\u000c\u0000""""
            }
        }
    }
}
