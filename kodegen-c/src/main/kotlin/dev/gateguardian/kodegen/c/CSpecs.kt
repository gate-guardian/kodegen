package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.core.KodegenDsl

internal enum class CCompositeKind(
    val keyword: String,
) {
    STRUCT("struct"),
    UNION("union"),
}

internal data class CField(
    val type: CType,
    val name: String,
    val align: Int? = null,
    val specifierPrefix: String? = null,
) {
    init {
        if (align != null) {
            require(isPositivePowerOfTwo(align)) {
                "Field alignment must be a positive power of two, got $align"
            }
        }
        if (specifierPrefix != null) {
            require(specifierPrefix.isNotBlank()) { "Field specifierPrefix must not be blank" }
            require('\n' !in specifierPrefix && '\r' !in specifierPrefix) {
                "Field specifierPrefix must not contain line breaks"
            }
        }
    }
}

private fun isPositivePowerOfTwo(value: Int): Boolean = value > 0 && (value and (value - 1)) == 0

@KodegenDsl
public sealed class CCompositeSpec {
    internal val fields: MutableList<CField> = mutableListOf()
    internal var packAlignment: Int? = null
    internal val attributes: MutableList<String> = mutableListOf()

    /**
     * Adds a field declaration. Optional [align] emits `_Alignas(align)` (positive power of two),
     * and [specifierPrefix] emits a leading declaration specifier prefix (e.g. `"AC_ALIGNAS(16)"`)
     * before alignment and type.
     */
    public fun field(
        type: CType,
        name: String,
        align: Int? = null,
        specifierPrefix: String? = null,
    ) {
        fields += CField(type, name, align, specifierPrefix)
    }

    /**
     * Adds a field declaration from a raw type spelling. See [field] for [align] and [specifierPrefix].
     */
    public fun field(
        type: String,
        name: String,
        align: Int? = null,
        specifierPrefix: String? = null,
    ) {
        field(CType.raw(type), name, align, specifierPrefix)
    }

    /** Wraps the declaration in `#pragma pack(push, alignment)` / `#pragma pack(pop)`. */
    public fun pragmaPack(alignment: Int = 1) {
        require(isPositivePowerOfTwo(alignment)) {
            "pragmaPack alignment must be a positive power of two, got $alignment"
        }
        packAlignment = alignment
    }

    /** Appends a type attribute (e.g. `"__attribute__((packed))"`) after the `struct`/`union` keyword. */
    public fun attribute(attr: String) {
        require(attr.isNotBlank()) { "Attribute must not be blank" }
        require('\n' !in attr && '\r' !in attr) { "Attribute must not contain line breaks" }
        attributes += attr
    }
}

public class CStructSpec : CCompositeSpec()

public class CUnionSpec : CCompositeSpec()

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
