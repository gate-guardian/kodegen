@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.core

/**
 * Language-agnostic single-pass DSL recorder with two-pass rendering:
 * - User lambdas run exactly once and append lightweight operations.
 * - Pass 1 feeds every recorded [SymbolRef] into [SymbolResolver] so header/import decisions are order-independent.
 * - Pass 2 emits preamble, resolved headers, indented body, and epilogue.
 *
 * Supported template placeholders (uses `%` so Kotlin's `$` string interpolation stays conflict-free):
 * - `%L` / `%1L`: literal value
 * - `%S` / `%1S`: string literal escaped via [quoteStringLiteral]
 * - `%T` / `%1T`: symbol/type reference (triggers automatic dependency collection)
 * - `%C` / `%1C`: nested [CodeSnippet] expanded recursively
 * - `%%`: literal `%`
 */
@KodegenDsl
public abstract class SourceEmitter<S : SourceEmitter<S>> protected constructor(
    protected val indentUnit: String = "    ",
) {
    internal val ops = mutableListOf<EmitterOp>()

    protected val contentPosition: Int
        get() = ops.size

    @Suppress("UNCHECKED_CAST")
    protected fun self(): S = this as S

    /** Converts a `%T` argument into a language-specific [SymbolRef]. */
    protected open fun coerceSymbol(arg: Any): SymbolRef =
        arg as? SymbolRef ?: throw IllegalArgumentException(
            "%T expects SymbolRef, got ${arg::class.qualifiedName ?: arg::class.java.name}",
        )

    /** Formats a string literal for `%S` according to the target language's escaping rules. */
    protected abstract fun quoteStringLiteral(value: String): String

    /** Hook invoked whenever content is appended to this emitter. */
    protected open fun onContentAppended() {}

    protected fun isEmpty(): Boolean = ops.isEmpty()

    protected fun emitText(text: String) {
        ops += EmitterOp.Text(text)
    }

    /** Records a symbol dependency for Pass 1 resolution without emitting text in Pass 2. */
    protected fun recordSymbol(ref: SymbolRef) {
        ops += EmitterOp.Dependency(ref)
    }

    protected fun emitNewLine() {
        ops += EmitterOp.NewLine
    }

    protected fun emitIndent(delta: Int) {
        ops += EmitterOp.Indent(delta)
    }

    protected fun trimTrailingNewLine(): Boolean {
        if (ops.isNotEmpty() && ops.last() === EmitterOp.NewLine) {
            ops.removeAt(ops.lastIndex)
            return true
        }
        return false
    }

    protected fun emitTemplate(
        template: String,
        args: Array<out Any>,
    ) {
        emitTemplateOps(
            ops = ops,
            template = template,
            args = args,
            coerceSymbol = ::coerceSymbol,
            quoteStringLiteral = ::quoteStringLiteral,
        )
    }

    protected fun emitSnippet(snippet: CodeSnippet) {
        emitSnippetOps(
            ops = ops,
            snippet = snippet,
            coerceSymbol = ::coerceSymbol,
            quoteStringLiteral = ::quoteStringLiteral,
        )
    }

    /** Appends raw text on its own indented line without parsing `%` placeholders. */
    public fun rawLine(rawText: String): S {
        onContentAppended()
        if (rawText.isEmpty()) {
            ops += EmitterOp.NewLine
        } else {
            appendRawOps(ops, rawText)
            ops += EmitterOp.NewLine
        }
        return self()
    }

    /** Appends raw text at column 0 without indentation (e.g. directives or labels). */
    public fun unindentedRawLine(rawText: String): S {
        onContentAppended()
        val normalized = KodegenInternal.normalizeLineEndings(rawText)
        var start = 0
        while (true) {
            val nl = normalized.indexOf('\n', start)
            if (nl < 0) {
                ops += EmitterOp.UnindentedLine(normalized.substring(start))
                break
            }
            ops += EmitterOp.UnindentedLine(normalized.substring(start, nl))
            start = nl + 1
        }
        return self()
    }

    /** Emits an idempotent blank line (leading and consecutive blank lines are collapsed). */
    public fun blankLine(): S {
        onContentAppended()
        ops += EmitterOp.BlankLine
        return self()
    }

    /** Appends raw text inline without parsing `%` placeholders or trailing newline. */
    public fun emitRaw(rawText: String): S {
        onContentAppended()
        appendRawOps(ops, rawText)
        return self()
    }

    /** Appends a [SymbolRef] inline (triggers automatic dependency collection). */
    public fun emitSymbol(ref: SymbolRef): S {
        onContentAppended()
        ops += EmitterOp.Symbol(ref)
        return self()
    }

    /** Appends formatted text inline without a trailing newline. */
    public fun emit(
        template: String,
        vararg args: Any,
    ): S {
        onContentAppended()
        emitTemplate(template, args)
        return self()
    }

    /** Appends a [CodeSnippet] inline without a trailing newline. */
    public fun emit(snippet: CodeSnippet): S {
        onContentAppended()
        emitSnippet(snippet)
        return self()
    }

    /**
     * Appends a formatted line followed by a newline.
     *
     * Unlike [blankLine], calling `line()` unconditionally emits a newline (useful for terminating
     * partial lines started with [emit] or [emitRaw]); use [blankLine] for collapsible vertical spacing.
     */
    public fun line(
        template: String = "",
        vararg args: Any,
    ): S {
        onContentAppended()
        if (template.isNotEmpty()) {
            emitTemplate(template, args)
        }
        ops += EmitterOp.NewLine
        return self()
    }

    /** Appends a [CodeSnippet] followed by a newline. */
    public fun line(snippet: CodeSnippet): S {
        onContentAppended()
        if (snippet.isNotEmpty()) {
            emitSnippet(snippet)
        }
        ops += EmitterOp.NewLine
        return self()
    }

    /**
     * Appends a multi-line text block (CRLF/CR normalized to LF) with placeholder expansion
     * and automatic indentation on every non-empty line.
     */
    public fun code(
        textBlock: String,
        vararg args: Any,
    ): S {
        onContentAppended()
        val normalized = KodegenInternal.normalizeLineEndings(textBlock).trimIndent()
        if (normalized.isEmpty()) return self()
        emitTemplate(normalized, args)
        ops += EmitterOp.NewLine
        return self()
    }

    /** Temporarily increases indentation by [levels] for the duration of [body]. */
    public fun indented(
        levels: Int = 1,
        body: S.() -> Unit,
    ): S {
        require(levels >= 1) { "levels must be >= 1, got $levels" }
        onContentAppended()
        ops += EmitterOp.Indent(+levels)
        try {
            self().body()
        } finally {
            ops += EmitterOp.Indent(-levels)
            onContentAppended()
        }
        return self()
    }

    /**
     * Formats [template] directly into a [String] without appending to this emitter.
     * Supports `%L`, `%S`, `%C` (without `%T`), positional forms, and `%%`.
     * (`%T` requires rendering through a [SymbolResolver].)
     */
    public fun format(
        template: String,
        vararg args: Any,
    ): String = formatTemplateString(template, args, ::quoteStringLiteral)

    protected fun render(
        resolver: SymbolResolver,
        preamble: String = "",
        beforeBody: String = "",
        epilogue: String = "",
        initialIndent: Int = 0,
    ): String =
        renderEmitterOps(
            ops = ops,
            indentUnit = indentUnit,
            resolver = resolver,
            preamble = preamble,
            beforeBody = beforeBody,
            epilogue = epilogue,
            initialIndent = initialIndent,
        )
}
