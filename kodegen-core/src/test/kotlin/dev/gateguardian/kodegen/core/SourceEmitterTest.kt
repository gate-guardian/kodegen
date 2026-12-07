@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.core

import dev.gateguardian.kodegen.testing.BraceEmitterContract
import dev.gateguardian.kodegen.testing.assertSourceEquals
import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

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

class SourceEmitterTest {
    @Nested
    inner class PlainSourceEmitter {
        @Test
        fun `supports indent-dependent languages without braces`() {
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

        @Test
        fun `supports initialIndent while keeping unindented lines at column zero and empty lines clean`() {
            val py = TestPlainEmitter()
            py.line("int x = 1;")
            py.line()
            py.unindentedRawLine("#define FLAG 1")
            py.line("int y = 2;")
            assertEquals(
                """
                    int x = 1;

                #define FLAG 1
                    int y = 2;

                """.trimIndent(),
                py.render(initialIndent = 1),
            )
        }
    }

    @Nested
    internal inner class Contract : BraceEmitterContract<TestBraceEmitter> {
        override fun newEmitter(): TestBraceEmitter = TestBraceEmitter()

        override fun renderEmitter(emitter: TestBraceEmitter): String = emitter.render()

        override fun emitDeclaration(emitter: TestBraceEmitter) {
            emitter.decl("fn foo()") { ret("1") }
        }

        override val expectedStatementTerminator: String = ";"
    }

    @Nested
    inner class BlocksTemplatesAndSymbols {
        @Test
        fun `resolves symbols in two passes with chained try blocks and crlf normalization`() {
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
            assertEquals(1, lambdaRuns, "DSL lambda must run once")
        }

        @Test
        fun `restores indentation balance when indented or block body throws`() {
            val e = TestBraceEmitter()
            assertThrows<IllegalStateException> {
                e.indented {
                    e.stmt("inside()")
                    error("boom")
                }
            }
            assertThrows<IllegalStateException> {
                e.ifBlock("cond") {
                    stmt("before()")
                    error("boom2")
                }
            }
            e.stmt("after()")
            assertEquals(
                """
                    inside();
                if (cond) {
                    before();
                after();

                """.trimIndent(),
                e.render(),
            )
        }
    }

    @Nested
    inner class CommentHelpers {
        @Test
        fun `sanitizes closing block comment tokens`() {
            assertEquals("glob * / safe", KodegenInternal.sanitizeBlockCommentLine("glob */ safe"))
        }

        @Test
        fun `formats single and multi line comment headers`() {
            assertEquals("", KodegenInternal.formatLineCommentHeader(""))
            assertEquals("// one\n", KodegenInternal.formatLineCommentHeader("one"))
            assertEquals(
                """
                // line 1
                //
                // line 2

                """.trimIndent(),
                KodegenInternal.formatLineCommentHeader("line 1\r\n\r\nline 2"),
            )
        }

        @Test
        fun `formats block comment headers with comment sanitization`() {
            assertEquals("", KodegenInternal.formatBlockCommentHeader(""))
            assertEquals("/* one */\n", KodegenInternal.formatBlockCommentHeader("one"))
            assertEquals(
                """
                /*
                 * line 1
                 *
                 * glob * / safe
                 */

                """.trimIndent(),
                KodegenInternal.formatBlockCommentHeader("line 1\r\n\r\nglob */ safe"),
            )
        }

        @Test
        fun `normalizes standalone CR across comments, headers, code, raw lines, and templates`() {
            assertEquals("// safe\n// injected();\n", KodegenInternal.formatLineCommentHeader("safe\rinjected();"))
            assertEquals(
                """
                /*
                 * safe
                 * injected();
                 */

                """.trimIndent(),
                KodegenInternal.formatBlockCommentHeader("safe\rinjected();"),
            )

            val e = TestBraceEmitter()
            e.indented {
                comment("safe\rinjected();")
                rawLine("a\rb")
                unindentedRawLine("#one\r#two")
                line("x(%L);", "1\r2")
                line("y(\r%L);", 3)
                code("first();\rsecond();")
            }
            assertEquals(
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

                """.trimIndent(),
                e.render(),
            )
        }
    }
}
