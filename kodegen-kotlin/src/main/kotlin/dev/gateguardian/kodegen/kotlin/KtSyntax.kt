@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal

/**
 * Kotlin lexical helpers: hard keyword backtick escaping and Kotlin string literal quoting.
 */
public object KtSyntax {
    /** Kotlin hard keywords that require backtick escaping when used as identifiers. */
    public val KEYWORDS: Set<String> =
        setOf(
            "as",
            "break",
            "class",
            "continue",
            "do",
            "else",
            "false",
            "for",
            "fun",
            "if",
            "in",
            "interface",
            "is",
            "null",
            "object",
            "package",
            "return",
            "super",
            "this",
            "throw",
            "true",
            "try",
            "typealias",
            "typeof",
            "val",
            "var",
            "when",
            "while",
        )

    public fun escapeIdent(ident: String): String = if (ident in KEYWORDS) "`$ident`" else ident

    public fun quoteString(value: String): String =
        KodegenInternal.quoteStringLiteral(
            value = value,
            escapeDollar = true,
            escapeBackspace = true,
            escapeFormFeed = false,
        ) { code ->
            "\\u${code.toString(HEX_RADIX).padStart(UNICODE_ESCAPE_WIDTH, '0')}"
        }

    private const val HEX_RADIX = 16
    private const val UNICODE_ESCAPE_WIDTH = 4
}
