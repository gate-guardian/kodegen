package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.jvm.JvmDialect
import dev.gateguardian.kodegen.jvm.JvmType

/**
 * Java language dialect for [dev.gateguardian.kodegen.jvm.JvmImportResolver].
 */
public object JavaDialect : JvmDialect {
    public override val implicitPackages: Set<String> = setOf("java.lang")

    public override val importTerminator: String = ";"

    public override fun normalizeTypeArgument(arg: JvmType): JvmType = JavaTypes.boxIfPrimitive(arg)

    public override fun normalizeNullable(inner: JvmType): JvmType = JavaTypes.boxIfPrimitive(inner)

    public override fun renderArray(
        component: JvmType,
        render: (JvmType) -> String,
    ): String = "${render(component)}[]"

    /**
     * Java has no syntactic `?` nullability suffix, so reference types render as-is
     * (primitive types are already boxed via [normalizeNullable]).
     */
    public override fun renderNullable(
        inner: JvmType,
        render: (JvmType) -> String,
    ): String = render(inner)

    public override fun renderWildcard(
        wildcard: JvmType.Wildcard,
        render: (JvmType) -> String,
    ): String =
        when (wildcard) {
            JvmType.Wildcard.Star -> "?"
            is JvmType.Wildcard.Out -> "? extends ${render(wildcard.upperBound)}"
            is JvmType.Wildcard.In -> "? super ${render(wildcard.lowerBound)}"
        }
}
