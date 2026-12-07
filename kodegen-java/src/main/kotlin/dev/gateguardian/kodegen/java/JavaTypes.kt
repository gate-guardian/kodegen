package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.jvm.JvmType
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.KTypeProjection
import kotlin.reflect.KVariance
import kotlin.reflect.typeOf

/**
 * Java primitive constants, string parsing, and type helpers producing [JvmType] nodes.
 */
public object JavaTypes {
    public val VOID: JvmType.Primitive = JvmType.Primitive("void")
    public val BOOLEAN: JvmType.Primitive = JvmType.Primitive("boolean")
    public val BYTE: JvmType.Primitive = JvmType.Primitive("byte")
    public val SHORT: JvmType.Primitive = JvmType.Primitive("short")
    public val CHAR: JvmType.Primitive = JvmType.Primitive("char")
    public val INT: JvmType.Primitive = JvmType.Primitive("int")
    public val LONG: JvmType.Primitive = JvmType.Primitive("long")
    public val FLOAT: JvmType.Primitive = JvmType.Primitive("float")
    public val DOUBLE: JvmType.Primitive = JvmType.Primitive("double")

    private val BOXED_PRIMITIVES =
        mapOf(
            "void" to JvmType.ClassName("java.lang", "Void"),
            "boolean" to JvmType.ClassName("java.lang", "Boolean"),
            "byte" to JvmType.ClassName("java.lang", "Byte"),
            "short" to JvmType.ClassName("java.lang", "Short"),
            "char" to JvmType.ClassName("java.lang", "Character"),
            "int" to JvmType.ClassName("java.lang", "Integer"),
            "long" to JvmType.ClassName("java.lang", "Long"),
            "float" to JvmType.ClassName("java.lang", "Float"),
            "double" to JvmType.ClassName("java.lang", "Double"),
        )

    public fun of(kClass: KClass<*>): JvmType = if (kClass == Unit::class) VOID else JvmType.of(kClass.java)

    public fun of(kType: KType): JvmType = ofKType(kType, boxed = false)

    /**
     * Parses a Java type name such as `"int"`, `"char[]"`, `"java.util.List"`,
     * or `"java.lang.foreign.Linker.Option"`.
     *
     * Class names are parsed via [JvmType.parseClassName] (first capitalized segment marks the class boundary).
     */
    public fun parse(name: String): JvmType {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Type name must not be blank" }
        return when {
            trimmed.endsWith("[]") -> JvmType.ArrayType(parse(trimmed.dropLast(2)))
            trimmed in BOXED_PRIMITIVES -> JvmType.Primitive(trimmed)
            else -> JvmType.parseClassName(trimmed)
        }
    }

    public fun parameterized(
        raw: JvmType.ClassName,
        firstArg: JvmType,
        vararg moreArgs: JvmType,
    ): JvmType.Parameterized =
        JvmType.Parameterized(
            raw,
            buildList(1 + moreArgs.size) {
                add(boxIfPrimitive(firstArg))
                moreArgs.forEach { add(boxIfPrimitive(it)) }
            },
        )

    public fun parameterized(
        raw: KClass<*>,
        firstArg: JvmType,
        vararg moreArgs: JvmType,
    ): JvmType.Parameterized {
        val rawClass =
            of(raw) as? JvmType.ClassName
                ?: throw IllegalArgumentException("Expected ClassName raw type for parameterization, got $raw")
        return parameterized(rawClass, firstArg, *moreArgs)
    }

    public fun parameterized(
        raw: KClass<*>,
        firstArg: KClass<*>,
        vararg moreArgs: KClass<*>,
    ): JvmType.Parameterized {
        val rawClass =
            of(raw) as? JvmType.ClassName
                ?: throw IllegalArgumentException("Expected ClassName raw type for parameterization, got $raw")
        val boxedFirst = boxIfPrimitive(of(firstArg))
        val boxedRest = moreArgs.map { boxIfPrimitive(of(it)) }.toTypedArray()
        return JvmType.Parameterized(rawClass, listOf(boxedFirst, *boxedRest))
    }

    internal fun coerce(arg: Any): JvmType =
        when (arg) {
            is JvmType -> arg

            is KType -> of(arg)

            is Class<*> -> JvmType.of(arg)

            is KClass<*> -> of(arg)

            is String -> parse(arg)

            else -> throw IllegalArgumentException(
                "Expected JvmType, KType, Class, KClass, or FQCN String, " +
                    "got ${arg::class.qualifiedName ?: arg::class.java.name}",
            )
        }

    internal fun boxIfPrimitive(type: JvmType): JvmType =
        when (type) {
            is JvmType.Primitive -> BOXED_PRIMITIVES[type.name] ?: type
            is JvmType.Nullable -> boxIfPrimitive(type.inner)
            is JvmType.Wildcard.Out -> JvmType.Wildcard.Out(boxIfPrimitive(type.upperBound))
            is JvmType.Wildcard.In -> JvmType.Wildcard.In(boxIfPrimitive(type.lowerBound))
            else -> type
        }

    private fun ofKType(
        kType: KType,
        boxed: Boolean,
    ): JvmType {
        val kClass =
            kType.classifier as? KClass<*>
                ?: throw IllegalArgumentException("Unsupported non-class KType classifier: $kType")
        return when {
            kClass == Unit::class -> {
                if (boxed || kType.isMarkedNullable) BOXED_PRIMITIVES.getValue("void") else VOID
            }

            kClass.java.isArray -> {
                ofArrayKType(kType, kClass)
            }

            else -> {
                val jClass = if (boxed || kType.isMarkedNullable) kClass.javaObjectType else kClass.java
                val base = JvmType.of(jClass)
                val projections = kType.arguments
                if (projections.isEmpty()) {
                    base
                } else {
                    val rawClass =
                        base as? JvmType.ClassName
                            ?: throw IllegalArgumentException("Expected ClassName for parameterized type $kType")
                    JvmType.Parameterized(rawClass, projections.map(::coerceProjection))
                }
            }
        }
    }

    private fun ofArrayKType(
        kType: KType,
        kClass: KClass<*>,
    ): JvmType {
        val comp = kClass.java.componentType
        return if (comp.isPrimitive) {
            JvmType.of(kClass.java)
        } else {
            val elemType =
                kType.arguments
                    .firstOrNull()
                    ?.type
                    ?.let { ofKType(it, boxed = true) }
                    ?: JvmType.ClassName("java.lang", "Object")
            JvmType.ArrayType(elemType)
        }
    }

    private fun coerceProjection(projection: KTypeProjection): JvmType {
        val argType = projection.type ?: return JvmType.Wildcard.Star
        val resolved = ofKType(argType, boxed = true)
        return when (projection.variance) {
            KVariance.OUT -> JvmType.Wildcard.Out(resolved)
            KVariance.IN -> JvmType.Wildcard.In(resolved)
            KVariance.INVARIANT, null -> resolved
        }
    }
}

public inline fun <reified T> javaType(): JvmType = JavaTypes.of(typeOf<T>())
