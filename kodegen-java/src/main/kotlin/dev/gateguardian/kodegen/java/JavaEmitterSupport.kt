package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.core.BraceEmitter
import dev.gateguardian.kodegen.core.SourceFile
import dev.gateguardian.kodegen.jvm.JvmAnnotation
import dev.gateguardian.kodegen.jvm.JvmType

internal fun JavaEmitter.emitModifiers(modifiers: List<JavaModifier>) {
    if (modifiers.isNotEmpty()) {
        emitRaw(modifiers.joinToString(" ") { it.keyword })
        emitRaw(" ")
    }
}

internal fun JavaEmitter.emitAnnotation(ann: JvmAnnotation) {
    emitRaw("@")
    emitSymbol(ann.type)
    if (ann.args.isNotEmpty()) {
        emitRaw("(${ann.args.joinToString(", ")})")
    }
}

internal fun JavaEmitter.emitTypeHeader(
    modifiers: List<JavaModifier>,
    kind: String,
    name: String,
    typeParams: List<JavaTypeParam>,
    extends: JvmType?,
    implements: List<JvmType>,
) {
    emitModifiers(modifiers)
    emitRaw("$kind $name")
    emitTypeParams(typeParams)
    if (extends != null) {
        emitRaw(" extends ")
        emitSymbol(extends)
    }
    if (implements.isNotEmpty()) {
        emitRaw(" implements ")
        emitTypeList(implements)
    }
    emitRaw(" ")
}

internal fun JavaEmitter.emitTypeParams(typeParams: List<JavaTypeParam>) {
    if (typeParams.isEmpty()) return
    emitRaw("<")
    typeParams.forEachIndexed { idx, tp ->
        if (idx > 0) emitRaw(", ")
        emitRaw(JavaSyntax.escapeTypeIdent(tp.name))
        if (tp.bounds.isNotEmpty()) {
            emitRaw(" extends ")
            tp.bounds.forEachIndexed { bIdx, bound ->
                if (bIdx > 0) emitRaw(" & ")
                emitSymbol(bound)
            }
        }
    }
    emitRaw(">")
}

internal fun JavaEmitter.emitTypeList(types: List<JvmType>) {
    types.forEachIndexed { idx, t ->
        if (idx > 0) emitRaw(", ")
        emitSymbol(t)
    }
}

internal fun JavaEmitter.emitParamList(params: List<JavaParam>) {
    params.forEachIndexed { idx, p ->
        require(!p.isVarargs || idx == params.lastIndex) {
            "Varargs parameter '${p.name}' must be the last parameter"
        }
        if (idx > 0) emitRaw(", ")
        for (ann in p.annotations) {
            emitAnnotation(ann)
            emitRaw(" ")
        }
        emitSymbol(p.type)
        if (p.isVarargs) emitRaw("...")
        emitRaw(" ${JavaSyntax.escapeIdent(p.name)}")
    }
}

internal fun JavaEmitter.emitThrowsClause(throws: List<JvmType>) {
    if (throws.isNotEmpty()) {
        emitRaw(" throws ")
        emitTypeList(throws)
    }
}

public fun BraceEmitter<JavaEmitter>.BlockChain.catch(
    exceptionType: JvmType,
    varName: String = "e",
    body: JavaEmitter.() -> Unit,
): BraceEmitter<JavaEmitter>.BlockChain =
    chain("catch (%T %L)", exceptionType, JavaSyntax.escapeIdent(varName), body = body)

public fun BraceEmitter<JavaEmitter>.BlockChain.catch(
    exceptionType: String,
    varName: String = "e",
    body: JavaEmitter.() -> Unit,
): BraceEmitter<JavaEmitter>.BlockChain = catch(JavaTypes.parse(exceptionType), varName, body)

public inline fun <reified E : Throwable> BraceEmitter<JavaEmitter>.BlockChain.catch(
    varName: String = "e",
    noinline body: JavaEmitter.() -> Unit,
): BraceEmitter<JavaEmitter>.BlockChain = catch(javaType<E>(), varName, body)

public fun BraceEmitter<JavaEmitter>.BlockChain.finallyBlock(
    body: JavaEmitter.() -> Unit,
): BraceEmitter<JavaEmitter>.BlockChain = chain("finally", body = body)

/**
 * Emits a Java [SourceFile] under [packageName] for the simple file stem [className] (without `.java`).
 *
 * Any `public` top-level declaration emitted via `classDecl`/`interfaceDecl`/`enum`/`record` must match
 * the escaped [className]; package-private top-level types, `package-info`, and raw `code(...)` blocks
 * are permitted without restriction.
 */
public fun javaFile(
    packageName: String,
    className: String,
    body: JavaEmitter.() -> Unit,
): SourceFile {
    require(className.isNotBlank()) { "Java className must not be blank" }
    require(!className.endsWith(".java")) { "Java className must not include '.java' suffix: '$className'" }
    require('/' !in className && '\\' !in className) {
        "Java className must not contain path separators: '$className'"
    }
    val emitter = JavaEmitter(packageName)
    emitter.body()
    val safeClassName = JavaSyntax.escapeTypeIdent(className)
    require(emitter.publicTopLevelTypes.size <= 1) {
        "Java file '$safeClassName.java' declares multiple public top-level types: ${emitter.publicTopLevelTypes}"
    }
    val publicTop = emitter.publicTopLevelTypes.singleOrNull()
    require(publicTop == null || publicTop == safeClassName) {
        "Java file '$safeClassName.java' cannot declare public top-level type '$publicTop'"
    }
    val dir = packageName.replace('.', '/')
    val path = if (dir.isEmpty()) "$safeClassName.java" else "$dir/$safeClassName.java"
    return SourceFile(path, emitter.render())
}
