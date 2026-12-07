package dev.gateguardian.kodegen.core

internal inline fun parseTemplate(
    template: String,
    args: Array<out Any>,
    onChar: (Char) -> Unit = {},
    onPlaceholder: (Char, Any) -> Unit,
) {
    val state = TemplateScanState(template, args)
    var i = 0
    while (i < template.length) {
        val ch = template[i]
        if (ch != '%') {
            onChar(ch)
            i++
        } else {
            i = handlePercentEscape(state, i, onChar, onPlaceholder)
        }
    }
    validateTemplateArguments(state)
}

internal inline fun handlePercentEscape(
    state: TemplateScanState,
    percentIndex: Int,
    onChar: (Char) -> Unit,
    onPlaceholder: (Char, Any) -> Unit,
): Int {
    val template = state.template
    require(percentIndex + 1 < template.length) { "Dangling '%' in template: $template" }
    val next = template[percentIndex + 1]
    return when {
        next == '%' -> {
            onChar('%')
            percentIndex + 2
        }

        next.isDigit() -> {
            parsePositionalPlaceholder(state, percentIndex, onPlaceholder)
        }

        else -> {
            parseRelativePlaceholder(state, next, onPlaceholder)
            percentIndex + 2
        }
    }
}

internal inline fun parsePositionalPlaceholder(
    state: TemplateScanState,
    percentIndex: Int,
    onPlaceholder: (Char, Any) -> Unit,
): Int {
    val template = state.template
    require(!state.usedRelative) { "Cannot mix positional and relative placeholders in: $template" }
    state.usedPositional = true

    var j = percentIndex + 1
    while (j < template.length && template[j].isDigit()) j++
    require(j < template.length) { "Dangling '%' positional index in template: $template" }

    val idx1 =
        template.substring(percentIndex + 1, j).toIntOrNull()
            ?: throw IllegalArgumentException("Invalid positional index in template: $template")
    require(idx1 in 1..state.args.size) {
        "Positional placeholder '%$idx1' out of range [1..${state.args.size}] in: $template"
    }
    state.usedMask[idx1 - 1] = true
    val code = template[j]
    onPlaceholder(code, state.args[idx1 - 1])
    return j + 1
}

internal inline fun parseRelativePlaceholder(
    state: TemplateScanState,
    code: Char,
    onPlaceholder: (Char, Any) -> Unit,
) {
    val template = state.template
    require(!state.usedPositional) { "Cannot mix positional and relative placeholders in: $template" }
    state.usedRelative = true
    val idx = state.relativeIdx
    require(idx < state.args.size) {
        "Missing argument for '%$code' at index $idx in: $template"
    }
    state.relativeIdx++
    onPlaceholder(code, state.args[idx])
}

internal fun validateTemplateArguments(state: TemplateScanState) {
    if (state.usedPositional) {
        for (k in state.usedMask.indices) {
            require(state.usedMask[k]) {
                "Unused positional template argument at index ${k + 1} for: ${state.template}"
            }
        }
    } else if (state.relativeIdx < state.args.size) {
        throw IllegalArgumentException(
            "Unused template arguments (${state.args.size - state.relativeIdx} extra) for: ${state.template}",
        )
    }
}
