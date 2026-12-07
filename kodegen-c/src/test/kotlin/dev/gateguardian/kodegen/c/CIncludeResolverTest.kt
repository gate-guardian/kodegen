package dev.gateguardian.kodegen.c

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class CIncludeResolverTest : FunSpec() {
    init {
        context("header mode") {
            test("emits forward declarations for pointer-only structs and promotes to include when used by value") {
                val profile = CType.structRef("Profile", header = "profile.h", tagName = "profile_s")
                val meta = CType.structRef("Meta", header = "meta.h")

                val resolver = CIncludeResolver(selfHeader = "user.h", isHeaderFile = true)
                resolver.record(CType.UINT64)
                resolver.record(profile.ptr(constTarget = true))
                resolver.record(meta.ptr())
                resolver.record(meta)
                resolver.finalizeResolution()

                val out = StringBuilder()
                resolver.emitHeader(out)
                out.toString() shouldBe
                    """
                    #include <stdint.h>
                    #include "meta.h"

                    typedef struct profile_s Profile;


                    """.trimIndent()
            }

            test("suppresses self-header and locally declared struct forward declarations") {
                val resolver = CIncludeResolver(selfHeader = "node.h", isHeaderFile = true)
                resolver.registerLocalStruct("Node")
                resolver.record(CType.structRef("Node", header = "external_node.h").ptr())
                resolver.record(CType.structRef("SelfType", header = "node.h").ptr())
                resolver.finalizeResolution()

                val out = StringBuilder()
                resolver.emitHeader(out)
                out.toString() shouldBe ""
            }

            test(
                "emits forward declarations for explicit opaqueStruct while skipping default headerless StructRef",
            ) {
                val resolver = CIncludeResolver(selfHeader = "api.h", isHeaderFile = true)
                resolver.record(CType.opaqueStruct("Ctx", tagName = "ctx_s").ptr)
                resolver.record(CType.structRef("ManualType").ptr)
                resolver.finalizeResolution()

                val out = StringBuilder()
                resolver.emitHeader(out)
                out.toString() shouldBe "typedef struct ctx_s Ctx;\n\n"
            }
        }

        context("source mode") {
            test("emits self-header first followed by sorted system and local headers without forward decls") {
                val resolver = CIncludeResolver(selfHeader = "api/widget.h", isHeaderFile = false)
                resolver.record(CType.symbol("memset", "string.h"))
                resolver.record(CType.BOOL)
                resolver.record(CType.structRef("Profile", header = "profile.h").ptr())
                resolver.record(CType.structRef("Meta", header = "meta.h"))
                resolver.finalizeResolution()

                val out = StringBuilder()
                resolver.emitHeader(out)
                out.toString() shouldBe
                    """
                    #include "api/widget.h"
                    #include <stdbool.h>
                    #include <string.h>
                    #include "meta.h"
                    #include "profile.h"


                    """.trimIndent()
            }

            test("emits nothing when autoEmitHeaders is disabled") {
                val resolver = CIncludeResolver(autoEmitHeaders = false)
                resolver.record(CType.INT32)
                resolver.finalizeResolution()

                val out = StringBuilder()
                resolver.emitHeader(out)
                out.toString() shouldBe ""
            }

            test("rejects non-CType SymbolRef and blank header or struct names") {
                val resolver = CIncludeResolver()
                val foreignSymbol = object : dev.gateguardian.kodegen.core.SymbolRef {}
                shouldThrow<IllegalArgumentException> {
                    resolver.record(foreignSymbol)
                }
                shouldThrow<IllegalArgumentException> { resolver.registerLocalStruct(" ") }
                shouldThrow<IllegalArgumentException> { resolver.addSystemHeader("") }
                shouldThrow<IllegalArgumentException> { resolver.addLocalHeader("  ") }
            }
        }
    }
}
