package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.core.SymbolRef
import dev.gateguardian.kodegen.core.SymbolResolver

/**
 * Two-pass C dependency resolver that manages `<system.h>` includes, `"local.h"` includes,
 * and automatic header forward declarations for pointer-only struct references.
 */
public class CIncludeResolver(
    private val selfHeader: String? = null,
    private val isHeaderFile: Boolean = false,
    private val autoEmitHeaders: Boolean = true,
    private val pointerStyle: CPointerStyle = CPointerStyle.ATTACH_NAME,
    private val emitForwardDecls: Boolean = true,
) : SymbolResolver {
    private data class ForwardDecl(
        val tagName: String,
        val typedefName: String,
        val header: String?,
    )

    private val systemHeaders = sortedSetOf<String>()
    private val localHeaders = sortedSetOf<String>()
    private val localStructs = linkedSetOf<String>()
    private val forwardStructs = linkedMapOf<String, ForwardDecl>() // typedefName -> ForwardDecl

    public fun registerLocalStruct(name: String) {
        require(name.isNotBlank()) { "Struct name must not be blank" }
        localStructs += name
    }

    public fun addSystemHeader(header: String) {
        require(header.isNotBlank()) { "System header must not be blank" }
        systemHeaders += header
    }

    public fun addLocalHeader(header: String) {
        require(header.isNotBlank()) { "Local header must not be blank" }
        if (header != selfHeader) localHeaders += header
    }

    public override fun record(ref: SymbolRef) {
        val type =
            ref as? CType
                ?: throw IllegalArgumentException("CIncludeResolver expects CType, got ${ref::class.qualifiedName}")
        recordInternal(type, insidePointer = false)
    }

    private fun recordInternal(
        type: CType,
        insidePointer: Boolean,
    ) {
        when (type) {
            is CType.Primitive -> type.systemHeader?.let { systemHeaders += it }
            is CType.Symbol -> recordHeader(type.header, type.isSystem)
            is CType.Raw -> recordHeader(type.header, type.isSystem)
            is CType.Const -> recordInternal(type.target, insidePointer)
            is CType.Array -> recordInternal(type.element, insidePointer = false)
            is CType.Pointer -> recordInternal(type.target, insidePointer = true)
            is CType.FunctionPointer -> recordFunctionPointer(type)
            is CType.StructRef -> recordStructRef(type, insidePointer)
        }
    }

    private fun recordFunctionPointer(type: CType.FunctionPointer) {
        recordInternal(type.returnType, insidePointer = false)
        type.params.forEach { recordInternal(it.type, insidePointer = false) }
    }

    private fun recordStructRef(
        type: CType.StructRef,
        insidePointer: Boolean,
    ) {
        if (type.name in localStructs || (type.header != null && type.header == selfHeader)) return
        val canForwardInHeader = isHeaderFile && insidePointer && emitForwardDecls
        val isExternalForwardable = !type.isSystem && type.forwardDeclare
        if (canForwardInHeader && isExternalForwardable) {
            forwardStructs.putIfAbsent(type.name, ForwardDecl(type.tagName, type.name, type.header))
        } else {
            recordHeader(type.header, type.isSystem)
        }
    }

    private fun recordHeader(
        header: String?,
        isSystem: Boolean,
    ) {
        if (header.isNullOrBlank()) return
        if (isSystem) {
            systemHeaders += header
        } else if (header != selfHeader) {
            localHeaders += header
        }
    }

    public override fun finalizeResolution() {
        // Drop forward declarations for structs whose header is already included by value or locally declared.
        forwardStructs.entries.removeIf { (name, decl) ->
            name in localStructs || (decl.header != null && decl.header in localHeaders)
        }
    }

    public override fun renderSymbol(ref: SymbolRef): String = CType.formatType(ref as CType, pointerStyle)

    public override fun emitHeader(out: StringBuilder) {
        if (!autoEmitHeaders) return

        var wroteIncludes = false
        if (!isHeaderFile && !selfHeader.isNullOrBlank()) {
            out.append("#include \"").append(selfHeader).append("\"\n")
            wroteIncludes = true
        }
        for (h in systemHeaders) {
            out.append("#include <").append(h).append(">\n")
            wroteIncludes = true
        }
        for (h in localHeaders) {
            out.append("#include \"").append(h).append("\"\n")
            wroteIncludes = true
        }
        if (wroteIncludes) {
            out.append('\n')
        }

        if (isHeaderFile && forwardStructs.isNotEmpty()) {
            for (name in forwardStructs.keys.sorted()) {
                val decl = forwardStructs.getValue(name)
                out
                    .append("typedef struct ")
                    .append(decl.tagName)
                    .append(' ')
                    .append(decl.typedefName)
                    .append(";\n")
            }
            out.append('\n')
        }
    }
}
