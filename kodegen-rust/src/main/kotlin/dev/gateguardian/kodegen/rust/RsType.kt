package dev.gateguardian.kodegen.rust

import dev.gateguardian.kodegen.core.SymbolRef

private fun isBareRsIdent(segment: String): Boolean =
    segment.isNotEmpty() &&
        segment != "_" &&
        (segment[0] == '_' || segment[0].isLetter()) &&
        (1 until segment.length).all { segment[it] == '_' || segment[it].isLetterOrDigit() }

internal fun isValidRsPathSegment(segment: String): Boolean =
    when {
        segment in RsSyntax.NON_RAW_KEYWORDS -> {
            true
        }

        segment.startsWith("r#") -> {
            val raw = segment.substring(2)
            raw !in RsSyntax.NON_RAW_KEYWORDS && isBareRsIdent(raw)
        }

        else -> {
            segment !in RsSyntax.RAW_ESCAPABLE_KEYWORDS && isBareRsIdent(segment)
        }
    }

private fun escapeRsPathSegment(segment: String): String =
    if (segment in RsSyntax.RAW_ESCAPABLE_KEYWORDS) "r#$segment" else segment

/**
 * Structured Rust type AST carrying path segments for two-pass `use` collection,
 * references, lifetimes, raw pointers, slices, arrays, tuples, and `fn` pointers.
 */
public sealed interface RsType : SymbolRef {
    public data class Primitive(
        public val name: String,
    ) : RsType

    public data class Path(
        public val segments: List<String>,
    ) : RsType {
        init {
            require(segments.isNotEmpty() && segments.all(::isValidRsPathSegment)) {
                "Invalid Rust path segments $segments; " +
                    "escape keyword segments with 'r#' (or use RsType.path(...)), " +
                    "use .ref / .mutRef / .constPtr / [...] for composite types, " +
                    "or RsType.raw(...) for arbitrary syntax"
            }
        }

        public val simpleName: String get() = segments.last()

        public val fullPath: String get() = segments.joinToString("::")

        public val isSingleSegment: Boolean get() = segments.size == 1
    }

    public data class Generic(
        public val base: RsType,
        public val lifetimes: List<String> = emptyList(),
        public val args: List<RsType> = emptyList(),
    ) : RsType

    public data class Ref(
        public val target: RsType,
        public val mutable: Boolean = false,
        public val lifetime: String? = null,
    ) : RsType

    public data class RawPtr(
        public val target: RsType,
        public val mutable: Boolean = false,
    ) : RsType

    public data class Slice(
        public val element: RsType,
    ) : RsType

    public data class Array(
        public val element: RsType,
        public val size: Int,
    ) : RsType

    public data class Tuple(
        public val elements: List<RsType>,
    ) : RsType

    public data class FnPtr(
        public val params: List<RsType> = emptyList(),
        public val returnType: RsType? = null,
        public val abi: String? = null,
        public val isUnsafe: Boolean = false,
    ) : RsType

    public data class Raw(
        public val spelling: String,
    ) : RsType

    public val ref: Ref get() = Ref(this, mutable = false)

    public val mutRef: Ref get() = Ref(this, mutable = true)

    public fun ref(
        lifetime: String? = null,
        mutable: Boolean = false,
    ): Ref = Ref(this, mutable = mutable, lifetime = lifetime?.removePrefix("'"))

    public val constPtr: RawPtr get() = RawPtr(this, mutable = false)

    public val mutPtr: RawPtr get() = RawPtr(this, mutable = true)

    public val slice: Slice get() = Slice(this)

    public operator fun get(size: Int): Array = Array(this, size)

    public operator fun get(vararg args: RsType): Generic = withArgs(*args)

    public fun withArgs(
        vararg args: RsType,
        lifetimes: List<String> = emptyList(),
    ): Generic = Generic(this, lifetimes.map { it.removePrefix("'") }, args.toList())

    public companion object {
        public val UNIT: Primitive = Primitive("()")
        public val NEVER: Primitive = Primitive("!")
        public val BOOL: Primitive = Primitive("bool")
        public val CHAR: Primitive = Primitive("char")
        public val STR: Primitive = Primitive("str")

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

        public val F32: Primitive = Primitive("f32")
        public val F64: Primitive = Primitive("f64")

        public val STRING: Path = path("std::string::String")
        public val OPTION: Path = path("std::option::Option")
        public val RESULT: Path = path("std::result::Result")
        public val VEC: Path = path("std::vec::Vec")
        public val BOX: Path = path("std::boxed::Box")

        public val HASH_MAP: Path = path("std::collections::HashMap")
        public val HASH_SET: Path = path("std::collections::HashSet")
        public val BTREE_MAP: Path = path("std::collections::BTreeMap")
        public val ARC: Path = path("std::sync::Arc")

        public val C_VOID: Path = path("core::ffi::c_void")
        public val C_CHAR: Path = path("core::ffi::c_char")
        public val C_INT: Path = path("core::ffi::c_int")
        public val C_UINT: Path = path("core::ffi::c_uint")
        public val C_STR: Path = path("core::ffi::CStr")
        public val C_STRING: Path = path("std::ffi::CString")
        public val NON_NULL: Path = path("core::ptr::NonNull")
        public val PHANTOM_DATA: Path = path("core::marker::PhantomData")

        private val PRIMITIVE_MAP =
            listOf(
                UNIT,
                NEVER,
                BOOL,
                CHAR,
                STR,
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
                F32,
                F64,
            ).associateBy { it.name }

        public fun path(fullPath: String): Path {
            val parts = fullPath.trim().split("::").map { escapeRsPathSegment(it.trim()) }
            return Path(parts)
        }

        public fun parse(name: String): RsType {
            val trimmed = name.trim()
            return PRIMITIVE_MAP[trimmed]
                ?: if (trimmed.contains("::")) {
                    path(trimmed)
                } else {
                    Path(listOf(escapeRsPathSegment(trimmed)))
                }
        }

        public fun tuple(vararg elements: RsType): Tuple = Tuple(elements.toList())

        public fun fnPtr(
            params: List<RsType> = emptyList(),
            returnType: RsType? = null,
            abi: String? = null,
            isUnsafe: Boolean = false,
        ): FnPtr = FnPtr(params = params, returnType = returnType, abi = abi, isUnsafe = isUnsafe)

        public fun raw(spelling: String): Raw = Raw(spelling)

        internal fun coerce(arg: Any): RsType =
            when (arg) {
                is RsType -> arg

                is String -> parse(arg)

                else -> throw IllegalArgumentException(
                    "Expected RsType or String, got ${arg::class.qualifiedName ?: arg::class.java.name}",
                )
            }
    }
}
