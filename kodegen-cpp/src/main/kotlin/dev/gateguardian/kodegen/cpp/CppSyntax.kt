@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal

/**
 * C++20/23 lexical helpers: keyword escaping and C++ string literal quoting.
 */
public object CppSyntax {
    public val KEYWORDS: Set<String> =
        setOf(
            "alignas",
            "alignof",
            "and",
            "and_eq",
            "asm",
            "atomic_cancel",
            "atomic_commit",
            "atomic_noexcept",
            "auto",
            "bitand",
            "bitor",
            "bool",
            "break",
            "case",
            "catch",
            "char",
            "char8_t",
            "char16_t",
            "char32_t",
            "class",
            "compl",
            "concept",
            "const",
            "consteval",
            "constexpr",
            "constinit",
            "const_cast",
            "continue",
            "co_await",
            "co_return",
            "co_yield",
            "decltype",
            "default",
            "delete",
            "do",
            "double",
            "dynamic_cast",
            "else",
            "enum",
            "explicit",
            "export",
            "extern",
            "false",
            "float",
            "for",
            "friend",
            "goto",
            "if",
            "inline",
            "int",
            "long",
            "mutable",
            "namespace",
            "new",
            "noexcept",
            "not",
            "not_eq",
            "nullptr",
            "operator",
            "or",
            "or_eq",
            "private",
            "protected",
            "public",
            "reflexpr",
            "register",
            "reinterpret_cast",
            "requires",
            "return",
            "short",
            "signed",
            "sizeof",
            "static",
            "static_assert",
            "static_cast",
            "struct",
            "switch",
            "synchronized",
            "template",
            "this",
            "thread_local",
            "throw",
            "true",
            "try",
            "typedef",
            "typeid",
            "typename",
            "union",
            "unsigned",
            "using",
            "virtual",
            "void",
            "volatile",
            "wchar_t",
            "while",
            "xor",
            "xor_eq",
        )

    public fun escapeIdent(ident: String): String = if (ident in KEYWORDS) "${ident}_" else ident

    public fun quoteString(value: String): String =
        KodegenInternal.quoteStringLiteral(value) { code ->
            "\\${code.toString(OCTAL_RADIX).padStart(OCTAL_ESCAPE_WIDTH, '0')}"
        }

    private const val OCTAL_RADIX = 8
    private const val OCTAL_ESCAPE_WIDTH = 3
}
