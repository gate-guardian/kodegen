@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.core.BraceEmitter
import dev.gateguardian.kodegen.core.CodeSnippet
import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal
import dev.gateguardian.kodegen.core.SourceFile
import dev.gateguardian.kodegen.core.SymbolRef

private val C_IDENTIFIER_REGEX = Regex("^[A-Za-z_][A-Za-z0-9_]*$")

/**
 * Structured C11 source and header emitter.
 */
public class CEmitter(
    internal val resolver: CIncludeResolver = CIncludeResolver(),
    public val pointerStyle: CPointerStyle = CPointerStyle.ATTACH_NAME,
    indentUnit: String = "    ",
) : BraceEmitter<CEmitter>(indentUnit) {
    internal var fileHeaderText: String? = null

    override fun coerceSymbol(arg: Any): SymbolRef = CType.coerce(arg)

    override fun quoteStringLiteral(value: String): String = CSyntax.quoteString(value)

    public fun fileHeader(comment: String): CEmitter {
        this.fileHeaderText = comment
        return self()
    }

    public fun requireSystemHeader(header: String): CEmitter {
        resolver.addSystemHeader(header)
        return self()
    }

    public fun requireLocalHeader(header: String): CEmitter {
        resolver.addLocalHeader(header)
        return self()
    }

    /** Registers a `#define` emitted before auto-resolved `#include` directives. */
    public fun requirePreIncludeDefine(
        name: String,
        value: String? = null,
    ): CEmitter {
        resolver.addPreIncludeDefine(name, value)
        return self()
    }

    public fun doc(vararg lines: String): CEmitter = doc(lines.asList())

    public fun doc(lines: List<String>): CEmitter = emitBlockComment(lines)

    /** Manual inline `#ifndef` guard for free-form [cFile] emission. */
    public fun includeGuard(
        guard: String,
        body: CEmitter.() -> Unit,
    ): CEmitter {
        unindentedRawLine("#ifndef $guard")
        unindentedRawLine("#define $guard")
        blankLine()
        self().body()
        blankLine()
        return unindentedRawLine("#endif /* $guard */")
    }

    /** Manual inline `#include <header>` for free-form [cFile] emission. */
    public fun includeSystem(header: String): CEmitter = unindentedRawLine("#include <$header>")

    /** Manual inline `#include "header"` for free-form [cFile] emission. */
    public fun includeLocal(header: String): CEmitter = unindentedRawLine("#include \"$header\"")

    /** Manual inline `extern "C"` wrapper for free-form [cFile] emission. */
    public fun externC(body: CEmitter.() -> Unit): CEmitter {
        unindentedRawLine("#ifdef __cplusplus")
        unindentedRawLine("""extern "C" {""")
        unindentedRawLine("#endif")
        blankLine()
        self().body()
        blankLine()
        unindentedRawLine("#ifdef __cplusplus")
        unindentedRawLine("""} /* extern "C" */""")
        return unindentedRawLine("#endif")
    }

    public fun define(
        name: String,
        value: String? = null,
    ): CEmitter = if (value == null) unindentedRawLine("#define $name") else unindentedRawLine("#define $name $value")

    public fun voidUnused(vararg names: String): CEmitter {
        for (n in names) stmt("(void)%L", CSyntax.escapeIdent(n))
        return self()
    }

    public fun label(name: String): CEmitter = unindentedRawLine("${CSyntax.escapeIdent(name)}:")

    public fun gotoLabel(name: String): CEmitter = stmt("goto %L", CSyntax.escapeIdent(name))

    public fun typedef(
        type: CType,
        alias: String,
    ): CEmitter {
        emitRaw("typedef ")
        emitDeclarator(type, CSyntax.escapeIdent(alias))
        return rawLine(";")
    }

    public fun typedef(
        type: String,
        alias: String,
    ): CEmitter = typedef(CType.raw(type), alias)

    public fun struct(
        name: String,
        typedefName: String = name,
        spec: CStructSpec.() -> Unit,
    ): CEmitter = emitCompositeDecl(CCompositeKind.STRUCT, name, typedefName, CStructSpec().apply(spec))

    public fun union(
        name: String,
        typedefName: String = name,
        spec: CUnionSpec.() -> Unit,
    ): CEmitter = emitCompositeDecl(CCompositeKind.UNION, name, typedefName, CUnionSpec().apply(spec))

    /** Emits a local anonymous union variable (`union { ... } varName;`) for type-punning casts. */
    public fun unionVar(
        varName: String,
        spec: CUnionSpec.() -> Unit,
    ): CEmitter {
        val safeVar = CSyntax.escapeIdent(varName)
        val built = CUnionSpec().apply(spec)
        val attrPart = if (built.attributes.isEmpty()) "" else " ${built.attributes.joinToString(" ")}"
        built.packAlignment?.let { unindentedRawLine("#pragma pack(push, $it)") }
        rawLine("union$attrPart {")
        emitCompositeFields(built.fields)
        rawLine("} $safeVar;")
        built.packAlignment?.let { unindentedRawLine("#pragma pack(pop)") }
        return self()
    }

    /**
     * Emits a compile-time assertion. Defaults to `static_assert(...)` with automatic `<assert.h>`
     * inclusion (compatible with both C11 and C++ headers); pass [keyword] such as `"_Static_assert"`
     * or a project macro to customize without adding `<assert.h>`.
     */
    public fun staticAssert(
        conditionTemplate: String,
        message: String,
        vararg args: Any,
        keyword: String = "static_assert",
    ): CEmitter {
        beginStaticAssert(keyword)
        emit(conditionTemplate, *args)
        return rawLine(", ${CSyntax.quoteString(message)});")
    }

    public fun staticAssert(
        condition: CodeSnippet,
        message: String,
        keyword: String = "static_assert",
    ): CEmitter {
        beginStaticAssert(keyword)
        emit(condition)
        return rawLine(", ${CSyntax.quoteString(message)});")
    }

    private fun beginStaticAssert(keyword: String) {
        require(keyword.isNotBlank()) { "staticAssert keyword must not be blank" }
        require(C_IDENTIFIER_REGEX.matches(keyword)) {
            "staticAssert keyword must be a valid C identifier: '$keyword'"
        }
        if (keyword == "static_assert") {
            requireSystemHeader("assert.h")
        }
        emitRaw("$keyword(")
    }

    public fun enum(
        name: String,
        typedefName: String = name,
        spec: CEnumSpec.() -> Unit,
    ): CEmitter {
        val safeName = CSyntax.escapeIdent(name)
        val safeTypedef = CSyntax.escapeIdent(typedefName)
        val built = CEnumSpec().apply(spec)
        rawLine("typedef enum $safeName {")
        indented {
            built.entries.forEachIndexed { idx, (entryName, value) ->
                val safeEntry = CSyntax.escapeIdent(entryName)
                val comma = if (idx < built.entries.lastIndex) "," else ""
                if (value == null) rawLine("$safeEntry$comma") else rawLine("$safeEntry = $value$comma")
            }
        }
        return rawLine("} $safeTypedef;")
    }

    public fun function(
        name: String,
        returnType: CType,
        exportMacro: String = "",
        body: CEmitter.() -> Unit,
    ): CEmitter {
        emitSignature(
            exportMacro = exportMacro,
            callingConvention = "",
            isStatic = false,
            isInline = false,
            returnType = returnType,
            name = name,
            params = emptyList(),
            multilineParams = false,
        )
        emitRaw(" ")
        return bodyBlock(body)
    }

    public fun function(
        name: String,
        returnType: String,
        exportMacro: String = "",
        body: CEmitter.() -> Unit,
    ): CEmitter = function(name, CType.raw(returnType), exportMacro, body)

    public fun function(
        name: String,
        spec: CFuncSpec.() -> Unit,
    ): CEmitter {
        val built = CFuncSpec().apply(spec)
        if (built.docLines.isNotEmpty()) {
            doc(built.docLines)
        }
        emitSignature(
            exportMacro = built.exportMacro,
            callingConvention = built.callingConvention,
            isStatic = built.isStatic,
            isInline = built.isInline,
            returnType = built.returnType,
            name = name,
            params = built.params,
            multilineParams = built.multilineParams,
        )
        val fnBody = built.bodyBlock
        return if (fnBody == null) {
            rawLine(";")
        } else {
            emitRaw(" ")
            bodyBlock(fnBody)
        }
    }

    internal val emitterIndentUnit: String
        get() = indentUnit

    internal fun isBodyEmpty(): Boolean = isEmpty()

    internal fun recordTypeDependency(ref: SymbolRef) {
        recordSymbol(ref)
    }

    public fun render(
        preamble: String = "",
        beforeBody: String = "",
        epilogue: String = "",
    ): String {
        val effectivePreamble =
            if (preamble.isNotEmpty() || fileHeaderText.isNullOrEmpty()) {
                preamble
            } else {
                KodegenInternal.formatBlockCommentHeader(fileHeaderText!!) + "\n"
            }
        return super.render(
            resolver = resolver,
            preamble = effectivePreamble,
            beforeBody = beforeBody,
            epilogue = epilogue,
            initialIndent = 0,
        )
    }
}

/** Free-form single C source or header file (automatic or manual `#include` handling). */
public fun cFile(
    fileName: String,
    autoHeaders: Boolean = true,
    isHeaderFile: Boolean = fileName.endsWith(".h"),
    pointerStyle: CPointerStyle = CPointerStyle.ATTACH_NAME,
    sortLocalHeaders: Boolean = true,
    sortSystemHeaders: Boolean = true,
    body: CEmitter.() -> Unit,
): SourceFile {
    val resolver =
        CIncludeResolver(
            selfHeader = if (isHeaderFile) fileName.substringAfterLast('/') else null,
            isHeaderFile = isHeaderFile,
            autoEmitHeaders = autoHeaders,
            pointerStyle = pointerStyle,
            sortLocalHeaders = sortLocalHeaders,
            sortSystemHeaders = sortSystemHeaders,
        )
    val emitter = CEmitter(resolver, pointerStyle)
    emitter.body()
    return SourceFile(fileName, emitter.render())
}
