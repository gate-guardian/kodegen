package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.jvm.JvmType

internal fun validateInterfaceModifiers(
    name: String,
    modifiers: List<JavaModifier>,
) {
    require(JavaModifier.FINAL !in modifiers) {
        "Java interface '$name' cannot have modifier 'final'"
    }
}

internal fun validateEnumModifiers(
    name: String,
    modifiers: List<JavaModifier>,
) {
    val forbidden = modifiers.filter { it == JavaModifier.FINAL || it == JavaModifier.ABSTRACT }
    require(forbidden.isEmpty()) {
        "Java enum '$name' cannot have modifiers: ${forbidden.joinToString { it.keyword }}"
    }
}

internal fun validateConstructorModifiers(
    name: String,
    modifiers: List<JavaModifier>,
) {
    val forbidden =
        modifiers.filter {
            it == JavaModifier.STATIC || it == JavaModifier.FINAL || it == JavaModifier.ABSTRACT
        }
    require(forbidden.isEmpty()) {
        "Java constructor '$name' cannot have modifiers: ${forbidden.joinToString { it.keyword }}"
    }
}

internal fun JavaEmitter.emitSpecPreamble(spec: JavaDeclSpec) {
    if (spec.docLines.isNotEmpty()) {
        doc(spec.docLines)
    }
    for (ann in spec.annotations) {
        annotation(ann)
    }
}

internal fun JavaEmitter.emitClassDecl(
    name: String,
    modifiers: List<JavaModifier>,
    typeParams: List<JavaTypeParam>,
    extends: JvmType?,
    implements: List<JvmType>,
    body: (JavaEmitter.() -> Unit)?,
): JavaEmitter {
    val safeName = JavaSyntax.escapeTypeIdent(name)
    registerDeclaredType(safeName, modifiers)
    emitTypeHeader(modifiers, "class", safeName, typeParams, extends, implements)
    return enterTypeBody(body)
}

internal fun JavaEmitter.emitInterfaceDecl(
    name: String,
    modifiers: List<JavaModifier>,
    typeParams: List<JavaTypeParam>,
    extends: List<JvmType>,
    body: (JavaEmitter.() -> Unit)?,
): JavaEmitter {
    val safeName = JavaSyntax.escapeTypeIdent(name)
    registerDeclaredType(safeName, modifiers)
    emitModifiers(modifiers)
    emitRaw("interface $safeName")
    emitTypeParams(typeParams)
    if (extends.isNotEmpty()) {
        emitRaw(" extends ")
        emitTypeList(extends)
    }
    emitRaw(" ")
    return enterTypeBody(body)
}

internal fun JavaEmitter.emitRecordDecl(
    name: String,
    spec: JavaRecordSpec.() -> Unit,
): JavaEmitter {
    val built = JavaRecordSpec().apply(spec)
    emitSpecPreamble(built)
    val safeName = JavaSyntax.escapeTypeIdent(name)
    val mods = built.resolveModifiers(JavaVisibility.PUBLIC)
    registerDeclaredType(safeName, mods)
    emitModifiers(mods)
    emitRaw("record $safeName")
    emitTypeParams(built.typeParams)
    emitRaw("(")
    emitParamList(built.components)
    emitRaw(")")
    if (built.interfaces.isNotEmpty()) {
        emitRaw(" implements ")
        emitTypeList(built.interfaces)
    }
    emitRaw(" ")
    return enterTypeBody(built.bodyBlock)
}

internal fun JavaEmitter.emitConstructor(
    name: String,
    modifiers: List<JavaModifier>,
    typeParams: List<JavaTypeParam>,
    params: List<JavaParam>,
    throws: List<JvmType>,
    body: (JavaEmitter.() -> Unit)?,
): JavaEmitter {
    emitModifiers(modifiers)
    if (typeParams.isNotEmpty()) {
        emitTypeParams(typeParams)
        emitRaw(" ")
    }
    emitRaw("${JavaSyntax.escapeTypeIdent(name)}(")
    emitParamList(params)
    emitRaw(")")
    emitThrowsClause(throws)
    emitRaw(" ")
    return if (body == null) emitEmptyBody() else emitBlockBody(body)
}

internal fun JavaEmitter.emitMethodSignature(
    name: String,
    returnType: JvmType,
    modifiers: List<JavaModifier>,
    typeParams: List<JavaTypeParam>,
    params: List<JavaParam>,
    throws: List<JvmType>,
) {
    emitModifiers(modifiers)
    if (typeParams.isNotEmpty()) {
        emitTypeParams(typeParams)
        emitRaw(" ")
    }
    emitSymbol(returnType)
    emitRaw(" ${JavaSyntax.escapeIdent(name)}(")
    emitParamList(params)
    emitRaw(")")
    emitThrowsClause(throws)
}

internal fun JavaEmitter.emitMethod(
    name: String,
    returnType: JvmType,
    modifiers: List<JavaModifier>,
    typeParams: List<JavaTypeParam>,
    params: List<JavaParam>,
    throws: List<JvmType>,
    body: JavaEmitter.() -> Unit,
): JavaEmitter {
    emitMethodSignature(name, returnType, modifiers, typeParams, params, throws)
    emitRaw(" ")
    return emitBlockBody(body)
}

internal fun JavaEmitter.emitMethodDecl(
    name: String,
    returnType: JvmType,
    modifiers: List<JavaModifier>,
    typeParams: List<JavaTypeParam>,
    params: List<JavaParam>,
    throws: List<JvmType>,
): JavaEmitter {
    emitMethodSignature(name, returnType, modifiers, typeParams, params, throws)
    return rawLine(";")
}

internal fun JavaEmitter.registerDeclaredType(
    name: String,
    modifiers: List<JavaModifier>,
) {
    if (typeDepth == 0) {
        resolver.registerLocalType(name)
        if (JavaModifier.PUBLIC in modifiers) {
            publicTopLevelTypes += name
        }
    } else {
        resolver.registerNestedLocalType(name)
    }
}

internal fun JavaEmitter.enterTypeBody(body: (JavaEmitter.() -> Unit)?): JavaEmitter {
    if (body == null) return emitEmptyBody()
    typeDepth++
    return try {
        emitBlockBody(body)
    } finally {
        typeDepth--
    }
}
