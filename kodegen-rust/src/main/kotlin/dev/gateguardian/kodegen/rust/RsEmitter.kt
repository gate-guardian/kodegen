@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.rust

import dev.gateguardian.kodegen.core.BraceEmitter
import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal
import dev.gateguardian.kodegen.core.SymbolRef

/**
 * Structured Rust 2021/2024 source emitter with two-pass grouped `use` resolution,
 * `r#` keyword escaping, lifetimes/generics/`where`, enums/traits/impls, and FFI support.
 */
public class RsEmitter(
    internal val resolver: RsUseResolver = RsUseResolver(),
    indentUnit: String = "    ",
    public val edition: RsEdition = RsEdition.EDITION_2024,
) : BraceEmitter<RsEmitter>(indentUnit) {
    override val parenthesizeControlFlow: Boolean = false

    internal var fileHeaderText: String? = null
    internal val innerDocLines: MutableList<String> = mutableListOf()

    override fun coerceSymbol(arg: Any): SymbolRef = RsType.coerce(arg)

    override fun quoteStringLiteral(value: String): String = RsSyntax.quoteString(value)

    public fun fileHeader(comment: String): RsEmitter {
        this.fileHeaderText = comment
        return self()
    }

    public fun requireUse(path: String): RsEmitter {
        resolver.addUse(path)
        return self()
    }

    public fun innerDoc(vararg lines: String): RsEmitter = innerDoc(lines.asList())

    public fun innerDoc(lines: List<String>): RsEmitter {
        innerDocLines += lines
        return self()
    }

    public fun doc(vararg lines: String): RsEmitter = doc(lines.asList())

    public fun doc(lines: List<String>): RsEmitter {
        for (l in KodegenInternal.splitLinesNormalized(lines)) {
            if (l.isEmpty()) rawLine("///") else rawLine("/// $l")
        }
        return self()
    }

    public fun attr(attribute: String): RsEmitter = rawLine("#[$attribute]")

    public fun expr(
        template: String,
        vararg args: Any,
    ): RsEmitter = line(template, *args)

    public fun let(
        name: String,
        valueTemplate: String,
        vararg args: Any,
        type: RsType? = null,
        mutable: Boolean = false,
    ): RsEmitter {
        emitRaw("let ")
        if (mutable) emitRaw("mut ")
        emitRaw(RsSyntax.escapeIdent(name))
        if (type != null) {
            emitRaw(": ")
            emitSymbol(type)
        }
        emitRaw(" = ")
        return stmt(valueTemplate, *args)
    }

    public fun let(
        name: String,
        valueTemplate: String,
        vararg args: Any,
        type: String,
        mutable: Boolean = false,
    ): RsEmitter = let(name, valueTemplate, *args, type = RsType.parse(type), mutable = mutable)

    public fun const(
        name: String,
        type: RsType,
        valueTemplate: String,
        vararg args: Any,
        visibility: RsVisibility = RsVisibility.PRIVATE,
    ): RsEmitter {
        emitVisibility(visibility)
        emitRaw("const ${RsSyntax.escapeIdent(name)}: ")
        emitSymbol(type)
        emitRaw(" = ")
        return stmt(valueTemplate, *args)
    }

    public fun const(
        name: String,
        type: String,
        valueTemplate: String,
        vararg args: Any,
        visibility: RsVisibility = RsVisibility.PRIVATE,
    ): RsEmitter = const(name, RsType.parse(type), valueTemplate, *args, visibility = visibility)

    public fun static(
        name: String,
        type: RsType,
        valueTemplate: String,
        vararg args: Any,
        visibility: RsVisibility = RsVisibility.PRIVATE,
        mutable: Boolean = false,
    ): RsEmitter {
        emitVisibility(visibility)
        emitRaw("static ")
        if (mutable) emitRaw("mut ")
        emitRaw("${RsSyntax.escapeIdent(name)}: ")
        emitSymbol(type)
        emitRaw(" = ")
        return stmt(valueTemplate, *args)
    }

    public fun static(
        name: String,
        type: String,
        valueTemplate: String,
        vararg args: Any,
        visibility: RsVisibility = RsVisibility.PRIVATE,
        mutable: Boolean = false,
    ): RsEmitter = static(name, RsType.parse(type), valueTemplate, *args, visibility = visibility, mutable = mutable)

    public fun typeAlias(
        name: String,
        type: RsType,
        visibility: RsVisibility = RsVisibility.PRIVATE,
    ): RsEmitter {
        registerLocalDeclaredType(name)
        emitVisibility(visibility)
        emitRaw("type ${RsSyntax.escapeIdent(name)} = ")
        emitSymbol(type)
        return rawLine(";")
    }

    public fun typeAlias(
        name: String,
        type: String,
        visibility: RsVisibility = RsVisibility.PRIVATE,
    ): RsEmitter = typeAlias(name, RsType.parse(type), visibility)

    public fun mod(
        name: String,
        visibility: RsVisibility = RsVisibility.PRIVATE,
        body: (RsEmitter.() -> Unit)? = null,
    ): RsEmitter {
        emitVisibility(visibility)
        if (body == null) {
            return rawLine("mod ${RsSyntax.escapeIdent(name)};")
        }
        emitRaw("mod ${RsSyntax.escapeIdent(name)} ")
        return bodyBlock(body)
    }

    public fun fn(
        name: String,
        returnType: RsType?,
        visibility: RsVisibility = RsVisibility.PRIVATE,
        body: RsEmitter.() -> Unit,
    ): RsEmitter {
        val built =
            RsFnSpec().apply {
                visibility(visibility)
                if (returnType != null) returns(returnType)
            }
        emitFnHeader(name, built)
        emitRaw(" ")
        return bodyBlock(body)
    }

    public fun fn(
        name: String,
        returnType: String,
        visibility: RsVisibility = RsVisibility.PRIVATE,
        body: RsEmitter.() -> Unit,
    ): RsEmitter = fn(name, RsType.parse(returnType), visibility, body)

    public fun fn(
        name: String,
        spec: RsFnSpec.() -> Unit,
    ): RsEmitter {
        val built = RsFnSpec().apply(spec)
        emitSpecPreamble(built)
        emitFnHeader(name, built)
        val fnBody = built.bodyBlock
        return if (fnBody == null) {
            rawLine(";")
        } else {
            if (built.wherePredicates.isEmpty()) emitRaw(" ")
            bodyBlock(fnBody)
        }
    }

    public fun struct(
        name: String,
        spec: RsStructSpec.() -> Unit,
    ): RsEmitter {
        val built = RsStructSpec().apply(spec)
        registerLocalDeclaredType(name)
        emitSpecPreamble(built)
        emitVisibility(built.visibility)
        emitRaw("struct ${RsSyntax.escapeIdent(name)}")
        emitGenerics(built.generics)

        return when {
            built.isTupleStruct -> {
                emitTupleStructTail(built)
                rawLine(";")
            }

            built.fields.isEmpty() && built.wherePredicates.isEmpty() -> {
                rawLine(";")
            }

            else -> {
                emitWhereClause(built.wherePredicates)
                rawLine(if (built.wherePredicates.isEmpty()) " {" else "{")
                emitFieldsBlock(built.fields)
                rawLine("}")
            }
        }
    }

    public fun enum(
        name: String,
        spec: RsEnumSpec.() -> Unit,
    ): RsEmitter {
        val built = RsEnumSpec().apply(spec)
        registerLocalDeclaredType(name)
        emitSpecPreamble(built)
        emitVisibility(built.visibility)
        emitRaw("enum ${RsSyntax.escapeIdent(name)}")
        emitGenerics(built.generics)
        emitWhereClause(built.wherePredicates)
        rawLine(if (built.wherePredicates.isEmpty()) " {" else "{")
        indented {
            for (v in built.variants) {
                emitEnumVariant(v)
            }
        }
        return rawLine("}")
    }

    public fun trait(
        name: String,
        spec: RsTraitSpec.() -> Unit = {},
    ): RsEmitter {
        val built = RsTraitSpec().apply(spec)
        registerLocalDeclaredType(name)
        emitSpecPreamble(built)
        emitVisibility(built.visibility)
        emitRaw("trait ${RsSyntax.escapeIdent(name)}")
        emitGenerics(built.generics)
        if (built.superTraits.isNotEmpty()) {
            emitRaw(": ")
            built.superTraits.forEachIndexed { idx, bound ->
                if (idx > 0) emitRaw(" + ")
                when (bound) {
                    is RsType -> emitSymbol(bound)
                    else -> emitRaw(bound.toString())
                }
            }
        }
        emitWhereClause(built.wherePredicates)
        if (built.wherePredicates.isEmpty()) emitRaw(" ")
        return bodyBlock(built.bodyBlock ?: {})
    }

    public fun impl(
        targetType: RsType,
        spec: RsImplSpec.() -> Unit,
    ): RsEmitter {
        val built = RsImplSpec().apply(spec)
        for (a in built.attrs) attr(a)
        emitRaw("impl")
        emitGenerics(built.generics)
        emitRaw(" ")
        built.traitType?.let { tr ->
            emitSymbol(tr)
            emitRaw(" for ")
        }
        emitSymbol(targetType)
        emitWhereClause(built.wherePredicates)
        if (built.wherePredicates.isEmpty()) emitRaw(" ")
        return bodyBlock(built.bodyBlock ?: {})
    }

    public fun impl(
        targetType: String,
        spec: RsImplSpec.() -> Unit,
    ): RsEmitter = impl(RsType.parse(targetType), spec)

    public fun extern(
        abi: String = "C",
        isUnsafe: Boolean = edition == RsEdition.EDITION_2024,
        body: RsEmitter.() -> Unit,
    ): RsEmitter {
        if (isUnsafe) emitRaw("unsafe ")
        emitRaw("""extern "$abi" """)
        return bodyBlock(body)
    }

    public fun match(
        exprTemplate: String,
        vararg args: Any,
        body: RsMatchScope.() -> Unit,
    ): RsEmitter {
        emit("match $exprTemplate ", *args)
        return bodyBlock {
            RsMatchScope(this).body()
        }
    }

    internal fun armBodyBlock(body: RsEmitter.() -> Unit) {
        onContentAppended()
        emitText("{")
        emitNewLine()
        emitIndent(+1)
        try {
            self().body()
        } finally {
            emitIndent(-1)
        }
        rawLine("},")
    }

    public fun render(preamble: String = ""): String {
        val fullPreamble =
            buildString {
                fileHeaderText?.takeIf { it.isNotEmpty() }?.let {
                    append(KodegenInternal.formatLineCommentHeader(it))
                }
                if (innerDocLines.isNotEmpty()) {
                    for (l in KodegenInternal.splitLinesNormalized(innerDocLines)) {
                        if (l.isEmpty()) append("//!\n") else append("//! ").append(l).append('\n')
                    }
                    append('\n')
                }
                append(preamble)
            }
        return render(resolver = resolver, preamble = fullPreamble)
    }
}
