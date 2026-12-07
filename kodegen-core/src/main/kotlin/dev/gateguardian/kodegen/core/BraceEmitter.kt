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

        public fun chain(
            header: CodeSnippet,
            body: S.() -> Unit,
        ): BlockChain = this@BraceEmitter.chain(header, body = body)

        public fun chainEmpty(
            headerTemplate: String,
            vararg args: Any,
        ): BlockChain = this@BraceEmitter.chainEmpty(headerTemplate, *args)

        public fun chainEmpty(header: CodeSnippet): BlockChain = this@BraceEmitter.chainEmpty(header)

        public fun elseIf(
            conditionTemplate: String,
            vararg args: Any,
            body: S.() -> Unit,
        ): BlockChain = chain(formatControlHeader("else if", conditionTemplate), *args, body = body)

        public fun elseIf(
            condition: CodeSnippet,
            body: S.() -> Unit,
        ): BlockChain = chain(formatControlHeaderSnippet("else if", condition), body = body)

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
        return finishBlock(body)
    }

    /** Opens a `{ ... }` block whose header is formatted from [header]. */
    public fun block(
        header: CodeSnippet,
        body: S.() -> Unit,
    ): BlockChain {
        onContentAppended()
        if (header.isNotEmpty()) {
            emitSnippet(header)
            emitText(" {")
        } else {
            emitText("{")
        }
        return finishBlock(body)
    }

    public fun ifBlock(
        conditionTemplate: String,
        vararg args: Any,
        body: S.() -> Unit,
    ): BlockChain = block(formatControlHeader("if", conditionTemplate), *args, body = body)

    public fun ifBlock(
        condition: CodeSnippet,
        body: S.() -> Unit,
    ): BlockChain = block(formatControlHeaderSnippet("if", condition), body = body)

    public fun whileBlock(
        conditionTemplate: String,
        vararg args: Any,
        body: S.() -> Unit,
    ): BlockChain = block(formatControlHeader("while", conditionTemplate), *args, body = body)

    public fun whileBlock(
        condition: CodeSnippet,
        body: S.() -> Unit,
    ): BlockChain = block(formatControlHeaderSnippet("while", condition), body = body)

    public fun forBlock(
        headerTemplate: String,
        vararg args: Any,
        body: S.() -> Unit,
    ): BlockChain = block(formatControlHeader("for", headerTemplate), *args, body = body)

    public fun forBlock(
        header: CodeSnippet,
        body: S.() -> Unit,
    ): BlockChain = block(formatControlHeaderSnippet("for", header), body = body)

    /**
     * Continues an immediately preceding [block] or [chain] on the same closing-brace line
     * (e.g. `} else if (...) {`, `} catch (...) {`).
     */
    public fun chain(
        headerTemplate: String,
        vararg args: Any,
        body: S.() -> Unit,
    ): BlockChain {
        prepareChain { headerTemplate }
        emitTemplate(headerTemplate, args)
        emitText(" {")
        return finishBlock(body)
    }

    /** Continues an immediately preceding [block] or [chain] using a [CodeSnippet] header. */
    public fun chain(
        header: CodeSnippet,
        body: S.() -> Unit,
    ): BlockChain {
        prepareChain { header.preview() }
        emitSnippet(header)
        emitText(" {")
        return finishBlock(body)
    }

    /** Continues an immediately preceding [block] or [chain] with a compact empty `{}` body. */
    public fun chainEmpty(
        headerTemplate: String,
        vararg args: Any,
    ): BlockChain {
        prepareChain { headerTemplate }
        emitTemplate(headerTemplate, args)
        emitText(" {}")
        emitNewLine()
        lastBlockClosePosition = contentPosition
        return BlockChain()
    }

    /** Continues an immediately preceding [block] or [chain] with a compact empty `{}` body using [header]. */
    public fun chainEmpty(header: CodeSnippet): BlockChain {
        prepareChain { header.preview() }
        emitSnippet(header)
        emitText(" {}")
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
        return terminateStatement()
    }

    /** Appends a statement formatted from [snippet], terminated with [statementTerminator] and a newline. */
    public fun stmt(snippet: CodeSnippet): S {
        onContentAppended()
        emitSnippet(snippet)
        return terminateStatement()
    }

    /** Appends raw text without parsing `%` placeholders, terminated with [statementTerminator] and a newline. */
    public fun rawStmt(rawText: String): S {
        onContentAppended()
        appendRawOps(ops, rawText)
        return terminateStatement()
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

    /** Appends a `return <expr>` statement formatted from [snippet]. */
    public fun ret(snippet: CodeSnippet): S {
        emitRaw("return ")
        return stmt(snippet)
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

    /** Emits a compact `{}` declaration body that cannot be followed by [chain]. */
    protected fun emptyBodyBlock(): S {
        onContentAppended()
        emitText("{}")
        emitNewLine()
        lastBlockClosePosition = -1
        return self()
    }

    private fun prepareChain(label: () -> String) {
        check(lastBlockClosePosition == contentPosition && trimTrailingNewLine()) {
            "Cannot chain '${label()}' after subsequent emissions"
        }
        lastBlockClosePosition = -1
        emitText(" ")
    }

    private fun finishBlock(body: S.() -> Unit): BlockChain {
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

    private fun terminateStatement(): S {
        if (statementTerminator.isNotEmpty()) {
            emitText(statementTerminator)
        }
        emitNewLine()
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

    private fun formatControlHeaderSnippet(
        keyword: String,
        expr: CodeSnippet,
    ): CodeSnippet =
        if (parenthesizeControlFlow) {
            codeSnippet {
                addRaw("$keyword (")
                add(expr)
                addRaw(")")
            }
        } else {
            codeSnippet {
                addRaw("$keyword ")
                add(expr)
            }
        }
}
