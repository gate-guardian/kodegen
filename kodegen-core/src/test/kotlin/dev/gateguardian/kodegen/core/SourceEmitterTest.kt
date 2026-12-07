@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.core

import dev.gateguardian.kodegen.testing.assertSourceEquals
import dev.gateguardian.kodegen.testing.braceEmitterContract
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private data class TestSymbol(
    val pkg: String,
    val name: String,
) : SymbolRef

private class TestSymbolResolver : SymbolResolver {
    private val imports = sortedSetOf<String>()

    override fun record(ref: SymbolRef) {
        val sym = ref as TestSymbol
        if (sym.pkg.isNotEmpty()) imports += "${sym.pkg}.${sym.name}"
    }

    override fun renderSymbol(ref: SymbolRef): String = (ref as TestSymbol).name

    override fun emitHeader(out: StringBuilder) {
        if (imports.isEmpty()) return
        for (imp in imports) {
            out.append("use ").append(imp).append('\n')
        }
        out.append('\n')
    }
}

private class TestPlainEmitter : SourceEmitter<TestPlainEmitter>() {
    override fun quoteStringLiteral(value: String): String =
        "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    fun render(
        preamble: String = "",
        initialIndent: Int = 0,
    ): String = render(TestSymbolResolver(), preamble = preamble, initialIndent = initialIndent)
}

internal class TestBraceEmitter : BraceEmitter<TestBraceEmitter>() {
    override fun coerceSymbol(arg: Any): SymbolRef =
        when (arg) {
            is SymbolRef -> {
                arg
            }

            is String -> {
                val idx = arg.lastIndexOf('.')
                if (idx < 0) TestSymbol("", arg) else TestSymbol(arg.substring(0, idx), arg.substring(idx + 1))
            }

            else -> {
                super.coerceSymbol(arg)
            }
        }

    override fun quoteStringLiteral(value: String): String =
        buildString(value.length + 2) {
            append('"')
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
            append('"')
        }

    fun decl(
        header: String,
        body: TestBraceEmitter.() -> Unit,
    ): TestBraceEmitter {
        emitRaw("$header ")
        return bodyBlock(body)
    }

    fun render(preamble: String = ""): String = render(TestSymbolResolver(), preamble = preamble)
}

class SourceEmitterTest : FunSpec() {
    init {
        context("plain source emitter") {
            test("supports indent-dependent languages without braces") {
                val py = TestPlainEmitter()
                py.line("def greet(name):")
                py.indented {
                    line("msg = %S", "hello \"world\"")
                    line("print(msg)")
                }
                assertSourceEquals(
                    """
                    def greet(name):
                        msg = "hello \"world\""
                        print(msg)
                    """,
                    py.render(),
                )
            }

            test("supports initialIndent while keeping unindented lines at column zero and empty lines clean") {
                val py = TestPlainEmitter()
                py.line("int x = 1;")
                py.line()
                py.unindentedRawLine("#define FLAG 1")
                py.line("int y = 2;")
                py.render(initialIndent = 1) shouldBe
                    """
                        int x = 1;

                    #define FLAG 1
                        int y = 2;

                    """.trimIndent()
            }
        }

        include(
            braceEmitterContract(
                newEmitter = { TestBraceEmitter() },
                renderEmitter = { it.render() },
                emitDeclaration = { it.decl("fn foo()") { ret("1") } },
                expectedStatementTerminator = ";",
            ),
        )

        context("blocks, templates and symbols") {
            test("resolves symbols in two passes with chained try blocks and crlf normalization") {
                var lambdaRuns = 0
                val e = TestBraceEmitter()
                e
                    .block("try (%1T arena = %1T.ofConfined())", "std.Arena") {
                        lambdaRuns++
                        stmt("arena.scope()")
                    }.chain("catch (%T e)", "std.RuntimeException") {
                        stmt("throw e")
                    }.chain("finally") {
                        val crlf = "\r\n"
                        code("// free resources${crlf}${crlf}cleanup(%1S);$crlf", "done")
                    }

                assertSourceEquals(
                    """
                    use std.Arena
                    use std.RuntimeException

                    try (Arena arena = Arena.ofConfined()) {
                        arena.scope();
                    } catch (RuntimeException e) {
                        throw e;
                    } finally {
                        // free resources

                        cleanup("done");
                    }
                    """,
                    e.render(),
                )
                withClue("DSL lambda must run once") { lambdaRuns shouldBe 1 }
            }

            test("restores indentation balance when indented or block body throws") {
                val e = TestBraceEmitter()
                shouldThrow<IllegalStateException> {
                    e.indented {
                        e.stmt("inside()")
                        error("boom")
                    }
                }
                shouldThrow<IllegalStateException> {
                    e.ifBlock("cond") {
                        stmt("before()")
                        error("boom2")
                    }
                }
                e.stmt("after()")
                e.render() shouldBe
                    """
                        inside();
                    if (cond) {
                        before();
                    after();

                    """.trimIndent()
            }
        }

        context("comment helpers") {
            test("sanitizes closing block comment tokens") {
                KodegenInternal.sanitizeBlockCommentLine("glob */ safe") shouldBe "glob * / safe"
            }

            test("formats single and multi line comment headers") {
                KodegenInternal.formatLineCommentHeader("") shouldBe ""
                KodegenInternal.formatLineCommentHeader("one") shouldBe "// one\n"
                KodegenInternal.formatLineCommentHeader("line 1\r\n\r\nline 2") shouldBe
                    """
                    // line 1
                    //
                    // line 2

                    """.trimIndent()
            }

            test("formats block comment headers with comment sanitization") {
                KodegenInternal.formatBlockCommentHeader("") shouldBe ""
                KodegenInternal.formatBlockCommentHeader("one") shouldBe "/* one */\n"
                KodegenInternal.formatBlockCommentHeader("line 1\r\n\r\nglob */ safe") shouldBe
                    """
                    /*
                     * line 1
                     *
                     * glob * / safe
                     */

                    """.trimIndent()
            }

            test("normalizes standalone CR across comments, headers, code, raw lines, and templates") {
                KodegenInternal.formatLineCommentHeader("safe\rinjected();") shouldBe "// safe\n// injected();\n"
                KodegenInternal.formatBlockCommentHeader("safe\rinjected();") shouldBe
                    """
                    /*
                     * safe
                     * injected();
                     */

                    """.trimIndent()

                val e = TestBraceEmitter()
                e.indented {
                    comment("safe\rinjected();")
                    rawLine("a\rb")
                    unindentedRawLine("#one\r#two")
                    line("x(%L);", "1\r2")
                    line("y(\r%L);", 3)
                    code("first();\rsecond();")
                }
                e.render() shouldBe
                    """
                        // safe
                        // injected();
                        a
                        b
                    #one
                    #two
                        x(1
                        2);
                        y(
                        3);
                        first();
                        second();

                    """.trimIndent()
            }
        }
    }
}
