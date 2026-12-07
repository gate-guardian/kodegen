package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.core.CodeSnippet
import dev.gateguardian.kodegen.jvm.JvmAnnotation
import dev.gateguardian.kodegen.jvm.JvmType
import kotlin.reflect.KClass

public class JavaClassSpec : JavaDeclSpec() {
    internal val typeParams: MutableList<JavaTypeParam> = mutableListOf()
    internal var superClass: JvmType? = null
    internal val interfaces: MutableList<JvmType> = mutableListOf()
    internal var bodyBlock: (JavaEmitter.() -> Unit)? = null

    public fun typeParam(name: String) {
        typeParams += JavaTypeParam(name, emptyList())
    }

    public fun typeParam(
        name: String,
        firstBound: JvmType,
        vararg moreBounds: JvmType,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds))
    }

    public fun typeParam(
        name: String,
        firstBound: String,
        vararg moreBounds: String,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds).map(JavaTypes::parse))
    }

    public fun typeParam(
        name: String,
        firstBound: KClass<*>,
        vararg moreBounds: KClass<*>,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds).map(JavaTypes::of))
    }

    public fun extends(type: JvmType) {
        superClass = type
    }

    public fun extends(type: String) {
        superClass = JavaTypes.parse(type)
    }

    public inline fun <reified T> extends() {
        extends(javaType<T>())
    }

    public fun implements(
        first: JvmType,
        vararg more: JvmType,
    ) {
        interfaces += first
        interfaces.addAll(more)
    }

    public fun implements(
        first: String,
        vararg more: String,
    ) {
        interfaces += JavaTypes.parse(first)
        more.forEach { interfaces += JavaTypes.parse(it) }
    }

    public fun implements(
        first: KClass<*>,
        vararg more: KClass<*>,
    ) {
        interfaces += JavaTypes.of(first)
        more.forEach { interfaces += JavaTypes.of(it) }
    }

    public inline fun <reified T> implements() {
        implements(javaType<T>())
    }

    public fun static() {
        addNonVisibilityModifier(JavaModifier.STATIC)
    }

    public fun final() {
        addNonVisibilityModifier(JavaModifier.FINAL)
    }

    public fun abstract() {
        addNonVisibilityModifier(JavaModifier.ABSTRACT)
    }

    public fun sealed() {
        addNonVisibilityModifier(JavaModifier.SEALED)
    }

    public fun nonSealed() {
        addNonVisibilityModifier(JavaModifier.NON_SEALED)
    }

    public fun strictfp() {
        addNonVisibilityModifier(JavaModifier.STRICTFP)
    }

    public fun body(block: JavaEmitter.() -> Unit) {
        bodyBlock = block
    }
}

public class JavaInterfaceSpec : JavaDeclSpec() {
    internal val typeParams: MutableList<JavaTypeParam> = mutableListOf()
    internal val superInterfaces: MutableList<JvmType> = mutableListOf()
    internal var bodyBlock: (JavaEmitter.() -> Unit)? = null

    public fun typeParam(name: String) {
        typeParams += JavaTypeParam(name, emptyList())
    }

    public fun typeParam(
        name: String,
        firstBound: JvmType,
        vararg moreBounds: JvmType,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds))
    }

    public fun typeParam(
        name: String,
        firstBound: String,
        vararg moreBounds: String,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds).map(JavaTypes::parse))
    }

    public fun typeParam(
        name: String,
        firstBound: KClass<*>,
        vararg moreBounds: KClass<*>,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds).map(JavaTypes::of))
    }

    public fun extends(
        first: JvmType,
        vararg more: JvmType,
    ) {
        superInterfaces += first
        superInterfaces.addAll(more)
    }

    public fun extends(
        first: String,
        vararg more: String,
    ) {
        superInterfaces += JavaTypes.parse(first)
        more.forEach { superInterfaces += JavaTypes.parse(it) }
    }

    public fun extends(
        first: KClass<*>,
        vararg more: KClass<*>,
    ) {
        superInterfaces += JavaTypes.of(first)
        more.forEach { superInterfaces += JavaTypes.of(it) }
    }

    public inline fun <reified T> extends() {
        extends(javaType<T>())
    }

    public fun static() {
        addNonVisibilityModifier(JavaModifier.STATIC)
    }

    public fun sealed() {
        addNonVisibilityModifier(JavaModifier.SEALED)
    }

    public fun nonSealed() {
        addNonVisibilityModifier(JavaModifier.NON_SEALED)
    }

    public fun strictfp() {
        addNonVisibilityModifier(JavaModifier.STRICTFP)
    }

    public fun body(block: JavaEmitter.() -> Unit) {
        bodyBlock = block
    }
}

public class JavaEnumSpec : JavaDeclSpec() {
    internal val interfaces: MutableList<JvmType> = mutableListOf()
    internal var bodyBlock: (JavaEmitter.() -> Unit)? = null

    public fun implements(
        first: JvmType,
        vararg more: JvmType,
    ) {
        interfaces += first
        interfaces.addAll(more)
    }

    public fun implements(
        first: String,
        vararg more: String,
    ) {
        interfaces += JavaTypes.parse(first)
        more.forEach { interfaces += JavaTypes.parse(it) }
    }

    public fun implements(
        first: KClass<*>,
        vararg more: KClass<*>,
    ) {
        interfaces += JavaTypes.of(first)
        more.forEach { interfaces += JavaTypes.of(it) }
    }

    public inline fun <reified T> implements() {
        implements(javaType<T>())
    }

    public fun static() {
        addNonVisibilityModifier(JavaModifier.STATIC)
    }

    public fun body(block: JavaEmitter.() -> Unit) {
        bodyBlock = block
    }
}

public class JavaRecordSpec : JavaDeclSpec() {
    internal val typeParams: MutableList<JavaTypeParam> = mutableListOf()
    internal val interfaces: MutableList<JvmType> = mutableListOf()
    internal val components: MutableList<JavaParam> = mutableListOf()
    internal var bodyBlock: (JavaEmitter.() -> Unit)? = null

    public fun static() {
        addNonVisibilityModifier(JavaModifier.STATIC)
    }

    public fun typeParam(name: String) {
        typeParams += JavaTypeParam(name, emptyList())
    }

    public fun typeParam(
        name: String,
        firstBound: JvmType,
        vararg moreBounds: JvmType,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds))
    }

    public fun typeParam(
        name: String,
        firstBound: String,
        vararg moreBounds: String,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds).map(JavaTypes::parse))
    }

    public fun typeParam(
        name: String,
        firstBound: KClass<*>,
        vararg moreBounds: KClass<*>,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds).map(JavaTypes::of))
    }

    public fun implements(
        first: JvmType,
        vararg more: JvmType,
    ) {
        interfaces += first
        interfaces.addAll(more)
    }

    public fun implements(
        first: String,
        vararg more: String,
    ) {
        interfaces += JavaTypes.parse(first)
        more.forEach { interfaces += JavaTypes.parse(it) }
    }

    public fun implements(
        first: KClass<*>,
        vararg more: KClass<*>,
    ) {
        interfaces += JavaTypes.of(first)
        more.forEach { interfaces += JavaTypes.of(it) }
    }

    public inline fun <reified T> implements() {
        implements(javaType<T>())
    }

    public fun component(
        type: JvmType,
        name: String,
        annotations: List<JvmAnnotation> = emptyList(),
    ) {
        components += JavaParam(type, name, annotations, isVarargs = false)
    }

    public fun component(
        type: String,
        name: String,
        annotations: List<JvmAnnotation> = emptyList(),
    ) {
        component(JavaTypes.parse(type), name, annotations)
    }

    public inline fun <reified T> component(
        name: String,
        annotations: List<JvmAnnotation> = emptyList(),
    ) {
        component(javaType<T>(), name, annotations)
    }

    public fun body(block: JavaEmitter.() -> Unit) {
        bodyBlock = block
    }
}

public sealed class JavaCallableSpec : JavaDeclSpec() {
    internal val typeParams: MutableList<JavaTypeParam> = mutableListOf()
    internal val params: MutableList<JavaParam> = mutableListOf()
    internal val throwsTypes: MutableList<JvmType> = mutableListOf()
    internal var bodyBlock: (JavaEmitter.() -> Unit)? = null

    public fun typeParam(name: String) {
        typeParams += JavaTypeParam(name, emptyList())
    }

    public fun typeParam(
        name: String,
        firstBound: JvmType,
        vararg moreBounds: JvmType,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds))
    }

    public fun typeParam(
        name: String,
        firstBound: String,
        vararg moreBounds: String,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds).map(JavaTypes::parse))
    }

    public fun typeParam(
        name: String,
        firstBound: KClass<*>,
        vararg moreBounds: KClass<*>,
    ) {
        typeParams += JavaTypeParam(name, listOf(firstBound, *moreBounds).map(JavaTypes::of))
    }

    public fun param(
        type: JvmType,
        name: String,
        annotations: List<JvmAnnotation> = emptyList(),
        isVarargs: Boolean = false,
    ) {
        params += JavaParam(type, name, annotations, isVarargs)
    }

    public fun param(
        type: String,
        name: String,
        annotations: List<JvmAnnotation> = emptyList(),
        isVarargs: Boolean = false,
    ) {
        param(JavaTypes.parse(type), name, annotations, isVarargs)
    }

    public inline fun <reified T> param(
        name: String,
        annotations: List<JvmAnnotation> = emptyList(),
        isVarargs: Boolean = false,
    ) {
        param(javaType<T>(), name, annotations, isVarargs)
    }

    public fun varargParam(
        type: JvmType,
        name: String,
        annotations: List<JvmAnnotation> = emptyList(),
    ) {
        param(type, name, annotations, isVarargs = true)
    }

    public fun varargParam(
        type: String,
        name: String,
        annotations: List<JvmAnnotation> = emptyList(),
    ) {
        param(type, name, annotations, isVarargs = true)
    }

    public inline fun <reified T> varargParam(
        name: String,
        annotations: List<JvmAnnotation> = emptyList(),
    ) {
        varargParam(javaType<T>(), name, annotations)
    }

    public fun throws(
        first: JvmType,
        vararg more: JvmType,
    ) {
        throwsTypes += first
        throwsTypes.addAll(more)
    }

    public fun throws(
        first: String,
        vararg more: String,
    ) {
        throwsTypes += JavaTypes.parse(first)
        more.forEach { throwsTypes += JavaTypes.parse(it) }
    }

    public fun throws(
        first: KClass<out Throwable>,
        vararg more: KClass<out Throwable>,
    ) {
        throwsTypes += JavaTypes.of(first)
        more.forEach { throwsTypes += JavaTypes.of(it) }
    }

    public inline fun <reified T : Throwable> throws() {
        throws(javaType<T>())
    }

    public open fun body(block: JavaEmitter.() -> Unit) {
        bodyBlock = block
    }
}

public class JavaConstructorSpec : JavaCallableSpec()

public class JavaMethodSpec : JavaCallableSpec() {
    internal var returnType: JvmType = JavaTypes.VOID
    internal var hasEmptyBody: Boolean = false

    public fun static() {
        addNonVisibilityModifier(JavaModifier.STATIC)
    }

    public fun final() {
        addNonVisibilityModifier(JavaModifier.FINAL)
    }

    public fun abstract() {
        addNonVisibilityModifier(JavaModifier.ABSTRACT)
    }

    public fun native() {
        addNonVisibilityModifier(JavaModifier.NATIVE)
    }

    public fun synchronized() {
        addNonVisibilityModifier(JavaModifier.SYNCHRONIZED)
    }

    public fun default() {
        addNonVisibilityModifier(JavaModifier.DEFAULT)
    }

    public fun strictfp() {
        addNonVisibilityModifier(JavaModifier.STRICTFP)
    }

    public fun emptyBody() {
        require(bodyBlock == null) { "Method cannot specify both body {} and emptyBody()" }
        hasEmptyBody = true
    }

    public override fun body(block: JavaEmitter.() -> Unit) {
        require(!hasEmptyBody) { "Method cannot specify both emptyBody() and body {}" }
        super.body(block)
    }

    public fun returns(type: JvmType) {
        returnType = type
    }

    public fun returns(type: String) {
        returnType = JavaTypes.parse(type)
    }

    public inline fun <reified T> returns() {
        returns(javaType<T>())
    }
}

public class JavaFieldSpec : JavaDeclSpec() {
    internal var fieldType: JvmType? = null
    internal var initSnippet: CodeSnippet? = null

    public fun static() {
        addNonVisibilityModifier(JavaModifier.STATIC)
    }

    public fun final() {
        addNonVisibilityModifier(JavaModifier.FINAL)
    }

    public fun volatile() {
        addNonVisibilityModifier(JavaModifier.VOLATILE)
    }

    public fun transient() {
        addNonVisibilityModifier(JavaModifier.TRANSIENT)
    }

    public fun type(type: JvmType) {
        fieldType = type
    }

    public fun type(type: String) {
        fieldType = JavaTypes.parse(type)
    }

    public inline fun <reified T> type() {
        type(javaType<T>())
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
