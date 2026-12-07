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

private val DATA_CLASS_FORBIDDEN_MODIFIERS: Set<KtModifier> =
    setOf(
        KtModifier.OPEN,
        KtModifier.ABSTRACT,
        KtModifier.SEALED,
        KtModifier.INNER,
        KtModifier.ENUM,
        KtModifier.ANNOTATION,
        KtModifier.VALUE,
    )

internal fun validateClassModifiers(
    name: String,
    modifiers: List<KtModifier>,
    primaryParams: List<KtParam>,
) {
    if (KtModifier.DATA in modifiers) {
        val forbidden = modifiers.filter { it in DATA_CLASS_FORBIDDEN_MODIFIERS }
        require(forbidden.isEmpty()) {
            "Kotlin data class '$name' cannot have modifiers: ${forbidden.joinToString { it.keyword }}"
        }
        require(primaryParams.isNotEmpty()) {
            "Kotlin data class '$name' requires at least one primary constructor parameter (valParam/varParam)"
        }
        require(primaryParams.all { it.propKind != null }) {
            "Kotlin data class '$name' primary constructor parameters must all be valParam/varParam"
        }
        require(primaryParams.none { it.isVararg }) {
            "Kotlin data class '$name' primary constructor parameters cannot be vararg"
        }
    }
}

internal fun KtEmitter.emitDataClass(
    name: String,
    spec: KtDataClassSpec.() -> Unit,
): KtEmitter {
    val built = KtDataClassSpec().apply(spec)
    val mods = built.resolveModifiers(required = KtModifier.DATA)
    validateClassModifiers(name, mods, built.primaryParams)
    emitSpecPreamble(built)
    return emitClassDecl(name, mods, built.primaryParams, built.superTypes, built.typeParams, built.bodyBlock)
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

private fun validatePropertyModifiers(
    kind: KtPropKind,
    name: String,
    modifiers: List<KtModifier>,
    hasInitializer: Boolean,
) {
    if (KtModifier.CONST in modifiers) {
        require(kind == KtPropKind.VAL) { "Kotlin 'const' property '$name' must be declared with valProp" }
        require(hasInitializer) { "Kotlin 'const val $name' requires an initializer" }
    }
    if (KtModifier.LATEINIT in modifiers) {
        require(kind == KtPropKind.VAR) { "Kotlin 'lateinit' property '$name' must be declared with varProp" }
        require(!hasInitializer) { "Kotlin 'lateinit var $name' cannot have an initializer" }
    }
}

internal fun KtEmitter.propertyRaw(
    kind: KtPropKind,
    name: String,
    type: JvmType?,
    init: String?,
    modifiers: List<KtModifier>,
): KtEmitter {
    validatePropertyModifiers(kind, name, modifiers, hasInitializer = init != null)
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
    spec: KtPropSpec,
): KtEmitter {
    val mods = spec.resolveModifiers()
    validatePropertyModifiers(kind, name, mods, hasInitializer = spec.initSnippet != null)
    emitSpecPreamble(spec)
    emitModifiers(mods)
    emitRaw("${kind.keyword} ${KtSyntax.escapeIdent(name)}")
    spec.propType?.let {
        emitRaw(": ")
        emitSymbol(it)
    }
    spec.initSnippet?.let { snippet ->
        emitRaw(" = ")
        emit(snippet)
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
