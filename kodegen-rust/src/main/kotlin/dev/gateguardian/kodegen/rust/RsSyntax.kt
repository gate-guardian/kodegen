@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.rust

import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal

/**
 * Rust 2021/2024 lexical helpers: keyword escaping (`r#`) and Rust string literal quoting.
 */
public object RsSyntax {
    public val RAW_ESCAPABLE_KEYWORDS: Set<String> =
        setOf(
            "as",
            "async",
            "await",
            "break",
            "const",
            "continue",
            "dyn",
            "else",
            "enum",
            "extern",
            "false",
            "fn",
            "for",
            "gen",
            "if",
            "impl",
            "in",
            "let",
            "loop",
            "match",
            "mod",
            "move",
            "mut",
            "pub",
            "ref",
            "return",
            "static",
            "struct",
            "trait",
            "true",
            "try",
            "type",
            "unsafe",
            "use",
            "where",
            "while",
            "abstract",
            "become",
            "box",
            "do",
            "final",
            "macro",
            "override",
            "priv",
            "typeof",
            "unsized",
            "virtual",
            "yield",
        )

    public val NON_RAW_KEYWORDS: Set<String> = setOf("self", "Self", "super", "crate")

    public fun escapeIdent(ident: String): String =
        when (ident) {
            in NON_RAW_KEYWORDS -> "${ident}_"
            in RAW_ESCAPABLE_KEYWORDS -> "r#$ident"
            else -> ident
        }

    public fun quoteString(value: String): String =
        KodegenInternal.quoteStringLiteral(
            value = value,
            escapeDollar = false,
            escapeBackspace = false,
            escapeFormFeed = false,
            escapeNullAsZero = true,
        ) { code ->
            "\\u{${code.toString(HEX_RADIX)}}"
        }

    private const val HEX_RADIX = 16
}
