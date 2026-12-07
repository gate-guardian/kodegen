package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.core.SymbolRef

public enum class CPointerStyle {
    /** Classic C style: `const char *ptr`, `int32_t *out`. */
    ATTACH_NAME,

    /** C++-like style: `const char* ptr`, `int32_t* out`. */
    ATTACH_TYPE,
}

public data class CParam(
    public val type: CType,
    public val name: String = "",
) {
    public constructor(type: String, name: String = "") : this(CType.raw(type), name)
}

/**
 * C type and symbol references carrying optional header metadata for automatic `#include`
 * and forward-declaration resolution.
 */
public sealed interface CType : SymbolRef {
    public data class Primitive(
        public val name: String,
        public val systemHeader: String? = null,
    ) : CType

    /**
     * Reference to a struct typedef (e.g. `typedef struct User User;` or `typedef struct user_s User;`).
     * In header files, pointer-only references emit a forward declaration instead of `#include`
     * to prevent cyclic header dependencies.
     *
     * This is exclusively for `struct` types (C11 does not support standard forward declarations of
     * `enum` or non-struct `typedef` aliases; use [symbol] or [raw] for those).
     */
    public data class StructRef(
        public val name: String,
        public val header: String? = null,
        public val isSystem: Boolean = false,
        public val tagName: String = name,
        public val forwardDeclare: Boolean = header != null,
    ) : CType

    /**
     * Reference to a C function, macro, enum, or constant symbol (e.g. `memset` from `<string.h>`).
     */
    public data class Symbol(
        public val name: String,
        public val header: String? = null,
        public val isSystem: Boolean = true,
    ) : CType

    /** `const`-qualified C type (e.g. `const char`, `const struct Foo`). */
    public data class Const(
        public val target: CType,
    ) : CType

    /**
     * C pointer type. [constPtr] qualifies the pointer itself (`T * const`), while `const` on the
     * pointee is represented by wrapping [target] in [Const] (via `ptr(constTarget = true)` or `target.const`).
     */
    public data class Pointer(
        public val target: CType,
        public val constPtr: Boolean = false,
        public val restrict: Boolean = false,
    ) : CType

    public data class Array(
        public val element: CType,
        public val size: Int? = null,
    ) : CType

    /** C function pointer type (e.g. `int32_t (*cb)(void *ctx)`). */
    public data class FunctionPointer(
        public val returnType: CType,
        public val params: List<CParam> = emptyList(),
        public val constPtr: Boolean = false,
    ) : CType

    /** Escape hatch for arbitrary raw C type spellings (e.g. `"struct sockaddr_storage"`). */
    public data class Raw(
        public val declaration: String,
        public val header: String? = null,
        public val isSystem: Boolean = false,
    ) : CType

    public val const: CType
        get() =
            when (this) {
                is Const -> this
                is Pointer -> copy(constPtr = true)
                is FunctionPointer -> copy(constPtr = true)
                else -> Const(this)
            }

    public val ptr: Pointer
        get() = ptr()

    public fun ptr(
        constTarget: Boolean = false,
        constPtr: Boolean = false,
        restrict: Boolean = false,
    ): Pointer =
        Pointer(
            target = if (constTarget) this.const else this,
            constPtr = constPtr,
            restrict = restrict,
        )

    public operator fun get(size: Int?): Array = Array(this, size)

    public companion object {
        public val VOID: Primitive = Primitive("void")
        public val CHAR: Primitive = Primitive("char")
        public val SHORT: Primitive = Primitive("short")
        public val INT: Primitive = Primitive("int")
        public val LONG: Primitive = Primitive("long")
        public val FLOAT: Primitive = Primitive("float")
        public val DOUBLE: Primitive = Primitive("double")

        public val BOOL: Primitive = Primitive("bool", "stdbool.h")
        public val SIZE_T: Primitive = Primitive("size_t", "stddef.h")
        public val PTRDIFF_T: Primitive = Primitive("ptrdiff_t", "stddef.h")

        public val INT8: Primitive = Primitive("int8_t", "stdint.h")
        public val INT16: Primitive = Primitive("int16_t", "stdint.h")
        public val INT32: Primitive = Primitive("int32_t", "stdint.h")
        public val INT64: Primitive = Primitive("int64_t", "stdint.h")
        public val UINT8: Primitive = Primitive("uint8_t", "stdint.h")
        public val UINT16: Primitive = Primitive("uint16_t", "stdint.h")
        public val UINT32: Primitive = Primitive("uint32_t", "stdint.h")
        public val UINT64: Primitive = Primitive("uint64_t", "stdint.h")
        public val INTPTR: Primitive = Primitive("intptr_t", "stdint.h")
        public val UINTPTR: Primitive = Primitive("uintptr_t", "stdint.h")

        public val CHAR_PTR: Pointer = CHAR.ptr()
        public val CONST_CHAR_PTR: Pointer = CHAR.ptr(constTarget = true)
        public val VOID_PTR: Pointer = VOID.ptr()
        public val CONST_VOID_PTR: Pointer = VOID.ptr(constTarget = true)

        public fun structRef(
            name: String,
            header: String? = null,
            isSystem: Boolean = false,
            tagName: String = name,
            forwardDeclare: Boolean = header != null,
        ): StructRef = StructRef(name, header, isSystem, tagName, forwardDeclare)

        public fun opaqueStruct(
            name: String,
            tagName: String = name,
        ): StructRef = StructRef(name = name, header = null, isSystem = false, tagName = tagName, forwardDeclare = true)

        public fun symbol(
            name: String,
            header: String? = null,
            isSystem: Boolean = true,
        ): Symbol = Symbol(name, header, isSystem)

        public fun fnPtr(
            returnType: CType = VOID,
            params: List<CParam> = emptyList(),
            constPtr: Boolean = false,
        ): FunctionPointer = FunctionPointer(returnType, params, constPtr)

        public fun fnPtrOfTypes(
            returnType: CType = VOID,
            vararg paramTypes: CType,
        ): FunctionPointer = FunctionPointer(returnType, paramTypes.map { CParam(it) })

        public fun raw(
            declaration: String,
            header: String? = null,
            isSystem: Boolean = false,
        ): Raw = Raw(declaration, header, isSystem)

        internal fun coerce(arg: Any): CType =
            when (arg) {
                is CType -> arg

                is String -> Raw(arg)

                else -> throw IllegalArgumentException(
                    "Expected CType or String, got ${arg::class.qualifiedName ?: arg::class.java.name}",
                )
            }

        public fun formatType(
            type: CType,
            style: CPointerStyle = CPointerStyle.ATTACH_NAME,
        ): String = CTypeFormatter.formatType(type, style)

        /** Formats a C declaration combining [type] and [name] (e.g. `const char *ptr`, `uint8_t buf[16]`). */
        public fun formatDeclarator(
            type: CType,
            name: String,
            style: CPointerStyle = CPointerStyle.ATTACH_NAME,
        ): String = CTypeFormatter.formatDeclarator(type, name, style)

        /**
         * Formats a C function prototype/definition declarator.
         *
         * [name] is formatted verbatim (consistent with [formatDeclarator]), while named [params]
         * have C keywords escaped.
         */
        public fun formatFunctionDeclarator(
            returnType: CType,
            name: String,
            params: List<CParam> = emptyList(),
            style: CPointerStyle = CPointerStyle.ATTACH_NAME,
            callingConvention: String = "",
            multilineParams: Boolean = false,
            indentUnit: String = "    ",
        ): String =
            CTypeFormatter.formatFunctionDeclarator(
                returnType = returnType,
                name = name,
                params = params,
                style = style,
                callingConvention = callingConvention,
                multilineParams = multilineParams,
                indentUnit = indentUnit,
            )
    }
}
