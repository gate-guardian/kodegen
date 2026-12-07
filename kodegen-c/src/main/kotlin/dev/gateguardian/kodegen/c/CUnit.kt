@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.core.CodeSnippet
import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenDsl
import dev.gateguardian.kodegen.core.KodegenInternal
import dev.gateguardian.kodegen.core.SourceFile

public data class CUnitFiles(
    public val header: SourceFile,
    public val source: SourceFile,
) : Iterable<SourceFile> {
    public override fun iterator(): Iterator<SourceFile> = listOf(header, source).iterator()
}

public sealed interface CHeaderGuard {
    public data object PragmaOnce : CHeaderGuard

    public data class Macro(
        public val name: String,
    ) : CHeaderGuard

    public data object None : CHeaderGuard
}

/**
 * Dual-buffer C unit scope that emits paired `<name>.h` and `<name>.c` from a single definition.
 * Public functions have their prototypes written to `.h` and implementations written to `.c` automatically;
 * `#include` directives and forward declarations are placed before `extern "C"`.
 */
@KodegenDsl
public class CUnitScope internal constructor(
    public val unitName: String,
    private val headerPath: String,
    private val sourcePath: String,
    selfIncludePath: String,
    private val guard: CHeaderGuard,
    private val cppCompat: Boolean,
    pointerStyle: CPointerStyle,
    sortLocalHeaders: Boolean = true,
    sortSystemHeaders: Boolean = true,
) {
    private val headerResolver =
        CIncludeResolver(
            selfHeader = selfIncludePath,
            isHeaderFile = true,
            autoEmitHeaders = true,
            pointerStyle = pointerStyle,
            sortLocalHeaders = sortLocalHeaders,
            sortSystemHeaders = sortSystemHeaders,
        )
    private val sourceResolver =
        CIncludeResolver(
            selfHeader = selfIncludePath,
            isHeaderFile = false,
            autoEmitHeaders = true,
            pointerStyle = pointerStyle,
            sortLocalHeaders = sortLocalHeaders,
            sortSystemHeaders = sortSystemHeaders,
        )

    public val headerEmitter: CEmitter = CEmitter(headerResolver, pointerStyle)
    public val sourceEmitter: CEmitter = CEmitter(sourceResolver, pointerStyle)
    internal var fileHeaderText: String? = null

    public fun fileHeader(comment: String) {
        this.fileHeaderText = comment
    }

    public fun header(body: CEmitter.() -> Unit) {
        headerEmitter.body()
    }

    public fun source(body: CEmitter.() -> Unit) {
        sourceEmitter.body()
    }

    public fun struct(
        name: String,
        typedefName: String = name,
        spec: CStructSpec.() -> Unit,
    ) {
        sourceResolver.registerLocalComposite(CSyntax.escapeIdent(typedefName))
        headerEmitter.blankLine()
        headerEmitter.struct(name, typedefName, spec)
    }

    public fun union(
        name: String,
        typedefName: String = name,
        spec: CUnionSpec.() -> Unit,
    ) {
        sourceResolver.registerLocalComposite(CSyntax.escapeIdent(typedefName))
        headerEmitter.blankLine()
        headerEmitter.union(name, typedefName, spec)
    }

    public fun staticAssert(
        conditionTemplate: String,
        message: String,
        vararg args: Any,
        keyword: String = "static_assert",
    ) {
        headerEmitter.blankLine()
        headerEmitter.staticAssert(conditionTemplate, message, *args, keyword = keyword)
    }

    public fun staticAssert(
        condition: CodeSnippet,
        message: String,
        keyword: String = "static_assert",
    ) {
        headerEmitter.blankLine()
        headerEmitter.staticAssert(condition, message, keyword = keyword)
    }

    public fun enum(
        name: String,
        typedefName: String = name,
        spec: CEnumSpec.() -> Unit,
    ) {
        headerEmitter.blankLine()
        headerEmitter.enum(name, typedefName, spec)
    }

    public fun typedef(
        type: CType,
        alias: String,
    ) {
        headerEmitter.blankLine()
        headerEmitter.typedef(type, alias)
    }

    public fun typedef(
        type: String,
        alias: String,
    ) {
        typedef(CType.raw(type), alias)
    }

    /**
     * Emits prototype in `.h` and implementation in `.c` with guaranteed identical signatures.
     *
     * [exportMacro] is emitted on the `.h` prototype declaration only and omitted from the `.c` definition.
     */
    public fun function(
        name: String,
        returnType: CType,
        exportMacro: String = "",
        body: CEmitter.() -> Unit,
    ) {
        headerEmitter.blankLine()
        headerEmitter.function(name) {
            returns(returnType)
            export(exportMacro)
        }

        sourceEmitter.blankLine()
        sourceEmitter.function(name, returnType, exportMacro = "", body = body)
    }

    public fun function(
        name: String,
        returnType: String,
        exportMacro: String = "",
        body: CEmitter.() -> Unit,
    ) {
        function(name, CType.raw(returnType), exportMacro, body)
    }

    /**
     * Emits prototype in `.h` and implementation in `.c` using [CFuncSpec].
     *
     * `export(...)` is emitted on the `.h` prototype declaration only and omitted from the `.c` definition.
     */
    public fun function(
        name: String,
        spec: CFuncSpec.() -> Unit,
    ) {
        val built = CFuncSpec().apply(spec)
        val fnBody =
            built.bodyBlock
                ?: throw IllegalArgumentException("CUnitScope.function '$name' requires body {}")
        headerEmitter.blankLine()
        headerEmitter.function(name) {
            copySignatureFrom(built, includeDocs = true)
        }

        sourceEmitter.blankLine()
        sourceEmitter.function(name) {
            copySignatureFrom(built, includeDocs = false)
            exportMacro = ""
            body(fnBody)
        }
    }

    /** Emits a file-private `static` function in `.c` only. */
    public fun staticFunction(
        name: String,
        returnType: CType,
        body: CEmitter.() -> Unit,
    ) {
        staticFunction(name) {
            returns(returnType)
            body(body)
        }
    }

    public fun staticFunction(
        name: String,
        returnType: String,
        body: CEmitter.() -> Unit,
    ) {
        staticFunction(name, CType.raw(returnType), body)
    }

    /** Emits a file-private `static` function in `.c` only using [CFuncSpec]. */
    public fun staticFunction(
        name: String,
        spec: CFuncSpec.() -> Unit,
    ) {
        val built = CFuncSpec().apply(spec)
        val fnBody =
            built.bodyBlock
                ?: throw IllegalArgumentException("CUnitScope.staticFunction '$name' requires body {}")
        sourceEmitter.blankLine()
        sourceEmitter.function(name) {
            copySignatureFrom(built, includeDocs = true)
            static()
            body(fnBody)
        }
    }

    /** Emits a `static inline` helper function directly in `.h`. */
    public fun inlineFunction(
        name: String,
        returnType: CType,
        body: CEmitter.() -> Unit,
    ) {
        inlineFunction(name) {
            returns(returnType)
            body(body)
        }
    }

    public fun inlineFunction(
        name: String,
        returnType: String,
        body: CEmitter.() -> Unit,
    ) {
        inlineFunction(name, CType.raw(returnType), body)
    }

    /** Emits a `static inline` helper function directly in `.h` using [CFuncSpec]. */
    public fun inlineFunction(
        name: String,
        spec: CFuncSpec.() -> Unit,
    ) {
        val built = CFuncSpec().apply(spec)
        val fnBody =
            built.bodyBlock
                ?: throw IllegalArgumentException("CUnitScope.inlineFunction '$name' requires body {}")
        headerEmitter.blankLine()
        headerEmitter.function(name) {
            copySignatureFrom(built, includeDocs = true)
            static()
            inline()
            body(fnBody)
        }
    }

    internal fun buildFiles(): CUnitFiles {
        val headerPreamble = buildHeaderPreamble(fileHeaderText, guard)
        val headerBeforeBody = buildCppCompatOpen(cppCompat)
        val headerEpilogue = buildHeaderEpilogue(cppCompat, guard, headerEmitter.isBodyEmpty())
        val sourcePreamble =
            fileHeaderText
                ?.takeIf { it.isNotEmpty() }
                ?.let { KodegenInternal.formatBlockCommentHeader(it) + "\n" }
                ?: ""

        return CUnitFiles(
            header = SourceFile(headerPath, headerEmitter.render(headerPreamble, headerBeforeBody, headerEpilogue)),
            source = SourceFile(sourcePath, sourceEmitter.render(sourcePreamble)),
        )
    }
}

private fun buildCppCompatOpen(cppCompat: Boolean): String =
    if (!cppCompat) {
        ""
    } else {
        """
        #ifdef __cplusplus
        extern "C" {
        #endif


        """.trimIndent()
    }

private fun buildHeaderPreamble(
    fileHeader: String?,
    guard: CHeaderGuard,
): String =
    buildString {
        fileHeader?.takeIf { it.isNotEmpty() }?.let { append(KodegenInternal.formatBlockCommentHeader(it)) }
        when (guard) {
            CHeaderGuard.PragmaOnce -> {
                append(
                    """
                    #pragma once


                    """.trimIndent(),
                )
            }

            is CHeaderGuard.Macro -> {
                append(
                    """
                    #ifndef ${guard.name}
                    #define ${guard.name}


                    """.trimIndent(),
                )
            }

            CHeaderGuard.None -> {
            }
        }
    }

private fun buildHeaderEpilogue(
    cppCompat: Boolean,
    guard: CHeaderGuard,
    bodyEmpty: Boolean,
): String =
    buildString {
        if (cppCompat) {
            if (!bodyEmpty) append('\n')
            append(
                """
                #ifdef __cplusplus
                } /* extern "C" */
                #endif

                """.trimIndent(),
            )
        }
        if (guard is CHeaderGuard.Macro) {
            append(
                """

                #endif /* ${guard.name} */

                """.trimIndent(),
            )
        }
    }

private fun joinDir(
    dir: String,
    file: String,
): String {
    val cleanDir = dir.trimEnd('/')
    return if (cleanDir.isEmpty()) file else "$cleanDir/$file"
}

/** Structured C header file with automatic include guard, `#include`s, forward decls, and `extern "C"`. */
public fun cHeader(
    fileName: String,
    includePath: String? = null,
    guard: CHeaderGuard = CHeaderGuard.PragmaOnce,
    cppCompat: Boolean = true,
    fileHeader: String? = null,
    pointerStyle: CPointerStyle = CPointerStyle.ATTACH_NAME,
    sortLocalHeaders: Boolean = true,
    sortSystemHeaders: Boolean = true,
    body: CEmitter.() -> Unit,
): SourceFile {
    val selfInclude = includePath ?: fileName.substringAfterLast('/')
    val resolver =
        CIncludeResolver(
            selfHeader = selfInclude,
            isHeaderFile = true,
            autoEmitHeaders = true,
            pointerStyle = pointerStyle,
            sortLocalHeaders = sortLocalHeaders,
            sortSystemHeaders = sortSystemHeaders,
        )
    val emitter = CEmitter(resolver, pointerStyle)
    emitter.body()

    val preamble = buildHeaderPreamble(fileHeader, guard)
    val beforeBody = buildCppCompatOpen(cppCompat)
    val epilogue = buildHeaderEpilogue(cppCompat, guard, emitter.isBodyEmpty())
    return SourceFile(fileName, emitter.render(preamble, beforeBody, epilogue))
}

/** Paired C compilation unit generating both `<name>.h` and `<name>.c` from one DSL block. */
public fun cUnit(
    name: String,
    dir: String = "",
    headerDir: String = dir,
    sourceDir: String = dir,
    includePath: String? = null,
    guard: CHeaderGuard = CHeaderGuard.PragmaOnce,
    cppCompat: Boolean = true,
    pointerStyle: CPointerStyle = CPointerStyle.ATTACH_NAME,
    sortLocalHeaders: Boolean = true,
    sortSystemHeaders: Boolean = true,
    body: CUnitScope.() -> Unit,
): CUnitFiles {
    val scope =
        CUnitScope(
            unitName = name,
            headerPath = joinDir(headerDir, "$name.h"),
            sourcePath = joinDir(sourceDir, "$name.c"),
            selfIncludePath = includePath ?: "$name.h",
            guard = guard,
            cppCompat = cppCompat,
            pointerStyle = pointerStyle,
            sortLocalHeaders = sortLocalHeaders,
            sortSystemHeaders = sortSystemHeaders,
        )
    scope.body()
    return scope.buildFiles()
}
