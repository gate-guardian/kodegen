package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.jvm.JvmType

internal fun KtEmitter.emitSpecPreamble(spec: KtDeclSpec) {
    if (spec.docLines.isNotEmpty()) {
        doc(spec.docLines)
    }
    for (ann in spec.annotations) {
        annotation(ann)
    }
}

internal fun KtEmitter.emitDataClass(
    name: String,
    spec: KtClassSpec.() -> Unit,
): KtEmitter {
    val built = KtClassSpec().apply(spec)
    require(built.primaryParams.isNotEmpty()) {
        "Kotlin data class '$name' requires at least one primary constructor parameter"
    }
    emitSpecPreamble(built)
    val normProps =
        built.primaryParams.map {
            if (it.propKind == null) it.copy(propKind = KtPropKind.VAL) else it
        }
    val mods =
        if (KtModifier.DATA in built.modifiers) {
            built.modifiers
        } else {
            built.modifiers + KtModifier.DATA
        }
    return emitClassDecl(name, mods, normProps, built.superTypes, built.typeParams, built.bodyBlock)
}

internal fun KtEmitter.emitClassDecl(
    name: String,
    modifiers: List<KtModifier>,
    primaryParams: List<KtParam>,
    superTypes: List<KtSuperType>,
    typeParams: List<KtTypeParam>,
    body: (KtEmitter.() -> Unit)?,
): KtEmitter {
    registerDeclaredType(name)
    emitModifiers(modifiers)
    emitRaw("class ${KtSyntax.escapeIdent(name)}")
    emitTypeParams(typeParams)
    if (primaryParams.isNotEmpty()) {
        emitPrimaryParams(primaryParams)
    }
    emitSuperTypes(superTypes)
    emitWhereClause(typeParams)
    return emitOptionalTypeBody(body)
}

internal fun KtEmitter.emitInterfaceDecl(
    name: String,
    modifiers: List<KtModifier>,
    typeParams: List<KtTypeParam>,
    superTypes: List<JvmType>,
    body: (KtEmitter.() -> Unit)?,
): KtEmitter {
    registerDeclaredType(name)
    emitModifiers(modifiers)
    emitRaw("interface ${KtSyntax.escapeIdent(name)}")
    emitTypeParams(typeParams)
    emitSuperTypes(superTypes.map { KtSuperType(it) })
    emitWhereClause(typeParams)
    return emitOptionalTypeBody(body)
}

internal fun KtEmitter.emitObjectDecl(
    name: String,
    modifiers: List<KtModifier>,
    superTypes: List<KtSuperType>,
    body: (KtEmitter.() -> Unit)?,
): KtEmitter {
    registerDeclaredType(name)
    emitModifiers(modifiers)
    emitRaw("object ${KtSyntax.escapeIdent(name)}")
    emitSuperTypes(superTypes)
    return emitOptionalTypeBody(body)
}

internal fun KtEmitter.propertyRaw(
    kind: KtPropKind,
    name: String,
    type: JvmType?,
    init: String?,
    modifiers: List<KtModifier>,
): KtEmitter {
    emitModifiers(modifiers)
    emitRaw("${kind.keyword} ${KtSyntax.escapeIdent(name)}")
    if (type != null) {
        emitRaw(": ")
        emitSymbol(type)
    }
    if (init != null) {
        emitRaw(" = ")
        emitRaw(init)
    }
    return line()
}

internal fun KtEmitter.propertySpec(
    kind: KtPropKind,
    name: String,
    spec: KtPropSpec.() -> Unit,
): KtEmitter {
    val built = KtPropSpec().apply(spec)
    emitSpecPreamble(built)
    emitModifiers(built.modifiers)
    emitRaw("${kind.keyword} ${KtSyntax.escapeIdent(name)}")
    built.propType?.let {
        emitRaw(": ")
        emitSymbol(it)
    }
    built.initTemplate?.let { tmpl ->
        emitRaw(" = ")
        emit(tmpl, *built.initArgs)
    }
    return line()
}

internal fun KtEmitter.registerDeclaredType(name: String) {
    if (typeDepth == 0) {
        resolver.registerLocalType(name)
    } else {
        resolver.registerNestedLocalType(name)
    }
}

private fun KtEmitter.emitOptionalTypeBody(body: (KtEmitter.() -> Unit)?): KtEmitter =
    if (body == null) {
        line()
    } else {
        emitRaw(" ")
        typeDepth++
        try {
            emitBlockBody(body)
        } finally {
            typeDepth--
        }
    }
