package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.testing.assertCommandSucceeds
import dev.gateguardian.kodegen.testing.toolchainVerifiedTest
import dev.gateguardian.kodegen.testing.writeSourceFiles
import io.kotest.core.spec.style.FunSpec

class CCompilerVerificationTest : FunSpec() {
    init {
        toolchainVerifiedTest("generated C unit passes clang C11 syntax check", "clang") { workDir, clang ->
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

        toolchainVerifiedTest("packed structs, alignas, unionVar, and static_assert compile as C11", "clang") {
            workDir,
            clang,
            ->
            val fnPtr = CType.fnPtr(CType.INT32, listOf(CParam(CType.INT32)))
            val unit =
                cUnit("layout") {
                    header {
                        requirePreIncludeDefine("LAYOUT_TEST_ENABLED", "1")
                    }
                    struct("PackedMsg") {
                        pragmaPack(1)
                        field(CType.UINT8, "kind")
                        field(CType.UINT32, "size")
                    }
                    struct("AlignedVec") {
                        field(CType.FLOAT[4], "xyzw", align = 16)
                    }
                    union("Payload") {
                        field(CType.UINT32, "u32")
                        field(CType.FLOAT, "f32")
                    }
                    staticAssert("sizeof(%T) == 5", "packed size", CType.structRef("PackedMsg"))
                    function("call_raw") {
                        returns(CType.INT32)
                        param(CType.VOID_PTR, "ptr")
                        param(CType.INT32, "x")
                        body {
                            unionVar("u") {
                                field(CType.VOID_PTR, "p")
                                field(fnPtr, "f")
                            }
                            stmt("u.p = ptr")
                            ret("u.f(x)")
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
