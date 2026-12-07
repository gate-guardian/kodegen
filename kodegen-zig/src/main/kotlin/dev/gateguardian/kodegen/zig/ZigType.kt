package dev.gateguardian.kodegen.zig

import dev.gateguardian.kodegen.core.SymbolRef

public data class ZigParam(
    public val name: String,
    public val type: ZigType,
    public val isComptime: Boolean = false,
    public val isNoAlias: Boolean = false,
)

/**
 * Structured Zig type AST supporting optionals (`?T`), error unions (`E!T` / `!T`),
 * pointers (`*T`, `[*]T`, `[*:0]T`, `[*c]T`), slices, fixed arrays, and `fn (...) callconv(.c)`.
 */
public sealed interface ZigType : SymbolRef {
    public data class Primitive(
        public val name: String,
    ) : ZigType

    public data class Symbol(
        public val name: String,
        public val importModule: String? = null,
        public val importAlias: String? = null,
    ) : ZigType

    public data class Optional(
        public val inner: ZigType,
    ) : ZigType

    public data class ErrorUnion(
        public val payload: ZigType,
        public val errorSet: ZigType? = null,
    ) : ZigType

    public data class Pointer(
        public val target: ZigType,
        public val kind: Kind = Kind.SINGLE,
        public val isConst: Boolean = false,
        public val sentinel: String? = null,
        public val allowZero: Boolean = false,
    ) : ZigType {
        public enum class Kind { SINGLE, MANY, C }

        init {
            require(!(kind == Kind.C && allowZero)) {
                "Zig C pointers ([*c]) implicitly allow address zero and cannot be qualified with allowzero"
            }
            require(sentinel == null || kind == Kind.MANY) {
                "Zig pointer sentinel is only valid on MANY ([*:sentinel]) pointers, got $kind"
            }
        }
    }

    public data class Slice(
        public val element: ZigType,
        public val isConst: Boolean = false,
        public val sentinel: String? = null,
    ) : ZigType

    public data class Array(
        public val element: ZigType,
        public val size: Int,
        public val sentinel: String? = null,
    ) : ZigType

    public data class FnType(
        public val params: List<ZigParam> = emptyList(),
        public val returnType: ZigType = VOID,
        public val callingConvention: String? = null,
    ) : ZigType

    public data class Raw(
        public val spelling: String,
    ) : ZigType

    public val optional: Optional get() = Optional(this)

    public fun orError(errorSet: ZigType? = null): ErrorUnion = ErrorUnion(this, errorSet)

    public fun orError(errorSet: String): ErrorUnion = ErrorUnion(this, parse(errorSet))

    public val ptr: Pointer get() = Pointer(this, Pointer.Kind.SINGLE, isConst = false)

    public val constPtr: Pointer get() = Pointer(this, Pointer.Kind.SINGLE, isConst = true)

    public val manyPtr: Pointer get() = Pointer(this, Pointer.Kind.MANY, isConst = false)

    public val constManyPtr: Pointer get() = Pointer(this, Pointer.Kind.MANY, isConst = true)

    public val cPtr: Pointer get() = Pointer(this, Pointer.Kind.C, isConst = false)

    public fun sentinelPtr(
        sentinel: String = "0",
        isConst: Boolean = true,
    ): Pointer = Pointer(this, Pointer.Kind.MANY, isConst = isConst, sentinel = sentinel)

    public val slice: Slice get() = Slice(this, isConst = false)

    public val constSlice: Slice get() = Slice(this, isConst = true)

    public fun sentinelSlice(
        sentinel: String = "0",
        isConst: Boolean = true,
    ): Slice = Slice(this, isConst = isConst, sentinel = sentinel)

    public operator fun get(size: Int): Array = Array(this, size)

    public fun array(
        size: Int,
        sentinel: String? = null,
    ): Array = Array(this, size, sentinel)

    public companion object {
        public val VOID: Primitive = Primitive("void")
        public val BOOL: Primitive = Primitive("bool")
        public val ANYOPAQUE: Primitive = Primitive("anyopaque")
        public val ANYTYPE: Primitive = Primitive("anytype")
        public val NORETURN: Primitive = Primitive("noreturn")
        public val COMPTIME_INT: Primitive = Primitive("comptime_int")
        public val COMPTIME_FLOAT: Primitive = Primitive("comptime_float")

        public val I8: Primitive = Primitive("i8")
        public val I16: Primitive = Primitive("i16")
        public val I32: Primitive = Primitive("i32")
        public val I64: Primitive = Primitive("i64")
        public val I128: Primitive = Primitive("i128")
        public val ISIZE: Primitive = Primitive("isize")

        public val U8: Primitive = Primitive("u8")
        public val U16: Primitive = Primitive("u16")
        public val U32: Primitive = Primitive("u32")
        public val U64: Primitive = Primitive("u64")
        public val U128: Primitive = Primitive("u128")
        public val USIZE: Primitive = Primitive("usize")

        public val F16: Primitive = Primitive("f16")
        public val F32: Primitive = Primitive("f32")
        public val F64: Primitive = Primitive("f64")
        public val F128: Primitive = Primitive("f128")

        public val C_CHAR: Primitive = Primitive("c_char")
        public val C_INT: Primitive = Primitive("c_int")
        public val C_UINT: Primitive = Primitive("c_uint")
        public val C_LONG: Primitive = Primitive("c_long")
        public val C_ULONG: Primitive = Primitive("c_ulong")

        public val C_STR: Pointer = U8.sentinelPtr("0", isConst = true)
        public val BYTE_SLICE: Slice = U8.slice
        public val CONST_BYTE_SLICE: Slice = U8.constSlice
        public val ALLOCATOR: Symbol = Symbol("std.mem.Allocator", importModule = "std", importAlias = "std")

        private val PRIMITIVE_MAP =
            listOf(
                VOID,
                BOOL,
                ANYOPAQUE,
                ANYTYPE,
                NORETURN,
                COMPTIME_INT,
                COMPTIME_FLOAT,
                I8,
                I16,
                I32,
                I64,
                I128,
                ISIZE,
                U8,
                U16,
                U32,
                U64,
                U128,
                USIZE,
                F16,
                F32,
                F64,
                F128,
                C_CHAR,
                C_INT,
                C_UINT,
                C_LONG,
                C_ULONG,
            ).associateBy { it.name }

        public fun symbol(
            name: String,
            importModule: String? = null,
            importAlias: String? = null,
        ): Symbol = Symbol(name, importModule, importAlias)

        public fun imported(
            module: String,
            typeName: String,
            alias: String = defaultAlias(module),
        ): Symbol {
            val escapedAlias = ZigSyntax.escapeIdent(alias)
            val escapedType = typeName.split('.').joinToString(".") { ZigSyntax.escapeIdent(it) }
            return Symbol("$escapedAlias.$escapedType", importModule = module, importAlias = alias)
        }

        public fun fnType(
            params: List<ZigParam> = emptyList(),
            returnType: ZigType = VOID,
            callingConvention: String? = null,
        ): FnType = FnType(params, returnType, callingConvention)

        public fun raw(spelling: String): Raw = Raw(spelling)

        public fun parse(name: String): ZigType = PRIMITIVE_MAP[name.trim()] ?: Raw(name)

        internal fun coerce(arg: Any): ZigType =
            when (arg) {
                is ZigType -> arg

                is String -> parse(arg)

                else -> throw IllegalArgumentException(
                    "Expected ZigType or String, got ${arg::class.qualifiedName ?: arg::class.java.name}",
                )
            }

        private fun defaultAlias(module: String): String = module.substringAfterLast('/').removeSuffix(".zig")
    }
}
