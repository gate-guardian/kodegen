package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.jvm.JvmType
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.typeOf

/**
 * Kotlin built-in type constants, string parsing, and type helpers producing [JvmType] nodes.
 */
public object KtTypes {
    public val UNIT: JvmType.ClassName = JvmType.ClassName("kotlin", "Unit")
    public val ANY: JvmType.ClassName = JvmType.ClassName("kotlin", "Any")
    public val NOTHING: JvmType.ClassName = JvmType.ClassName("kotlin", "Nothing")
    public val BOOLEAN: JvmType.ClassName = JvmType.ClassName("kotlin", "Boolean")
    public val BYTE: JvmType.ClassName = JvmType.ClassName("kotlin", "Byte")
    public val SHORT: JvmType.ClassName = JvmType.ClassName("kotlin", "Short")
    public val CHAR: JvmType.ClassName = JvmType.ClassName("kotlin", "Char")
    public val INT: JvmType.ClassName = JvmType.ClassName("kotlin", "Int")
    public val LONG: JvmType.ClassName = JvmType.ClassName("kotlin", "Long")
    public val FLOAT: JvmType.ClassName = JvmType.ClassName("kotlin", "Float")
    public val DOUBLE: JvmType.ClassName = JvmType.ClassName("kotlin", "Double")
    public val UBYTE: JvmType.ClassName = JvmType.ClassName("kotlin", "UByte")
    public val USHORT: JvmType.ClassName = JvmType.ClassName("kotlin", "UShort")
    public val UINT: JvmType.ClassName = JvmType.ClassName("kotlin", "UInt")
    public val ULONG: JvmType.ClassName = JvmType.ClassName("kotlin", "ULong")
    public val STRING: JvmType.ClassName = JvmType.ClassName("kotlin", "String")
    public val CHAR_SEQUENCE: JvmType.ClassName = JvmType.ClassName("kotlin", "CharSequence")
    public val NUMBER: JvmType.ClassName = JvmType.ClassName("kotlin", "Number")
    public val COMPARABLE: JvmType.ClassName = JvmType.ClassName("kotlin", "Comparable")
    public val THROWABLE: JvmType.ClassName = JvmType.ClassName("kotlin", "Throwable")
    public val ANNOTATION: JvmType.ClassName = JvmType.ClassName("kotlin", "Annotation")
    public val BYTE_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "ByteArray")
    public val SHORT_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "ShortArray")
    public val CHAR_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "CharArray")
    public val INT_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "IntArray")
    public val LONG_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "LongArray")
    public val FLOAT_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "FloatArray")
    public val DOUBLE_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "DoubleArray")
    public val BOOLEAN_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "BooleanArray")
    public val UBYTE_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "UByteArray")
    public val USHORT_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "UShortArray")
    public val UINT_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "UIntArray")
    public val ULONG_ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "ULongArray")
    public val ARRAY: JvmType.ClassName = JvmType.ClassName("kotlin", "Array")
    public val ITERABLE: JvmType.ClassName = JvmType.ClassName("kotlin.collections", "Iterable")
    public val MUTABLE_ITERABLE: JvmType.ClassName = JvmType.ClassName("kotlin.collections", "MutableIterable")
    public val COLLECTION: JvmType.ClassName = JvmType.ClassName("kotlin.collections", "Collection")
    public val MUTABLE_COLLECTION: JvmType.ClassName = JvmType.ClassName("kotlin.collections", "MutableCollection")
    public val LIST: JvmType.ClassName = JvmType.ClassName("kotlin.collections", "List")
    public val MUTABLE_LIST: JvmType.ClassName = JvmType.ClassName("kotlin.collections", "MutableList")
    public val SET: JvmType.ClassName = JvmType.ClassName("kotlin.collections", "Set")
    public val MUTABLE_SET: JvmType.ClassName = JvmType.ClassName("kotlin.collections", "MutableSet")
    public val MAP: JvmType.ClassName = JvmType.ClassName("kotlin.collections", "Map")
    public val MUTABLE_MAP: JvmType.ClassName = JvmType.ClassName("kotlin.collections", "MutableMap")

    private val BUILTINS_BY_SIMPLE_NAME: Map<String, JvmType.ClassName> =
        mapOf(
            "Unit" to UNIT,
            "Any" to ANY,
            "Nothing" to NOTHING,
            "Boolean" to BOOLEAN,
            "Byte" to BYTE,
            "Short" to SHORT,
            "Char" to CHAR,
            "Int" to INT,
            "Long" to LONG,
            "Float" to FLOAT,
            "Double" to DOUBLE,
            "UByte" to UBYTE,
            "UShort" to USHORT,
            "UInt" to UINT,
            "ULong" to ULONG,
            "String" to STRING,
            "CharSequence" to CHAR_SEQUENCE,
            "Number" to NUMBER,
            "Comparable" to COMPARABLE,
            "Throwable" to THROWABLE,
            "Annotation" to ANNOTATION,
            "ByteArray" to BYTE_ARRAY,
            "ShortArray" to SHORT_ARRAY,
            "CharArray" to CHAR_ARRAY,
            "IntArray" to INT_ARRAY,
            "LongArray" to LONG_ARRAY,
            "FloatArray" to FLOAT_ARRAY,
            "DoubleArray" to DOUBLE_ARRAY,
            "BooleanArray" to BOOLEAN_ARRAY,
            "UByteArray" to UBYTE_ARRAY,
            "UShortArray" to USHORT_ARRAY,
            "UIntArray" to UINT_ARRAY,
            "ULongArray" to ULONG_ARRAY,
            "Array" to ARRAY,
            "Iterable" to ITERABLE,
            "MutableIterable" to MUTABLE_ITERABLE,
            "Collection" to COLLECTION,
            "MutableCollection" to MUTABLE_COLLECTION,
            "List" to LIST,
            "MutableList" to MUTABLE_LIST,
            "Set" to SET,
            "MutableSet" to MUTABLE_SET,
            "Map" to MAP,
            "MutableMap" to MUTABLE_MAP,
        )

    private val KCLASS_BUILTINS: Map<KClass<*>, JvmType.ClassName> =
        mapOf(
            Unit::class to UNIT,
            Any::class to ANY,
            Nothing::class to NOTHING,
            Boolean::class to BOOLEAN,
            Byte::class to BYTE,
            Short::class to SHORT,
            Char::class to CHAR,
            Int::class to INT,
            Long::class to LONG,
            Float::class to FLOAT,
            Double::class to DOUBLE,
            UByte::class to UBYTE,
            UShort::class to USHORT,
            UInt::class to UINT,
            ULong::class to ULONG,
            String::class to STRING,
            CharSequence::class to CHAR_SEQUENCE,
            Number::class to NUMBER,
            Comparable::class to COMPARABLE,
            Throwable::class to THROWABLE,
            Annotation::class to ANNOTATION,
            ByteArray::class to BYTE_ARRAY,
            ShortArray::class to SHORT_ARRAY,
            CharArray::class to CHAR_ARRAY,
            IntArray::class to INT_ARRAY,
            LongArray::class to LONG_ARRAY,
            FloatArray::class to FLOAT_ARRAY,
            DoubleArray::class to DOUBLE_ARRAY,
            BooleanArray::class to BOOLEAN_ARRAY,
            Array::class to ARRAY,
            Iterable::class to ITERABLE,
            Collection::class to COLLECTION,
            List::class to LIST,
            Set::class to SET,
            Map::class to MAP,
        )

    private val UNSIGNED_ARRAY_BY_FQCN: Map<String, JvmType.ClassName> =
        mapOf(
            "kotlin.UByteArray" to UBYTE_ARRAY,
            "kotlin.UShortArray" to USHORT_ARRAY,
            "kotlin.UIntArray" to UINT_ARRAY,
            "kotlin.ULongArray" to ULONG_ARRAY,
        )

    public fun of(kClass: KClass<*>): JvmType =
        KCLASS_BUILTINS[kClass]
            ?: UNSIGNED_ARRAY_BY_FQCN[kClass.qualifiedName]
            ?: JvmType.of(kClass.java)

    /**
     * Parses a Kotlin type name such as `"Int"`, `"List"`, `"String?"`, or `"java.nio.file.Path"`.
     */
    public fun parse(name: String): JvmType {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Type name must not be blank" }
        return if (trimmed.endsWith("?")) {
            JvmType.Nullable(parse(trimmed.dropLast(1)))
        } else {
            BUILTINS_BY_SIMPLE_NAME[trimmed] ?: JvmType.parseClassName(trimmed)
        }
    }

    public fun of(kType: KType): JvmType {
        val kClass =
            kType.classifier as? KClass<*>
                ?: throw IllegalArgumentException("Unsupported non-class KType classifier: $kType")
        val resolved: JvmType =
            if (kClass.java.isArray) {
                coerceJavaArrayKType(kType, kClass.java.componentType)
            } else {
                val base = of(kClass)
                val projections = kType.arguments
                if (projections.isEmpty()) {
                    base
                } else {
                    val rawClass =
                        base as? JvmType.ClassName
                            ?: throw IllegalArgumentException("Expected ClassName for parameterized type $kType")
                    JvmType.Parameterized(rawClass, projections.map(::coerceKTypeProjection))
                }
            }
        return if (kType.isMarkedNullable) resolved.nullable else resolved
    }

    public fun parameterized(
        raw: JvmType.ClassName,
        firstArg: JvmType,
        vararg moreArgs: JvmType,
    ): JvmType.Parameterized = JvmType.Parameterized(raw, listOf(firstArg, *moreArgs))

    public fun parameterized(
        raw: KClass<*>,
        firstArg: JvmType,
        vararg moreArgs: JvmType,
    ): JvmType.Parameterized {
        val rawClass =
            of(raw) as? JvmType.ClassName
                ?: throw IllegalArgumentException("Expected ClassName raw type for parameterization, got $raw")
        return JvmType.Parameterized(rawClass, listOf(firstArg, *moreArgs))
    }

    public fun parameterized(
        raw: KClass<*>,
        firstArg: KClass<*>,
        vararg moreArgs: KClass<*>,
    ): JvmType.Parameterized {
        val rawClass =
            of(raw) as? JvmType.ClassName
                ?: throw IllegalArgumentException("Expected ClassName raw type for parameterization, got $raw")
        val resolvedArgs =
            buildList(1 + moreArgs.size) {
                add(of(firstArg))
                moreArgs.forEach { add(of(it)) }
            }
        return JvmType.Parameterized(rawClass, resolvedArgs)
    }

    internal fun coerce(arg: Any): JvmType =
        when (arg) {
            is JvmType -> arg

            is KType -> of(arg)

            is KClass<*> -> of(arg)

            is Class<*> -> coerceJavaClassType(arg)

            is String -> parse(arg)

            else -> throw IllegalArgumentException(
                "Expected JvmType, KType, KClass, Class, or FQCN String, " +
                    "got ${arg::class.qualifiedName ?: arg::class.java.name}",
            )
        }

    internal fun kotlinNameForJavaPrimitive(name: String): String =
        if (name in JAVA_PRIMITIVE_TO_KOTLIN) kotlinTypeForJavaPrimitive(name).topLevelSimpleName else name

    internal fun kotlinArrayClassForJavaPrimitive(name: String): JvmType.ClassName =
        if (name in JAVA_PRIMITIVE_TO_KOTLIN_ARRAY) kotlinArrayTypeForJavaPrimitive(name) else ARRAY
}

public inline fun <reified T> ktType(): JvmType = KtTypes.of(typeOf<T>())
