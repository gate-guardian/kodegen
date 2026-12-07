package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.core.BraceEmitter
import dev.gateguardian.kodegen.core.SourceFile

private const val OPERATOR_KEYWORD = "operator"
private const val OPERATOR_PREFIX_LEN = OPERATOR_KEYWORD.length

internal fun escapeCppQualified(name: String): String =
    name.split("::").joinToString("::") { CppSyntax.escapeIdent(it) }

internal fun escapeCppFuncName(name: String): String =
    when {
        name.startsWith("~") && name.length > 1 -> {
            "~${CppSyntax.escapeIdent(name.substring(1))}"
        }

        name.startsWith(OPERATOR_KEYWORD) &&
            name.length > OPERATOR_PREFIX_LEN &&
            !name[OPERATOR_PREFIX_LEN].isLetterOrDigit() &&
            name[OPERATOR_PREFIX_LEN] != '_' -> {
            name
        }

        else -> {
            CppSyntax.escapeIdent(name)
        }
    }

internal fun CppEmitter.emitTemplateHeader(templateParams: List<String>) {
    if (templateParams.isEmpty()) return
    rawLine("template <${templateParams.joinToString(", ")}>")
}

internal fun CppEmitter.emitParamList(
    params: List<CppParam>,
    includeDefaults: Boolean,
) {
    emitRaw("(")
    params.forEachIndexed { idx, p ->
        if (idx > 0) emitRaw(", ")
        val safeName = if (p.name.isEmpty()) "" else CppSyntax.escapeIdent(p.name)
        emitDeclarator(p.type, safeName)
        if (includeDefaults && p.defaultValue != null) {
            emitRaw(" = ${p.defaultValue}")
        }
    }
    emitRaw(")")
}

internal fun CppEmitter.emitFuncSignature(
    name: String,
    spec: CppFuncSpec,
    includeDefaults: Boolean,
    ownerQualifier: String? = null,
) {
    emitFuncPrefixSpecifiers(spec, isOutOfLine = ownerQualifier != null)
    emitCppSymbol(spec.returnType)
    val renderedReturn = CppType.formatType(spec.returnType, pointerStyle, activeNamespace)
    val omitSpace =
        pointerStyle == CppPointerStyle.ATTACH_NAME &&
            (renderedReturn.endsWith("*") || renderedReturn.endsWith("&"))
    if (!omitSpace) emitRaw(" ")
    if (!ownerQualifier.isNullOrEmpty()) {
        emitRaw("${escapeCppQualified(ownerQualifier)}::")
    }
    emitRaw(escapeCppFuncName(name))
    emitParamList(spec.params, includeDefaults)
    emitFuncSuffixSpecifiers(spec, isOutOfLine = ownerQualifier != null)
}

private fun CppEmitter.emitFuncPrefixSpecifiers(
    spec: CppFuncSpec,
    isOutOfLine: Boolean,
) {
    if (spec.isNodiscard && !isOutOfLine) emitRaw("[[nodiscard]] ")
    if (spec.exportMacro.isNotEmpty() && !isOutOfLine) emitRaw("${spec.exportMacro} ")
    if (spec.isStatic && !isOutOfLine) emitRaw("static ")
    if (spec.isInline) emitRaw("inline ")
    if (spec.isConstexpr) emitRaw("constexpr ")
    if (spec.isVirtual && !isOutOfLine) emitRaw("virtual ")
}

private fun CppEmitter.emitFuncSuffixSpecifiers(
    spec: CppFuncSpec,
    isOutOfLine: Boolean,
) {
    if (spec.isConstMethod) emitRaw(" const")
    if (spec.isNoexcept) emitRaw(" noexcept")
    if (spec.isOverride && !isOutOfLine) emitRaw(" override")
    if (spec.isFinal && !isOutOfLine) emitRaw(" final")
}

internal fun CppEmitter.emitCtorSignature(
    className: String,
    spec: CppCtorSpec,
    includeDefaults: Boolean,
    includeInitializers: Boolean,
    ownerQualifier: String? = null,
) {
    if (spec.isExplicit && ownerQualifier == null) emitRaw("explicit ")
    if (spec.isConstexpr) emitRaw("constexpr ")
    if (!ownerQualifier.isNullOrEmpty()) {
        emitRaw("${escapeCppQualified(ownerQualifier)}::")
    }
    emitRaw(CppSyntax.escapeIdent(className))
    emitParamList(spec.params, includeDefaults)
    if (spec.isNoexcept) emitRaw(" noexcept")
    if (includeInitializers && spec.memberInits.isNotEmpty()) {
        emitRaw(" : ")
        spec.memberInits.forEachIndexed { idx, (field, expr) ->
            if (idx > 0) emitRaw(", ")
            emitRaw("${CppSyntax.escapeIdent(field)}($expr)")
        }
    }
}

public fun BraceEmitter<CppEmitter>.BlockChain.catch(
    exceptionType: CppType,
    varName: String = "e",
    body: CppEmitter.() -> Unit,
): BraceEmitter<CppEmitter>.BlockChain =
    chain("catch (%T %L)", exceptionType, CppSyntax.escapeIdent(varName), body = body)

public fun BraceEmitter<CppEmitter>.BlockChain.catch(
    exceptionType: String,
    varName: String = "e",
    body: CppEmitter.() -> Unit,
): BraceEmitter<CppEmitter>.BlockChain = catch(CppType.raw(exceptionType), varName, body)

public fun BraceEmitter<CppEmitter>.BlockChain.catchAll(
    body: CppEmitter.() -> Unit,
): BraceEmitter<CppEmitter>.BlockChain = chain("catch (...)", body = body)

/**
 * Emits a C++20 source or header [SourceFile].
 *
 * When [namespace] is non-empty, it wraps the emitted body in `namespace <namespace> { ... }` and sets
 * symbol qualification to that namespace, matching [cppHeader] and [cppUnit].
 */
public fun cppFile(
    fileName: String,
    autoHeaders: Boolean = true,
    isHeaderFile: Boolean = fileName.endsWith(".hpp") || fileName.endsWith(".h"),
    namespace: String = "",
    pointerStyle: CppPointerStyle = CppPointerStyle.ATTACH_TYPE,
    sortLocalHeaders: Boolean = true,
    sortSystemHeaders: Boolean = true,
    body: CppEmitter.() -> Unit,
): SourceFile {
    val escapedNs = if (namespace.isEmpty()) "" else escapeCppQualified(namespace)
    val resolver =
        CppIncludeResolver(
            selfHeader = if (isHeaderFile) fileName.substringAfterLast('/') else null,
            isHeaderFile = isHeaderFile,
            autoEmitHeaders = autoHeaders,
            pointerStyle = pointerStyle,
            currentNamespace = escapedNs,
            sortLocalHeaders = sortLocalHeaders,
            sortSystemHeaders = sortSystemHeaders,
        )
    val emitter =
        CppEmitter(resolver, pointerStyle).apply {
            wrappedNamespace = escapedNs
        }
    emitter.body()
    return SourceFile(fileName, renderWithNamespace(emitter, preamble = "", namespace = escapedNs))
}
