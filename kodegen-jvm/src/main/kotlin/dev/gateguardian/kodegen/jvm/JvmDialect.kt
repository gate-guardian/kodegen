package dev.gateguardian.kodegen.jvm

/**
 * Language-specific dialect SPI for [JvmImportResolver], decoupling JVM import rules
 * and type syntax from specific languages such as Java or Kotlin.
 */
public interface JvmDialect {
    public val implicitPackages: Set<String>

    public val importTerminator: String

    /**
     * Returns `true` when [candidate] is shadowed in unqualified scope by another implicit package
     * (for example, `java.lang.Deprecated` being shadowed by `kotlin.Deprecated` in Kotlin),
     * forcing [JvmImportResolver] to emit its fully qualified name instead of importing or shortening it.
     */
    public fun isShadowedByImplicit(candidate: JvmType.ClassName): Boolean = false

    /**
     * Deterministic tie-breaker when multiple implicit-package candidates share a simple name
     * (lower value wins).
     */
    public fun implicitPriority(candidate: JvmType.ClassName): Int = 0

    /** Allows a dialect to normalize generic type arguments (e.g., Java primitive boxing). */
    public fun normalizeTypeArgument(arg: JvmType): JvmType = arg

    /** Allows a dialect to normalize the inner type of [JvmType.Nullable] (e.g., Java primitive boxing). */
    public fun normalizeNullable(inner: JvmType): JvmType = inner

    /** Returns an optional backing [JvmType.ClassName] to record for array types (e.g., `kotlin.Array`). */
    public fun arrayBackingClass(component: JvmType): JvmType.ClassName? = null

    public fun renderPrimitive(name: String): String = name

    public fun renderArray(
        component: JvmType,
        render: (JvmType) -> String,
    ): String

    public fun renderNullable(
        inner: JvmType,
        render: (JvmType) -> String,
    ): String

    public fun renderWildcard(
        wildcard: JvmType.Wildcard,
        render: (JvmType) -> String,
    ): String
}
