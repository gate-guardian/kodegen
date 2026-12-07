package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.core.SymbolRef

public enum class CppPointerStyle {
    /** Modern C++ style (default): `const User& u`, `const char* p`. */
    ATTACH_TYPE,

    /** Classic C style: `const User &u`, `const char *p`. */
    ATTACH_NAME,
}

internal data class CppParam(
    val type: CppType,
    val name: String = "",
    val defaultValue: String? = null,
)

/**
 * Modern C++20 type AST carrying system/local headers and namespaces for automatic `#include`
 * and namespace-grouped forward declarations.
 */
public sealed interface CppType : SymbolRef {
    public data class Primitive(
        public val name: String,
        public val systemHeader: String? = null,
    ) : CppType

    /**
     * Reference to a C++ `class` or `struct` type for automatic `#include` and pointer/reference
     * forward declarations. Use [EnumRef] for `enum` / `enum class` types and [Symbol] or [Raw]
     * for `using` aliases.
     */
    public data class ClassRef(
        public val name: String,
        public val namespace: String = "",
        public val header: String? = null,
        public val isSystem: Boolean = false,
        public val isStruct: Boolean = false,
        public val forwardDeclare: Boolean = header != null,
    ) : CppType {
        public val qualifiedName: String
            get() = if (namespace.isEmpty()) name else "$namespace::$name"
    }

    /**
     * Reference to a C++ scoped (`enum class`) or unscoped (`enum`) enumeration type.
     *
     * [forwardDeclare] defaults to `false` so missing [underlyingType] metadata cannot silently
     * mismatch a non-`int` definition; when enabled (`opaqueEnum` or `forwardDeclare = true`),
     * opaque enum forward declarations require [underlyingType] to match the definition (and
     * unscoped enums must always specify [underlyingType]).
     */
    public data class EnumRef(
        public val name: String,
        public val namespace: String = "",
        public val header: String? = null,
        public val isSystem: Boolean = false,
        public val isScoped: Boolean = true,
        public val underlyingType: CppType? = null,
        public val forwardDeclare: Boolean = false,
    ) : CppType {
        init {
            require(isScoped || !forwardDeclare || underlyingType != null) {
                "Unscoped C++ enum '$name' requires an explicit underlyingType when forwardDeclare is true"
            }
        }

        public val qualifiedName: String
            get() = if (namespace.isEmpty()) name else "$namespace::$name"
    }

    public data class Symbol(
        public val name: String,
        public val header: String? = null,
        public val isSystem: Boolean = true,
    ) : CppType

    public data class Const(
        public val target: CppType,
    ) : CppType

    public data class Pointer(
        public val target: CppType,
        public val constPtr: Boolean = false,
    ) : CppType

    public data class LValueRef(
        public val target: CppType,
    ) : CppType

    public data class RValueRef(
        public val target: CppType,
    ) : CppType

    public data class Template(
        public val base: CppType,
        public val args: List<CppType>,
    ) : CppType

    public data class Raw(
        public val declaration: String,
        public val header: String? = null,
        public val isSystem: Boolean = false,
    ) : CppType

    public val const: CppType
        get() =
            when (this) {
                is Const -> this
                is Pointer -> copy(constPtr = true)
                else -> Const(this)
            }

    public val ptr: Pointer
        get() = ptr()

    public fun ptr(
        constTarget: Boolean = false,
        constPtr: Boolean = false,
    ): Pointer =
        Pointer(
            target = if (constTarget) this.const else this,
            constPtr = constPtr,
        )

    public val ref: LValueRef get() = LValueRef(this)

    public val constRef: LValueRef get() = LValueRef(this.const)

    public val rvalueRef: RValueRef get() = RValueRef(this)

    public operator fun get(vararg args: CppType): Template = Template(this, args.toList())

    public companion object {
        public val VOID: Primitive = Primitive("void")
        public val BOOL: Primitive = Primitive("bool")
        public val CHAR: Primitive = Primitive("char")
        public val SHORT: Primitive = Primitive("short")
        public val INT: Primitive = Primitive("int")
        public val LONG: Primitive = Primitive("long")
        public val FLOAT: Primitive = Primitive("float")
        public val DOUBLE: Primitive = Primitive("double")
        public val AUTO: Primitive = Primitive("auto")

        public val SIZE_T: Primitive = Primitive("std::size_t", "cstddef")
        public val PTRDIFF_T: Primitive = Primitive("std::ptrdiff_t", "cstddef")
        public val BYTE: Primitive = Primitive("std::byte", "cstddef")

        public val INT8: Primitive = Primitive("std::int8_t", "cstdint")
        public val INT16: Primitive = Primitive("std::int16_t", "cstdint")
        public val INT32: Primitive = Primitive("std::int32_t", "cstdint")
        public val INT64: Primitive = Primitive("std::int64_t", "cstdint")
        public val UINT8: Primitive = Primitive("std::uint8_t", "cstdint")
        public val UINT16: Primitive = Primitive("std::uint16_t", "cstdint")
        public val UINT32: Primitive = Primitive("std::uint32_t", "cstdint")
        public val UINT64: Primitive = Primitive("std::uint64_t", "cstdint")
        public val INTPTR: Primitive = Primitive("std::intptr_t", "cstdint")
        public val UINTPTR: Primitive = Primitive("std::uintptr_t", "cstdint")

        public val CHAR_PTR: Pointer = CHAR.ptr()
        public val CONST_CHAR_PTR: Pointer = CHAR.ptr(constTarget = true)
        public val VOID_PTR: Pointer = VOID.ptr()
        public val CONST_VOID_PTR: Pointer = VOID.ptr(constTarget = true)

        public val STRING: ClassRef = stdClass("string", "string")
        public val STRING_VIEW: ClassRef = stdClass("string_view", "string_view")
        public val VECTOR: ClassRef = stdClass("vector", "vector")
        public val SPAN: ClassRef = stdClass("span", "span")
        public val OPTIONAL: ClassRef = stdClass("optional", "optional")
        public val UNIQUE_PTR: ClassRef = stdClass("unique_ptr", "memory")
        public val SHARED_PTR: ClassRef = stdClass("shared_ptr", "memory")
        public val FUNCTION: ClassRef = stdClass("function", "functional")
        public val MAP: ClassRef = stdClass("map", "map")
        public val UNORDERED_MAP: ClassRef = stdClass("unordered_map", "unordered_map")
        public val VARIANT: ClassRef = stdClass("variant", "variant")
        public val PAIR: ClassRef = stdClass("pair", "utility")
        public val TUPLE: ClassRef = stdClass("tuple", "tuple")

        public fun classRef(
            name: String,
            namespace: String = "",
            header: String? = null,
            isSystem: Boolean = false,
            forwardDeclare: Boolean = header != null,
        ): ClassRef = ClassRef(name, namespace, header, isSystem, isStruct = false, forwardDeclare = forwardDeclare)

        public fun structRef(
            name: String,
            namespace: String = "",
            header: String? = null,
            isSystem: Boolean = false,
            forwardDeclare: Boolean = header != null,
        ): ClassRef = ClassRef(name, namespace, header, isSystem, isStruct = true, forwardDeclare = forwardDeclare)

        public fun opaqueClass(
            name: String,
            namespace: String = "",
        ): ClassRef =
            ClassRef(
                name = name,
                namespace = namespace,
                header = null,
                isSystem = false,
                isStruct = false,
                forwardDeclare = true,
            )

        public fun opaqueStruct(
            name: String,
            namespace: String = "",
        ): ClassRef =
            ClassRef(
                name = name,
                namespace = namespace,
                header = null,
                isSystem = false,
                isStruct = true,
                forwardDeclare = true,
            )

        public fun enumRef(
            name: String,
            namespace: String = "",
            header: String? = null,
            isSystem: Boolean = false,
            isScoped: Boolean = true,
            underlyingType: CppType? = null,
            forwardDeclare: Boolean = false,
        ): EnumRef =
            EnumRef(
                name = name,
                namespace = namespace,
                header = header,
                isSystem = isSystem,
                isScoped = isScoped,
                underlyingType = underlyingType,
                forwardDeclare = forwardDeclare,
            )

        public fun opaqueEnum(
            name: String,
            namespace: String = "",
            isScoped: Boolean = true,
            underlyingType: CppType? = null,
        ): EnumRef =
            EnumRef(
                name = name,
                namespace = namespace,
                header = null,
                isSystem = false,
                isScoped = isScoped,
                underlyingType = underlyingType,
                forwardDeclare = true,
            )

        public fun symbol(
            name: String,
            header: String? = null,
            isSystem: Boolean = true,
        ): Symbol = Symbol(name, header, isSystem)

        public fun raw(
            declaration: String,
            header: String? = null,
            isSystem: Boolean = false,
        ): Raw = Raw(declaration, header, isSystem)

        internal fun coerce(arg: Any): CppType =
            when (arg) {
                is CppType -> arg

                is String -> Raw(arg)

                else -> throw IllegalArgumentException(
                    "Expected CppType or String, got ${arg::class.qualifiedName ?: arg::class.java.name}",
                )
            }

        public fun formatType(
            type: CppType,
            style: CppPointerStyle = CppPointerStyle.ATTACH_TYPE,
            currentNamespace: String = "",
        ): String = CppTypeFormatter.formatType(type, style, currentNamespace)

        public fun formatDeclarator(
            type: CppType,
            name: String,
            style: CppPointerStyle = CppPointerStyle.ATTACH_TYPE,
            currentNamespace: String = "",
        ): String = CppTypeFormatter.formatDeclarator(type, name, style, currentNamespace)

        private fun stdClass(
            name: String,
            header: String,
        ): ClassRef = ClassRef(name, namespace = "std", header = header, isSystem = true, isStruct = false)
    }
}
