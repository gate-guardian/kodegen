@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal

/**
 * C11/C23 lexical helpers: keyword escaping and C string literal quoting.
 */
public object CSyntax {
    public val KEYWORDS: Set<String> =
        setOf(
            "auto",
            "break",
            "case",
            "char",
            "const",
            "continue",
            "default",
            "do",
            "double",
            "else",
            "enum",
            "extern",
            "float",
            "for",
            "goto",
            "if",
            "inline",
            "int",
            "long",
            "register",
            "restrict",
            "return",
            "short",
            "signed",
            "sizeof",
            "static",
            "struct",
            "switch",
            "typedef",
            "union",
            "unsigned",
            "void",
            "volatile",
            "while",
            "alignas",
            "alignof",
            "bool",
            "constexpr",
            "false",
            "nullptr",
            "static_assert",
            "thread_local",
            "true",
            "typeof",
            "typeof_unqual",
            "_Alignas",
            "_Alignof",
            "_Atomic",
            "_BitInt",
            "_Bool",
            "_Complex",
            "_Decimal128",
            "_Decimal32",
            "_Decimal64",
            "_Generic",
            "_Imaginary",
            "_Noreturn",
            "_Static_assert",
            "_Thread_local",
        )

    public fun escapeIdent(ident: String): String = if (ident in KEYWORDS) "${ident}_" else ident

    public fun quoteString(value: String): String =
        KodegenInternal.quoteStringLiteral(value) { code ->
            "\\${code.toString(OCTAL_RADIX).padStart(OCTAL_ESCAPE_WIDTH, '0')}"
        }

    private const val OCTAL_RADIX = 8
    private const val OCTAL_ESCAPE_WIDTH = 3
}
