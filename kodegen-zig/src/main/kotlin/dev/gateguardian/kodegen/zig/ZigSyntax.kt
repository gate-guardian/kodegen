@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.zig

import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal

/**
 * Zig 0.14/0.15 lexical helpers: `@"..."` keyword escaping and Zig string literal quoting.
 */
public object ZigSyntax {
    public val KEYWORDS: Set<String> =
        setOf(
            "addrspace",
            "align",
            "allowzero",
            "and",
            "anyframe",
            "anytype",
            "asm",
            "async",
            "await",
            "break",
            "callconv",
            "catch",
            "comptime",
            "const",
            "continue",
            "defer",
            "else",
            "enum",
            "errdefer",
            "error",
            "export",
            "extern",
            "fn",
            "for",
            "if",
            "inline",
            "linksection",
            "noalias",
            "noinline",
            "nosuspend",
            "opaque",
            "or",
            "orelse",
            "packed",
            "pub",
            "resume",
            "return",
            "struct",
            "suspend",
            "switch",
            "test",
            "threadlocal",
            "try",
            "union",
            "unreachable",
            "usingnamespace",
            "var",
            "volatile",
            "while",
        )

    private fun isIdentStart(ch: Char): Boolean = ch == '_' || ch in 'A'..'Z' || ch in 'a'..'z'

    private fun isIdentContinue(ch: Char): Boolean = isIdentStart(ch) || ch in '0'..'9'

    private fun isSimpleIdent(ident: String): Boolean =
        ident.isNotEmpty() &&
            isIdentStart(ident[0]) &&
            (1 until ident.length).all { isIdentContinue(ident[it]) }

    public fun escapeIdent(ident: String): String {
        require(ident.isNotEmpty()) { "Zig identifier must not be empty" }
        require('\u0000' !in ident) { "Zig identifier must not contain NUL bytes" }
        return if (ident in KEYWORDS || !isSimpleIdent(ident)) "@${quoteString(ident)}" else ident
    }

    public fun quoteString(value: String): String =
        KodegenInternal.quoteStringLiteral(
            value = value,
            escapeDollar = false,
            escapeBackspace = false,
            escapeFormFeed = false,
            escapeNullAsZero = false,
        ) { code ->
            "\\x${code.toString(HEX_RADIX).padStart(HEX_ESCAPE_WIDTH, '0')}"
        }

    private const val HEX_RADIX = 16
    private const val HEX_ESCAPE_WIDTH = 2
}
