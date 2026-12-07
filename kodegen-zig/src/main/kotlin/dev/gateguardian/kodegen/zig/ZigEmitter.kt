@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.zig

import dev.gateguardian.kodegen.core.BraceEmitter
import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal
import dev.gateguardian.kodegen.core.SymbolRef

/**
 * Structured Zig 0.14/0.15 source emitter with two-pass `@import` collection,
 * `@"..."` keyword escaping, `extern`/`packed` structs, tagged unions, and C ABI functions.
 */
public class ZigEmitter(
    internal val resolver: ZigImportResolver = ZigImportResolver(),
    indentUnit: String = "    ",
) : BraceEmitter<ZigEmitter>(indentUnit) {
    internal var fileHeaderText: String? = null
    internal val fileDocLines: MutableList<String> = mutableListOf()

    override fun coerceSymbol(arg: Any): SymbolRef = ZigType.coerce(arg)

    override fun quoteStringLiteral(value: String): String = ZigSyntax.quoteString(value)

    public fun fileHeader(comment: String): ZigEmitter {
        this.fileHeaderText = comment
        return self()
    }

    public fun requireImport(
        alias: String,
        module: String,
    ): ZigEmitter {
        resolver.requireImport(alias, module)
        return self()
    }

    public fun fileDoc(vararg lines: String): ZigEmitter = fileDoc(lines.asList())

    public fun fileDoc(lines: List<String>): ZigEmitter {
        fileDocLines += lines
        return self()
    }

    public fun doc(vararg lines: String): ZigEmitter = doc(lines.asList())

    public fun doc(lines: List<String>): ZigEmitter {
        for (l in KodegenInternal.splitLinesNormalized(lines)) {
            if (l.isEmpty()) rawLine("///") else rawLine("/// $l")
        }
        return self()
    }

    public fun const(
        name: String,
        valueTemplate: String,
        vararg args: Any,
        type: ZigType? = null,
        isPublic: Boolean = false,
    ): ZigEmitter = emitZigBinding("const", name, valueTemplate, args, type, isPublic)

    public fun const(
        name: String,
        valueTemplate: String,
        vararg args: Any,
        type: String,
        isPublic: Boolean = false,
    ): ZigEmitter = const(name, valueTemplate, *args, type = ZigType.parse(type), isPublic = isPublic)

    public fun varDecl(
        name: String,
        valueTemplate: String,
        vararg args: Any,
        type: ZigType? = null,
        isPublic: Boolean = false,
    ): ZigEmitter = emitZigBinding("var", name, valueTemplate, args, type, isPublic)

    public fun varDecl(
        name: String,
        valueTemplate: String,
        vararg args: Any,
        type: String,
        isPublic: Boolean = false,
    ): ZigEmitter = varDecl(name, valueTemplate, *args, type = ZigType.parse(type), isPublic = isPublic)

    public fun cImport(
        alias: String = "c",
        body: ZigCImportScope.() -> Unit,
    ): ZigEmitter = emitCImportBlock(alias, body)

    public fun errorSet(
        name: String,
        vararg errors: String,
        isPublic: Boolean = false,
    ): ZigEmitter {
        if (isPublic) emitRaw("pub ")
        rawLine("const ${ZigSyntax.escapeIdent(name)} = error{")
        indented {
            for (err in errors) rawLine("${ZigSyntax.escapeIdent(err)},")
        }
        return rawLine("};")
    }

    public fun struct(
        name: String,
        spec: ZigStructSpec.() -> Unit,
    ): ZigEmitter {
        val built = ZigStructSpec().apply(spec)
        doc(built.docLines)
        if (built.isPublic) emitRaw("pub ")
        rawLine("const ${ZigSyntax.escapeIdent(name)} = ${built.layout.prefix}struct {")
        emitContainerFields(built.fields)
        built.bodyBlock?.let { containerBody ->
            if (built.fields.isNotEmpty()) blankLine()
            indented {
                containerBody()
            }
        }
        return rawLine("};")
    }

    public fun enum(
        name: String,
        spec: ZigEnumSpec.() -> Unit,
    ): ZigEmitter {
        val built = ZigEnumSpec().apply(spec)
        doc(built.docLines)
        if (built.isPublic) emitRaw("pub ")
        emitRaw("const ${ZigSyntax.escapeIdent(name)} = enum")
        built.backingType?.let { bt ->
            emitRaw("(")
            emitSymbol(bt)
            emitRaw(")")
        }
        rawLine(" {")
        indented {
            emitZigEnumEntries(built.entries)
            built.bodyBlock?.let { containerBody ->
                if (built.entries.isNotEmpty()) blankLine()
                containerBody()
            }
        }
        return rawLine("};")
    }

    public fun union(
        name: String,
        spec: ZigUnionSpec.() -> Unit,
    ): ZigEmitter {
        val built = ZigUnionSpec().apply(spec)
        doc(built.docLines)
        if (built.isPublic) emitRaw("pub ")
        emitRaw("const ${ZigSyntax.escapeIdent(name)} = ")
        if (built.tagType != null) {
            emitRaw("union(")
            emitSymbol(built.tagType!!)
            emitRaw(")")
        } else {
            emitRaw(built.kind.header)
        }
        rawLine(" {")
        emitContainerFields(built.fields)
        built.bodyBlock?.let { containerBody ->
            if (built.fields.isNotEmpty()) blankLine()
            indented {
                containerBody()
            }
        }
        return rawLine("};")
    }

    public fun fn(
        name: String,
        returnType: ZigType,
        isPublic: Boolean = false,
        body: ZigEmitter.() -> Unit,
    ): ZigEmitter {
        val built =
            ZigFnSpec().apply {
                if (isPublic) pub()
                returns(returnType)
            }
        emitFnSignature(name, built)
        emitRaw(" ")
        return bodyBlock(body)
    }

    public fun fn(
        name: String,
        returnType: String,
        isPublic: Boolean = false,
        body: ZigEmitter.() -> Unit,
    ): ZigEmitter = fn(name, ZigType.parse(returnType), isPublic, body)

    public fun fn(
        name: String,
        spec: ZigFnSpec.() -> Unit,
    ): ZigEmitter {
        val built = ZigFnSpec().apply(spec)
        doc(built.docLines)
        emitFnSignature(name, built)
        val fnBody = built.bodyBlock
        return if (fnBody == null) {
            rawLine(";")
        } else {
            emitRaw(" ")
            bodyBlock(fnBody)
        }
    }

    public fun defer(
        template: String,
        vararg args: Any,
    ): ZigEmitter = stmt("defer $template", *args)

    public fun errdefer(
        template: String,
        vararg args: Any,
        capture: String? = null,
    ): ZigEmitter {
        if (capture == null) {
            return stmt("errdefer $template", *args)
        }
        emitRaw("errdefer |${escapeZigCapture(capture)}| ")
        return stmt(template, *args)
    }

    public fun switch(
        exprTemplate: String,
        vararg args: Any,
        body: ZigSwitchScope.() -> Unit,
    ): ZigEmitter {
        emit("switch ($exprTemplate) ", *args)
        return bodyBlock {
            ZigSwitchScope(this).body()
        }
    }

    public fun test(
        name: String,
        body: ZigEmitter.() -> Unit,
    ): ZigEmitter {
        emitRaw("test ${ZigSyntax.quoteString(name)} ")
        return bodyBlock(body)
    }

    internal fun switchBodyBlock(body: ZigEmitter.() -> Unit) {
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
                if (fileDocLines.isNotEmpty()) {
                    for (l in KodegenInternal.splitLinesNormalized(fileDocLines)) {
                        if (l.isEmpty()) append("//!\n") else append("//! ").append(l).append('\n')
                    }
                    append('\n')
                }
                append(preamble)
            }
        return render(resolver = resolver, preamble = fullPreamble)
    }
}
