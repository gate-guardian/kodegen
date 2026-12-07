package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.testing.assertCommandSucceeds
import dev.gateguardian.kodegen.testing.findExecutable
import dev.gateguardian.kodegen.testing.hasExecutable
import dev.gateguardian.kodegen.testing.writeSourceFiles
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import java.nio.file.Files

class CCompilerVerificationTest : FunSpec() {
    init {
        val dir = tempdir().toPath()

        test("generated C unit passes clang C11 syntax check")
            .config(enabledIf = { hasExecutable("clang") }) {
                val clang = requireNotNull(findExecutable("clang"))
                val workDir = Files.createDirectory(dir.resolve("c11"))

                val retFn = CType.fnPtr(returnType = CType.INT32, params = listOf(CParam(CType.VOID_PTR, "ctx")))
                val nestedFn =
                    CType.fnPtr(
                        returnType = CType.fnPtr(returnType = CType.VOID, params = listOf(CParam(CType.INT))),
                    )

                val unit =
                    cUnit("widget") {
                        fileHeader("Header\rSafe CR line")
                        source {
                            requireSystemHeader("stddef.h")
                        }
                        struct("Holder") {
                            field(CType.INT32[4].ptr, "rows")
                            field(nestedFn, "nested")
                            field(CType.opaqueStruct("OpaqueCtx", tagName = "opaque_ctx_s").ptr, "ctx")
                        }
                        function("get_cb") {
                            returns(retFn)
                            param(CType.INT32[4].ptr, "rows")
                            body {
                                stmt("(void)rows")
                                ret("NULL")
                            }
                        }
                    }

                val paths = writeSourceFiles(workDir, unit.header, unit.source)
                assertCommandSucceeds(
                    listOf(
                        clang.toString(),
                        "-std=c11",
                        "-Wall",
                        "-Wextra",
                        "-Werror",
                        "-Wno-unused-command-line-argument",
                        "-fsyntax-only",
                        paths[1].toString(),
                    ),
                    workDir,
                )
            }
    }
}
