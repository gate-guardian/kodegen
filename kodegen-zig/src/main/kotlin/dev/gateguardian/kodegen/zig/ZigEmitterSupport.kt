package dev.gateguardian.kodegen.zig

import dev.gateguardian.kodegen.core.SourceFile

internal fun ZigEmitter.emitZigBinding(
    keyword: String,
    name: String,
    valueTemplate: String,
    args: Array<out Any>,
    type: ZigType?,
    isPublic: Boolean,
): ZigEmitter {
    if (isPublic) emitRaw("pub ")
    emitRaw("$keyword ${ZigSyntax.escapeIdent(name)}")
    if (type != null) {
        emitRaw(": ")
        emitSymbol(type)
    }
    emitRaw(" = ")
    return stmt(valueTemplate, *args)
}

internal fun ZigEmitter.emitCImportBlock(
    alias: String,
    body: ZigCImportScope.() -> Unit,
): ZigEmitter {
    emitRaw("const ${ZigSyntax.escapeIdent(alias)} = @cImport(")
    emitRaw("{\n")
    indented {
        ZigCImportScope(this).body()
    }
    return rawLine("});")
}

internal fun ZigEmitter.emitZigEnumEntries(entries: List<ZigEnumEntry>) {
    for (entry in entries) {
        doc(entry.docLines)
        if (entry.value == null) {
            rawLine("${ZigSyntax.escapeIdent(entry.name)},")
        } else {
            rawLine("${ZigSyntax.escapeIdent(entry.name)} = ${entry.value},")
        }
    }
}

internal fun ZigEmitter.emitFnSignature(
    name: String,
    spec: ZigFnSpec,
) {
    if (spec.isPublic) emitRaw("pub ")
    if (spec.isExport) emitRaw("export ")
    spec.externAbi?.let { emitRaw("""extern "$it" """) }
    if (spec.isInline) emitRaw("inline ")
    emitRaw("fn ${ZigSyntax.escapeIdent(name)}(")
    spec.params.forEachIndexed { idx, p ->
        if (idx > 0) emitRaw(", ")
        if (p.isComptime) emitRaw("comptime ")
        if (p.isNoAlias) emitRaw("noalias ")
        emitRaw("${ZigSyntax.escapeIdent(p.name)}: ")
        emitSymbol(p.type)
    }
    emitRaw(") ")
    spec.callingConvention?.let { emitRaw("callconv($it) ") }
    emitSymbol(spec.returnType)
}

internal fun ZigEmitter.emitContainerFields(fields: List<ZigField>) {
    indented {
        for (f in fields) {
            doc(f.docLines)
            emitRaw("${ZigSyntax.escapeIdent(f.name)}: ")
            emitSymbol(f.type)
            f.alignExpr?.let { emitRaw(" align($it)") }
            f.defaultValue?.let { emitRaw(" = $it") }
            rawLine(",")
        }
    }
}

public fun zigFile(
    fileName: String,
    autoImports: Boolean = true,
    body: ZigEmitter.() -> Unit,
): SourceFile {
    val emitter = ZigEmitter(ZigImportResolver(autoEmitImports = autoImports))
    emitter.body()
    return SourceFile(fileName, emitter.render())
}
