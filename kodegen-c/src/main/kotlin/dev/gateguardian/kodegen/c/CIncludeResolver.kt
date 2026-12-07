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
    private val sortLocalHeaders: Boolean = true,
    private val sortSystemHeaders: Boolean = true,
) : SymbolResolver {
    private data class ForwardDecl(
        val tagName: String,
        val typedefName: String,
        val header: String?,
    )

    private val preIncludeDefines = linkedMapOf<String, String?>()
    private val systemHeaders: MutableSet<String> = if (sortSystemHeaders) sortedSetOf() else linkedSetOf()
    private val localHeaders: MutableSet<String> = if (sortLocalHeaders) sortedSetOf() else linkedSetOf()
    private val localComposites = linkedSetOf<String>()
    private val forwardStructs = linkedMapOf<String, ForwardDecl>() // typedefName -> ForwardDecl

    public fun addPreIncludeDefine(
        name: String,
        value: String? = null,
    ) {
        require(name.isNotBlank()) { "Macro name must not be blank" }
        require(name.none(Char::isWhitespace)) { "Macro name must not contain whitespace: '$name'" }
        if (value != null) {
            require('\n' !in value && '\r' !in value) { "Macro value for '$name' must not contain line breaks" }
        }
        if (name in preIncludeDefines) {
            require(preIncludeDefines[name] == value) {
                "Conflicting pre-include define '$name': existing=${preIncludeDefines[name]}, new=$value"
            }
            return
        }
        preIncludeDefines[name] = value
    }

    public fun registerLocalComposite(name: String) {
        require(name.isNotBlank()) { "Composite type name must not be blank" }
        localComposites += name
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
        if (type.name in localComposites || (type.header != null && type.header == selfHeader)) return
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
            name in localComposites || (decl.header != null && decl.header in localHeaders)
        }
    }

    public override fun renderSymbol(ref: SymbolRef): String = CType.formatType(ref as CType, pointerStyle)

    public override fun emitHeader(out: StringBuilder) {
        if (!autoEmitHeaders) return

        emitPreIncludeDefines(out)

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

    private fun emitPreIncludeDefines(out: StringBuilder) {
        if (preIncludeDefines.isEmpty()) return
        for ((name, value) in preIncludeDefines) {
            out.append("#define ").append(name)
            if (value != null) {
                out.append(' ').append(value)
            }
            out.append('\n')
        }
        out.append('\n')
    }
}
