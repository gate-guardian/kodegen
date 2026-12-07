package dev.gateguardian.kodegen.testing

import dev.gateguardian.kodegen.core.BraceEmitter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

interface BraceEmitterContract<E : BraceEmitter<E>> {
    fun newEmitter(): E

    fun renderEmitter(emitter: E): String

    fun emitDeclaration(emitter: E)

    val expectedStatementTerminator: String

    val expectedParenthesizeControlFlow: Boolean
        get() = true

    @Test
    fun `chains block with else if and else`() {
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

    @Test
    fun `rejects chain after intervening emission`() {
        val e = newEmitter()
        e.block("if (true)") { ret() }
        e.rawLine("// break")
        assertThrows<IllegalStateException> {
            e.chain("else") {}
        }
    }

    @Test
    fun `rejects chain after declaration body block`() {
        val e = newEmitter()
        emitDeclaration(e)
        assertThrows<IllegalStateException> {
            e.chain("else") {}
        }
    }

    @Test
    fun `rejects non-positive indentation levels`() {
        val e = newEmitter()
        assertThrows<IllegalArgumentException> { e.indented(0) {} }
        assertThrows<IllegalArgumentException> { e.indented(-1) {} }
    }

    @Test
    fun `preserves indentation and skips template parsing in raw emissions`() {
        val e = newEmitter()
        e.indented {
            e.emitRaw("a % 2\nb % 3")
            e.line()
            e.rawLine("c % 4\nd % 5")
            e.unindentedRawLine("#raw 100%\n#end")
        }
        assertEquals(
            "    a % 2\n    b % 3\n    c % 4\n    d % 5\n#raw 100%\n#end\n",
            renderEmitter(e),
        )
    }

    @Test
    fun `ignores leading blank lines and collapses consecutive blank lines`() {
        val e = newEmitter()
        e.blankLine()
        e.stmt("x")
        e.blankLine()
        e.blankLine()
        e.stmt("y")
        val term = expectedStatementTerminator
        assertSourceEquals("x$term\n\ny$term", renderEmitter(e))
    }

    @Test
    fun `quotes common escape characters in string placeholder`() {
        val e = newEmitter()
        assertEquals(
            """"a\\b\"c\n\r\t"""",
            e.format("%S", "a\\b\"c\n\r\t"),
        )
    }

    @Test
    fun `emits semantic if elseIf elseBlock whileBlock and forBlock`() {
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

    @Test
    fun `trims indentation automatically in multi-line code blocks`() {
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

    @Test
    public fun `emits single and multi-line slash comments without template parsing`() {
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
