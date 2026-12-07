package dev.gateguardian.kodegen.rust

internal fun formatRustType(
    type: RsType,
    shortPaths: Set<String>,
): String =
    when (type) {
        is RsType.Primitive -> type.name
        is RsType.Raw -> type.spelling
        is RsType.Path -> if (type.isSingleSegment || type.fullPath in shortPaths) type.simpleName else type.fullPath
        is RsType.Generic -> formatGenericRustType(type, shortPaths)
        is RsType.Ref -> formatRefRustType(type, shortPaths)
        is RsType.RawPtr -> formatRawPtrRustType(type, shortPaths)
        is RsType.Slice -> "[${formatRustType(type.element, shortPaths)}]"
        is RsType.Array -> "[${formatRustType(type.element, shortPaths)}; ${type.size}]"
        is RsType.Tuple -> formatTupleRustType(type, shortPaths)
        is RsType.FnPtr -> formatFnPtrRustType(type, shortPaths)
    }

private fun formatGenericRustType(
    type: RsType.Generic,
    shortPaths: Set<String>,
): String =
    buildString {
        append(formatRustType(type.base, shortPaths))
        if (type.lifetimes.isNotEmpty() || type.args.isNotEmpty()) {
            append('<')
            var first = true
            for (lt in type.lifetimes) {
                if (!first) append(", ")
                first = false
                append('\'').append(lt)
            }
            for (arg in type.args) {
                if (!first) append(", ")
                first = false
                append(formatRustType(arg, shortPaths))
            }
            append('>')
        }
    }

private fun formatRefRustType(
    type: RsType.Ref,
    shortPaths: Set<String>,
): String =
    buildString {
        append('&')
        if (type.lifetime != null) append('\'').append(type.lifetime).append(' ')
        if (type.mutable) append("mut ")
        append(formatRustType(type.target, shortPaths))
    }

private fun formatRawPtrRustType(
    type: RsType.RawPtr,
    shortPaths: Set<String>,
): String {
    val qual = if (type.mutable) "*mut " else "*const "
    return "$qual${formatRustType(type.target, shortPaths)}"
}

private fun formatTupleRustType(
    type: RsType.Tuple,
    shortPaths: Set<String>,
): String =
    when (type.elements.size) {
        0 -> "()"
        1 -> "(${formatRustType(type.elements.first(), shortPaths)},)"
        else -> type.elements.joinToString(", ", "(", ")") { formatRustType(it, shortPaths) }
    }

private fun formatFnPtrRustType(
    type: RsType.FnPtr,
    shortPaths: Set<String>,
): String =
    buildString {
        if (type.isUnsafe) append("unsafe ")
        if (type.abi != null) append("extern \"").append(type.abi).append("\" ")
        append("fn(")
        append(type.params.joinToString(", ") { formatRustType(it, shortPaths) })
        append(')')
        if (type.returnType != null && type.returnType != RsType.UNIT) {
            append(" -> ").append(formatRustType(type.returnType, shortPaths))
        }
    }
