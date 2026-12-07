package dev.gateguardian.kodegen.core

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

private class Harness : SourceEmitter<Harness>() {
    override fun quoteStringLiteral(value: String): String = "\"$value\""
}

private data class InvalidTemplate(
    val template: String,
    val args: Array<Any>,
) {
    override fun toString(): String = template
}

private val invalidTemplateCases =
    listOf(
        InvalidTemplate("%X", arrayOf<Any>(1)),
        InvalidTemplate("trailing %", emptyArray()),
        InvalidTemplate("trailing %1", arrayOf<Any>("a")),
        InvalidTemplate("%1L %L", arrayOf<Any>("a", "b")),
        InvalidTemplate("%L %1L", arrayOf<Any>("a", "b")),
        InvalidTemplate("%L %L", arrayOf<Any>(1)),
        InvalidTemplate("%L", arrayOf<Any>(1, 2)),
        InvalidTemplate("%0L", arrayOf<Any>("a")),
        InvalidTemplate("%2L", arrayOf<Any>("a")),
        InvalidTemplate("%2L", arrayOf<Any>("a", "b")),
    )

class TemplateParserTest : FunSpec() {
    init {
        val formatter = Harness()

        context("valid templates") {
            test("formats plain literal without placeholders") {
                formatter.format("plain literal") shouldBe "plain literal"
            }

            test("formats literal string and escaped percent placeholders") {
                formatter.format("0x%LL", "deadbeef") shouldBe "0xdeadbeefL"
                formatter.format("rate=%L%%", 100) shouldBe "rate=100%"
                formatter.format("say %S", "hi") shouldBe "say \"hi\""
            }

            test("supports positional reuse and reordering") {
                formatter.format(
                    "jsize %1L_len = %1L != NULL ? (*env)->GetArrayLength(env, %1L) : 0",
                    "x",
                ) shouldBe "jsize x_len = x != NULL ? (*env)->GetArrayLength(env, x) : 0"
                formatter.format("swap(%2L, %1L)", "a", "b") shouldBe "swap(b, a)"
            }
        }

        context("invalid templates") {
            test("reports clear errors for unsupported type and unknown placeholders in format") {
                val typeEx =
                    shouldThrow<IllegalArgumentException> {
                        formatter.format("%T", "foo")
                    }
                typeEx.message!! shouldContain "'%T'"
                typeEx.message!! shouldContain "format()"

                val unknownEx =
                    shouldThrow<IllegalArgumentException> {
                        formatter.format("%X", 1)
                    }
                unknownEx.message!! shouldContain "Unknown placeholder '%X'"

                val moduloZeroArgs =
                    shouldThrow<IllegalArgumentException> {
                        formatter.format("int r = a % b")
                    }
                moduloZeroArgs.message!! shouldContain "Unknown placeholder '% '"
                moduloZeroArgs.message!! shouldContain "%%"

                val moduloDigit =
                    shouldThrow<IllegalArgumentException> {
                        formatter.format("a %2 + 1")
                    }
                moduloDigit.message!! shouldContain "Unknown placeholder '% '"
                moduloDigit.message!! shouldContain "%%"
            }

            withData(nameFn = { "rejects malformed template: ${it.template}" }, invalidTemplateCases) { case ->
                shouldThrow<IllegalArgumentException> {
                    formatter.format(case.template, *case.args)
                }
            }
        }
    }
}
