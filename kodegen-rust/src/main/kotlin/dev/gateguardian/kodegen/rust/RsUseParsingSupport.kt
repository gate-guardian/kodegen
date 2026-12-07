package dev.gateguardian.kodegen.rust

private const val ALIAS_SEPARATOR = " as "

internal fun extractExplicitUseBindings(usePath: String): List<Pair<String, String>> {
    val clean =
        usePath
            .trim()
            .removePrefix("use ")
            .removeSuffix(";")
            .trim()
    return when {
        clean.isEmpty() -> emptyList()
        clean.indexOf('{') >= 0 && clean.endsWith("}") -> extractBracedUseBindings(clean)
        else -> extractSingleUseBinding(clean, prefix = "")
    }
}

private fun extractBracedUseBindings(clean: String): List<Pair<String, String>> {
    val braceIdx = clean.indexOf('{')
    val prefix = clean.substring(0, braceIdx).trim().removeSuffix("::")
    val inner = clean.substring(braceIdx + 1, clean.length - 1)
    return splitTopLevelCommas(inner).flatMap { extractSingleUseBinding(it.trim(), prefix) }
}

private fun extractSingleUseBinding(
    item: String,
    prefix: String,
): List<Pair<String, String>> {
    if (item.isEmpty() || item == "*") return emptyList()
    val (targetPart, aliasPart) = splitAlias(item)
    return if (aliasPart == "_" || targetPart.endsWith("::*") || targetPart == "*") {
        emptyList()
    } else {
        resolveTargetBinding(targetPart, aliasPart, prefix)
    }
}

private fun resolveTargetBinding(
    targetPart: String,
    aliasPart: String?,
    prefix: String,
): List<Pair<String, String>> =
    when {
        targetPart == "self" && prefix.isNotEmpty() -> {
            val ident = aliasPart ?: prefix.substringAfterLast("::")
            if (ident.isEmpty()) emptyList() else listOf(ident to prefix)
        }

        '{' in targetPart -> {
            val full = if (prefix.isEmpty()) targetPart else "$prefix::$targetPart"
            extractExplicitUseBindings(full)
        }

        else -> {
            val full = if (prefix.isEmpty()) targetPart else "$prefix::$targetPart"
            val ident = aliasPart ?: targetPart.substringAfterLast("::")
            if (ident.isEmpty() || ident == "*") emptyList() else listOf(ident to full)
        }
    }

private fun splitAlias(expr: String): Pair<String, String?> {
    val idx = expr.lastIndexOf(ALIAS_SEPARATOR)
    return if (idx < 0) {
        expr.trim() to null
    } else {
        expr.substring(0, idx).trim() to expr.substring(idx + ALIAS_SEPARATOR.length).trim()
    }
}

private fun splitTopLevelCommas(text: String): List<String> {
    val parts = mutableListOf<String>()
    var depth = 0
    var start = 0
    for (i in text.indices) {
        when (text[i]) {
            '{' -> {
                depth++
            }

            '}' -> {
                if (depth > 0) depth--
            }

            ',' -> {
                if (depth == 0) {
                    parts += text.substring(start, i)
                    start = i + 1
                }
            }
        }
    }
    parts += text.substring(start)
    return parts
}
