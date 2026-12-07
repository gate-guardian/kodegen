@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.core

private const val INITIAL_RENDER_CAPACITY_MULTIPLIER = 16
private const val FORMAT_EXTRA_CAPACITY = 16
private const val BLANK_LINE_SUFFIX_LEN = 2

internal sealed interface EmitterOp {
    data class Text(
        val value: String,
    ) : EmitterOp

    data class Symbol(
        val ref: SymbolRef,
    ) : EmitterOp

    data class Indent(
        val delta: Int,
    ) : EmitterOp

    data object NewLine : EmitterOp

    data object BlankLine : EmitterOp

    data class UnindentedLine(
        val value: String,
    ) : EmitterOp

    data class Dependency(
        val ref: SymbolRef,
    ) : EmitterOp
}

internal fun formatTemplateString(
    template: String,
    args: Array<out Any>,
    quoteStringLiteral: (String) -> String,
): String {
    val sb = StringBuilder(template.length + FORMAT_EXTRA_CAPACITY)
    parseTemplate(
        template = template,
        args = args,
        onChar = { sb.append(it) },
        onPlaceholder = { code, arg ->
            when (code) {
                'L' -> sb.append(arg.toString())

                'S' -> sb.append(quoteStringLiteral(arg.toString()))

                'T' -> throw IllegalArgumentException(
                    "Placeholder '%T' is not supported in format(); " +
                        "use emit/line/stmt/code for symbol resolution in: $template",
                )

                else -> throw IllegalArgumentException(
                    "Unknown placeholder '%$code' in format() (supported: %L, %S, %%): $template",
                )
            }
        },
    )
    return sb.toString()
}

internal fun renderEmitterOps(
    ops: List<EmitterOp>,
    indentUnit: String,
    resolver: SymbolResolver,
    preamble: String,
    beforeBody: String,
    epilogue: String,
    initialIndent: Int,
): String {
    require(initialIndent >= 0) { "initialIndent must be >= 0, got $initialIndent" }
    for (op in ops) {
        when (op) {
            is EmitterOp.Symbol -> {
                resolver.record(op.ref)
            }

            is EmitterOp.Dependency -> {
                resolver.record(op.ref)
            }

            else -> {}
        }
    }
    resolver.finalizeResolution()

    val capacity = ops.size * INITIAL_RENDER_CAPACITY_MULTIPLIER + preamble.length + beforeBody.length + epilogue.length
    val out = StringBuilder(capacity)
    out.append(preamble)
    resolver.emitHeader(out)
    out.append(beforeBody)

    val state = RenderCursor(out, out.length, initialIndent, indentUnit)
    for (op in ops) {
        state.applyOp(op, resolver)
    }
    out.append(epilogue)
    return out.toString()
}

private class RenderCursor(
    private val out: StringBuilder,
    private val bodyStart: Int,
    initialIndent: Int,
    private val indentUnit: String,
) {
    private var indentLevel = initialIndent
    private var atLineStart = true

    fun applyOp(
        op: EmitterOp,
        resolver: SymbolResolver,
    ) {
        when (op) {
            is EmitterOp.Text -> {
                emitIndented(op.value)
            }

            is EmitterOp.Symbol -> {
                emitIndented(resolver.renderSymbol(op.ref))
            }

            is EmitterOp.Indent -> {
                indentLevel = (indentLevel + op.delta).coerceAtLeast(0)
            }

            EmitterOp.NewLine -> {
                appendNewLine()
            }

            EmitterOp.BlankLine -> {
                appendBlankLine()
            }

            is EmitterOp.UnindentedLine -> {
                appendUnindentedLine(op.value)
            }

            is EmitterOp.Dependency -> {}
        }
    }

    private fun emitIndented(text: String) {
        if (text.isEmpty()) return
        if (atLineStart) {
            repeat(indentLevel) { out.append(indentUnit) }
            atLineStart = false
        }
        out.append(text)
    }

    private fun appendNewLine() {
        out.append('\n')
        atLineStart = true
    }

    private fun appendBlankLine() {
        if (out.length <= bodyStart) return
        if (!atLineStart) {
            out.append('\n')
            atLineStart = true
        }
        val len = out.length
        val endsWithBlankLine =
            len >= bodyStart + BLANK_LINE_SUFFIX_LEN &&
                out[len - 1] == '\n' &&
                out[len - BLANK_LINE_SUFFIX_LEN] == '\n'
        if (!endsWithBlankLine) {
            out.append('\n')
        }
    }

    private fun appendUnindentedLine(value: String) {
        if (!atLineStart) {
            out.append('\n')
        }
        out.append(value).append('\n')
        atLineStart = true
    }
}

internal fun emitTemplateOps(
    ops: MutableList<EmitterOp>,
    template: String,
    args: Array<out Any>,
    coerceSymbol: (Any) -> SymbolRef,
    quoteStringLiteral: (String) -> String,
) {
    val textBuf = StringBuilder()

    fun flushText() {
        if (textBuf.isNotEmpty()) {
            ops += EmitterOp.Text(textBuf.toString())
            textBuf.clear()
        }
    }

    parseTemplate(
        template = KodegenInternal.normalizeLineEndings(template),
        args = args,
        onChar = { ch -> appendNormalizedChar(ops, textBuf, ch, ::flushText) },
        onPlaceholder = { code, arg ->
            when (code) {
                'L' -> {
                    for (c in KodegenInternal.normalizeLineEndings(arg.toString())) {
                        appendNormalizedChar(ops, textBuf, c, ::flushText)
                    }
                }

                'S' -> {
                    textBuf.append(quoteStringLiteral(arg.toString()))
                }

                'T' -> {
                    flushText()
                    ops += EmitterOp.Symbol(coerceSymbol(arg))
                }

                else -> {
                    throw IllegalArgumentException("Unknown placeholder '%$code' in: $template")
                }
            }
        },
    )
    flushText()
}

private fun appendNormalizedChar(
    ops: MutableList<EmitterOp>,
    textBuf: StringBuilder,
    ch: Char,
    flushText: () -> Unit,
) {
    if (ch == '\n') {
        flushText()
        ops += EmitterOp.NewLine
    } else {
        textBuf.append(ch)
    }
}

internal fun appendRawOps(
    ops: MutableList<EmitterOp>,
    rawText: String,
) {
    if (rawText.isEmpty()) return
    val normalized = KodegenInternal.normalizeLineEndings(rawText)
    var start = 0
    while (true) {
        val nl = normalized.indexOf('\n', start)
        if (nl < 0) {
            if (start < normalized.length) {
                ops += EmitterOp.Text(normalized.substring(start))
            }
            break
        }
        if (nl > start) {
            ops += EmitterOp.Text(normalized.substring(start, nl))
        }
        ops += EmitterOp.NewLine
        start = nl + 1
    }
}
