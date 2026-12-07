package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.core.BraceEmitter
import dev.gateguardian.kodegen.core.SourceFile
import dev.gateguardian.kodegen.jvm.JvmAnnotation
import dev.gateguardian.kodegen.jvm.JvmType

internal fun KtEmitter.emitModifiers(modifiers: List<KtModifier>) {
    if (modifiers.isNotEmpty()) {
        emitRaw(modifiers.joinToString(" ") { it.keyword })
        emitRaw(" ")
    }
}

internal fun KtEmitter.emitAnnotation(ann: JvmAnnotation) {
    emitRaw("@")
    emitSymbol(ann.type)
    if (ann.args.isNotEmpty()) {
        emitRaw("(${ann.args.joinToString(", ")})")
    }
}

internal fun KtEmitter.emitFunSignature(
    name: String,
    params: List<KtParam>,
    returnType: JvmType?,
    modifiers: List<KtModifier>,
    typeParams: List<KtTypeParam>,
) {
    emitModifiers(modifiers)
    emitRaw("fun ")
    if (typeParams.isNotEmpty()) {
        emitTypeParams(typeParams)
        emitRaw(" ")
    }
    emitRaw("${KtSyntax.escapeIdent(name)}(")
    params.forEachIndexed { idx, p ->
        if (idx > 0) emitRaw(", ")
        emitParam(p)
    }
    emitRaw(")")
    if (returnType != null) {
        emitRaw(": ")
        emitSymbol(returnType)
    }
    emitWhereClause(typeParams)
}

internal fun KtEmitter.emitTypeParams(typeParams: List<KtTypeParam>) {
    if (typeParams.isEmpty()) return
    emitRaw("<")
    typeParams.forEachIndexed { idx, tp ->
        if (idx > 0) emitRaw(", ")
        if (tp.isReified) emitRaw("reified ")
        when (tp.variance) {
            KtVariance.INVARIANT -> Unit
            KtVariance.OUT -> emitRaw("out ")
            KtVariance.IN -> emitRaw("in ")
        }
        emitRaw(KtSyntax.escapeIdent(tp.name))
        if (tp.bounds.size == 1) {
            emitRaw(" : ")
            emitSymbol(tp.bounds.first())
        }
    }
    emitRaw(">")
}

internal fun KtEmitter.emitWhereClause(typeParams: List<KtTypeParam>) {
    val multiBounds = typeParams.filter { it.bounds.size > 1 }
    if (multiBounds.isEmpty()) return
    emitRaw(" where ")
    var first = true
    for (tp in multiBounds) {
        for (bound in tp.bounds) {
            if (!first) emitRaw(", ")
            first = false
            emitRaw("${KtSyntax.escapeIdent(tp.name)} : ")
            emitSymbol(bound)
        }
    }
}

internal fun KtEmitter.emitSuperTypes(superTypes: List<KtSuperType>) {
    if (superTypes.isEmpty()) return
    emitRaw(" : ")
    superTypes.forEachIndexed { idx, entry ->
        if (idx > 0) emitRaw(", ")
        emitSymbol(entry.type)
        if (entry.constructorArgs != null) {
            emitRaw("(")
            if (entry.constructorArgs.isNotEmpty()) {
                emit(entry.constructorArgs)
            }
            emitRaw(")")
        } else if (entry.delegate != null) {
            emitRaw(" by ")
            emit(entry.delegate)
        }
    }
}

internal fun KtEmitter.emitPrimaryParams(params: List<KtParam>) {
    if (params.size <= 2) {
        emitRaw("(")
        params.forEachIndexed { idx, p ->
            if (idx > 0) emitRaw(", ")
            emitParam(p)
        }
        emitRaw(")")
    } else {
        line("(")
        indented {
            params.forEach { p ->
                emitParam(p)
                rawLine(",")
            }
        }
        emitRaw(")")
    }
}

internal fun KtEmitter.emitParam(p: KtParam) {
    emitModifiers(p.modifiers)
    if (p.isVararg) emitRaw("vararg ")
    p.propKind?.let { emitRaw("${it.keyword} ") }
    emitRaw("${KtSyntax.escapeIdent(p.name)}: ")
    emitSymbol(p.type)
    p.defaultValue?.let {
        emitRaw(" = ")
        emitRaw(it)
    }
}

public fun BraceEmitter<KtEmitter>.BlockChain.catch(
    exceptionType: JvmType,
    varName: String = "e",
    body: (KtEmitter.() -> Unit)? = null,
): BraceEmitter<KtEmitter>.BlockChain {
    val safeVar = KtSyntax.escapeIdent(varName)
    return if (body == null) {
        chainEmpty("catch (%L: %T)", safeVar, exceptionType)
    } else {
        chain("catch (%L: %T)", safeVar, exceptionType, body = body)
    }
}

public fun BraceEmitter<KtEmitter>.BlockChain.catch(
    exceptionType: String,
    varName: String = "e",
    body: (KtEmitter.() -> Unit)? = null,
): BraceEmitter<KtEmitter>.BlockChain = catch(KtTypes.parse(exceptionType), varName, body)

public inline fun <reified E : Throwable> BraceEmitter<KtEmitter>.BlockChain.catch(
    varName: String = "e",
    noinline body: (KtEmitter.() -> Unit)? = null,
): BraceEmitter<KtEmitter>.BlockChain = catch(ktType<E>(), varName, body)

public fun BraceEmitter<KtEmitter>.BlockChain.finallyBlock(
    body: KtEmitter.() -> Unit,
): BraceEmitter<KtEmitter>.BlockChain = chain("finally", body = body)

public fun ktFile(
    packageName: String,
    fileName: String,
    body: KtEmitter.() -> Unit,
): SourceFile {
    val emitter = KtEmitter(packageName)
    emitter.body()
    val dir = packageName.replace('.', '/')
    val path = if (dir.isEmpty()) "$fileName.kt" else "$dir/$fileName.kt"
    return SourceFile(path, emitter.render())
}
