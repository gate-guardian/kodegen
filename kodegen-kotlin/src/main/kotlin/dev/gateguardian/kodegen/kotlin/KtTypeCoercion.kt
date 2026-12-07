package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.jvm.JvmType
import kotlin.reflect.KType
import kotlin.reflect.KTypeProjection
import kotlin.reflect.KVariance

internal val JAVA_PRIMITIVE_TO_KOTLIN: Map<String, JvmType.ClassName> =
    mapOf(
        "void" to KtTypes.UNIT,
        "boolean" to KtTypes.BOOLEAN,
        "byte" to KtTypes.BYTE,
        "short" to KtTypes.SHORT,
        "char" to KtTypes.CHAR,
        "int" to KtTypes.INT,
        "long" to KtTypes.LONG,
        "float" to KtTypes.FLOAT,
        "double" to KtTypes.DOUBLE,
    )

internal val JAVA_PRIMITIVE_TO_KOTLIN_ARRAY: Map<String, JvmType.ClassName> =
    mapOf(
        "boolean" to KtTypes.BOOLEAN_ARRAY,
        "byte" to KtTypes.BYTE_ARRAY,
        "short" to KtTypes.SHORT_ARRAY,
        "char" to KtTypes.CHAR_ARRAY,
        "int" to KtTypes.INT_ARRAY,
        "long" to KtTypes.LONG_ARRAY,
        "float" to KtTypes.FLOAT_ARRAY,
        "double" to KtTypes.DOUBLE_ARRAY,
    )

internal fun coerceKTypeProjection(projection: KTypeProjection): JvmType {
    val argType = projection.type ?: return JvmType.Wildcard.Star
    val resolved = KtTypes.of(argType)
    return when (projection.variance) {
        KVariance.OUT -> JvmType.Wildcard.Out(resolved)
        KVariance.IN -> JvmType.Wildcard.In(resolved)
        KVariance.INVARIANT, null -> resolved
    }
}

internal fun coerceJavaArrayKType(
    kType: KType,
    componentType: Class<*>,
): JvmType {
    if (componentType.isPrimitive) {
        return kotlinArrayTypeForJavaPrimitive(componentType.name)
    }
    val proj = kType.arguments.firstOrNull()
    return when {
        proj == null -> JvmType.ArrayType(coerceJavaClassType(componentType))
        proj.type == null -> KtTypes.ARRAY[JvmType.Wildcard.Star]
        proj.variance == KVariance.OUT -> KtTypes.ARRAY[JvmType.Wildcard.Out(KtTypes.of(proj.type!!))]
        proj.variance == KVariance.IN -> KtTypes.ARRAY[JvmType.Wildcard.In(KtTypes.of(proj.type!!))]
        else -> JvmType.ArrayType(KtTypes.of(proj.type!!))
    }
}

internal fun coerceJavaClassType(cls: Class<*>): JvmType =
    when {
        cls.isArray -> {
            val comp = cls.componentType
            if (comp.isPrimitive) {
                kotlinArrayTypeForJavaPrimitive(comp.name)
            } else {
                JvmType.ArrayType(coerceJavaClassType(comp))
            }
        }

        cls.isPrimitive -> {
            kotlinTypeForJavaPrimitive(cls.name)
        }

        else -> {
            KtTypes.of(cls.kotlin)
        }
    }

internal fun kotlinTypeForJavaPrimitive(name: String): JvmType.ClassName =
    JAVA_PRIMITIVE_TO_KOTLIN[name]
        ?: throw IllegalArgumentException("Unknown Java primitive: $name")

internal fun kotlinArrayTypeForJavaPrimitive(name: String): JvmType.ClassName =
    JAVA_PRIMITIVE_TO_KOTLIN_ARRAY[name]
        ?: throw IllegalArgumentException("No Kotlin primitive array for Java primitive: $name")
