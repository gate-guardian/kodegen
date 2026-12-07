package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.core.CodeSnippet
import dev.gateguardian.kodegen.jvm.JvmType
import kotlin.reflect.KClass

public sealed class KtTypeWithSupersSpec : KtDeclSpec() {
    internal val superTypes: MutableList<KtSuperType> = mutableListOf()
    internal var bodyBlock: (KtEmitter.() -> Unit)? = null

    public fun superType(type: JvmType) {
        superTypes += KtSuperType(type)
    }

    public fun superType(type: String) {
        superTypes += KtSuperType(KtTypes.parse(type))
    }

    public inline fun <reified T> superType() {
        superType(ktType<T>())
    }

    public fun superCall(
        type: JvmType,
        argsTemplate: String = "",
        vararg args: Any,
    ) {
        superTypes += KtSuperType(type, constructorArgs = CodeSnippet.of(argsTemplate, *args))
    }

    public fun superCall(
        type: String,
        argsTemplate: String = "",
        vararg args: Any,
    ) {
        superCall(KtTypes.parse(type), argsTemplate, *args)
    }

    public fun superCall(
        type: JvmType,
        args: CodeSnippet,
    ) {
        superTypes += KtSuperType(type, constructorArgs = args)
    }

    public fun superCall(
        type: String,
        args: CodeSnippet,
    ) {
        superCall(KtTypes.parse(type), args)
    }

    public inline fun <reified T> superCall() {
        superCall(ktType<T>(), "")
    }

    public fun superDelegate(
        type: JvmType,
        delegateTemplate: String,
        vararg args: Any,
    ) {
        superTypes += KtSuperType(type, delegate = CodeSnippet.of(delegateTemplate, *args))
    }

    public fun superDelegate(
        type: String,
        delegateTemplate: String,
        vararg args: Any,
    ) {
        superDelegate(KtTypes.parse(type), delegateTemplate, *args)
    }

    public fun superDelegate(
        type: JvmType,
        delegate: CodeSnippet,
    ) {
        superTypes += KtSuperType(type, delegate = delegate)
    }

    public fun superDelegate(
        type: String,
        delegate: CodeSnippet,
    ) {
        superDelegate(KtTypes.parse(type), delegate)
    }

    public fun body(block: KtEmitter.() -> Unit) {
        bodyBlock = block
    }
}

public sealed class KtPrimaryCtorSpec : KtTypeWithSupersSpec() {
    internal val typeParams: MutableList<KtTypeParam> = mutableListOf()
    internal val primaryParams: MutableList<KtParam> = mutableListOf()

    public fun typeParam(
        name: String,
        variance: KtVariance = KtVariance.INVARIANT,
    ) {
        typeParams += KtTypeParam(name, emptyList(), variance, isReified = false)
    }

    public fun typeParam(
        name: String,
        firstBound: JvmType,
        vararg moreBounds: JvmType,
        variance: KtVariance = KtVariance.INVARIANT,
    ) {
        typeParams += KtTypeParam(name, listOf(firstBound, *moreBounds), variance, isReified = false)
    }

    public fun typeParam(
        name: String,
        firstBound: String,
        vararg moreBounds: String,
        variance: KtVariance = KtVariance.INVARIANT,
    ) {
        typeParams +=
            KtTypeParam(name, listOf(firstBound, *moreBounds).map(KtTypes::parse), variance, isReified = false)
    }

    public fun typeParam(
        name: String,
        firstBound: KClass<*>,
        vararg moreBounds: KClass<*>,
        variance: KtVariance = KtVariance.INVARIANT,
    ) {
        typeParams += KtTypeParam(name, listOf(firstBound, *moreBounds).map(KtTypes::of), variance, isReified = false)
    }

    public fun valParam(
        name: String,
        type: JvmType,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
    ) {
        primaryParams += KtParam(name, type, propKind = KtPropKind.VAL, defaultValue, modifiers)
    }

    public fun valParam(
        name: String,
        type: String,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
    ) {
        valParam(name, KtTypes.parse(type), defaultValue, modifiers)
    }

    public inline fun <reified T> valParam(
        name: String,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
    ) {
        valParam(name, ktType<T>(), defaultValue, modifiers)
    }

    public fun varParam(
        name: String,
        type: JvmType,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
    ) {
        primaryParams += KtParam(name, type, propKind = KtPropKind.VAR, defaultValue, modifiers)
    }

    public fun varParam(
        name: String,
        type: String,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
    ) {
        varParam(name, KtTypes.parse(type), defaultValue, modifiers)
    }

    public inline fun <reified T> varParam(
        name: String,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
    ) {
        varParam(name, ktType<T>(), defaultValue, modifiers)
    }
}

public class KtDataClassSpec : KtPrimaryCtorSpec()

public class KtClassSpec : KtPrimaryCtorSpec() {
    public fun open() {
        addNonVisibilityModifier(KtModifier.OPEN)
    }

    public fun abstract() {
        addNonVisibilityModifier(KtModifier.ABSTRACT)
    }

    public fun final() {
        addNonVisibilityModifier(KtModifier.FINAL)
    }

    public fun sealed() {
        addNonVisibilityModifier(KtModifier.SEALED)
    }

    public fun value() {
        addNonVisibilityModifier(KtModifier.VALUE)
    }

    public fun inner() {
        addNonVisibilityModifier(KtModifier.INNER)
    }

    public fun enum() {
        addNonVisibilityModifier(KtModifier.ENUM)
    }

    public fun annotation() {
        addNonVisibilityModifier(KtModifier.ANNOTATION)
    }

    public fun param(
        name: String,
        type: JvmType,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
        isVararg: Boolean = false,
    ) {
        primaryParams += KtParam(name, type, propKind = null, defaultValue, modifiers, isVararg)
    }

    public fun param(
        name: String,
        type: String,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
        isVararg: Boolean = false,
    ) {
        param(name, KtTypes.parse(type), defaultValue, modifiers, isVararg)
    }

    public inline fun <reified T> param(
        name: String,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
        isVararg: Boolean = false,
    ) {
        param(name, ktType<T>(), defaultValue, modifiers, isVararg)
    }
}

public class KtInterfaceSpec : KtDeclSpec() {
    internal val typeParams: MutableList<KtTypeParam> = mutableListOf()
    internal val superInterfaces: MutableList<JvmType> = mutableListOf()
    internal var bodyBlock: (KtEmitter.() -> Unit)? = null

    public fun sealed() {
        addNonVisibilityModifier(KtModifier.SEALED)
    }

    public fun typeParam(
        name: String,
        variance: KtVariance = KtVariance.INVARIANT,
    ) {
        typeParams += KtTypeParam(name, emptyList(), variance, isReified = false)
    }

    public fun typeParam(
        name: String,
        firstBound: JvmType,
        vararg moreBounds: JvmType,
        variance: KtVariance = KtVariance.INVARIANT,
    ) {
        typeParams += KtTypeParam(name, listOf(firstBound, *moreBounds), variance, isReified = false)
    }

    public fun typeParam(
        name: String,
        firstBound: String,
        vararg moreBounds: String,
        variance: KtVariance = KtVariance.INVARIANT,
    ) {
        typeParams +=
            KtTypeParam(name, listOf(firstBound, *moreBounds).map(KtTypes::parse), variance, isReified = false)
    }

    public fun typeParam(
        name: String,
        firstBound: KClass<*>,
        vararg moreBounds: KClass<*>,
        variance: KtVariance = KtVariance.INVARIANT,
    ) {
        typeParams += KtTypeParam(name, listOf(firstBound, *moreBounds).map(KtTypes::of), variance, isReified = false)
    }

    public fun superType(type: JvmType) {
        superInterfaces += type
    }

    public fun superType(type: String) {
        superInterfaces += KtTypes.parse(type)
    }

    public inline fun <reified T> superType() {
        superType(ktType<T>())
    }

    public fun body(block: KtEmitter.() -> Unit) {
        bodyBlock = block
    }
}

public class KtObjectSpec : KtTypeWithSupersSpec() {
    public fun data() {
        addNonVisibilityModifier(KtModifier.DATA)
    }
}

public class KtFunSpec : KtDeclSpec() {
    internal var returnType: JvmType? = null
    internal val typeParams: MutableList<KtTypeParam> = mutableListOf()
    internal val params: MutableList<KtParam> = mutableListOf()
    internal var bodyBlock: (KtEmitter.() -> Unit)? = null
    internal var hasEmptyBody: Boolean = false
    internal var exprSnippet: CodeSnippet? = null

    public fun open() {
        addNonVisibilityModifier(KtModifier.OPEN)
    }

    public fun abstract() {
        addNonVisibilityModifier(KtModifier.ABSTRACT)
    }

    public fun final() {
        addNonVisibilityModifier(KtModifier.FINAL)
    }

    public fun override() {
        addNonVisibilityModifier(KtModifier.OVERRIDE)
    }

    public fun inline() {
        addNonVisibilityModifier(KtModifier.INLINE)
    }

    public fun suspend() {
        addNonVisibilityModifier(KtModifier.SUSPEND)
    }

    public fun operator() {
        addNonVisibilityModifier(KtModifier.OPERATOR)
    }

    public fun infix() {
        addNonVisibilityModifier(KtModifier.INFIX)
    }

    public fun external() {
        addNonVisibilityModifier(KtModifier.EXTERNAL)
    }

    public fun tailrec() {
        addNonVisibilityModifier(KtModifier.TAILREC)
    }

    public fun returns(type: JvmType) {
        returnType = type
    }

    public fun returns(type: String) {
        returnType = KtTypes.parse(type)
    }

    public inline fun <reified T> returns() {
        returns(ktType<T>())
    }

    public fun typeParam(
        name: String,
        variance: KtVariance = KtVariance.INVARIANT,
        isReified: Boolean = false,
    ) {
        typeParams += KtTypeParam(name, emptyList(), variance, isReified)
    }

    public fun typeParam(
        name: String,
        firstBound: JvmType,
        vararg moreBounds: JvmType,
        variance: KtVariance = KtVariance.INVARIANT,
        isReified: Boolean = false,
    ) {
        typeParams += KtTypeParam(name, listOf(firstBound, *moreBounds), variance, isReified)
    }

    public fun typeParam(
        name: String,
        firstBound: String,
        vararg moreBounds: String,
        variance: KtVariance = KtVariance.INVARIANT,
        isReified: Boolean = false,
    ) {
        typeParams += KtTypeParam(name, listOf(firstBound, *moreBounds).map(KtTypes::parse), variance, isReified)
    }

    public fun typeParam(
        name: String,
        firstBound: KClass<*>,
        vararg moreBounds: KClass<*>,
        variance: KtVariance = KtVariance.INVARIANT,
        isReified: Boolean = false,
    ) {
        typeParams += KtTypeParam(name, listOf(firstBound, *moreBounds).map(KtTypes::of), variance, isReified)
    }

    public fun reifiedTypeParam(name: String) {
        typeParam(name, isReified = true)
    }

    public fun reifiedTypeParam(
        name: String,
        firstBound: JvmType,
        vararg moreBounds: JvmType,
    ) {
        typeParam(name, firstBound, *moreBounds, isReified = true)
    }

    public fun reifiedTypeParam(
        name: String,
        firstBound: String,
        vararg moreBounds: String,
    ) {
        typeParam(name, firstBound, *moreBounds, isReified = true)
    }

    public fun reifiedTypeParam(
        name: String,
        firstBound: KClass<*>,
        vararg moreBounds: KClass<*>,
    ) {
        typeParam(name, firstBound, *moreBounds, isReified = true)
    }

    public fun param(
        name: String,
        type: JvmType,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
        isVararg: Boolean = false,
    ) {
        params += KtParam(name, type, propKind = null, defaultValue, modifiers, isVararg)
    }

    public fun param(
        name: String,
        type: String,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
        isVararg: Boolean = false,
    ) {
        param(name, KtTypes.parse(type), defaultValue, modifiers, isVararg)
    }

    public inline fun <reified T> param(
        name: String,
        defaultValue: String? = null,
        modifiers: List<KtModifier> = emptyList(),
        isVararg: Boolean = false,
    ) {
        param(name, ktType<T>(), defaultValue, modifiers, isVararg)
    }

    public fun varargParam(
        name: String,
        type: JvmType,
    ) {
        param(name, type, isVararg = true)
    }

    public fun varargParam(
        name: String,
        type: String,
    ) {
        param(name, type, isVararg = true)
    }

    public inline fun <reified T> varargParam(name: String) {
        varargParam(name, ktType<T>())
    }

    public fun emptyBody() {
        require(bodyBlock == null && exprSnippet == null) {
            "Function cannot combine emptyBody() with body {} or expr(...)"
        }
        hasEmptyBody = true
    }

    public fun body(block: KtEmitter.() -> Unit) {
        require(!hasEmptyBody && exprSnippet == null) {
            "Function cannot combine body {} with emptyBody() or expr(...)"
        }
        bodyBlock = block
    }

    public fun expr(
        template: String,
        vararg args: Any,
    ) {
        expr(CodeSnippet.of(template, *args))
    }

    public fun expr(snippet: CodeSnippet) {
        require(bodyBlock == null && !hasEmptyBody) {
            "Function cannot combine expr(...) with body {} or emptyBody()"
        }
        exprSnippet = snippet
    }
}

public sealed class KtPropSpec : KtDeclSpec() {
    internal var propType: JvmType? = null
    internal var initSnippet: CodeSnippet? = null

    public fun open() {
        addNonVisibilityModifier(KtModifier.OPEN)
    }

    public fun abstract() {
        addNonVisibilityModifier(KtModifier.ABSTRACT)
    }

    public fun final() {
        addNonVisibilityModifier(KtModifier.FINAL)
    }

    public fun override() {
        addNonVisibilityModifier(KtModifier.OVERRIDE)
    }

    public fun external() {
        addNonVisibilityModifier(KtModifier.EXTERNAL)
    }

    public fun type(type: JvmType) {
        propType = type
    }

    public fun type(type: String) {
        propType = KtTypes.parse(type)
    }

    public inline fun <reified T> type() {
        type(ktType<T>())
    }

    public fun init(
        template: String,
        vararg args: Any,
    ) {
        initSnippet = CodeSnippet.of(template, *args)
    }

    public fun init(snippet: CodeSnippet) {
        initSnippet = snippet
    }
}

public class KtValPropSpec : KtPropSpec() {
    public fun const() {
        addNonVisibilityModifier(KtModifier.CONST)
    }
}

public class KtVarPropSpec : KtPropSpec() {
    public fun lateinit() {
        addNonVisibilityModifier(KtModifier.LATEINIT)
    }
}
