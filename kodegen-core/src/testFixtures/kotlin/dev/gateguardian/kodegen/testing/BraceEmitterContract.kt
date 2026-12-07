package dev.gateguardian.kodegen.testing

import dev.gateguardian.kodegen.core.BraceEmitter
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.factory.TestFactory
import io.kotest.core.spec.style.funSpec
import io.kotest.matchers.shouldBe

fun <E : BraceEmitter<E>> braceEmitterContract(
    newEmitter: () -> E,
    renderEmitter: (E) -> String,
    emitDeclaration: (E) -> Unit,
    expectedStatementTerminator: String,
    expectedParenthesizeControlFlow: Boolean = true,
): TestFactory =
    funSpec {
        context("brace emitter contract") {
            test("chains block with else if and else") {
                val e = newEmitter()
                e
                    .block("if (a < 0)") {
                        ret("-1")
                    }.chain("else if (a == 0)") {
                        ret("0")
                    }.chain("else") {
                        ret("a")
                    }

                val term = expectedStatementTerminator
                assertSourceEquals(
                    """
                    if (a < 0) {
                        return -1$term
                    } else if (a == 0) {
                        return 0$term
                    } else {
                        return a$term
                    }
                    """,
                    renderEmitter(e),
                )
            }

            test("rejects chain after intervening emission") {
                val e = newEmitter()
                e.block("if (true)") { ret() }
                e.rawLine("// break")
                shouldThrow<IllegalStateException> {
                    e.chain("else") {}
                }
            }

            test("rejects chain after declaration body block") {
                val e = newEmitter()
                emitDeclaration(e)
                shouldThrow<IllegalStateException> {
                    e.chain("else") {}
                }
            }

            test("rejects non-positive indentation levels") {
                val e = newEmitter()
                shouldThrow<IllegalArgumentException> { e.indented(0) {} }
                shouldThrow<IllegalArgumentException> { e.indented(-1) {} }
            }

            test("preserves indentation and skips template parsing in raw emissions") {
                val e = newEmitter()
                e.indented {
                    e.emitRaw("a % 2\nb % 3")
                    e.line()
                    e.rawLine("c % 4\nd % 5")
                    e.unindentedRawLine("#raw 100%\n#end")
                    e.rawStmt("int r = a % b")
                }
                val term = expectedStatementTerminator
                renderEmitter(e) shouldBe
                    "    a % 2\n    b % 3\n    c % 4\n    d % 5\n#raw 100%\n#end\n    int r = a % b$term\n"
            }

            test("ignores leading blank lines and collapses consecutive blank lines") {
                val e = newEmitter()
                e.blankLine()
                e.stmt("x")
                e.blankLine()
                e.blankLine()
                e.stmt("y")
                val term = expectedStatementTerminator
                assertSourceEquals("x$term\n\ny$term", renderEmitter(e))
            }

            test("quotes common escape characters in string placeholder") {
                val e = newEmitter()
                e.format("%S", "a\\b\"c\n\r\t") shouldBe """"a\\b\"c\n\r\t""""
            }

            test("emits semantic if elseIf elseBlock whileBlock and forBlock") {
                val e = newEmitter()
                e
                    .ifBlock("x < 0") {
                        ret("-1")
                    }.elseIf("x == 0") {
                        ret("0")
                    }.elseBlock {
                        ret("1")
                    }
                e.whileBlock("running") {
                    stmt("tick()")
                }
                e.forBlock("i = 0") {
                    stmt("step(i)")
                }

                val term = expectedStatementTerminator
                val parens = expectedParenthesizeControlFlow

                fun hdr(
                    kw: String,
                    expr: String,
                ): String = if (parens) "$kw ($expr)" else "$kw $expr"
                assertSourceEquals(
                    """
                    ${hdr("if", "x < 0")} {
                        return -1$term
                    } ${hdr("else if", "x == 0")} {
                        return 0$term
                    } else {
                        return 1$term
                    }
                    ${hdr("while", "running")} {
                        tick()$term
                    }
                    ${hdr("for", "i = 0")} {
                        step(i)$term
                    }
                    """,
                    renderEmitter(e),
                )
            }

            test("trims indentation automatically in multi-line code blocks") {
                val e = newEmitter()
                e.ifBlock("ready") {
                    code(
                        """
                        first();
                        second(%S);
                        """,
                        "ok",
                    )
                }
                val ifHdr = if (expectedParenthesizeControlFlow) "if (ready)" else "if ready"
                assertSourceEquals(
                    """
                    $ifHdr {
                        first();
                        second("ok");
                    }
                    """,
                    renderEmitter(e),
                )
            }

            test("emits single and multi-line slash comments without template parsing") {
                val e = newEmitter()
                e.comment("handles 100% of %T", "", "done")
                assertSourceEquals(
                    """
                    // handles 100% of %T
                    //
                    // done
                    """,
                    renderEmitter(e),
                )
            }
        }
    }
