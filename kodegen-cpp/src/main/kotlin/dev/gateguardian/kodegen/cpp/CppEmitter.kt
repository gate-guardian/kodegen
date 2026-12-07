@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.core.BraceEmitter
import dev.gateguardian.kodegen.core.CodeSnippet
import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal
import dev.gateguardian.kodegen.core.SymbolRef

/**
 * Structured C++20 source and header emitter supporting namespaces, templates, classes,
 * `enum class`, `using` aliases, RAII member-initializer constructors, and exceptions.
 */
public class CppEmitter(
    internal val resolver: CppIncludeResolver = CppIncludeResolver(),
    public val pointerStyle: CppPointerStyle = CppPointerStyle.ATTACH_TYPE,
    indentUnit: String = "    ",
) : BraceEmitter<CppEmitter>(indentUnit) {
    internal var wrappedNamespace: String = ""
    internal val namespaceStack: MutableList<String> = mutableListOf()
    internal var fileHeaderText: String? = null

    internal val activeNamespace: String
        get() =
            when {
                wrappedNamespace.isNotEmpty() && namespaceStack.isNotEmpty() -> {
                    "$wrappedNamespace::${namespaceStack.joinToString("::")}"
                }

                wrappedNamespace.isNotEmpty() -> {
                    wrappedNamespace
                }

                namespaceStack.isNotEmpty() -> {
                    namespaceStack.joinToString("::")
                }

                else -> {
                    resolver.baseNamespace
                }
            }

    internal val bodyIsEmpty: Boolean
        get() = isEmpty()

    override fun coerceSymbol(arg: Any): SymbolRef = ScopedCppSymbol(CppType.coerce(arg), activeNamespace)

    override fun quoteStringLiteral(value: String): String = CppSyntax.quoteString(value)

    public fun fileHeader(comment: String): CppEmitter {
        this.fileHeaderText = comment
        return self()
    }

    public fun requireSystemHeader(header: String): CppEmitter {
        resolver.addSystemHeader(header)
        return self()
    }

    public fun requireLocalHeader(header: String): CppEmitter {
        resolver.addLocalHeader(header)
        return self()
    }

    /** Registers a `#define` emitted before auto-resolved `#include` directives. */
    public fun requirePreIncludeDefine(
        name: String,
        value: String? = null,
    ): CppEmitter {
        resolver.addPreIncludeDefine(name, value)
        return self()
    }

    public fun doc(vararg lines: String): CppEmitter = doc(lines.asList())

    public fun doc(lines: List<String>): CppEmitter {
        for (l in KodegenInternal.splitLinesNormalized(lines)) {
            if (l.isEmpty()) rawLine("///") else rawLine("/// $l")
        }
        return self()
    }

    public fun blockComment(vararg lines: String): CppEmitter = blockComment(lines.asList())

    public fun blockComment(lines: List<String>): CppEmitter = emitBlockComment(lines)

    public fun includeGuard(
        guard: String,
        body: CppEmitter.() -> Unit,
    ): CppEmitter {
        unindentedRawLine("#ifndef $guard")
        unindentedRawLine("#define $guard")
        blankLine()
        self().body()
        blankLine()
        return unindentedRawLine("#endif // $guard")
    }

    public fun includeSystem(header: String): CppEmitter = unindentedRawLine("#include <$header>")

    public fun includeLocal(header: String): CppEmitter = unindentedRawLine("#include \"$header\"")

    public fun externC(body: CppEmitter.() -> Unit): CppEmitter {
        rawLine("""extern "C" {""")
        self().body()
        return rawLine("""} // extern "C"""")
    }

    public fun namespace(
        name: String,
        body: CppEmitter.() -> Unit,
    ): CppEmitter {
        if (name.isEmpty()) {
            rawLine("namespace {")
            indented { self().body() }
            return rawLine("} // namespace")
        }
        val safeNs = escapeCppQualified(name)
        rawLine("namespace $safeNs {")
        namespaceStack += safeNs
        try {
            indented { self().body() }
        } finally {
            namespaceStack.removeAt(namespaceStack.lastIndex)
        }
        return rawLine("} // namespace $safeNs")
    }

    public fun usingAlias(
        alias: String,
        type: CppType,
    ): CppEmitter {
        emitRaw("using ${CppSyntax.escapeIdent(alias)} = ")
        emitCppSymbol(type)
        return rawLine(";")
    }

    public fun usingAlias(
        alias: String,
        type: String,
    ): CppEmitter = usingAlias(alias, CppType.raw(type))

    public fun accessLabel(access: CppAccess): CppEmitter {
        onContentAppended()
        emitIndent(-1)
        rawLine("${access.keyword}:")
        emitIndent(+1)
        return self()
    }

    public fun publicSection(body: CppEmitter.() -> Unit): CppEmitter {
        accessLabel(CppAccess.PUBLIC)
        self().body()
        return self()
    }

    public fun protectedSection(body: CppEmitter.() -> Unit): CppEmitter {
        accessLabel(CppAccess.PROTECTED)
        self().body()
        return self()
    }

    public fun privateSection(body: CppEmitter.() -> Unit): CppEmitter {
        accessLabel(CppAccess.PRIVATE)
        self().body()
        return self()
    }

    public fun field(
        type: CppType,
        name: String,
        defaultValue: String? = null,
    ): CppEmitter {
        emitDeclarator(type, CppSyntax.escapeIdent(name))
        if (defaultValue != null) {
            emitRaw(" = $defaultValue")
        }
        return rawLine(";")
    }

    public fun field(
        type: String,
        name: String,
        defaultValue: String? = null,
    ): CppEmitter = field(CppType.raw(type), name, defaultValue)

    public fun enum(
        name: String,
        spec: CppEnumSpec.() -> Unit,
    ): CppEmitter {
        val built = CppEnumSpec().apply(spec)
        val safeName = CppSyntax.escapeIdent(name)
        resolver.registerLocalClass(safeName, activeNamespace)
        if (built.docLines.isNotEmpty()) doc(built.docLines)
        emitRaw(if (built.isScoped) "enum class " else "enum ")
        emitRaw(safeName)
        built.underlyingType?.let { ut ->
            emitRaw(" : ")
            emitCppSymbol(ut)
        }
        rawLine(" {")
        indented {
            built.entries.forEachIndexed { idx, (entryName, value) ->
                val safeEntry = CppSyntax.escapeIdent(entryName)
                val comma = if (idx < built.entries.lastIndex) "," else ""
                if (value == null) rawLine("$safeEntry$comma") else rawLine("$safeEntry = $value$comma")
            }
        }
        return rawLine("};")
    }

    public fun classDecl(
        name: String,
        spec: CppClassSpec.() -> Unit = {},
    ): CppEmitter = emitRecord("class", name, spec)

    public fun struct(
        name: String,
        spec: CppClassSpec.() -> Unit = {},
    ): CppEmitter = emitRecord("struct", name, spec)

    public fun constructor(
        className: String,
        spec: CppCtorSpec.() -> Unit = {},
    ): CppEmitter = emitConstructorDecl(className, spec)

    public fun constructorDef(
        className: String,
        spec: CppCtorSpec.() -> Unit,
    ): CppEmitter {
        val built = CppCtorSpec().apply(spec)
        val ctorBody =
            built.bodyBlock
                ?: throw IllegalArgumentException("Out-of-line constructor definition '$className' requires body {}")
        require(!built.isDefaulted && !built.isDeleted) {
            "Out-of-line constructor definition '$className' cannot be defaulted() or deleted()"
        }
        if (built.docLines.isNotEmpty()) doc(built.docLines)
        emitCtorSignature(
            className = className,
            spec = built,
            includeDefaults = false,
            includeInitializers = true,
            ownerQualifier = className,
        )
        emitRaw(" ")
        return bodyBlock(ctorBody)
    }

    public fun function(
        name: String,
        returnType: CppType,
        exportMacro: String = "",
        body: CppEmitter.() -> Unit,
    ): CppEmitter {
        val spec =
            CppFuncSpec().apply {
                returns(returnType)
                export(exportMacro)
            }
        emitFuncSignature(name, spec, includeDefaults = true)
        emitRaw(" ")
        return bodyBlock(body)
    }

    public fun function(
        name: String,
        returnType: String,
        exportMacro: String = "",
        body: CppEmitter.() -> Unit,
    ): CppEmitter = function(name, CppType.raw(returnType), exportMacro, body)

    public fun function(
        name: String,
        spec: CppFuncSpec.() -> Unit,
    ): CppEmitter {
        val built = CppFuncSpec().apply(spec)
        if (built.docLines.isNotEmpty()) doc(built.docLines)
        emitTemplateHeader(built.templateParams)
        emitFuncSignature(name, built, includeDefaults = true)
        val fnBody = built.bodyBlock
        return if (fnBody == null) {
            rawLine(";")
        } else {
            emitRaw(" ")
            bodyBlock(fnBody)
        }
    }

    public fun methodDef(
        ownerClass: String,
        name: String,
        spec: CppFuncSpec.() -> Unit,
    ): CppEmitter {
        val built = CppFuncSpec().apply(spec)
        val fnBody =
            built.bodyBlock
                ?: throw IllegalArgumentException("Out-of-line method definition '$ownerClass::$name' requires body {}")
        if (built.docLines.isNotEmpty()) doc(built.docLines)
        emitTemplateHeader(built.templateParams)
        emitFuncSignature(name, built, includeDefaults = false, ownerQualifier = ownerClass)
        emitRaw(" ")
        return bodyBlock(fnBody)
    }

    public fun tryBlock(body: CppEmitter.() -> Unit): BlockChain = block("try", body = body)

    /** Emits a C++ `static_assert` declaration with an optional diagnostic message. */
    public fun staticAssert(
        conditionTemplate: String,
        message: String? = null,
        vararg args: Any,
    ): CppEmitter {
        emitRaw("static_assert(")
        emit(conditionTemplate, *args)
        return if (message == null) {
            rawLine(");")
        } else {
            rawLine(", ${CppSyntax.quoteString(message)});")
        }
    }

    public fun staticAssert(
        condition: CodeSnippet,
        message: String? = null,
    ): CppEmitter {
        emitRaw("static_assert(")
        emit(condition)
        return if (message == null) {
            rawLine(");")
        } else {
            rawLine(", ${CppSyntax.quoteString(message)});")
        }
    }

    internal fun emitBodyBlock(body: CppEmitter.() -> Unit): CppEmitter = bodyBlock(body)

    public fun render(
        preamble: String = "",
        beforeBody: String = "",
        epilogue: String = "",
        initialIndent: Int = 0,
    ): String {
        val effectivePreamble =
            if (preamble.isNotEmpty()) {
                preamble
            } else if (!fileHeaderText.isNullOrEmpty()) {
                KodegenInternal.formatLineCommentHeader(fileHeaderText!!) + "\n"
            } else {
                ""
            }
        return super.render(
            resolver = resolver,
            preamble = effectivePreamble,
            beforeBody = beforeBody,
            epilogue = epilogue,
            initialIndent = initialIndent,
        )
    }
}
