package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.core.KodegenDsl

@KodegenDsl
public class CStructSpec {
    internal val fields = mutableListOf<CParam>()

    public fun field(
        type: CType,
        name: String,
    ) {
        fields += CParam(type, name)
    }

    public fun field(
        type: String,
        name: String,
    ) {
        field(CType.raw(type), name)
    }
}

@KodegenDsl
public class CEnumSpec {
    internal val entries = mutableListOf<Pair<String, String?>>()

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
public class CFuncSpec {
    internal var returnType: CType = CType.VOID
    internal val params: MutableList<CParam> = mutableListOf()
    internal var exportMacro: String = ""
    internal var callingConvention: String = ""
    internal var isStatic: Boolean = false
    internal var isInline: Boolean = false
    internal var multilineParams: Boolean = false
    internal val docLines: MutableList<String> = mutableListOf()
    internal var bodyBlock: (CEmitter.() -> Unit)? = null

    public fun returns(type: CType) {
        returnType = type
    }

    public fun returns(type: String) {
        returnType = CType.raw(type)
    }

    public fun param(
        type: CType,
        name: String = "",
    ) {
        params += CParam(type, name)
    }

    public fun param(
        type: String,
        name: String = "",
    ) {
        param(CType.raw(type), name)
    }

    public fun export(macro: String) {
        exportMacro = macro
    }

    public fun callingConvention(convention: String) {
        callingConvention = convention
    }

    public fun static() {
        isStatic = true
    }

    public fun inline() {
        isInline = true
    }

    public fun multilineParams(enabled: Boolean = true) {
        multilineParams = enabled
    }

    public fun doc(vararg lines: String) {
        docLines += lines
    }

    public fun doc(lines: List<String>) {
        docLines += lines
    }

    public fun body(block: CEmitter.() -> Unit) {
        bodyBlock = block
    }

    internal fun copySignatureFrom(
        src: CFuncSpec,
        includeDocs: Boolean,
    ) {
        returnType = src.returnType
        params += src.params
        exportMacro = src.exportMacro
        callingConvention = src.callingConvention
        isStatic = src.isStatic
        isInline = src.isInline
        multilineParams = src.multilineParams
        if (includeDocs) {
            docLines += src.docLines
        }
    }
}
