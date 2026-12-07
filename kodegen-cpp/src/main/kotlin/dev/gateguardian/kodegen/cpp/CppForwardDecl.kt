package dev.gateguardian.kodegen.cpp

internal sealed interface CppForwardKind {
    data object Class : CppForwardKind

    data object Struct : CppForwardKind

    data class Enum(
        val isScoped: Boolean,
        val underlyingType: CppType?,
    ) : CppForwardKind
}

internal data class CppForwardDecl(
    val namespace: String,
    val name: String,
    val kind: CppForwardKind,
    val header: String?,
)
