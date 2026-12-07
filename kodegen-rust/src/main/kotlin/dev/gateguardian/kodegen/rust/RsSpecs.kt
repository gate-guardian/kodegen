package dev.gateguardian.kodegen.rust

import dev.gateguardian.kodegen.core.KodegenDsl

public enum class RsEdition {
    EDITION_2021,
    EDITION_2024,
}

public enum class RsVisibility(
    public val keyword: String,
) {
    PRIVATE(""),
    PUB("pub"),
    PUB_CRATE("pub(crate)"),
    PUB_SUPER("pub(super)"),
}

public enum class RsSelfParam(
    public val syntax: String,
) {
    NONE(""),
    VALUE("self"),
    REF("&self"),
    MUT_REF("&mut self"),
    MUT_VALUE("mut self"),
}

internal data class RsParam(
    val name: String,
    val type: RsType,
    val isMut: Boolean = false,
)

internal data class RsGenericParam(
    val declaration: String,
)

internal data class RsField(
    val name: String,
    val type: RsType,
    val visibility: RsVisibility = RsVisibility.PRIVATE,
    val docLines: List<String> = emptyList(),
    val attrs: List<String> = emptyList(),
)

internal sealed interface RsEnumVariant {
    val name: String
    val docLines: List<String>
    val attrs: List<String>

    data class Unit(
        override val name: String,
        override val docLines: List<String> = emptyList(),
        override val attrs: List<String> = emptyList(),
        val discriminant: String? = null,
    ) : RsEnumVariant

    data class Tuple(
        override val name: String,
        val types: List<RsType>,
        override val docLines: List<String> = emptyList(),
        override val attrs: List<String> = emptyList(),
    ) : RsEnumVariant

    data class Struct(
        override val name: String,
        val fields: List<RsField>,
        override val docLines: List<String> = emptyList(),
        override val attrs: List<String> = emptyList(),
    ) : RsEnumVariant
}

@KodegenDsl
public sealed class RsDeclSpec {
    internal var visibility: RsVisibility = RsVisibility.PRIVATE
    internal val docLines: MutableList<String> = mutableListOf()
    internal val attrs: MutableList<String> = mutableListOf()

    public fun visibility(vis: RsVisibility) {
        visibility = vis
    }

    public fun pub() {
        visibility = RsVisibility.PUB
    }

    public fun pubCrate() {
        visibility = RsVisibility.PUB_CRATE
    }

    public fun doc(vararg lines: String) {
        docLines += lines
    }

    public fun doc(lines: List<String>) {
        docLines += lines
    }

    public fun attr(attribute: String) {
        attrs += attribute
    }
}

public sealed class RsTypeDeclSpec : RsDeclSpec() {
    public fun derive(vararg traits: String) {
        if (traits.isNotEmpty()) {
            attrs += "derive(${traits.joinToString(", ")})"
        }
    }

    public fun repr(vararg reprs: String) {
        if (reprs.isNotEmpty()) {
            attrs += "repr(${reprs.joinToString(", ")})"
        }
    }
}

public class RsStructSpec : RsTypeDeclSpec() {
    internal val generics: MutableList<RsGenericParam> = mutableListOf()
    internal val wherePredicates: MutableList<String> = mutableListOf()
    internal val fields: MutableList<RsField> = mutableListOf()
    internal val tupleFields: MutableList<Pair<RsVisibility, RsType>> = mutableListOf()
    internal var isTupleStruct: Boolean = false

    public fun lifetime(
        name: String,
        vararg bounds: String,
    ) {
        val clean = name.removePrefix("'")
        val decl = if (bounds.isEmpty()) "'$clean" else "'$clean: ${bounds.joinToString(" + ")}"
        generics += RsGenericParam(decl)
    }

    public fun typeParam(
        name: String,
        vararg bounds: String,
    ) {
        val decl = if (bounds.isEmpty()) name else "$name: ${bounds.joinToString(" + ")}"
        generics += RsGenericParam(decl)
    }

    public fun whereClause(predicate: String) {
        wherePredicates += predicate
    }

    public fun field(
        name: String,
        type: RsType,
        visibility: RsVisibility = RsVisibility.PRIVATE,
        doc: List<String> = emptyList(),
        attrs: List<String> = emptyList(),
    ) {
        require(!isTupleStruct) { "Rust struct cannot combine tupleField(...) and field(...)" }
        fields += RsField(name, type, visibility, doc, attrs)
    }

    public fun field(
        name: String,
        type: String,
        visibility: RsVisibility = RsVisibility.PRIVATE,
        doc: List<String> = emptyList(),
        attrs: List<String> = emptyList(),
    ) {
        field(name, RsType.parse(type), visibility, doc, attrs)
    }

    public fun tupleField(
        type: RsType,
        visibility: RsVisibility = RsVisibility.PRIVATE,
    ) {
        require(fields.isEmpty()) { "Rust struct cannot combine field(...) and tupleField(...)" }
        isTupleStruct = true
        tupleFields += visibility to type
    }

    public fun tupleField(
        type: String,
        visibility: RsVisibility = RsVisibility.PRIVATE,
    ) {
        tupleField(RsType.parse(type), visibility)
    }
}

public class RsEnumSpec : RsTypeDeclSpec() {
    internal val generics: MutableList<RsGenericParam> = mutableListOf()
    internal val wherePredicates: MutableList<String> = mutableListOf()
    internal val variants: MutableList<RsEnumVariant> = mutableListOf()

    public fun lifetime(
        name: String,
        vararg bounds: String,
    ) {
        val clean = name.removePrefix("'")
        val decl = if (bounds.isEmpty()) "'$clean" else "'$clean: ${bounds.joinToString(" + ")}"
        generics += RsGenericParam(decl)
    }

    public fun typeParam(
        name: String,
        vararg bounds: String,
    ) {
        val decl = if (bounds.isEmpty()) name else "$name: ${bounds.joinToString(" + ")}"
        generics += RsGenericParam(decl)
    }

    public fun whereClause(predicate: String) {
        wherePredicates += predicate
    }

    public fun unitVariant(
        name: String,
        discriminant: String? = null,
        doc: List<String> = emptyList(),
        attrs: List<String> = emptyList(),
    ) {
        variants += RsEnumVariant.Unit(name, doc, attrs, discriminant)
    }

    public fun tupleVariant(
        name: String,
        firstType: RsType,
        vararg moreTypes: RsType,
        doc: List<String> = emptyList(),
        attrs: List<String> = emptyList(),
    ) {
        variants += RsEnumVariant.Tuple(name, listOf(firstType, *moreTypes), doc, attrs)
    }

    public fun tupleVariant(
        name: String,
        firstType: String,
        vararg moreTypes: String,
        doc: List<String> = emptyList(),
        attrs: List<String> = emptyList(),
    ) {
        variants += RsEnumVariant.Tuple(name, listOf(firstType, *moreTypes).map(RsType::parse), doc, attrs)
    }

    public fun structVariant(
        name: String,
        spec: RsEnumStructVariantSpec.() -> Unit,
    ) {
        val built = RsEnumStructVariantSpec().apply(spec)
        variants += RsEnumVariant.Struct(name, built.fields, built.docLines, built.attrs)
    }
}

@KodegenDsl
public class RsEnumStructVariantSpec {
    internal val docLines: MutableList<String> = mutableListOf()
    internal val attrs: MutableList<String> = mutableListOf()
    internal val fields: MutableList<RsField> = mutableListOf()

    public fun doc(vararg lines: String) {
        docLines += lines
    }

    public fun doc(lines: List<String>) {
        docLines += lines
    }

    public fun attr(attribute: String) {
        attrs += attribute
    }

    public fun field(
        name: String,
        type: RsType,
        doc: List<String> = emptyList(),
        attrs: List<String> = emptyList(),
    ) {
        fields += RsField(name, type, RsVisibility.PRIVATE, doc, attrs)
    }

    public fun field(
        name: String,
        type: String,
        doc: List<String> = emptyList(),
        attrs: List<String> = emptyList(),
    ) {
        field(name, RsType.parse(type), doc, attrs)
    }
}

public class RsTraitSpec : RsDeclSpec() {
    internal val generics: MutableList<RsGenericParam> = mutableListOf()
    internal val superTraits: MutableList<Any> = mutableListOf()
    internal val wherePredicates: MutableList<String> = mutableListOf()
    internal var bodyBlock: (RsEmitter.() -> Unit)? = null

    public fun lifetime(
        name: String,
        vararg bounds: String,
    ) {
        val clean = name.removePrefix("'")
        val decl = if (bounds.isEmpty()) "'$clean" else "'$clean: ${bounds.joinToString(" + ")}"
        generics += RsGenericParam(decl)
    }

    public fun typeParam(
        name: String,
        vararg bounds: String,
    ) {
        val decl = if (bounds.isEmpty()) name else "$name: ${bounds.joinToString(" + ")}"
        generics += RsGenericParam(decl)
    }

    public fun superTrait(bound: String) {
        superTraits += bound
    }

    public fun superTrait(type: RsType) {
        superTraits += type
    }

    public fun whereClause(predicate: String) {
        wherePredicates += predicate
    }

    public fun body(block: RsEmitter.() -> Unit) {
        bodyBlock = block
    }
}

@KodegenDsl
public class RsImplSpec {
    internal val generics: MutableList<RsGenericParam> = mutableListOf()
    internal val attrs: MutableList<String> = mutableListOf()
    internal var traitType: RsType? = null
    internal val wherePredicates: MutableList<String> = mutableListOf()
    internal var bodyBlock: (RsEmitter.() -> Unit)? = null

    public fun lifetime(name: String) {
        generics += RsGenericParam("'${name.removePrefix("'")}")
    }

    public fun typeParam(
        name: String,
        vararg bounds: String,
    ) {
        val decl = if (bounds.isEmpty()) name else "$name: ${bounds.joinToString(" + ")}"
        generics += RsGenericParam(decl)
    }

    public fun forTrait(trait: RsType) {
        traitType = trait
    }

    public fun forTrait(trait: String) {
        traitType = RsType.parse(trait)
    }

    public fun attr(attribute: String) {
        attrs += attribute
    }

    public fun whereClause(predicate: String) {
        wherePredicates += predicate
    }

    public fun body(block: RsEmitter.() -> Unit) {
        bodyBlock = block
    }
}

public class RsFnSpec : RsDeclSpec() {
    internal var isUnsafe: Boolean = false
    internal var isAsync: Boolean = false
    internal var isConst: Boolean = false
    internal var externAbi: String? = null
    internal val generics: MutableList<RsGenericParam> = mutableListOf()
    internal val wherePredicates: MutableList<String> = mutableListOf()
    internal var selfParam: RsSelfParam = RsSelfParam.NONE
    internal val params: MutableList<RsParam> = mutableListOf()
    internal var returnType: RsType? = null
    internal var hasNoMangle: Boolean = false
    internal var noMangleUnsafeOverride: Boolean? = null
    internal var bodyBlock: (RsEmitter.() -> Unit)? = null

    /**
     * Marks this function with a `no_mangle` attribute.
     *
     * By default, emits `#[unsafe(no_mangle)]` on [RsEdition.EDITION_2024] and `#[no_mangle]` on
     * [RsEdition.EDITION_2021]; pass [unsafeAttr] to override explicitly.
     */
    public fun noMangle(unsafeAttr: Boolean? = null) {
        hasNoMangle = true
        noMangleUnsafeOverride = unsafeAttr
    }

    public fun unsafe() {
        isUnsafe = true
    }

    public fun async() {
        isAsync = true
    }

    public fun const() {
        isConst = true
    }

    public fun externAbi(abi: String = "C") {
        externAbi = abi
    }

    public fun lifetime(
        name: String,
        vararg bounds: String,
    ) {
        val clean = name.removePrefix("'")
        val decl = if (bounds.isEmpty()) "'$clean" else "'$clean: ${bounds.joinToString(" + ")}"
        generics += RsGenericParam(decl)
    }

    public fun typeParam(
        name: String,
        vararg bounds: String,
    ) {
        val decl = if (bounds.isEmpty()) name else "$name: ${bounds.joinToString(" + ")}"
        generics += RsGenericParam(decl)
    }

    public fun whereClause(predicate: String) {
        wherePredicates += predicate
    }

    public fun selfParam(kind: RsSelfParam) {
        selfParam = kind
    }

    public fun param(
        name: String,
        type: RsType,
        isMut: Boolean = false,
    ) {
        params += RsParam(name, type, isMut)
    }

    public fun param(
        name: String,
        type: String,
        isMut: Boolean = false,
    ) {
        param(name, RsType.parse(type), isMut)
    }

    public fun returns(type: RsType) {
        returnType = type
    }

    public fun returns(type: String) {
        returnType = RsType.parse(type)
    }

    public fun body(block: RsEmitter.() -> Unit) {
        bodyBlock = block
    }
}

@KodegenDsl
public class RsMatchScope internal constructor(
    private val emitter: RsEmitter,
) {
    public fun arm(
        patternTemplate: String,
        vararg args: Any,
        body: RsEmitter.() -> Unit,
    ) {
        emitter.emit(patternTemplate, *args)
        emitter.emitRaw(" => ")
        emitter.armBodyBlock(body)
    }

    public fun exprArm(
        pattern: String,
        exprTemplate: String,
        vararg args: Any,
    ) {
        emitter.emitRaw("$pattern => ")
        emitter.emit(exprTemplate, *args)
        emitter.rawLine(",")
    }
}
