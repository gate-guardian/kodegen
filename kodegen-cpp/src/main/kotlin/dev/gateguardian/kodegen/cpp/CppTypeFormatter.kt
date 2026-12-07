package dev.gateguardian.kodegen.cpp

internal object CppTypeFormatter {
    internal fun formatType(
        type: CppType,
        style: CppPointerStyle = CppPointerStyle.ATTACH_TYPE,
        currentNamespace: String = "",
    ): String =
        when (type) {
            is CppType.Primitive -> {
                type.name
            }

            is CppType.ClassRef -> {
                formatQualifiedName(type.name, type.namespace, type.qualifiedName, currentNamespace)
            }

            is CppType.EnumRef -> {
                formatQualifiedName(type.name, type.namespace, type.qualifiedName, currentNamespace)
            }

            is CppType.Symbol -> {
                type.name
            }

            is CppType.Raw -> {
                type.declaration
            }

            is CppType.Const -> {
                "const ${formatType(type.target, style, currentNamespace)}"
            }

            is CppType.Pointer -> {
                formatPointer(type, style, currentNamespace)
            }

            is CppType.LValueRef -> {
                formatRef(formatType(type.target, style, currentNamespace), "&", style)
            }

            is CppType.RValueRef -> {
                formatRef(formatType(type.target, style, currentNamespace), "&&", style)
            }

            is CppType.Template -> {
                buildString {
                    append(formatType(type.base, style, currentNamespace))
                    append('<')
                    append(type.args.joinToString(", ") { formatType(it, style, currentNamespace) })
                    append('>')
                }
            }
        }

    internal fun formatDeclarator(
        type: CppType,
        name: String,
        style: CppPointerStyle = CppPointerStyle.ATTACH_TYPE,
        currentNamespace: String = "",
    ): String {
        val rendered = formatType(type, style, currentNamespace)
        if (name.isEmpty()) return rendered
        return if (style == CppPointerStyle.ATTACH_NAME && (rendered.endsWith("*") || rendered.endsWith("&"))) {
            "$rendered$name"
        } else {
            "$rendered $name"
        }
    }

    private fun formatQualifiedName(
        name: String,
        namespace: String,
        qualifiedName: String,
        currentNamespace: String,
    ): String =
        if (namespace.isEmpty() || namespace == currentNamespace) {
            name
        } else {
            qualifiedName
        }

    private fun formatPointer(
        ptr: CppType.Pointer,
        style: CppPointerStyle,
        currentNamespace: String,
    ): String {
        val base = formatType(ptr.target, style, currentNamespace)
        val constSuffix = if (ptr.constPtr) " const" else ""
        return when (style) {
            CppPointerStyle.ATTACH_TYPE -> {
                "$base*$constSuffix"
            }

            CppPointerStyle.ATTACH_NAME -> {
                val star = if (base.endsWith("*")) "*" else " *"
                "$base$star$constSuffix"
            }
        }
    }

    private fun formatRef(
        base: String,
        refToken: String,
        style: CppPointerStyle,
    ): String =
        when (style) {
            CppPointerStyle.ATTACH_TYPE -> "$base$refToken"
            CppPointerStyle.ATTACH_NAME -> if (base.endsWith("*")) "$base$refToken" else "$base $refToken"
        }
}
