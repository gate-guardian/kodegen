package dev.gateguardian.kodegen.zig

internal fun formatZigType(type: ZigType): String =
    when (type) {
        is ZigType.Primitive -> type.name
        is ZigType.Symbol -> type.name
        is ZigType.Raw -> type.spelling
        is ZigType.Optional -> "?${formatZigType(type.inner)}"
        is ZigType.ErrorUnion -> "${type.errorSet?.let(::formatZigType) ?: ""}!${formatZigType(type.payload)}"
        is ZigType.Pointer -> formatZigPointer(type)
        is ZigType.Slice -> formatZigSlice(type)
        is ZigType.Array -> formatZigArray(type)
        is ZigType.FnType -> formatZigFnType(type)
    }

private fun formatZigPointer(type: ZigType.Pointer): String =
    buildString {
        when (type.kind) {
            ZigType.Pointer.Kind.SINGLE -> {
                append('*')
            }

            ZigType.Pointer.Kind.MANY -> {
                append("[*")
                if (type.sentinel != null) append(':').append(type.sentinel)
                append(']')
            }

            ZigType.Pointer.Kind.C -> {
                append("[*c]")
            }
        }
        if (type.allowZero) append("allowzero ")
        if (type.isConst) append("const ")
        append(formatZigType(type.target))
    }

private fun formatZigSlice(type: ZigType.Slice): String =
    buildString {
        append('[')
        if (type.sentinel != null) append(':').append(type.sentinel)
        append(']')
        if (type.isConst) append("const ")
        append(formatZigType(type.element))
    }

private fun formatZigArray(type: ZigType.Array): String =
    buildString {
        append('[').append(type.size)
        if (type.sentinel != null) append(':').append(type.sentinel)
        append(']').append(formatZigType(type.element))
    }

private fun formatZigFnType(type: ZigType.FnType): String =
    buildString {
        append("fn (")
        type.params.forEachIndexed { idx, p ->
            if (idx > 0) append(", ")
            if (p.isComptime) append("comptime ")
            if (p.isNoAlias) append("noalias ")
            if (p.name.isNotEmpty()) append(ZigSyntax.escapeIdent(p.name)).append(": ")
            append(formatZigType(p.type))
        }
        append(')')
        type.callingConvention?.let { append(" callconv(").append(it).append(')') }
        append(' ').append(formatZigType(type.returnType))
    }
