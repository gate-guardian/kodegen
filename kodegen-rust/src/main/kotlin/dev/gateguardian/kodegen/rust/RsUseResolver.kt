package dev.gateguardian.kodegen.rust

import dev.gateguardian.kodegen.core.SymbolRef
import dev.gateguardian.kodegen.core.SymbolResolver

/**
 * Two-pass Rust dependency resolver that emits grouped `use` statements
 * (std/core/alloc, external crates, crate/super/self) and qualifies collisions automatically.
 */
public class RsUseResolver(
    private val autoEmitUses: Boolean = true,
) : SymbolResolver {
    private companion object {
        private val PRELUDE_PATHS =
            setOf(
                "std::option::Option",
                "std::result::Result",
                "std::vec::Vec",
                "std::string::String",
                "std::boxed::Box",
                "core::option::Option",
                "core::result::Result",
            )
    }

    private val localTypes = linkedSetOf<String>()
    private val explicitUses = linkedSetOf<String>()
    private val pathsBySimpleName = linkedMapOf<String, LinkedHashSet<String>>()
    private val shortPaths = linkedSetOf<String>()
    private val resolvedUses = linkedSetOf<String>()

    public fun registerLocalType(name: String) {
        require(name.isNotBlank()) { "Local type name must not be blank" }
        localTypes += normalizeRsBindingKey(name)
    }

    public fun addUse(path: String) {
        val trimmed = path.trim()
        require(trimmed.isNotEmpty()) { "Use path must not be blank" }
        explicitUses += trimmed
    }

    public override fun record(ref: SymbolRef) {
        val type =
            ref as? RsType
                ?: throw IllegalArgumentException("RsUseResolver expects RsType, got ${ref::class.qualifiedName}")
        recordType(type)
    }

    private fun recordType(type: RsType) {
        when (type) {
            is RsType.Primitive, is RsType.Raw -> {}

            is RsType.Path -> {
                if (!type.isSingleSegment) {
                    pathsBySimpleName.getOrPut(normalizeRsBindingKey(type.simpleName)) { linkedSetOf() } +=
                        type.fullPath
                }
            }

            is RsType.Generic -> {
                recordType(type.base)
                type.args.forEach(::recordType)
            }

            is RsType.Ref -> {
                recordType(type.target)
            }

            is RsType.RawPtr -> {
                recordType(type.target)
            }

            is RsType.Slice -> {
                recordType(type.element)
            }

            is RsType.Array -> {
                recordType(type.element)
            }

            is RsType.Tuple -> {
                type.elements.forEach(::recordType)
            }

            is RsType.FnPtr -> {
                type.params.forEach(::recordType)
                type.returnType?.let(::recordType)
            }
        }
    }

    public override fun finalizeResolution() {
        shortPaths.clear()
        resolvedUses.clear()
        resolvedUses += explicitUses

        val explicitBindings = linkedMapOf<String, LinkedHashSet<String>>()
        for (explicit in explicitUses) {
            for ((ident, fullPath) in extractExplicitUseBindings(explicit)) {
                explicitBindings.getOrPut(normalizeRsBindingKey(ident)) { linkedSetOf() } += fullPath
            }
        }

        for ((simpleName, fullPaths) in pathsBySimpleName) {
            resolveImportedName(simpleName, fullPaths, explicitBindings)
        }
    }

    private fun normalizeRsBindingKey(ident: String): String = ident.removePrefix("r#")

    private fun resolveImportedName(
        simpleName: String,
        fullPaths: Set<String>,
        explicitBindings: Map<String, Set<String>>,
    ) {
        if (simpleName in localTypes) return
        val bound = explicitBindings[simpleName]
        when {
            bound != null -> {
                if (bound.size == 1 && bound.first() in fullPaths) {
                    shortPaths += bound.first()
                }
            }

            fullPaths.size == 1 -> {
                val chosen = fullPaths.first()
                shortPaths += chosen
                if (chosen !in PRELUDE_PATHS) {
                    resolvedUses += chosen
                }
            }
        }
    }

    public override fun renderSymbol(ref: SymbolRef): String {
        val type =
            ref as? RsType
                ?: throw IllegalArgumentException("RsUseResolver expects RsType, got ${ref::class.qualifiedName}")
        return formatRustType(type, shortPaths)
    }

    public override fun emitHeader(out: StringBuilder) {
        if (!autoEmitUses || resolvedUses.isEmpty()) return

        val stdUses = sortedSetOf<String>()
        val extUses = sortedSetOf<String>()
        val crateUses = sortedSetOf<String>()

        for (u in resolvedUses) {
            when {
                u.startsWith("std::") || u.startsWith("core::") || u.startsWith("alloc::") -> stdUses += u
                u.startsWith("crate::") || u.startsWith("super::") || u.startsWith("self::") -> crateUses += u
                else -> extUses += u
            }
        }

        val groups = listOf(stdUses, extUses, crateUses).filter { it.isNotEmpty() }
        groups.forEachIndexed { idx, group ->
            if (idx > 0) out.append('\n')
            for (u in group) {
                out.append("use ").append(u).append(";\n")
            }
        }
        out.append('\n')
    }
}
