@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.jvm.JvmAnnotation
import dev.gateguardian.kodegen.jvm.JvmType

public enum class JavaModifier(
    public val keyword: String,
) {
    PUBLIC("public"),
    PROTECTED("protected"),
    PRIVATE("private"),
    STATIC("static"),
    FINAL("final"),
    ABSTRACT("abstract"),
    SEALED("sealed"),
    NON_SEALED("non-sealed"),
    SYNCHRONIZED("synchronized"),
    NATIVE("native"),
    VOLATILE("volatile"),
    TRANSIENT("transient"),
    DEFAULT("default"),
    STRICTFP("strictfp"),
}

internal data class JavaTypeParam(
    val name: String,
    val bounds: List<JvmType> = emptyList(),
) {
    init {
        require(JvmType.isValidIdentSegment(name)) { "Invalid Java type parameter name: $name" }
        require(bounds.none { it is JvmType.Primitive }) {
            "Java type parameter '$name' cannot have primitive bounds: $bounds"
        }
    }
}

internal data class JavaParam(
    val type: JvmType,
    val name: String,
    val annotations: List<JvmAnnotation> = emptyList(),
    val isVarargs: Boolean = false,
)
