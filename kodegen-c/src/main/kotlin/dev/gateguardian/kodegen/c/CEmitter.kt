@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.core.BraceEmitter
import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal
import dev.gateguardian.kodegen.core.SourceFile
import dev.gateguardian.kodegen.core.SymbolRef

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
    ): CEmitter {
        val safeName = CSyntax.escapeIdent(name)
        val safeTypedef = CSyntax.escapeIdent(typedefName)
        resolver.registerLocalStruct(safeTypedef)
        val built = CStructSpec().apply(spec)
        val selfReferential =
            built.fields.any {
                containsStructRef(it.type, safeTypedef) || containsStructRef(it.type, typedefName)
            }
        if (selfReferential) {
            rawLine("typedef struct $safeName $safeTypedef;")
            rawLine("struct $safeName {")
            emitStructFields(built.fields)
            return rawLine("};")
        }
        rawLine("typedef struct $safeName {")
        emitStructFields(built.fields)
        return rawLine("} $safeTypedef;")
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
    body: CEmitter.() -> Unit,
): SourceFile {
    val resolver =
        CIncludeResolver(
            selfHeader = if (isHeaderFile) fileName.substringAfterLast('/') else null,
            isHeaderFile = isHeaderFile,
            autoEmitHeaders = autoHeaders,
            pointerStyle = pointerStyle,
        )
    val emitter = CEmitter(resolver, pointerStyle)
    emitter.body()
    return SourceFile(fileName, emitter.render())
}
