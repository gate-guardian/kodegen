package dev.gateguardian.kodegen.core

@RequiresOptIn(
    message = "Internal kodegen cross-module helper; not part of the public DSL API.",
    level = RequiresOptIn.Level.ERROR,
)
@Retention(AnnotationRetention.BINARY)
public annotation class InternalKodegenApi

@InternalKodegenApi
public object KodegenInternal {
    private const val ASCII_CONTROL_LIMIT = 0x20
    private const val ASCII_DELETE = 0x7F

    public fun normalizeLineEndings(text: String): String = text.replace("\r\n", "\n").replace('\r', '\n')

    public fun splitLinesNormalized(lines: List<String>): List<String> =
        lines.flatMap { normalizeLineEndings(it).split('\n') }

    public fun sanitizeBlockCommentLine(line: String): String = line.replace("*/", "* /")

    public fun formatLineCommentHeader(comment: String): String {
        if (comment.isEmpty()) return ""
        return buildString {
            for (headerLine in normalizeLineEndings(comment).split('\n')) {
                if (headerLine.isEmpty()) append("//\n") else append("// ").append(headerLine).append('\n')
            }
        }
    }

    public fun formatBlockCommentHeader(comment: String): String =
        if (comment.isEmpty()) {
            ""
        } else {
            val lines = normalizeLineEndings(comment).split('\n').map(::sanitizeBlockCommentLine)
            if (lines.size == 1) {
                "/* ${lines.first()} */\n"
            } else {
                buildString {
                    append("/*\n")
                    for (l in lines) {
                        if (l.isEmpty()) append(" *\n") else append(" * ").append(l).append('\n')
                    }
                    append(" */\n")
                }
            }
        }

    public fun quoteStringLiteral(
        value: String,
        escapeDollar: Boolean = false,
        escapeBackspace: Boolean = true,
        escapeFormFeed: Boolean = true,
        escapeNullAsZero: Boolean = false,
        formatControlChar: (Int) -> String,
    ): String =
        buildString(value.length + 2) {
            append('"')
            for (ch in value) {
                val escaped =
                    commonEscape(ch, escapeDollar, escapeBackspace, escapeFormFeed, escapeNullAsZero)
                if (escaped != null) {
                    append(escaped)
                } else {
                    val code = ch.code
                    if (code < ASCII_CONTROL_LIMIT || code == ASCII_DELETE) {
                        append(formatControlChar(code))
                    } else {
                        append(ch)
                    }
                }
            }
            append('"')
        }

    private fun commonEscape(
        ch: Char,
        escapeDollar: Boolean,
        escapeBackspace: Boolean,
        escapeFormFeed: Boolean,
        escapeNullAsZero: Boolean,
    ): String? =
        when (ch) {
            '\\' -> "\\\\"
            '"' -> "\\\""
            '\n' -> "\\n"
            '\r' -> "\\r"
            '\t' -> "\\t"
            else -> optionalEscape(ch, escapeDollar, escapeBackspace, escapeFormFeed, escapeNullAsZero)
        }

    private fun optionalEscape(
        ch: Char,
        escapeDollar: Boolean,
        escapeBackspace: Boolean,
        escapeFormFeed: Boolean,
        escapeNullAsZero: Boolean,
    ): String? =
        when {
            ch == '$' && escapeDollar -> "\\$"
            ch == '\b' && escapeBackspace -> "\\b"
            ch == '\u000C' && escapeFormFeed -> "\\f"
            ch == '\u0000' && escapeNullAsZero -> "\\0"
            else -> null
        }
}
