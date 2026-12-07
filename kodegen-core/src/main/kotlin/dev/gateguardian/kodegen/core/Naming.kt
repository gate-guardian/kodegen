package dev.gateguardian.kodegen.core

/**
 * Language-agnostic identifier casing conversions.
 */
public object Naming {
    private val WORD_SPLIT = Regex("[^A-Za-z0-9]+|(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])")

    public fun splitWords(input: String): List<String> = WORD_SPLIT.split(input.trim()).filter { it.isNotEmpty() }

    public fun toCamelCase(input: String): String {
        val words = splitWords(input)
        if (words.isEmpty()) return ""
        return buildString {
            words.forEachIndexed { idx, w ->
                val lower = w.lowercase()
                if (idx == 0) {
                    append(lower)
                } else {
                    append(lower.replaceFirstChar { it.uppercaseChar() })
                }
            }
        }
    }

    public fun toPascalCase(input: String): String =
        splitWords(input).joinToString("") { w ->
            w.lowercase().replaceFirstChar { it.uppercaseChar() }
        }

    public fun toSnakeCase(input: String): String = splitWords(input).joinToString("_") { it.lowercase() }

    public fun toScreamingSnakeCase(input: String): String = splitWords(input).joinToString("_") { it.uppercase() }
}
