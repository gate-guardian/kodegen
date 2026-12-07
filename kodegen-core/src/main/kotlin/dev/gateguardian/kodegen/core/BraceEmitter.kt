@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.core

/**
 * Curly-brace language extension of [SourceEmitter] providing `{ ... }` blocks,
 * `else`/`catch` chaining, statement termination, `return` helpers, and C-style comments.
 */
@KodegenDsl
public abstract class BraceEmitter<S : BraceEmitter<S>> protected constructor(
    indentUnit: String = "    ",
) : SourceEmitter<S>(indentUnit) {
    private var lastBlockClosePosition: Int = -1

    /** Statement terminator appended by [stmt] and [ret] (`";"` for Java/C, `""` for Kotlin). */
    protected open val statementTerminator: String = ";"

    /** Whether [ifBlock], [BlockChain.elseIf], [whileBlock], and [forBlock] wrap headers in parentheses `(...)`. */
    protected open val parenthesizeControlFlow: Boolean = true

    override fun onContentAppended() {
        lastBlockClosePosition = -1
    }

    /** Fluent handle returned by [block] and [chain] for chaining `else if` / `else` / `catch` / `finally`. */
    public inner class BlockChain internal constructor() {
        public fun chain(
            headerTemplate: String,
            vararg args: Any,
            body: S.() -> Unit,
        ): BlockChain = this@BraceEmitter.chain(headerTemplate, *args, body = body)

        public fun elseIf(
            conditionTemplate: String,
            vararg args: Any,
            body: S.() -> Unit,
        ): BlockChain = chain(formatControlHeader("else if", conditionTemplate), *args, body = body)

        public fun elseBlock(body: S.() -> Unit): BlockChain = chain("else", body = body)
    }

    /** Opens a `{ ... }` block with automatic indentation; returns a [BlockChain] for chaining `else` / `catch`. */
    public fun block(
        headerTemplate: String,
        vararg args: Any,
        body: S.() -> Unit,
    ): BlockChain {
        onContentAppended()
        if (headerTemplate.isNotEmpty()) {
            emitTemplate(headerTemplate, args)
            emitText(" {")
        } else {
            emitText("{")
        }
        emitNewLine()
        emitIndent(+1)
        try {
            self().body()
        } finally {
            emitIndent(-1)
        }
        emitText("}")
        emitNewLine()
        lastBlockClosePosition = contentPosition
        return BlockChain()
    }

    public fun ifBlock(
        conditionTemplate: String,
        vararg args: Any,
        body: S.() -> Unit,
    ): BlockChain = block(formatControlHeader("if", conditionTemplate), *args, body = body)

    public fun whileBlock(
        conditionTemplate: String,
        vararg args: Any,
        body: S.() -> Unit,
    ): BlockChain = block(formatControlHeader("while", conditionTemplate), *args, body = body)

    public fun forBlock(
        headerTemplate: String,
        vararg args: Any,
        body: S.() -> Unit,
    ): BlockChain = block(formatControlHeader("for", headerTemplate), *args, body = body)

    /**
     * Continues an immediately preceding [block] or [chain] on the same closing-brace line
     * (e.g. `} else if (...) {`, `} catch (...) {`).
     */
    public fun chain(
        headerTemplate: String,
        vararg args: Any,
        body: S.() -> Unit,
    ): BlockChain {
        check(lastBlockClosePosition == contentPosition && trimTrailingNewLine()) {
            "Cannot chain '$headerTemplate' after subsequent emissions"
        }
        lastBlockClosePosition = -1
        emitText(" ")
        emitTemplate(headerTemplate, args)
        emitText(" {")
        emitNewLine()
        emitIndent(+1)
        try {
            self().body()
        } finally {
            emitIndent(-1)
        }
        emitText("}")
        emitNewLine()
        lastBlockClosePosition = contentPosition
        return BlockChain()
    }

    /** Appends a formatted statement terminated with [statementTerminator] and a newline. */
    public fun stmt(
        template: String,
        vararg args: Any,
    ): S {
        onContentAppended()
        emitTemplate(template, args)
        if (statementTerminator.isNotEmpty()) {
            emitText(statementTerminator)
        }
        emitNewLine()
        return self()
    }

    /** Appends a bare `return` statement. */
    public fun ret(): S = stmt("return")

    /** Appends a `return <expr>` statement. */
    public fun ret(
        template: String,
        vararg args: Any,
    ): S {
        emitRaw("return ")
        return stmt(template, *args)
    }

    /** Emits a `{ ... }` declaration body that cannot be followed by [chain]. */
    protected fun bodyBlock(body: S.() -> Unit): S {
        onContentAppended()
        emitText("{")
        emitNewLine()
        emitIndent(+1)
        try {
            self().body()
        } finally {
            emitIndent(-1)
        }
        emitText("}")
        emitNewLine()
        lastBlockClosePosition = -1
        return self()
    }

    protected fun emitDocComment(lines: List<String>): S {
        rawLine("/**")
        for (l in KodegenInternal.splitLinesNormalized(lines)) {
            val safe = KodegenInternal.sanitizeBlockCommentLine(l)
            if (safe.isEmpty()) rawLine(" *") else rawLine(" * $safe")
        }
        return rawLine(" */")
    }

    protected fun emitBlockComment(lines: List<String>): S {
        val normalized = KodegenInternal.splitLinesNormalized(lines).map(KodegenInternal::sanitizeBlockCommentLine)
        return when (normalized.size) {
            0 -> {
                self()
            }

            1 -> {
                rawLine("/* ${normalized.first()} */")
            }

            else -> {
                rawLine("/*")
                for (l in normalized) {
                    if (l.isEmpty()) rawLine(" *") else rawLine(" * $l")
                }
                rawLine(" */")
            }
        }
    }

    public fun comment(vararg lines: String): S = comment(lines.asList())

    public fun comment(lines: List<String>): S {
        for (l in KodegenInternal.splitLinesNormalized(lines)) {
            if (l.isEmpty()) rawLine("//") else rawLine("// $l")
        }
        return self()
    }

    private fun formatControlHeader(
        keyword: String,
        exprTemplate: String,
    ): String = if (parenthesizeControlFlow) "$keyword ($exprTemplate)" else "$keyword $exprTemplate"
}
