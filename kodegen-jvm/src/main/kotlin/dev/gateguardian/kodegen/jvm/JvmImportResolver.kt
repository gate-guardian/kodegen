package dev.gateguardian.kodegen.jvm

import dev.gateguardian.kodegen.core.SymbolRef
import dev.gateguardian.kodegen.core.SymbolResolver

/**
 * Two-pass JVM import collector and deterministic simple-name collision resolver parameterized by [JvmDialect].
 *
 * Locally declared and same-package types win the simple name; external collisions stay fully qualified.
 */
public class JvmImportResolver(
    private val currentPackage: String,
    private val dialect: JvmDialect,
) : SymbolResolver {
    private val localDeclared = linkedSetOf<String>()
    private val nestedLocalDeclared = linkedSetOf<String>()
    private val seenByTopSimple = linkedMapOf<String, LinkedHashSet<JvmType.ClassName>>()
    private val chosenTopFqcn = hashMapOf<String, String>()
    private val resolvedImports = sortedSetOf<String>()

    /**
     * Registers a top-level type declared inside the file being emitted so external classes of the same name are
     * qualified.
     */
    public fun registerLocalType(simpleName: String) {
        require(simpleName.isNotBlank()) { "Local type simpleName must not be blank" }
        localDeclared += simpleName
    }

    /**
     * Registers a nested type declared inside the file being emitted so external/same-package top-level types of the
     * same name are qualified.
     */
    public fun registerNestedLocalType(simpleName: String) {
        require(simpleName.isNotBlank()) { "Nested local type simpleName must not be blank" }
        nestedLocalDeclared += simpleName
    }

    public override fun record(ref: SymbolRef) {
        val type =
            ref as? JvmType
                ?: throw IllegalArgumentException("JvmImportResolver expects JvmType, got ${ref::class.qualifiedName}")
        when (type) {
            is JvmType.Primitive, is JvmType.TypeVariable, JvmType.Wildcard.Star -> {}

            is JvmType.ClassName -> {
                if (type.packageName.isNotEmpty()) {
                    seenByTopSimple.getOrPut(type.topLevelSimpleName) { linkedSetOf() } +=
                        JvmType.ClassName(type.packageName, type.topLevelSimpleName)
                }
            }

            is JvmType.Parameterized -> {
                record(type.raw)
                type.args.forEach { record(dialect.normalizeTypeArgument(it)) }
            }

            is JvmType.ArrayType -> {
                dialect.arrayBackingClass(type.component)?.let(::record)
                record(type.component)
            }

            is JvmType.Nullable -> {
                record(dialect.normalizeNullable(type.inner))
            }

            is JvmType.Wildcard.Out -> {
                record(type.upperBound)
            }

            is JvmType.Wildcard.In -> {
                record(type.lowerBound)
            }
        }
    }

    public override fun finalizeResolution() {
        chosenTopFqcn.clear()
        resolvedImports.clear()

        for ((simple, candidates) in seenByTopSimple) {
            resolveSimpleName(simple, candidates)
        }
    }

    private fun resolveSimpleName(
        simple: String,
        candidates: Set<JvmType.ClassName>,
    ) {
        if (simple in localDeclared) {
            if (currentPackage.isNotEmpty()) {
                chosenTopFqcn[simple] = "$currentPackage.$simple"
            }
        } else if (simple !in nestedLocalDeclared) {
            resolveNonLocalSimpleName(simple, candidates)
        }
    }

    private fun resolveNonLocalSimpleName(
        simple: String,
        candidates: Set<JvmType.ClassName>,
    ) {
        val samePkg = candidates.firstOrNull { it.packageName == currentPackage }
        val implicit = if (samePkg == null) selectImplicitCandidate(candidates) else null
        when {
            samePkg != null -> {
                chosenTopFqcn[simple] = samePkg.topLevelFqcn
            }

            implicit != null -> {
                chosenTopFqcn[simple] = implicit.topLevelFqcn
            }

            candidates.size == 1 -> {
                val winner = candidates.first()
                if (!dialect.isShadowedByImplicit(winner)) {
                    chosenTopFqcn[simple] = winner.topLevelFqcn
                    resolvedImports += winner.topLevelFqcn
                }
            }
        }
    }

    private fun selectImplicitCandidate(candidates: Set<JvmType.ClassName>): JvmType.ClassName? =
        candidates
            .filter { it.packageName in dialect.implicitPackages && !dialect.isShadowedByImplicit(it) }
            .minWithOrNull(
                compareBy<JvmType.ClassName>(
                    { dialect.implicitPriority(it) },
                    { it.packageName },
                    { it.topLevelFqcn },
                ),
            )

    public override fun renderSymbol(ref: SymbolRef): String = renderJvmType(ref as JvmType)

    private fun renderJvmType(type: JvmType): String =
        when (type) {
            is JvmType.Primitive -> {
                dialect.renderPrimitive(type.name)
            }

            is JvmType.TypeVariable -> {
                type.name
            }

            is JvmType.ClassName -> {
                if (type.packageName.isEmpty()) {
                    type.relativeName
                } else {
                    val chosen = chosenTopFqcn[type.topLevelSimpleName]
                    if (chosen == type.topLevelFqcn) type.relativeName else type.fqcn
                }
            }

            is JvmType.Parameterized -> {
                "${renderJvmType(
                    type.raw,
                )}<${type.args.joinToString(", ") { renderJvmType(dialect.normalizeTypeArgument(it)) }}>"
            }

            is JvmType.ArrayType -> {
                dialect.renderArray(type.component, ::renderJvmType)
            }

            is JvmType.Nullable -> {
                dialect.renderNullable(dialect.normalizeNullable(type.inner), ::renderJvmType)
            }

            is JvmType.Wildcard -> {
                dialect.renderWildcard(type, ::renderJvmType)
            }
        }

    public override fun emitHeader(out: StringBuilder) {
        if (resolvedImports.isEmpty()) return
        val term = dialect.importTerminator
        for (imp in resolvedImports) {
            out
                .append("import ")
                .append(imp)
                .append(term)
                .append('\n')
        }
        out.append('\n')
    }
}
