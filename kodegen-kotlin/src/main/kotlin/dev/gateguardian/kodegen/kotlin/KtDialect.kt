package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.jvm.JvmDialect
import dev.gateguardian.kodegen.jvm.JvmType

/**
 * Kotlin language dialect for [dev.gateguardian.kodegen.jvm.JvmImportResolver].
 */
public object KtDialect : JvmDialect {
    public override val implicitPackages: Set<String> =
        setOf(
            "kotlin",
            "kotlin.annotation",
            "kotlin.collections",
            "kotlin.comparisons",
            "kotlin.io",
            "kotlin.jvm",
            "kotlin.ranges",
            "kotlin.sequences",
            "kotlin.text",
            "java.lang",
        )

    public override val importTerminator: String = ""

    private val SHADOWED_JAVA_LANG_TYPES =
        setOf(
            "Annotation",
            "Boolean",
            "Byte",
            "CharSequence",
            "Cloneable",
            "Comparable",
            "Deprecated",
            "Double",
            "Enum",
            "Float",
            "Iterable",
            "Long",
            "Number",
            "Object",
            "Short",
            "String",
            "Throwable",
        )

    public override fun isShadowedByImplicit(candidate: JvmType.ClassName): Boolean =
        candidate.packageName == "java.lang" && candidate.topLevelSimpleName in SHADOWED_JAVA_LANG_TYPES

    public override fun implicitPriority(candidate: JvmType.ClassName): Int =
        when {
            candidate.packageName == "kotlin" -> 0
            candidate.packageName.startsWith("kotlin.") -> 1
            else -> 2
        }

    public override fun arrayBackingClass(component: JvmType): JvmType.ClassName =
        if (component is JvmType.Primitive) {
            KtTypes.kotlinArrayClassForJavaPrimitive(component.name)
        } else {
            KtTypes.ARRAY
        }

    public override fun renderPrimitive(name: String): String = KtTypes.kotlinNameForJavaPrimitive(name)

    public override fun renderArray(
        component: JvmType,
        render: (JvmType) -> String,
    ): String =
        if (component is JvmType.Primitive && component.name != "void") {
            render(KtTypes.kotlinArrayClassForJavaPrimitive(component.name))
        } else {
            "${render(KtTypes.ARRAY)}<${render(component)}>"
        }

    public override fun renderNullable(
        inner: JvmType,
        render: (JvmType) -> String,
    ): String = "${render(inner)}?"

    public override fun renderWildcard(
        wildcard: JvmType.Wildcard,
        render: (JvmType) -> String,
    ): String =
        when (wildcard) {
            JvmType.Wildcard.Star -> "*"
            is JvmType.Wildcard.Out -> "out ${render(wildcard.upperBound)}"
            is JvmType.Wildcard.In -> "in ${render(wildcard.lowerBound)}"
        }
}
