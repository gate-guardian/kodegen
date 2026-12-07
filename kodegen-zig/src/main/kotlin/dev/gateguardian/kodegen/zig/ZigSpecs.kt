package dev.gateguardian.kodegen.zig

import dev.gateguardian.kodegen.core.KodegenDsl

internal enum class ZigStructLayout(
    val prefix: String,
) {
    NORMAL(""),
    EXTERN("extern "),
    PACKED("packed "),
}

internal enum class ZigUnionKind(
    val header: String,
) {
    NORMAL("union"),
    TAGGED_AUTO("union(enum)"),
    EXTERN("extern union"),
    PACKED("packed union"),
}

internal data class ZigField(
    val name: String,
    val type: ZigType,
    val defaultValue: String? = null,
    val alignExpr: String? = null,
    val docLines: List<String> = emptyList(),
)

internal data class ZigEnumEntry(
    val name: String,
    val value: String? = null,
    val docLines: List<String> = emptyList(),
)

@KodegenDsl
public sealed class ZigDeclSpec {
    internal var isPublic: Boolean = false
    internal val docLines: MutableList<String> = mutableListOf()

    public fun pub() {
        isPublic = true
    }

    public fun doc(vararg lines: String) {
        docLines += lines
    }

    public fun doc(lines: List<String>) {
        docLines += lines
    }
}

public class ZigStructSpec : ZigDeclSpec() {
    internal var layout: ZigStructLayout = ZigStructLayout.NORMAL
    internal val fields: MutableList<ZigField> = mutableListOf()
    internal var bodyBlock: (ZigEmitter.() -> Unit)? = null

    public fun extern() {
        layout = ZigStructLayout.EXTERN
    }

    public fun packed() {
        layout = ZigStructLayout.PACKED
    }

    public fun field(
        name: String,
        type: ZigType,
        defaultValue: String? = null,
        align: String? = null,
        doc: List<String> = emptyList(),
    ) {
        fields += ZigField(name, type, defaultValue, align, doc)
    }

    public fun field(
        name: String,
        type: String,
        defaultValue: String? = null,
        align: String? = null,
        doc: List<String> = emptyList(),
    ) {
        field(name, ZigType.parse(type), defaultValue, align, doc)
    }

    public fun body(block: ZigEmitter.() -> Unit) {
        bodyBlock = block
    }
}

public class ZigEnumSpec : ZigDeclSpec() {
    internal var backingType: ZigType? = null
    internal val entries: MutableList<ZigEnumEntry> = mutableListOf()
    internal var bodyBlock: (ZigEmitter.() -> Unit)? = null

    public fun backingType(type: ZigType) {
        backingType = type
    }

    public fun backingType(type: String) {
        backingType = ZigType.parse(type)
    }

    public fun entry(
        name: String,
        value: String? = null,
        doc: List<String> = emptyList(),
    ) {
        entries += ZigEnumEntry(name, value, doc)
    }

    public fun entry(
        name: String,
        value: Int,
        doc: List<String> = emptyList(),
    ) {
        entries += ZigEnumEntry(name, value.toString(), doc)
    }

    public fun body(block: ZigEmitter.() -> Unit) {
        bodyBlock = block
    }
}

public class ZigUnionSpec : ZigDeclSpec() {
    internal var kind: ZigUnionKind = ZigUnionKind.NORMAL
    internal var tagType: ZigType? = null
    internal val fields: MutableList<ZigField> = mutableListOf()
    internal var bodyBlock: (ZigEmitter.() -> Unit)? = null

    public fun taggedEnum() {
        kind = ZigUnionKind.TAGGED_AUTO
        tagType = null
    }

    public fun tagged(enumType: ZigType) {
        tagType = enumType
    }

    public fun tagged(enumType: String) {
        tagType = ZigType.parse(enumType)
    }

    public fun extern() {
        kind = ZigUnionKind.EXTERN
        tagType = null
    }

    public fun packed() {
        kind = ZigUnionKind.PACKED
        tagType = null
    }

    public fun field(
        name: String,
        type: ZigType,
        defaultValue: String? = null,
        doc: List<String> = emptyList(),
    ) {
        fields += ZigField(name, type, defaultValue, null, doc)
    }

    public fun field(
        name: String,
        type: String,
        defaultValue: String? = null,
        doc: List<String> = emptyList(),
    ) {
        field(name, ZigType.parse(type), defaultValue, doc)
    }

    public fun body(block: ZigEmitter.() -> Unit) {
        bodyBlock = block
    }
}

public class ZigFnSpec : ZigDeclSpec() {
    internal var isExport: Boolean = false
    internal var externAbi: String? = null
    internal var isInline: Boolean = false
    internal var callingConvention: String? = null
    internal val params: MutableList<ZigParam> = mutableListOf()
    internal var returnType: ZigType = ZigType.VOID
    internal var bodyBlock: (ZigEmitter.() -> Unit)? = null

    public fun export() {
        isExport = true
    }

    public fun externAbi(abi: String = "c") {
        externAbi = abi
    }

    public fun inline() {
        isInline = true
    }

    public fun callingConvention(conv: String = ".c") {
        callingConvention = conv
    }

    public fun param(
        name: String,
        type: ZigType,
        isComptime: Boolean = false,
        isNoAlias: Boolean = false,
    ) {
        params += ZigParam(name, type, isComptime, isNoAlias)
    }

    public fun param(
        name: String,
        type: String,
        isComptime: Boolean = false,
        isNoAlias: Boolean = false,
    ) {
        param(name, ZigType.parse(type), isComptime, isNoAlias)
    }

    public fun returns(type: ZigType) {
        returnType = type
    }

    public fun returns(type: String) {
        returnType = ZigType.parse(type)
    }

    public fun body(block: ZigEmitter.() -> Unit) {
        bodyBlock = block
    }
}

@KodegenDsl
public class ZigCImportScope internal constructor(
    private val emitter: ZigEmitter,
) {
    public fun include(header: String) {
        emitter.stmt("@cInclude(%S)", header)
    }

    public fun define(
        name: String,
        value: String = "",
    ) {
        emitter.stmt("@cDefine(%S, %S)", name, value)
    }

    public fun undef(name: String) {
        emitter.stmt("@cUndef(%S)", name)
    }
}

internal fun escapeZigCapture(capture: String): String =
    if (capture.startsWith("*") && capture.length > 1) {
        "*${ZigSyntax.escapeIdent(capture.substring(1))}"
    } else {
        ZigSyntax.escapeIdent(capture)
    }

@KodegenDsl
public class ZigSwitchScope internal constructor(
    private val emitter: ZigEmitter,
) {
    public fun branch(
        patternTemplate: String,
        vararg args: Any,
        capture: String? = null,
        body: ZigEmitter.() -> Unit,
    ) {
        emitter.emit(patternTemplate, *args)
        emitter.emitRaw(" => ")
        if (capture != null) emitter.emitRaw("|${escapeZigCapture(capture)}| ")
        emitter.switchBodyBlock(body)
    }

    public fun exprBranch(
        pattern: String,
        exprTemplate: String,
        vararg args: Any,
    ) {
        emitter.emitRaw("$pattern => ")
        emitter.emit(exprTemplate, *args)
        emitter.rawLine(",")
    }

    public fun elseBranch(body: ZigEmitter.() -> Unit) {
        emitter.emitRaw("else => ")
        emitter.switchBodyBlock(body)
    }

    public fun elseExpr(
        exprTemplate: String,
        vararg args: Any,
    ) {
        emitter.emitRaw("else => ")
        emitter.emit(exprTemplate, *args)
        emitter.rawLine(",")
    }
}
