@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.core.BraceEmitter
import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal
import dev.gateguardian.kodegen.core.SymbolRef
import dev.gateguardian.kodegen.jvm.JvmAnnotation
import dev.gateguardian.kodegen.jvm.JvmImportResolver
import dev.gateguardian.kodegen.jvm.JvmType

/**
 * Structured Java source emitter with two-pass sorted/deduplicated imports,
 * nested type handling, and deterministic collision qualification.
 */
public class JavaEmitter(
    public val packageName: String,
    indentUnit: String = "    ",
) : BraceEmitter<JavaEmitter>(indentUnit) {
    internal val resolver =
        JvmImportResolver(
            currentPackage = packageName,
            dialect = JavaDialect,
        )
    internal var fileHeaderText: String? = null
    internal var typeDepth: Int = 0
    internal val publicTopLevelTypes: MutableList<String> = mutableListOf()

    override fun coerceSymbol(arg: Any): SymbolRef = JavaTypes.coerce(arg)

    override fun quoteStringLiteral(value: String): String = JavaSyntax.quoteString(value)

    public fun fileHeader(comment: String): JavaEmitter {
        this.fileHeaderText = comment
        return self()
    }

    public fun annotation(
        type: JvmType,
        vararg args: String,
    ): JavaEmitter {
        emitAnnotation(JvmAnnotation(type, args.toList()))
        return line()
    }

    public fun annotation(
        fqcn: String,
        vararg args: String,
    ): JavaEmitter = annotation(JavaTypes.parse(fqcn), *args)

    public fun annotation(ann: JvmAnnotation): JavaEmitter {
        emitAnnotation(ann)
        return line()
    }

    public inline fun <reified A : Annotation> annotate(vararg args: String): JavaEmitter =
        annotation(javaType<A>(), *args)

    public fun doc(vararg lines: String): JavaEmitter = doc(lines.asList())

    public fun doc(lines: List<String>): JavaEmitter = emitDocComment(lines)

    public fun staticBlock(body: JavaEmitter.() -> Unit): JavaEmitter {
        emitRaw("static ")
        return bodyBlock(body)
    }

    public fun tryBlock(
        resourcesTemplate: String = "",
        vararg args: Any,
        body: JavaEmitter.() -> Unit,
    ): BlockChain =
        if (resourcesTemplate.isEmpty()) {
            block("try", body = body)
        } else {
            block("try ($resourcesTemplate)", *args, body = body)
        }

    public fun classDecl(
        name: String,
        spec: JavaClassSpec.() -> Unit = {},
    ): JavaEmitter {
        val built = JavaClassSpec().apply(spec)
        emitSpecPreamble(built)
        val mods = built.resolveModifiers(JavaVisibility.PUBLIC)
        return emitClassDecl(
            name = name,
            modifiers = mods,
            typeParams = built.typeParams,
            extends = built.superClass,
            implements = built.interfaces,
            body = built.bodyBlock,
        )
    }

    public fun interfaceDecl(
        name: String,
        spec: JavaInterfaceSpec.() -> Unit = {},
    ): JavaEmitter {
        val built = JavaInterfaceSpec().apply(spec)
        val mods = built.resolveModifiers(JavaVisibility.PUBLIC)
        validateInterfaceModifiers(name, mods)
        emitSpecPreamble(built)
        return emitInterfaceDecl(
            name = name,
            modifiers = mods,
            typeParams = built.typeParams,
            extends = built.superInterfaces,
            body = built.bodyBlock,
        )
    }

    public fun enum(
        name: String,
        spec: JavaEnumSpec.() -> Unit = {},
    ): JavaEmitter {
        val built = JavaEnumSpec().apply(spec)
        val mods = built.resolveModifiers(JavaVisibility.PUBLIC)
        validateEnumModifiers(name, mods)
        emitSpecPreamble(built)
        val safeName = JavaSyntax.escapeTypeIdent(name)
        registerDeclaredType(safeName, mods)
        emitTypeHeader(mods, "enum", safeName, emptyList(), null, built.interfaces)
        return enterTypeBody(built.bodyBlock)
    }

    public fun record(
        name: String,
        spec: JavaRecordSpec.() -> Unit,
    ): JavaEmitter = emitRecordDecl(name, spec)

    /**
     * Emits a field declaration. [init] is appended as raw expression text without `%` template parsing;
     * use the [JavaFieldSpec] overload with `init(template, vararg args)` for template formatting.
     */
    public fun field(
        type: JvmType,
        name: String,
        modifiers: List<JavaModifier> = listOf(JavaModifier.PRIVATE),
        init: String? = null,
    ): JavaEmitter {
        emitModifiers(modifiers)
        emitSymbol(type)
        emitRaw(" ${JavaSyntax.escapeIdent(name)}")
        if (init != null) {
            emitRaw(" = ")
            emitRaw(init)
        }
        return stmt("")
    }

    public fun field(
        type: String,
        name: String,
        modifiers: List<JavaModifier> = listOf(JavaModifier.PRIVATE),
        init: String? = null,
    ): JavaEmitter = field(JavaTypes.parse(type), name, modifiers, init)

    public fun field(
        name: String,
        spec: JavaFieldSpec.() -> Unit,
    ): JavaEmitter {
        val built = JavaFieldSpec().apply(spec)
        val resolvedType =
            built.fieldType
                ?: throw IllegalArgumentException("Java field '$name' requires type(...)")
        emitSpecPreamble(built)
        val mods = built.resolveModifiers(JavaVisibility.PRIVATE)
        emitModifiers(mods)
        emitSymbol(resolvedType)
        emitRaw(" ${JavaSyntax.escapeIdent(name)}")
        built.initSnippet?.let { snippet ->
            emitRaw(" = ")
            emit(snippet)
        }
        return stmt("")
    }

    public fun constructor(
        name: String,
        spec: JavaConstructorSpec.() -> Unit = {},
    ): JavaEmitter {
        val built = JavaConstructorSpec().apply(spec)
        val mods = built.resolveModifiers(JavaVisibility.PUBLIC)
        validateConstructorModifiers(name, mods)
        emitSpecPreamble(built)
        return emitConstructor(
            name = name,
            modifiers = mods,
            typeParams = built.typeParams,
            params = built.params,
            throws = built.throwsTypes,
            body = built.bodyBlock,
        )
    }

    public fun method(
        name: String,
        returnType: JvmType,
        modifiers: List<JavaModifier> = listOf(JavaModifier.PUBLIC),
        body: JavaEmitter.() -> Unit,
    ): JavaEmitter = emitMethod(name, returnType, modifiers, emptyList(), emptyList(), emptyList(), body)

    public fun method(
        name: String,
        returnType: String,
        modifiers: List<JavaModifier> = listOf(JavaModifier.PUBLIC),
        body: JavaEmitter.() -> Unit,
    ): JavaEmitter = method(name, JavaTypes.parse(returnType), modifiers, body)

    public fun method(
        name: String,
        spec: JavaMethodSpec.() -> Unit,
    ): JavaEmitter {
        val built = JavaMethodSpec().apply(spec)
        emitSpecPreamble(built)
        val methodBody = built.bodyBlock
        return when {
            methodBody != null -> {
                val mods = built.resolveModifiers(JavaVisibility.PUBLIC)
                emitMethod(
                    name = name,
                    returnType = built.returnType,
                    modifiers = mods,
                    typeParams = built.typeParams,
                    params = built.params,
                    throws = built.throwsTypes,
                    body = methodBody,
                )
            }

            built.hasEmptyBody -> {
                val mods = built.resolveModifiers(JavaVisibility.PUBLIC)
                emitMethodSignature(
                    name = name,
                    returnType = built.returnType,
                    modifiers = mods,
                    typeParams = built.typeParams,
                    params = built.params,
                    throws = built.throwsTypes,
                )
                emitRaw(" ")
                emptyBodyBlock()
            }

            else -> {
                val mods = built.resolveModifiers(JavaVisibility.PACKAGE_PRIVATE)
                emitMethodDecl(
                    name = name,
                    returnType = built.returnType,
                    modifiers = mods,
                    typeParams = built.typeParams,
                    params = built.params,
                    throws = built.throwsTypes,
                )
            }
        }
    }

    internal fun emitBlockBody(body: JavaEmitter.() -> Unit): JavaEmitter = bodyBlock(body)

    internal fun emitEmptyBody(): JavaEmitter = emptyBodyBlock()

    public fun render(): String {
        val preamble =
            buildString {
                fileHeaderText?.takeIf { it.isNotEmpty() }?.let { append(KodegenInternal.formatLineCommentHeader(it)) }
                if (packageName.isNotEmpty()) {
                    append("package ").append(packageName).append(";\n\n")
                }
            }
        return render(resolver = resolver, preamble = preamble)
    }
}
