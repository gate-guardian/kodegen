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
    formatTemplateInto(sb, template, args, quoteStringLiteral)
    return sb.toString()
}

private fun formatTemplateInto(
    sb: StringBuilder,
    template: String,
    args: Array<out Any>,
    quoteStringLiteral: (String) -> String,
) {
    parseTemplate(
        template = template,
        args = args,
        onChar = { sb.append(it) },
        onPlaceholder = { kind, arg ->
            when (kind) {
                PlaceholderKind.LITERAL -> {
                    sb.append(arg.toString())
                }

                PlaceholderKind.STRING -> {
                    sb.append(quoteStringLiteral(arg.toString()))
                }

                PlaceholderKind.SNIPPET -> {
                    val snippet = requireCodeSnippet(arg, template)
                    for (seg in snippet.segments) {
                        when (seg) {
                            is SnippetSegment.Raw -> {
                                sb.append(seg.text)
                            }

                            is SnippetSegment.Template -> {
                                formatTemplateInto(
                                    sb,
                                    seg.template,
                                    seg.args.toTypedArray(),
                                    quoteStringLiteral,
                                )
                            }
                        }
                    }
                }

                PlaceholderKind.TYPE -> {
                    throw IllegalArgumentException(
                        "Placeholder '%T' is not supported in format(); " +
                            "use emit/line/stmt/code for symbol resolution in: $template",
                    )
                }
            }
        },
    )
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
        onPlaceholder = { kind, arg ->
            when (kind) {
                PlaceholderKind.LITERAL -> {
                    for (c in KodegenInternal.normalizeLineEndings(arg.toString())) {
                        appendNormalizedChar(ops, textBuf, c, ::flushText)
                    }
                }

                PlaceholderKind.STRING -> {
                    textBuf.append(quoteStringLiteral(arg.toString()))
                }

                PlaceholderKind.TYPE -> {
                    flushText()
                    ops += EmitterOp.Symbol(coerceSymbol(arg))
                }

                PlaceholderKind.SNIPPET -> {
                    val snippet = requireCodeSnippet(arg, template)
                    flushText()
                    emitSnippetOps(ops, snippet, coerceSymbol, quoteStringLiteral)
                }
            }
        },
    )
    flushText()
}

internal fun emitSnippetOps(
    ops: MutableList<EmitterOp>,
    snippet: CodeSnippet,
    coerceSymbol: (Any) -> SymbolRef,
    quoteStringLiteral: (String) -> String,
) {
    for (seg in snippet.segments) {
        when (seg) {
            is SnippetSegment.Raw -> {
                appendRawOps(ops, seg.text)
            }

            is SnippetSegment.Template -> {
                emitTemplateOps(
                    ops = ops,
                    template = seg.template,
                    args = seg.args.toTypedArray(),
                    coerceSymbol = coerceSymbol,
                    quoteStringLiteral = quoteStringLiteral,
                )
            }
        }
    }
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
