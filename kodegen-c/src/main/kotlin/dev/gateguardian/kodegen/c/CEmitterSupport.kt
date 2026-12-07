package dev.gateguardian.kodegen.c

internal fun CEmitter.emitStructFields(fields: List<CParam>) {
    indented {
        for (field in fields) {
            emitDeclarator(field.type, CSyntax.escapeIdent(field.name))
            rawLine(";")
        }
    }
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
