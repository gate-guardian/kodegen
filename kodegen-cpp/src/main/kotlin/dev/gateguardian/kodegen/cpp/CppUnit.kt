@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.KodegenInternal
import dev.gateguardian.kodegen.core.SourceFile

internal fun renderWithNamespace(
    emitter: CppEmitter,
    preamble: String,
    namespace: String,
    extraEpilogue: String = "",
): String {
    if (namespace.isEmpty()) {
        return emitter.render(preamble = preamble, epilogue = extraEpilogue)
    }
    return if (emitter.bodyIsEmpty) {
        emitter.render(
            preamble = preamble,
            beforeBody = "namespace $namespace {\n",
            epilogue = "} // namespace $namespace\n$extraEpilogue",
            initialIndent = 1,
        )
    } else {
        emitter.render(
            preamble = preamble,
            beforeBody = "namespace $namespace {\n\n",
            epilogue = "\n} // namespace $namespace\n$extraEpilogue",
            initialIndent = 1,
        )
    }
}

internal fun buildHeaderPreamble(
    fileHeader: String?,
    guard: CppHeaderGuard,
): String =
    buildString {
        fileHeader?.takeIf { it.isNotEmpty() }?.let { append(KodegenInternal.formatLineCommentHeader(it)) }
        when (guard) {
            CppHeaderGuard.PragmaOnce -> {
                append(
                    """
                    #pragma once


                    """.trimIndent(),
                )
            }

            is CppHeaderGuard.Macro -> {
                append(
                    """
                    #ifndef ${guard.name}
                    #define ${guard.name}


                    """.trimIndent(),
                )
            }

            CppHeaderGuard.None -> {
            }
        }
    }

private fun joinDir(
    dir: String,
    file: String,
): String {
    val cleanDir = dir.trimEnd('/')
    return if (cleanDir.isEmpty()) file else "$cleanDir/$file"
}

public fun cppHeader(
    fileName: String,
    includePath: String? = null,
    guard: CppHeaderGuard = CppHeaderGuard.PragmaOnce,
    fileHeader: String? = null,
    namespace: String = "",
    pointerStyle: CppPointerStyle = CppPointerStyle.ATTACH_TYPE,
    sortLocalHeaders: Boolean = true,
    sortSystemHeaders: Boolean = true,
    body: CppEmitter.() -> Unit,
): SourceFile {
    val selfInclude = includePath ?: fileName.substringAfterLast('/')
    val escapedNs = if (namespace.isEmpty()) "" else escapeCppQualified(namespace)
    val resolver =
        CppIncludeResolver(
            selfHeader = selfInclude,
            isHeaderFile = true,
            autoEmitHeaders = true,
            pointerStyle = pointerStyle,
            currentNamespace = escapedNs,
            sortLocalHeaders = sortLocalHeaders,
            sortSystemHeaders = sortSystemHeaders,
        )
    val emitter =
        CppEmitter(resolver, pointerStyle).apply {
            wrappedNamespace = escapedNs
        }
    emitter.body()

    val preamble = buildHeaderPreamble(fileHeader, guard)
    val epilogue = if (guard is CppHeaderGuard.Macro) "\n#endif // ${guard.name}\n" else ""
    return SourceFile(fileName, renderWithNamespace(emitter, preamble, escapedNs, epilogue))
}

public fun cppUnit(
    name: String,
    namespace: String = "",
    dir: String = "",
    headerDir: String = dir,
    sourceDir: String = dir,
    includePath: String? = null,
    guard: CppHeaderGuard = CppHeaderGuard.PragmaOnce,
    pointerStyle: CppPointerStyle = CppPointerStyle.ATTACH_TYPE,
    sortLocalHeaders: Boolean = true,
    sortSystemHeaders: Boolean = true,
    body: CppUnitScope.() -> Unit,
): CppUnitFiles {
    val scope =
        CppUnitScope(
            unitName = name,
            headerPath = joinDir(headerDir, "$name.hpp"),
            sourcePath = joinDir(sourceDir, "$name.cpp"),
            selfIncludePath = includePath ?: "$name.hpp",
            namespaceName = namespace,
            guard = guard,
            pointerStyle = pointerStyle,
            sortLocalHeaders = sortLocalHeaders,
            sortSystemHeaders = sortSystemHeaders,
        )
    scope.body()
    return scope.buildFiles()
}
