package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.core.KodegenDsl
import dev.gateguardian.kodegen.core.SourceFile

public enum class CppAccess(
    public val keyword: String,
) {
    PUBLIC("public"),
    PROTECTED("protected"),
    PRIVATE("private"),
}

public data class CppUnitFiles(
    public val header: SourceFile,
    public val source: SourceFile,
) : Iterable<SourceFile> {
    public override fun iterator(): Iterator<SourceFile> = listOf(header, source).iterator()
}

public sealed interface CppHeaderGuard {
    public data object PragmaOnce : CppHeaderGuard

    public data class Macro(
        public val name: String,
    ) : CppHeaderGuard

    public data object None : CppHeaderGuard
}

@KodegenDsl
public class CppClassSpec {
    internal val docLines: MutableList<String> = mutableListOf()
    internal val templateParams: MutableList<String> = mutableListOf()
    internal var isFinal: Boolean = false
    internal val bases: MutableList<Pair<CppAccess, CppType>> = mutableListOf()
    internal var bodyBlock: (CppEmitter.() -> Unit)? = null

    public fun doc(vararg lines: String) {
        docLines += lines
    }

    public fun doc(lines: List<String>) {
        docLines += lines
    }

    public fun templateParam(
        name: String,
        kind: String = "typename",
    ) {
        templateParams += "$kind $name"
    }

    public fun final() {
        isFinal = true
    }

    public fun base(
        type: CppType,
        access: CppAccess = CppAccess.PUBLIC,
    ) {
        bases += access to type
    }

    public fun base(
        type: String,
        access: CppAccess = CppAccess.PUBLIC,
    ) {
        base(CppType.raw(type), access)
    }

    public fun body(block: CppEmitter.() -> Unit) {
        bodyBlock = block
    }
}

@KodegenDsl
public class CppEnumSpec {
    internal val docLines: MutableList<String> = mutableListOf()
    internal var underlyingType: CppType? = null
    internal var isScoped: Boolean = true
    internal val entries: MutableList<Pair<String, String?>> = mutableListOf()

    public fun doc(vararg lines: String) {
        docLines += lines
    }

    public fun doc(lines: List<String>) {
        docLines += lines
    }

    public fun underlying(type: CppType) {
        underlyingType = type
    }

    public fun underlying(type: String) {
        underlyingType = CppType.raw(type)
    }

    public fun scoped(enabled: Boolean = true) {
        isScoped = enabled
    }

    public fun entry(
        name: String,
        value: String? = null,
    ) {
        entries += name to value
    }

    public fun entry(
        name: String,
        value: Int,
    ) {
        entries += name to value.toString()
    }
}

@KodegenDsl
public class CppCtorSpec {
    internal val docLines: MutableList<String> = mutableListOf()
    internal var isExplicit: Boolean = false
    internal var isConstexpr: Boolean = false
    internal var isNoexcept: Boolean = false
    internal val params: MutableList<CppParam> = mutableListOf()
    internal val memberInits: MutableList<Pair<String, String>> = mutableListOf()
    internal var isDefaulted: Boolean = false
    internal var isDeleted: Boolean = false
    internal var bodyBlock: (CppEmitter.() -> Unit)? = null

    public fun doc(vararg lines: String) {
        docLines += lines
    }

    public fun doc(lines: List<String>) {
        docLines += lines
    }

    public fun explicit() {
        isExplicit = true
    }

    public fun constexpr() {
        isConstexpr = true
    }

    public fun noexcept() {
        isNoexcept = true
    }

    public fun param(
        type: CppType,
        name: String,
        defaultValue: String? = null,
    ) {
        params += CppParam(type, name, defaultValue)
    }

    public fun param(
        type: String,
        name: String,
        defaultValue: String? = null,
    ) {
        param(CppType.raw(type), name, defaultValue)
    }

    public fun memberInit(
        field: String,
        expr: String,
    ) {
        memberInits += field to expr
    }

    public fun defaulted() {
        isDefaulted = true
    }

    public fun deleted() {
        isDeleted = true
    }

    public fun body(block: CppEmitter.() -> Unit) {
        bodyBlock = block
    }
}

@KodegenDsl
public class CppFuncSpec {
    internal val docLines: MutableList<String> = mutableListOf()
    internal val templateParams: MutableList<String> = mutableListOf()
    internal var returnType: CppType = CppType.VOID
    internal val params: MutableList<CppParam> = mutableListOf()
    internal var exportMacro: String = ""
    internal var isNodiscard: Boolean = false
    internal var isStatic: Boolean = false
    internal var isInline: Boolean = false
    internal var isConstexpr: Boolean = false
    internal var isVirtual: Boolean = false
    internal var isOverride: Boolean = false
    internal var isFinal: Boolean = false
    internal var isConstMethod: Boolean = false
    internal var isNoexcept: Boolean = false
    internal var bodyBlock: (CppEmitter.() -> Unit)? = null

    public fun doc(vararg lines: String) {
        docLines += lines
    }

    public fun doc(lines: List<String>) {
        docLines += lines
    }

    public fun nodiscard() {
        isNodiscard = true
    }

    public fun templateParam(
        name: String,
        kind: String = "typename",
    ) {
        templateParams += "$kind $name"
    }

    public fun returns(type: CppType) {
        returnType = type
    }

    public fun returns(type: String) {
        returnType = CppType.raw(type)
    }

    public fun param(
        type: CppType,
        name: String,
        defaultValue: String? = null,
    ) {
        params += CppParam(type, name, defaultValue)
    }

    public fun param(
        type: String,
        name: String,
        defaultValue: String? = null,
    ) {
        param(CppType.raw(type), name, defaultValue)
    }

    public fun export(macro: String) {
        exportMacro = macro
    }

    public fun static() {
        isStatic = true
    }

    public fun inline() {
        isInline = true
    }

    public fun constexpr() {
        isConstexpr = true
    }

    public fun virtual() {
        isVirtual = true
    }

    public fun override() {
        isOverride = true
    }

    public fun final() {
        isFinal = true
    }

    public fun const() {
        isConstMethod = true
    }

    public fun noexcept() {
        isNoexcept = true
    }

    public fun body(block: CppEmitter.() -> Unit) {
        bodyBlock = block
    }

    internal fun copySignatureFrom(
        src: CppFuncSpec,
        includeDocs: Boolean,
    ) {
        templateParams += src.templateParams
        returnType = src.returnType
        params += src.params
        exportMacro = src.exportMacro
        isNodiscard = src.isNodiscard
        isStatic = src.isStatic
        isInline = src.isInline
        isConstexpr = src.isConstexpr
        isVirtual = src.isVirtual
        isOverride = src.isOverride
        isFinal = src.isFinal
        isConstMethod = src.isConstMethod
        isNoexcept = src.isNoexcept
        if (includeDocs) {
            docLines += src.docLines
        }
    }
}
