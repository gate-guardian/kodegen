@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.jvm.JvmType

public enum class KtModifier(
    public val keyword: String,
) {
    PUBLIC("public"),
    PRIVATE("private"),
    PROTECTED("protected"),
    INTERNAL("internal"),
    OPEN("open"),
    FINAL("final"),
    ABSTRACT("abstract"),
    SEALED("sealed"),
    DATA("data"),
    VALUE("value"),
    INNER("inner"),
    ENUM("enum"),
    ANNOTATION("annotation"),
    INLINE("inline"),
    NOINLINE("noinline"),
    CROSSINLINE("crossinline"),
    SUSPEND("suspend"),
    OVERRIDE("override"),
    OPERATOR("operator"),
    INFIX("infix"),
    EXTERNAL("external"),
    TAILREC("tailrec"),
    CONST("const"),
    LATEINIT("lateinit"),
    EXPECT("expect"),
    ACTUAL("actual"),
}

public enum class KtVariance {
    INVARIANT,
    OUT,
    IN,
}

internal data class KtTypeParam(
    val name: String,
    val bounds: List<JvmType> = emptyList(),
    val variance: KtVariance = KtVariance.INVARIANT,
    val isReified: Boolean = false,
) {
    init {
        require(JvmType.isValidIdentSegment(name)) { "Invalid Kotlin type parameter name: $name" }
    }
}

internal enum class KtPropKind(
    val keyword: String,
) {
    VAL("val"),
    VAR("var"),
}

internal data class KtParam(
    val name: String,
    val type: JvmType,
    val propKind: KtPropKind? = null,
    val defaultValue: String? = null,
    val modifiers: List<KtModifier> = emptyList(),
    val isVararg: Boolean = false,
)

internal data class KtSuperType(
    val type: JvmType,
    val constructorArgsTemplate: String? = null,
    val constructorArgs: List<Any> = emptyList(),
    val delegateTemplate: String? = null,
    val delegateArgs: List<Any> = emptyList(),
)
