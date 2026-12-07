@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal

/**
 * Java lexical helpers: keyword escaping and Java string literal quoting.
 */
public object JavaSyntax {
    public val KEYWORDS: Set<String> =
        setOf(
            "abstract",
            "assert",
            "boolean",
            "break",
            "byte",
            "case",
            "catch",
            "char",
            "class",
            "const",
            "continue",
            "default",
            "do",
            "double",
            "else",
            "enum",
            "extends",
            "final",
            "finally",
            "float",
            "for",
            "goto",
            "if",
            "implements",
            "import",
            "instanceof",
            "int",
            "interface",
            "long",
            "native",
            "new",
            "package",
            "private",
            "protected",
            "public",
            "return",
            "short",
            "static",
            "strictfp",
            "super",
            "switch",
            "synchronized",
            "this",
            "throw",
            "throws",
            "transient",
            "try",
            "void",
            "volatile",
            "while",
            "true",
            "false",
            "null",
            "_",
        )

    /**
     * JLS §3.8 restricted type identifiers: disallowed as class, interface, enum, record,
     * and type-parameter names, while still legal as field, parameter, method, or variable names.
     */
    public val RESTRICTED_TYPE_IDENTIFIERS: Set<String> =
        setOf(
            "permits",
            "record",
            "sealed",
            "var",
            "yield",
        )

    /** Escapes reserved Java keywords and literals (suitable for fields, parameters, methods, and variables). */
    public fun escapeIdent(ident: String): String = if (ident in KEYWORDS) "${ident}_" else ident

    /**
     * Escapes both reserved Java keywords and JLS §3.8 [RESTRICTED_TYPE_IDENTIFIERS]
     * (suitable for type declarations, constructors, type parameters, and `.java` file stems).
     */
    public fun escapeTypeIdent(ident: String): String =
        if (ident in KEYWORDS || ident in RESTRICTED_TYPE_IDENTIFIERS) "${ident}_" else ident

    public fun quoteString(value: String): String =
        KodegenInternal.quoteStringLiteral(value) { code ->
            "\\u${code.toString(HEX_RADIX).padStart(UNICODE_ESCAPE_WIDTH, '0')}"
        }

    private const val HEX_RADIX = 16
    private const val UNICODE_ESCAPE_WIDTH = 4
}
