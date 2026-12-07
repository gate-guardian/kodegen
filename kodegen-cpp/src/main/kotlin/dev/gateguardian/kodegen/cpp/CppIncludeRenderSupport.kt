package dev.gateguardian.kodegen.cpp

internal fun emitCppPreIncludeDefines(
    out: StringBuilder,
    preIncludeDefines: Map<String, String?>,
) {
    if (preIncludeDefines.isEmpty()) return
    for ((name, value) in preIncludeDefines) {
        out.append("#define ").append(name)
        if (value != null) {
            out.append(' ').append(value)
        }
        out.append('\n')
    }
    out.append('\n')
}

internal fun emitCppIncludeLines(
    out: StringBuilder,
    isHeaderFile: Boolean,
    selfHeader: String?,
    systemHeaders: Set<String>,
    localHeaders: Set<String>,
) {
    var wroteIncludes = false
    if (!isHeaderFile && !selfHeader.isNullOrBlank()) {
        out.append("#include \"").append(selfHeader).append("\"\n")
        wroteIncludes = true
    }
    for (h in systemHeaders) {
        out.append("#include <").append(h).append(">\n")
        wroteIncludes = true
    }
    for (h in localHeaders) {
        out.append("#include \"").append(h).append("\"\n")
        wroteIncludes = true
    }
    if (wroteIncludes) {
        out.append('\n')
    }
}

internal fun emitCppForwardDecls(
    out: StringBuilder,
    forwardDecls: Collection<CppForwardDecl>,
) {
    val byNamespace = sortedMapOf<String, MutableList<CppForwardDecl>>()
    for (decl in forwardDecls) {
        byNamespace.getOrPut(decl.namespace) { mutableListOf() } += decl
    }
    for ((ns, decls) in byNamespace) {
        val sorted = decls.sortedBy { it.name }
        if (ns.isEmpty()) {
            appendForwardDeclLines(out, sorted, indent = "")
        } else {
            out.append("namespace ").append(ns).append(" {\n")
            appendForwardDeclLines(out, sorted, indent = "    ")
            out.append("}\n")
        }
    }
    out.append('\n')
}

private fun appendForwardDeclLines(
    out: StringBuilder,
    decls: List<CppForwardDecl>,
    indent: String,
) {
    for (d in decls) {
        out.append(indent)
        when (val kind = d.kind) {
            CppForwardKind.Class -> {
                out.append("class ").append(d.name)
            }

            CppForwardKind.Struct -> {
                out.append("struct ").append(d.name)
            }

            is CppForwardKind.Enum -> {
                out.append(if (kind.isScoped) "enum class " else "enum ").append(d.name)
                kind.underlyingType?.let { ut ->
                    out.append(" : ").append(CppType.formatType(ut, currentNamespace = d.namespace))
                }
            }
        }
        out.append(";\n")
    }
}
