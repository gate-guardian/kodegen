@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.core

internal sealed interface SnippetSegment {
    data class Raw(
        val text: String,
    ) : SnippetSegment

    data class Template(
        val template: String,
        val args: List<Any>,
    ) : SnippetSegment
}

/**
 * Immutable, composable template fragment holding raw text and/or parameterized template segments.
 *
 * Each template segment tracks its own placeholders independently, so positional (`%1T`) and
 * relative (`%T`) placeholders never conflict across composed snippets.
 */
public class CodeSnippet internal constructor(
    internal val segments: List<SnippetSegment>,
) {
    public fun isEmpty(): Boolean = segments.isEmpty()

    public fun isNotEmpty(): Boolean = segments.isNotEmpty()

    internal fun preview(): String {
        if (segments.isEmpty()) return "<empty snippet>"
        return buildString {
            for (seg in segments) {
                when (seg) {
                    is SnippetSegment.Raw -> append(seg.text)
                    is SnippetSegment.Template -> append(seg.template)
                }
            }
        }
    }

    override fun equals(other: Any?): Boolean = other is CodeSnippet && segments == other.segments

    override fun hashCode(): Int = segments.hashCode()

    override fun toString(): String = "CodeSnippet(segments=$segments)"

    public companion object {
        public val EMPTY: CodeSnippet = CodeSnippet(emptyList())

        /** Creates a literal [CodeSnippet] without parsing `%` placeholders. */
        public fun raw(text: String): CodeSnippet =
            if (text.isEmpty()) EMPTY else CodeSnippet(listOf(SnippetSegment.Raw(text)))

        /**
         * Creates a [CodeSnippet] from [template] and [args], validating placeholder syntax eagerly.
         */
        public fun of(
            template: String,
            vararg args: Any,
        ): CodeSnippet {
            if (template.isEmpty() && args.isEmpty()) return EMPTY
            validateSnippetTemplate(template, args)
            return CodeSnippet(listOf(SnippetSegment.Template(template, args.toList())))
        }
    }
}

@KodegenDsl
public class CodeSnippetBuilder {
    private val segments = mutableListOf<SnippetSegment>()

    /** Appends a formatted template segment (placeholder syntax is validated immediately). */
    public fun add(
        template: String,
        vararg args: Any,
    ): CodeSnippetBuilder {
        if (template.isEmpty() && args.isEmpty()) return this
        validateSnippetTemplate(template, args)
        segments += SnippetSegment.Template(template, args.toList())
        return this
    }

    /** Appends raw text without parsing `%` placeholders. */
    public fun addRaw(text: String): CodeSnippetBuilder {
        if (text.isNotEmpty()) {
            segments += SnippetSegment.Raw(text)
        }
        return this
    }

    /** Appends all segments of an existing [snippet]. */
    public fun add(snippet: CodeSnippet): CodeSnippetBuilder {
        segments += snippet.segments
        return this
    }

    internal fun build(): CodeSnippet = if (segments.isEmpty()) CodeSnippet.EMPTY else CodeSnippet(segments.toList())
}

/** Builds a [CodeSnippet] using [CodeSnippetBuilder]. */
public fun codeSnippet(block: CodeSnippetBuilder.() -> Unit): CodeSnippet = CodeSnippetBuilder().apply(block).build()

/**
 * Joins a sequence of [CodeSnippet]s with literal [separator], [prefix], and [suffix] (never parsed as templates).
 *
 * Consistent with [Iterable.joinToString], [CodeSnippet.EMPTY] elements still emit separators; filter with
 * `.filter(CodeSnippet::isNotEmpty)` beforehand if empty items should be omitted.
 */
public fun Iterable<CodeSnippet>.joinToSnippet(
    separator: String = ", ",
    prefix: String = "",
    suffix: String = "",
): CodeSnippet {
    val segments = mutableListOf<SnippetSegment>()
    if (prefix.isNotEmpty()) {
        segments += SnippetSegment.Raw(prefix)
    }
    var first = true
    for (snippet in this) {
        if (!first && separator.isNotEmpty()) {
            segments += SnippetSegment.Raw(separator)
        }
        first = false
        segments += snippet.segments
    }
    if (suffix.isNotEmpty()) {
        segments += SnippetSegment.Raw(suffix)
    }
    return if (segments.isEmpty()) CodeSnippet.EMPTY else CodeSnippet(segments)
}

internal fun validateSnippetTemplate(
    template: String,
    args: Array<out Any>,
) {
    parseTemplate(
        template = KodegenInternal.normalizeLineEndings(template),
        args = args,
        onPlaceholder = { kind, arg ->
            if (kind == PlaceholderKind.SNIPPET) {
                requireCodeSnippet(arg, template)
            }
        },
    )
}

internal fun requireCodeSnippet(
    arg: Any,
    template: String,
): CodeSnippet =
    arg as? CodeSnippet ?: throw IllegalArgumentException(
        "Placeholder '%C' expects CodeSnippet, got " +
            "${arg::class.qualifiedName ?: arg::class.java.name} in: $template",
    )
