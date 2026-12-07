package dev.gateguardian.kodegen.rust

import dev.gateguardian.kodegen.core.SourceFile

internal fun RsEmitter.emitVisibility(vis: RsVisibility) {
    if (vis.keyword.isNotEmpty()) emitRaw("${vis.keyword} ")
}

internal fun RsEmitter.emitGenerics(generics: List<RsGenericParam>) {
    if (generics.isEmpty()) return
    emitRaw("<")
    generics.forEachIndexed { idx, g ->
        if (idx > 0) emitRaw(", ")
        emitRaw(g.declaration)
    }
    emitRaw(">")
}

internal fun RsEmitter.emitWhereClause(wherePredicates: List<String>) {
    if (wherePredicates.isEmpty()) return
    line()
    rawLine("where")
    indented {
        for (pred in wherePredicates) {
            rawLine("$pred,")
        }
    }
}

internal fun RsEmitter.emitFieldsBlock(fields: List<RsField>) {
    indented {
        for (f in fields) {
            doc(f.docLines)
            for (a in f.attrs) rawLine("#[$a]")
            emitVisibility(f.visibility)
            emitRaw("${RsSyntax.escapeIdent(f.name)}: ")
            emitSymbol(f.type)
            rawLine(",")
        }
    }
}

internal fun RsEmitter.emitFnHeader(
    name: String,
    spec: RsFnSpec,
) {
    emitVisibility(spec.visibility)
    if (spec.isConst) emitRaw("const ")
    if (spec.isAsync) emitRaw("async ")
    if (spec.isUnsafe) emitRaw("unsafe ")
    spec.externAbi?.let { emitRaw("""extern "$it" """) }
    emitRaw("fn ${RsSyntax.escapeIdent(name)}")
    emitGenerics(spec.generics)
    emitRaw("(")
    var first = true
    if (spec.selfParam != RsSelfParam.NONE) {
        emitRaw(spec.selfParam.syntax)
        first = false
    }
    for (p in spec.params) {
        if (!first) emitRaw(", ")
        first = false
        if (p.isMut) emitRaw("mut ")
        emitRaw("${RsSyntax.escapeIdent(p.name)}: ")
        emitSymbol(p.type)
    }
    emitRaw(")")
    spec.returnType?.let { rt ->
        if (rt != RsType.UNIT) {
            emitRaw(" -> ")
            emitSymbol(rt)
        }
    }
    emitWhereClause(spec.wherePredicates)
}

public fun rsFile(
    fileName: String,
    autoUses: Boolean = true,
    edition: RsEdition = RsEdition.EDITION_2024,
    body: RsEmitter.() -> Unit,
): SourceFile {
    val emitter = RsEmitter(RsUseResolver(autoEmitUses = autoUses), edition = edition)
    emitter.body()
    return SourceFile(fileName, emitter.render())
}
