package dev.gateguardian.kodegen.rust

internal fun RsEmitter.registerLocalDeclaredType(name: String) {
    resolver.registerLocalType(RsSyntax.escapeIdent(name))
}

internal fun RsEmitter.emitSpecPreamble(spec: RsDeclSpec) {
    doc(spec.docLines)
    if (spec is RsFnSpec && spec.hasNoMangle) {
        val useUnsafeAttr = spec.noMangleUnsafeOverride ?: (edition == RsEdition.EDITION_2024)
        rawLine(if (useUnsafeAttr) "#[unsafe(no_mangle)]" else "#[no_mangle]")
    }
    for (a in spec.attrs) rawLine("#[$a]")
}

internal fun RsEmitter.emitTupleStructTail(built: RsStructSpec) {
    emitRaw("(")
    built.tupleFields.forEachIndexed { idx, (vis, type) ->
        if (idx > 0) emitRaw(", ")
        emitVisibility(vis)
        emitSymbol(type)
    }
    emitRaw(")")
    emitWhereClause(built.wherePredicates)
}

internal fun RsEmitter.emitEnumVariant(variant: RsEnumVariant) {
    doc(variant.docLines)
    for (a in variant.attrs) rawLine("#[$a]")
    val safeVariant = RsSyntax.escapeIdent(variant.name)
    when (variant) {
        is RsEnumVariant.Unit -> {
            if (variant.discriminant == null) {
                rawLine("$safeVariant,")
            } else {
                rawLine("$safeVariant = ${variant.discriminant},")
            }
        }

        is RsEnumVariant.Tuple -> {
            emitRaw("$safeVariant(")
            variant.types.forEachIndexed { idx, t ->
                if (idx > 0) emitRaw(", ")
                emitSymbol(t)
            }
            rawLine("),")
        }

        is RsEnumVariant.Struct -> {
            rawLine("$safeVariant {")
            emitFieldsBlock(variant.fields)
            rawLine("},")
        }
    }
}
