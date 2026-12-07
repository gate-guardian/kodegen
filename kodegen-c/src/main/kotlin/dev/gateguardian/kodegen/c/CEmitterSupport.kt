package dev.gateguardian.kodegen.c

internal fun CEmitter.emitCompositeFields(fields: List<CField>) {
    indented {
        for (field in fields) {
            field.specifierPrefix?.let { emitRaw("$it ") }
            field.align?.let { emitRaw("_Alignas($it) ") }
            emitDeclarator(field.type, CSyntax.escapeIdent(field.name))
            rawLine(";")
        }
    }
}

internal fun CEmitter.emitCompositeDecl(
    kind: CCompositeKind,
    name: String,
    typedefName: String,
    spec: CCompositeSpec,
): CEmitter {
    val safeName = CSyntax.escapeIdent(name)
    val safeTypedef = CSyntax.escapeIdent(typedefName)
    resolver.registerLocalComposite(safeTypedef)
    val attrPart = if (spec.attributes.isEmpty()) "" else " ${spec.attributes.joinToString(" ")}"
    val selfReferential =
        spec.fields.any {
            containsStructRef(it.type, safeTypedef) ||
                (typedefName != safeTypedef && containsStructRef(it.type, typedefName))
        }
    if (selfReferential) {
        rawLine("typedef ${kind.keyword} $safeName $safeTypedef;")
        spec.packAlignment?.let { unindentedRawLine("#pragma pack(push, $it)") }
        rawLine("${kind.keyword}$attrPart $safeName {")
        emitCompositeFields(spec.fields)
        rawLine("};")
        spec.packAlignment?.let { unindentedRawLine("#pragma pack(pop)") }
        return this
    }
    spec.packAlignment?.let { unindentedRawLine("#pragma pack(push, $it)") }
    rawLine("typedef ${kind.keyword}$attrPart $safeName {")
    emitCompositeFields(spec.fields)
    rawLine("} $safeTypedef;")
    spec.packAlignment?.let { unindentedRawLine("#pragma pack(pop)") }
    return this
}

internal fun CEmitter.emitSignature(
    exportMacro: String,
    callingConvention: String,
    isStatic: Boolean,
    isInline: Boolean,
    returnType: CType,
    name: String,
    params: List<CParam>,
    multilineParams: Boolean,
) {
    val safeName = CSyntax.escapeIdent(name)
    if (exportMacro.isNotEmpty()) emitRaw("$exportMacro ")
    if (isStatic) emitRaw("static ")
    if (isInline) emitRaw("inline ")
    recordTypeDependency(returnType)
    for (p in params) {
        recordTypeDependency(p.type)
    }
    emitRaw(
        CTypeFormatter.formatFunctionDeclarator(
            returnType = returnType,
            name = safeName,
            params = params,
            style = pointerStyle,
            callingConvention = callingConvention,
            multilineParams = multilineParams,
            indentUnit = emitterIndentUnit,
        ),
    )
}

internal fun CEmitter.emitDeclarator(
    type: CType,
    name: String,
) {
    recordTypeDependency(type)
    emitRaw(CTypeFormatter.formatDeclarator(type, name, pointerStyle))
}

internal fun containsStructRef(
    type: CType,
    targetName: String,
): Boolean =
    when (type) {
        is CType.StructRef -> {
            type.name == targetName
        }

        is CType.Const -> {
            containsStructRef(type.target, targetName)
        }

        is CType.Pointer -> {
            containsStructRef(type.target, targetName)
        }

        is CType.Array -> {
            containsStructRef(type.element, targetName)
        }

        is CType.FunctionPointer -> {
            containsStructRef(type.returnType, targetName) ||
                type.params.any { containsStructRef(it.type, targetName) }
        }

        is CType.Primitive, is CType.Symbol, is CType.Raw -> {
            false
        }
    }
