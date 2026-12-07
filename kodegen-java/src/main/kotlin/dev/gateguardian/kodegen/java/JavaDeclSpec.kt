package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.core.KodegenDsl
import dev.gateguardian.kodegen.jvm.JvmAnnotation
import dev.gateguardian.kodegen.jvm.JvmType

internal enum class JavaVisibility(
    val modifier: JavaModifier?,
) {
    PUBLIC(JavaModifier.PUBLIC),
    PROTECTED(JavaModifier.PROTECTED),
    PRIVATE(JavaModifier.PRIVATE),
    PACKAGE_PRIVATE(null),
}

private val JLS_MODIFIER_ORDER: Map<JavaModifier, Int> =
    listOf(
        JavaModifier.PUBLIC,
        JavaModifier.PROTECTED,
        JavaModifier.PRIVATE,
        JavaModifier.ABSTRACT,
        JavaModifier.DEFAULT,
        JavaModifier.STATIC,
        JavaModifier.SEALED,
        JavaModifier.NON_SEALED,
        JavaModifier.FINAL,
        JavaModifier.TRANSIENT,
        JavaModifier.VOLATILE,
        JavaModifier.SYNCHRONIZED,
        JavaModifier.NATIVE,
        JavaModifier.STRICTFP,
    ).withIndex().associate { (index, mod) -> mod to index }

private fun javaModifierOrder(mod: JavaModifier): Int = JLS_MODIFIER_ORDER.getValue(mod)

private fun JavaModifier.toVisibilityOrNull(): JavaVisibility? =
    when (this) {
        JavaModifier.PUBLIC -> JavaVisibility.PUBLIC
        JavaModifier.PROTECTED -> JavaVisibility.PROTECTED
        JavaModifier.PRIVATE -> JavaVisibility.PRIVATE
        else -> null
    }

@KodegenDsl
public sealed class JavaDeclSpec {
    internal var explicitModifiers: List<JavaModifier>? = null
    internal var visibilityOverride: JavaVisibility? = null
    internal val addedModifiers: MutableSet<JavaModifier> = linkedSetOf()
    internal val docLines: MutableList<String> = mutableListOf()
    internal val annotations: MutableList<JvmAnnotation> = mutableListOf()

    /** Explicitly overrides all modifiers in exact order (disables default visibility). */
    public fun modifiers(vararg mods: JavaModifier) {
        explicitModifiers = mods.toList()
        visibilityOverride = null
        addedModifiers.clear()
    }

    /** Explicitly overrides all modifiers in exact order (disables default visibility). */
    public fun modifiers(mods: List<JavaModifier>) {
        explicitModifiers = mods.toList()
        visibilityOverride = null
        addedModifiers.clear()
    }

    public fun public() {
        setVisibility(JavaVisibility.PUBLIC)
    }

    public fun protected() {
        setVisibility(JavaVisibility.PROTECTED)
    }

    public fun private() {
        setVisibility(JavaVisibility.PRIVATE)
    }

    public fun packagePrivate() {
        setVisibility(JavaVisibility.PACKAGE_PRIVATE)
    }

    public fun addModifier(mod: JavaModifier) {
        val vis = mod.toVisibilityOrNull()
        if (vis != null) {
            setVisibility(vis)
        } else {
            addNonVisibilityModifier(mod)
        }
    }

    public fun doc(vararg lines: String) {
        docLines += lines
    }

    public fun doc(lines: List<String>) {
        docLines += lines
    }

    public fun annotation(
        type: JvmType,
        vararg args: String,
    ) {
        annotations += JvmAnnotation(type, args.toList())
    }

    public fun annotation(
        fqcn: String,
        vararg args: String,
    ) {
        annotations += JvmAnnotation(JavaTypes.parse(fqcn), args.toList())
    }

    public fun annotation(ann: JvmAnnotation) {
        annotations += ann
    }

    public inline fun <reified A : Annotation> annotate(vararg args: String) {
        annotation(javaType<A>(), *args)
    }

    protected fun addNonVisibilityModifier(mod: JavaModifier) {
        detachExplicitModifiers()
        addedModifiers += mod
    }

    private fun setVisibility(visibility: JavaVisibility) {
        detachExplicitModifiers()
        visibilityOverride = visibility
    }

    private fun detachExplicitModifiers() {
        val explicit = explicitModifiers ?: return
        explicitModifiers = null
        val lastVis = explicit.asReversed().firstNotNullOfOrNull { it.toVisibilityOrNull() }
        visibilityOverride = lastVis ?: JavaVisibility.PACKAGE_PRIVATE
        addedModifiers.clear()
        for (mod in explicit) {
            if (mod.toVisibilityOrNull() == null) {
                addedModifiers += mod
            }
        }
    }

    internal fun resolveModifiers(defaultVisibility: JavaVisibility): List<JavaModifier> {
        explicitModifiers?.let { return it }
        val vis = visibilityOverride ?: defaultVisibility
        return buildList {
            vis.modifier?.let(::add)
            addAll(addedModifiers)
        }.distinct().sortedBy(::javaModifierOrder)
    }
}
