package dev.gateguardian.kodegen.cpp

internal fun CppEmitter.emitCppSymbol(type: CppType): CppEmitter = emitSymbol(ScopedCppSymbol(type, activeNamespace))

internal fun CppEmitter.emitDeclarator(
    type: CppType,
    name: String,
) {
    emitCppSymbol(type)
    if (name.isNotEmpty()) {
        val rendered = CppType.formatType(type, pointerStyle, activeNamespace)
        if (pointerStyle == CppPointerStyle.ATTACH_NAME && (rendered.endsWith("*") || rendered.endsWith("&"))) {
            emitRaw(name)
        } else {
            emitRaw(" $name")
        }
    }
}

internal fun CppEmitter.emitConstructorDecl(
    className: String,
    spec: CppCtorSpec.() -> Unit,
): CppEmitter {
    val built = CppCtorSpec().apply(spec)
    val body = built.bodyBlock
    validateConstructorSpec(className, built, body != null)
    if (built.docLines.isNotEmpty()) doc(built.docLines)
    emitCtorSignature(
        className = className,
        spec = built,
        includeDefaults = true,
        includeInitializers = body != null,
    )
    return when {
        built.isDefaulted -> {
            rawLine(" = default;")
        }

        built.isDeleted -> {
            rawLine(" = delete;")
        }

        body == null -> {
            rawLine(";")
        }

        else -> {
            emitRaw(" ")
            emitBodyBlock(body)
        }
    }
}

private fun validateConstructorSpec(
    className: String,
    built: CppCtorSpec,
    hasBody: Boolean,
) {
    require(!(built.isDefaulted && built.isDeleted)) {
        "Constructor '$className' cannot be both defaulted() and deleted()"
    }
    if (built.isDefaulted || built.isDeleted) {
        val kind = if (built.isDefaulted) "defaulted()" else "deleted()"
        require(!hasBody) { "Constructor '$className' marked $kind cannot have a body" }
        require(built.memberInits.isEmpty()) {
            "Constructor '$className' marked $kind cannot have member initializers"
        }
    } else if (!hasBody) {
        require(built.memberInits.isEmpty()) {
            "Constructor declaration '$className' without body cannot have member initializers"
        }
    }
}

internal fun CppEmitter.emitRecord(
    keyword: String,
    name: String,
    spec: CppClassSpec.() -> Unit,
): CppEmitter {
    val built = CppClassSpec().apply(spec)
    val safeName = CppSyntax.escapeIdent(name)
    resolver.registerLocalClass(safeName, activeNamespace)
    if (built.docLines.isNotEmpty()) doc(built.docLines)
    emitTemplateHeader(built.templateParams)
    emitRaw("$keyword $safeName")
    if (built.isFinal) emitRaw(" final")
    if (built.bases.isNotEmpty()) {
        emitRaw(" : ")
        built.bases.forEachIndexed { idx, (access, baseType) ->
            if (idx > 0) emitRaw(", ")
            emitRaw("${access.keyword} ")
            emitCppSymbol(baseType)
        }
    }
    emitRaw(" ")
    emitRaw("{\n")
    built.bodyBlock?.let { indented(body = it) }
    return rawLine("};")
}
