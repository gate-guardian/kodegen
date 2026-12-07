package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.core.SymbolRef
import dev.gateguardian.kodegen.core.SymbolResolver

internal data class ScopedCppSymbol(
    val type: CppType,
    val activeNamespace: String,
) : SymbolRef

/**
 * Two-pass C++20 dependency resolver managing `<system>` headers, `"local.hpp"` headers,
 * and namespace-grouped forward declarations for pointer/reference-only types in headers.
 */
public class CppIncludeResolver(
    private val selfHeader: String? = null,
    private val isHeaderFile: Boolean = false,
    private val autoEmitHeaders: Boolean = true,
    private val pointerStyle: CppPointerStyle = CppPointerStyle.ATTACH_TYPE,
    private val emitForwardDecls: Boolean = true,
    private val currentNamespace: String = "",
    private val sortLocalHeaders: Boolean = true,
    private val sortSystemHeaders: Boolean = true,
) : SymbolResolver {
    private data class ForwardKey(
        val namespace: String,
        val name: String,
    ) : Comparable<ForwardKey> {
        override fun compareTo(other: ForwardKey): Int = compareValuesBy(this, other, { it.namespace }, { it.name })
    }

    private val preIncludeDefines = linkedMapOf<String, String?>()
    private val systemHeaders: MutableSet<String> = if (sortSystemHeaders) sortedSetOf() else linkedSetOf()
    private val localHeaders: MutableSet<String> = if (sortLocalHeaders) sortedSetOf() else linkedSetOf()
    private val localClasses = linkedSetOf<ForwardKey>()
    private val forwardDecls = linkedMapOf<ForwardKey, CppForwardDecl>()

    internal val baseNamespace: String
        get() = currentNamespace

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

    public fun registerLocalClass(
        name: String,
        namespace: String = currentNamespace,
    ) {
        require(name.isNotBlank()) { "Class name must not be blank" }
        localClasses += ForwardKey(namespace, name)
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
            when (ref) {
                is ScopedCppSymbol -> ref.type

                is CppType -> ref

                else -> throw IllegalArgumentException(
                    "CppIncludeResolver expects CppType, got ${ref::class.qualifiedName}",
                )
            }
        recordInternal(type, indirect = false)
    }

    private fun recordInternal(
        type: CppType,
        indirect: Boolean,
    ) {
        when (type) {
            is CppType.Primitive -> type.systemHeader?.let { systemHeaders += it }
            is CppType.Symbol -> recordHeader(type.header, type.isSystem)
            is CppType.Raw -> recordHeader(type.header, type.isSystem)
            is CppType.Const -> recordInternal(type.target, indirect)
            is CppType.Pointer -> recordInternal(type.target, indirect = true)
            is CppType.LValueRef -> recordInternal(type.target, indirect = true)
            is CppType.RValueRef -> recordInternal(type.target, indirect = true)
            is CppType.Template -> recordTemplateType(type)
            is CppType.ClassRef -> recordClassRef(type, indirect)
            is CppType.EnumRef -> recordEnumRef(type)
        }
    }

    private fun recordTemplateType(type: CppType.Template) {
        recordInternal(type.base, indirect = false)
        type.args.forEach { recordInternal(it, indirect = false) }
    }

    private fun recordClassRef(
        type: CppType.ClassRef,
        indirect: Boolean,
    ) {
        val key = ForwardKey(type.namespace, type.name)
        if (key in localClasses || (type.header != null && type.header == selfHeader)) return
        val canForward = isHeaderFile && indirect && emitForwardDecls && !type.isSystem && type.forwardDeclare
        if (canForward) {
            val kind = if (type.isStruct) CppForwardKind.Struct else CppForwardKind.Class
            forwardDecls.putIfAbsent(key, CppForwardDecl(type.namespace, type.name, kind, type.header))
        } else {
            recordHeader(type.header, type.isSystem)
        }
    }

    private fun recordEnumRef(type: CppType.EnumRef) {
        val key = ForwardKey(type.namespace, type.name)
        if (key in localClasses || (type.header != null && type.header == selfHeader)) return
        val canForward = isHeaderFile && emitForwardDecls && !type.isSystem && type.forwardDeclare
        if (canForward) {
            val kind = CppForwardKind.Enum(type.isScoped, type.underlyingType)
            forwardDecls.putIfAbsent(key, CppForwardDecl(type.namespace, type.name, kind, type.header))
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
        forwardDecls.entries.removeIf { (key, decl) ->
            key in localClasses || (decl.header != null && decl.header in localHeaders)
        }
        for (decl in forwardDecls.values) {
            val enumKind = decl.kind as? CppForwardKind.Enum ?: continue
            enumKind.underlyingType?.let { recordInternal(it, indirect = false) }
        }
    }

    public override fun renderSymbol(ref: SymbolRef): String =
        when (ref) {
            is ScopedCppSymbol -> CppType.formatType(ref.type, pointerStyle, ref.activeNamespace)

            is CppType -> CppType.formatType(ref, pointerStyle, currentNamespace)

            else -> throw IllegalArgumentException(
                "CppIncludeResolver expects CppType, got ${ref::class.qualifiedName}",
            )
        }

    public override fun emitHeader(out: StringBuilder) {
        if (!autoEmitHeaders) return
        emitCppPreIncludeDefines(out, preIncludeDefines)
        emitCppIncludeLines(out, isHeaderFile, selfHeader, systemHeaders, localHeaders)
        if (isHeaderFile && forwardDecls.isNotEmpty()) {
            emitCppForwardDecls(out, forwardDecls.values)
        }
    }
}
