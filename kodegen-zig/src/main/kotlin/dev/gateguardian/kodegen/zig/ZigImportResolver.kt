package dev.gateguardian.kodegen.zig

import dev.gateguardian.kodegen.core.SymbolRef
import dev.gateguardian.kodegen.core.SymbolResolver

/**
 * Two-pass Zig dependency resolver emitting deduplicated, canonically ordered
 * `const <alias> = @import("<module>");` declarations.
 */
public class ZigImportResolver(
    private val autoEmitImports: Boolean = true,
) : SymbolResolver {
    private val importsByAlias = linkedMapOf<String, String>() // alias -> module

    public fun requireImport(
        alias: String,
        module: String,
    ) {
        val cleanAlias = alias.trim()
        val cleanModule = module.trim()
        require(cleanAlias.isNotEmpty() && cleanModule.isNotEmpty()) {
            "Import alias and module must not be blank"
        }
        val existing = importsByAlias.putIfAbsent(cleanAlias, cleanModule)
        if (existing != null && existing != cleanModule) {
            throw IllegalArgumentException(
                "Import alias '$cleanAlias' bound to both '$existing' and '$cleanModule'",
            )
        }
    }

    public override fun record(ref: SymbolRef) {
        val type =
            ref as? ZigType
                ?: throw IllegalArgumentException("ZigImportResolver expects ZigType, got ${ref::class.qualifiedName}")
        recordType(type)
    }

    private fun recordType(type: ZigType) {
        when (type) {
            is ZigType.Primitive, is ZigType.Raw -> {
            }

            is ZigType.Symbol -> {
                if (type.importModule != null) {
                    val alias =
                        type.importAlias
                            ?: type.importModule.substringAfterLast('/').removeSuffix(".zig")
                    requireImport(alias, type.importModule)
                }
            }

            is ZigType.Optional -> {
                recordType(type.inner)
            }

            is ZigType.ErrorUnion -> {
                type.errorSet?.let(::recordType)
                recordType(type.payload)
            }

            is ZigType.Pointer -> {
                recordType(type.target)
            }

            is ZigType.Slice -> {
                recordType(type.element)
            }

            is ZigType.Array -> {
                recordType(type.element)
            }

            is ZigType.FnType -> {
                type.params.forEach { recordType(it.type) }
                recordType(type.returnType)
            }
        }
    }

    public override fun renderSymbol(ref: SymbolRef): String {
        val type =
            ref as? ZigType
                ?: throw IllegalArgumentException("ZigImportResolver expects ZigType, got ${ref::class.qualifiedName}")
        return formatZigType(type)
    }

    public override fun emitHeader(out: StringBuilder) {
        if (!autoEmitImports || importsByAlias.isEmpty()) return

        val ordered =
            importsByAlias.entries.sortedWith(
                compareBy<Map.Entry<String, String>>(
                    { moduleRank(it.value) },
                    { it.key },
                ),
            )
        for ((alias, module) in ordered) {
            out
                .append("const ")
                .append(ZigSyntax.escapeIdent(alias))
                .append(" = @import(")
                .append(ZigSyntax.quoteString(module))
                .append(");\n")
        }
        out.append('\n')
    }

    private fun moduleRank(module: String): Int =
        when {
            module == "std" || module == "builtin" -> 0
            module.endsWith(".zig") -> 2
            else -> 1
        }
}
