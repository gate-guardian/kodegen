@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.core.BraceEmitter
import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal
import dev.gateguardian.kodegen.core.SymbolRef
import dev.gateguardian.kodegen.jvm.JvmAnnotation
import dev.gateguardian.kodegen.jvm.JvmImportResolver
import dev.gateguardian.kodegen.jvm.JvmType

/**
 * Structured Kotlin source emitter with two-pass sorted imports, implicit Kotlin stdlib awareness,
 * backtick keyword escaping, and idiomatic declaration helpers.
 */
public class KtEmitter(
    public val packageName: String,
    indentUnit: String = "    ",
) : BraceEmitter<KtEmitter>(indentUnit) {
    override val statementTerminator: String = ""

    internal val resolver =
        JvmImportResolver(
            currentPackage = packageName,
            dialect = KtDialect,
        )
    internal var fileHeaderText: String? = null
    internal var typeDepth: Int = 0

    override fun coerceSymbol(arg: Any): SymbolRef = KtTypes.coerce(arg)

    override fun quoteStringLiteral(value: String): String = KtSyntax.quoteString(value)

    public fun fileHeader(comment: String): KtEmitter {
        this.fileHeaderText = comment
        return self()
    }

    public fun annotation(
        type: JvmType,
        vararg args: String,
    ): KtEmitter {
        emitAnnotation(JvmAnnotation(type, args.toList()))
        return line()
    }

    public fun annotation(
        fqcn: String,
        vararg args: String,
    ): KtEmitter = annotation(KtTypes.parse(fqcn), *args)

    public fun annotation(ann: JvmAnnotation): KtEmitter {
        emitAnnotation(ann)
        return line()
    }

    public inline fun <reified A : Annotation> annotate(vararg args: String): KtEmitter = annotation(ktType<A>(), *args)

    public fun doc(vararg lines: String): KtEmitter = doc(lines.asList())

    public fun doc(lines: List<String>): KtEmitter = emitDocComment(lines)

    public fun tryBlock(body: KtEmitter.() -> Unit): BlockChain = block("try", body = body)

    public fun dataClass(
        name: String,
        spec: KtDataClassSpec.() -> Unit,
    ): KtEmitter = emitDataClass(name, spec)

    public fun classDecl(
        name: String,
        spec: KtClassSpec.() -> Unit = {},
    ): KtEmitter {
        val built = KtClassSpec().apply(spec)
        val mods = built.resolveModifiers()
        validateClassModifiers(name, mods, built.primaryParams)
        emitSpecPreamble(built)
        return emitClassDecl(
            name = name,
            modifiers = mods,
            primaryParams = built.primaryParams,
            superTypes = built.superTypes,
            typeParams = built.typeParams,
            body = built.bodyBlock,
        )
    }

    public fun interfaceDecl(
        name: String,
        spec: KtInterfaceSpec.() -> Unit = {},
    ): KtEmitter {
        val built = KtInterfaceSpec().apply(spec)
        emitSpecPreamble(built)
        return emitInterfaceDecl(
            name = name,
            modifiers = built.resolveModifiers(),
            typeParams = built.typeParams,
            superTypes = built.superInterfaces,
            body = built.bodyBlock,
        )
    }

    public fun objectDecl(
        name: String,
        spec: KtObjectSpec.() -> Unit = {},
    ): KtEmitter {
        val built = KtObjectSpec().apply(spec)
        emitSpecPreamble(built)
        return emitObjectDecl(
            name = name,
            modifiers = built.resolveModifiers(),
            superTypes = built.superTypes,
            body = built.bodyBlock,
        )
    }

    public fun companionObject(
        name: String = "",
        body: KtEmitter.() -> Unit,
    ): KtEmitter {
        if (name.isEmpty()) {
            emitRaw("companion object ")
        } else {
            emitRaw("companion object ${KtSyntax.escapeIdent(name)} ")
        }
        return bodyBlock(body)
    }

    /**
     * Emits a `val` property. [init] is appended as raw expression text without `%` template parsing;
     * use the [KtValPropSpec] overload with `init(template, vararg args)` for template formatting.
     */
    public fun valProp(
        name: String,
        type: JvmType? = null,
        init: String? = null,
        modifiers: List<KtModifier> = emptyList(),
    ): KtEmitter = propertyRaw(KtPropKind.VAL, name, type, init, modifiers)

    public fun valProp(
        name: String,
        type: String,
        init: String? = null,
        modifiers: List<KtModifier> = emptyList(),
    ): KtEmitter = valProp(name, KtTypes.parse(type), init, modifiers)

    public fun valProp(
        name: String,
        spec: KtValPropSpec.() -> Unit,
    ): KtEmitter = propertySpec(KtPropKind.VAL, name, KtValPropSpec().apply(spec))

    /**
     * Emits a `var` property. [init] is appended as raw expression text without `%` template parsing;
     * use the [KtVarPropSpec] overload with `init(template, vararg args)` for template formatting.
     */
    public fun varProp(
        name: String,
        type: JvmType? = null,
        init: String? = null,
        modifiers: List<KtModifier> = emptyList(),
    ): KtEmitter = propertyRaw(KtPropKind.VAR, name, type, init, modifiers)

    public fun varProp(
        name: String,
        type: String,
        init: String? = null,
        modifiers: List<KtModifier> = emptyList(),
    ): KtEmitter = varProp(name, KtTypes.parse(type), init, modifiers)

    public fun varProp(
        name: String,
        spec: KtVarPropSpec.() -> Unit,
    ): KtEmitter = propertySpec(KtPropKind.VAR, name, KtVarPropSpec().apply(spec))

    public fun function(
        name: String,
        returnType: JvmType?,
        modifiers: List<KtModifier> = emptyList(),
        body: KtEmitter.() -> Unit,
    ): KtEmitter {
        emitFunSignature(name, emptyList(), returnType, modifiers, emptyList())
        emitRaw(" ")
        return bodyBlock(body)
    }

    public fun function(
        name: String,
        returnType: String,
        modifiers: List<KtModifier> = emptyList(),
        body: KtEmitter.() -> Unit,
    ): KtEmitter = function(name, KtTypes.parse(returnType), modifiers, body)

    public fun function(
        name: String,
        spec: KtFunSpec.() -> Unit,
    ): KtEmitter {
        val built = KtFunSpec().apply(spec)
        emitSpecPreamble(built)
        emitFunSignature(name, built.params, built.returnType, built.resolveModifiers(), built.typeParams)
        val exprSnippet = built.exprSnippet
        val funBody = built.bodyBlock
        return when {
            exprSnippet != null -> {
                emitRaw(" = ")
                emit(exprSnippet)
                line()
            }

            funBody != null -> {
                emitRaw(" ")
                bodyBlock(funBody)
            }

            built.hasEmptyBody -> {
                emitRaw(" ")
                emptyBodyBlock()
            }

            else -> {
                line()
            }
        }
    }

    internal fun emitBlockBody(body: KtEmitter.() -> Unit): KtEmitter = bodyBlock(body)

    public fun render(): String {
        val preamble =
            buildString {
                fileHeaderText?.takeIf { it.isNotEmpty() }?.let { append(KodegenInternal.formatLineCommentHeader(it)) }
                if (packageName.isNotEmpty()) {
                    append("package ").append(packageName).append("\n\n")
                }
            }
        return render(resolver = resolver, preamble = preamble)
    }
}
