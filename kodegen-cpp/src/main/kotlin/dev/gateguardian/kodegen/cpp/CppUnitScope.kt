@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.core.CodeSnippet
import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenDsl
import dev.gateguardian.kodegen.core.KodegenInternal
import dev.gateguardian.kodegen.core.SourceFile

/**
 * Dual-buffer C++20 unit scope emitting paired `<name>.hpp` and `<name>.cpp` from one definition.
 */
@KodegenDsl
public class CppUnitScope internal constructor(
    public val unitName: String,
    private val headerPath: String,
    private val sourcePath: String,
    selfIncludePath: String,
    namespaceName: String,
    private val guard: CppHeaderGuard,
    pointerStyle: CppPointerStyle,
    sortLocalHeaders: Boolean = true,
    sortSystemHeaders: Boolean = true,
) {
    private val escapedNamespace: String =
        if (namespaceName.isEmpty()) "" else escapeCppQualified(namespaceName)

    private val headerResolver =
        CppIncludeResolver(
            selfHeader = selfIncludePath,
            isHeaderFile = true,
            autoEmitHeaders = true,
            pointerStyle = pointerStyle,
            currentNamespace = escapedNamespace,
            sortLocalHeaders = sortLocalHeaders,
            sortSystemHeaders = sortSystemHeaders,
        )
    private val sourceResolver =
        CppIncludeResolver(
            selfHeader = selfIncludePath,
            isHeaderFile = false,
            autoEmitHeaders = true,
            pointerStyle = pointerStyle,
            currentNamespace = escapedNamespace,
            sortLocalHeaders = sortLocalHeaders,
            sortSystemHeaders = sortSystemHeaders,
        )

    public val headerEmitter: CppEmitter =
        CppEmitter(headerResolver, pointerStyle).apply {
            wrappedNamespace = this@CppUnitScope.escapedNamespace
        }
    public val sourceEmitter: CppEmitter =
        CppEmitter(sourceResolver, pointerStyle).apply {
            wrappedNamespace = this@CppUnitScope.escapedNamespace
        }
    internal var fileHeaderText: String? = null

    public fun fileHeader(comment: String) {
        this.fileHeaderText = comment
    }

    public fun header(body: CppEmitter.() -> Unit) {
        headerEmitter.body()
    }

    public fun source(body: CppEmitter.() -> Unit) {
        sourceEmitter.body()
    }

    public fun usingAlias(
        alias: String,
        type: CppType,
    ) {
        headerEmitter.blankLine()
        headerEmitter.usingAlias(alias, type)
    }

    public fun usingAlias(
        alias: String,
        type: String,
    ) {
        usingAlias(alias, CppType.raw(type))
    }

    public fun enum(
        name: String,
        spec: CppEnumSpec.() -> Unit,
    ) {
        val safeName = CppSyntax.escapeIdent(name)
        headerResolver.registerLocalClass(safeName, escapedNamespace)
        sourceResolver.registerLocalClass(safeName, escapedNamespace)
        headerEmitter.blankLine()
        headerEmitter.enum(name, spec)
    }

    public fun classDecl(
        name: String,
        spec: CppClassSpec.() -> Unit = {},
    ) {
        sourceResolver.registerLocalClass(CppSyntax.escapeIdent(name), escapedNamespace)
        headerEmitter.blankLine()
        headerEmitter.classDecl(name, spec)
    }

    public fun struct(
        name: String,
        spec: CppClassSpec.() -> Unit = {},
    ) {
        sourceResolver.registerLocalClass(CppSyntax.escapeIdent(name), escapedNamespace)
        headerEmitter.blankLine()
        headerEmitter.struct(name, spec)
    }

    public fun staticAssert(
        conditionTemplate: String,
        message: String? = null,
        vararg args: Any,
    ) {
        headerEmitter.blankLine()
        headerEmitter.staticAssert(conditionTemplate, message, *args)
    }

    public fun staticAssert(
        condition: CodeSnippet,
        message: String? = null,
    ) {
        headerEmitter.blankLine()
        headerEmitter.staticAssert(condition, message)
    }

    /**
     * Emits prototype in `.hpp` and implementation in `.cpp`.
     *
     * [exportMacro] is emitted on the `.hpp` declaration only and omitted from the `.cpp` definition.
     */
    public fun function(
        name: String,
        returnType: CppType,
        exportMacro: String = "",
        body: CppEmitter.() -> Unit,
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
        body: CppEmitter.() -> Unit,
    ) {
        function(name, CppType.raw(returnType), exportMacro, body)
    }

    /**
     * Emits prototype in `.hpp` and implementation in `.cpp` using [CppFuncSpec].
     *
     * `export(...)` is emitted on the `.hpp` declaration only and omitted from the `.cpp` definition.
     */
    public fun function(
        name: String,
        spec: CppFuncSpec.() -> Unit,
    ) {
        val built = CppFuncSpec().apply(spec)
        val fnBody =
            built.bodyBlock
                ?: throw IllegalArgumentException("CppUnitScope.function '$name' requires body {}")
        require(built.templateParams.isEmpty()) {
            "CppUnitScope.function '$name' cannot split template functions across .hpp/.cpp; " +
                "use inlineFunction(...) or header { function(...) }"
        }
        require(!built.isConstexpr && !built.isInline) {
            "CppUnitScope.function '$name' cannot split constexpr/inline functions across .hpp/.cpp; " +
                "use inlineFunction(...) or header { function(...) }"
        }
        headerEmitter.blankLine()
        headerEmitter.function(name) {
            copySignatureFrom(built, includeDocs = true)
        }

        sourceEmitter.blankLine()
        emitUnitFunctionBody(sourceEmitter, name, built, fnBody)
    }

    public fun staticFunction(
        name: String,
        returnType: CppType,
        body: CppEmitter.() -> Unit,
    ) {
        staticFunction(name) {
            returns(returnType)
            body(body)
        }
    }

    public fun staticFunction(
        name: String,
        returnType: String,
        body: CppEmitter.() -> Unit,
    ) {
        staticFunction(name, CppType.raw(returnType), body)
    }

    public fun staticFunction(
        name: String,
        spec: CppFuncSpec.() -> Unit,
    ) {
        val built = CppFuncSpec().apply(spec)
        val fnBody =
            built.bodyBlock
                ?: throw IllegalArgumentException("CppUnitScope.staticFunction '$name' requires body {}")
        sourceEmitter.blankLine()
        sourceEmitter.function(name) {
            copySignatureFrom(built, includeDocs = true)
            static()
            body(fnBody)
        }
    }

    public fun inlineFunction(
        name: String,
        returnType: CppType,
        body: CppEmitter.() -> Unit,
    ) {
        inlineFunction(name) {
            returns(returnType)
            body(body)
        }
    }

    public fun inlineFunction(
        name: String,
        returnType: String,
        body: CppEmitter.() -> Unit,
    ) {
        inlineFunction(name, CppType.raw(returnType), body)
    }

    public fun inlineFunction(
        name: String,
        spec: CppFuncSpec.() -> Unit,
    ) {
        val built = CppFuncSpec().apply(spec)
        val fnBody =
            built.bodyBlock
                ?: throw IllegalArgumentException("CppUnitScope.inlineFunction '$name' requires body {}")
        headerEmitter.blankLine()
        headerEmitter.function(name) {
            copySignatureFrom(built, includeDocs = true)
            inline()
            body(fnBody)
        }
    }

    internal fun buildFiles(): CppUnitFiles {
        val headerPreamble = buildHeaderPreamble(fileHeaderText, guard)
        val guardEnd = if (guard is CppHeaderGuard.Macro) "\n#endif // ${guard.name}\n" else ""

        val wrappedHeader = renderWithNamespace(headerEmitter, headerPreamble, escapedNamespace, guardEnd)
        val sourcePreamble =
            fileHeaderText
                ?.takeIf { it.isNotEmpty() }
                ?.let { KodegenInternal.formatLineCommentHeader(it) + "\n" }
                ?: ""
        val wrappedSource = renderWithNamespace(sourceEmitter, sourcePreamble, escapedNamespace)

        return CppUnitFiles(
            header = SourceFile(headerPath, wrappedHeader),
            source = SourceFile(sourcePath, wrappedSource),
        )
    }
}

private fun emitUnitFunctionBody(
    emitter: CppEmitter,
    name: String,
    built: CppFuncSpec,
    body: CppEmitter.() -> Unit,
) {
    emitter.emitTemplateHeader(built.templateParams)
    val implSpec =
        CppFuncSpec().apply {
            copySignatureFrom(built, includeDocs = false)
            exportMacro = ""
            isVirtual = false
            isOverride = false
            isFinal = false
            isNodiscard = false
        }
    emitter.emitFuncSignature(name, implSpec, includeDefaults = false)
    emitter.emitRaw(" ")
    emitter.emitBodyBlock(body)
}
