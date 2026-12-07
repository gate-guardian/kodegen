package dev.gateguardian.kodegen.c

internal object CTypeFormatter {
    internal fun formatType(
        type: CType,
        style: CPointerStyle = CPointerStyle.ATTACH_NAME,
    ): String = formatDeclarator(type, "", style)

    internal fun formatDeclarator(
        type: CType,
        name: String,
        style: CPointerStyle = CPointerStyle.ATTACH_NAME,
    ): String = formatDeclaratorInner(type, name, hasUnparenthesizedPtr = false, style = style)

    internal fun formatFunctionDeclarator(
        returnType: CType,
        name: String,
        params: List<CParam>,
        style: CPointerStyle = CPointerStyle.ATTACH_NAME,
        callingConvention: String = "",
        multilineParams: Boolean = false,
        indentUnit: String = "    ",
    ): String {
        val paramsBlock =
            if (multilineParams && params.isNotEmpty()) {
                val joined = joinParams(params, style)
                "\n$indentUnit($joined)"
            } else if (params.isEmpty()) {
                "(void)"
            } else {
                "(${joinParams(params, style)})"
            }
        val coreDecl =
            if (callingConvention.isNotEmpty()) {
                "$callingConvention $name$paramsBlock"
            } else {
                "$name$paramsBlock"
            }
        return formatDeclaratorInner(returnType, coreDecl, hasUnparenthesizedPtr = false, style = style)
    }

    private fun joinParams(
        params: List<CParam>,
        style: CPointerStyle,
    ): String =
        params.joinToString(", ") { p ->
            val safeName = if (p.name.isEmpty()) "" else CSyntax.escapeIdent(p.name)
            formatDeclarator(p.type, safeName, style)
        }

    private fun unwrapConst(type: CType): CType {
        var cur = type
        while (cur is CType.Const) {
            cur = cur.target
        }
        return cur
    }

    private fun formatDeclaratorInner(
        type: CType,
        inner: String,
        hasUnparenthesizedPtr: Boolean,
        style: CPointerStyle,
    ): String =
        when (type) {
            is CType.Array -> {
                val core = if (hasUnparenthesizedPtr) "($inner)" else inner
                val suffix = "[${type.size?.toString() ?: ""}]"
                formatDeclaratorInner(type.element, "$core$suffix", hasUnparenthesizedPtr = false, style = style)
            }

            is CType.FunctionPointer -> {
                formatFunctionPointerDeclarator(type, inner, style)
            }

            is CType.Pointer -> {
                formatPointerDeclarator(type, inner, style)
            }

            is CType.Const -> {
                "const ${formatDeclaratorInner(type.target, inner, hasUnparenthesizedPtr, style)}"
            }

            else -> {
                formatLeafDeclarator(type, inner, style)
            }
        }

    private fun formatFunctionPointerDeclarator(
        type: CType.FunctionPointer,
        inner: String,
        style: CPointerStyle,
    ): String {
        val paramsStr = if (type.params.isEmpty()) "void" else joinParams(type.params, style)
        val ptrPart =
            buildString {
                append('*')
                if (type.constPtr) {
                    append(
                        when {
                            inner.isEmpty() -> "const"
                            inner.startsWith("*") -> " const $inner"
                            else -> "const $inner"
                        },
                    )
                } else {
                    append(inner)
                }
            }
        return formatDeclaratorInner(
            type.returnType,
            "($ptrPart)($paramsStr)",
            hasUnparenthesizedPtr = false,
            style = style,
        )
    }

    private fun formatPointerDeclarator(
        type: CType.Pointer,
        inner: String,
        style: CPointerStyle,
    ): String {
        val targetNeedsParens =
            unwrapConst(type.target).let {
                it is CType.Array || it is CType.FunctionPointer
            }
        val qualifiers =
            buildString {
                if (type.constPtr) append(" const")
                if (type.restrict) append(" restrict")
            }
        val nextInner =
            if (targetNeedsParens) {
                formatParenthesizedPointerInner(qualifiers, inner, style)
            } else {
                formatPlainPointerInner(qualifiers, inner, style)
            }
        return formatDeclaratorInner(type.target, nextInner, hasUnparenthesizedPtr = true, style = style)
    }

    private fun formatParenthesizedPointerInner(
        qualifiers: String,
        inner: String,
        style: CPointerStyle,
    ): String {
        val needsSpaceAfterPtr =
            qualifiers.isNotEmpty() || (!inner.startsWith("*") && style == CPointerStyle.ATTACH_TYPE)
        return buildString {
            append('*')
            append(qualifiers)
            if (inner.isNotEmpty()) {
                if (needsSpaceAfterPtr) append(' ')
                append(inner)
            }
        }
    }

    private fun formatPlainPointerInner(
        qualifiers: String,
        inner: String,
        style: CPointerStyle,
    ): String =
        buildString {
            append('*')
            append(qualifiers)
            if (inner.isNotEmpty()) {
                val needsSpace =
                    when (style) {
                        CPointerStyle.ATTACH_NAME -> qualifiers.isNotEmpty()
                        CPointerStyle.ATTACH_TYPE -> !inner.startsWith("*")
                    }
                if (needsSpace) append(' ')
                append(inner)
            }
        }

    private fun formatLeafDeclarator(
        type: CType,
        inner: String,
        style: CPointerStyle,
    ): String {
        val base =
            when (type) {
                is CType.Primitive -> type.name

                is CType.StructRef -> type.name

                is CType.Symbol -> type.name

                is CType.Raw -> type.declaration

                is CType.Array,
                is CType.Const,
                is CType.FunctionPointer,
                is CType.Pointer,
                -> error("Handled above: $type")
            }
        return when {
            inner.isEmpty() -> base
            style == CPointerStyle.ATTACH_TYPE && inner.startsWith("*") -> "$base$inner"
            else -> "$base $inner"
        }
    }
}
