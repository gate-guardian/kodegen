package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.core.KodegenDsl
import dev.gateguardian.kodegen.jvm.JvmAnnotation
import dev.gateguardian.kodegen.jvm.JvmType

internal enum class KtVisibility(
    val modifier: KtModifier,
) {
    PUBLIC(KtModifier.PUBLIC),
    PROTECTED(KtModifier.PROTECTED),
    PRIVATE(KtModifier.PRIVATE),
    INTERNAL(KtModifier.INTERNAL),
}

private val KOTLIN_MODIFIER_ORDER: Map<KtModifier, Int> =
    listOf(
        KtModifier.PUBLIC,
        KtModifier.PROTECTED,
        KtModifier.PRIVATE,
        KtModifier.INTERNAL,
        KtModifier.EXPECT,
        KtModifier.ACTUAL,
        KtModifier.FINAL,
        KtModifier.OPEN,
        KtModifier.ABSTRACT,
        KtModifier.SEALED,
        KtModifier.CONST,
        KtModifier.EXTERNAL,
        KtModifier.OVERRIDE,
        KtModifier.LATEINIT,
        KtModifier.TAILREC,
        KtModifier.SUSPEND,
        KtModifier.INNER,
        KtModifier.ENUM,
        KtModifier.ANNOTATION,
        KtModifier.INLINE,
        KtModifier.VALUE,
        KtModifier.INFIX,
        KtModifier.OPERATOR,
        KtModifier.DATA,
        KtModifier.NOINLINE,
        KtModifier.CROSSINLINE,
    ).withIndex().associate { (index, mod) -> mod to index }

private fun ktModifierOrder(mod: KtModifier): Int = KOTLIN_MODIFIER_ORDER.getValue(mod)

private fun KtModifier.toVisibilityOrNull(): KtVisibility? =
    when (this) {
        KtModifier.PUBLIC -> KtVisibility.PUBLIC
        KtModifier.PROTECTED -> KtVisibility.PROTECTED
        KtModifier.PRIVATE -> KtVisibility.PRIVATE
        KtModifier.INTERNAL -> KtVisibility.INTERNAL
        else -> null
    }

@KodegenDsl
public sealed class KtDeclSpec {
    internal var explicitModifiers: List<KtModifier>? = null
    internal var visibilityOverride: KtVisibility? = null
    internal val addedModifiers: MutableSet<KtModifier> = linkedSetOf()
    internal val docLines: MutableList<String> = mutableListOf()
    internal val annotations: MutableList<JvmAnnotation> = mutableListOf()

    /** Explicitly overrides all modifiers in exact order. */
    public fun modifiers(vararg mods: KtModifier) {
        explicitModifiers = mods.toList()
        visibilityOverride = null
        addedModifiers.clear()
    }

    /** Explicitly overrides all modifiers in exact order. */
    public fun modifiers(mods: List<KtModifier>) {
        explicitModifiers = mods.toList()
        visibilityOverride = null
        addedModifiers.clear()
    }

    public fun public() {
        setVisibility(KtVisibility.PUBLIC)
    }

    public fun protected() {
        setVisibility(KtVisibility.PROTECTED)
    }

    public fun private() {
        setVisibility(KtVisibility.PRIVATE)
    }

    public fun internal() {
        setVisibility(KtVisibility.INTERNAL)
    }

    public fun expect() {
        addNonVisibilityModifier(KtModifier.EXPECT)
    }

    public fun actual() {
        addNonVisibilityModifier(KtModifier.ACTUAL)
    }

    public fun addModifier(mod: KtModifier) {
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
        annotations += JvmAnnotation(KtTypes.parse(fqcn), args.toList())
    }

    public fun annotation(ann: JvmAnnotation) {
        annotations += ann
    }

    public inline fun <reified A : Annotation> annotate(vararg args: String) {
        annotation(ktType<A>(), *args)
    }

    protected fun addNonVisibilityModifier(mod: KtModifier) {
        detachExplicitModifiers()
        addedModifiers += mod
    }

    private fun setVisibility(visibility: KtVisibility) {
        detachExplicitModifiers()
        visibilityOverride = visibility
    }

    private fun detachExplicitModifiers() {
        val explicit = explicitModifiers ?: return
        explicitModifiers = null
        visibilityOverride = explicit.asReversed().firstNotNullOfOrNull { it.toVisibilityOrNull() }
        addedModifiers.clear()
        for (mod in explicit) {
            if (mod.toVisibilityOrNull() == null) {
                addedModifiers += mod
            }
        }
    }

    internal fun resolveModifiers(required: KtModifier? = null): List<KtModifier> =
        explicitModifiers?.let { explicit ->
            if (required == null || required in explicit) explicit else explicit + required
        } ?: buildList {
            visibilityOverride?.modifier?.let(::add)
            addAll(addedModifiers)
            if (required != null) add(required)
        }.distinct().sortedBy(::ktModifierOrder)
}
