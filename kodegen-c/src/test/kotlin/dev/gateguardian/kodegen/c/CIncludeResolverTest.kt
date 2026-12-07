package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.testing.renderedHeader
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

                val out = resolver.renderedHeader()
                out shouldBe
                    """
                    #include <stdint.h>
                    #include "meta.h"

                    typedef struct profile_s Profile;


                    """.trimIndent()
            }

            test("suppresses self-header and locally declared struct forward declarations") {
                val resolver = CIncludeResolver(selfHeader = "node.h", isHeaderFile = true)
                resolver.registerLocalComposite("Node")
                resolver.record(CType.structRef("Node", header = "external_node.h").ptr())
                resolver.record(CType.structRef("SelfType", header = "node.h").ptr())
                resolver.finalizeResolution()

                val out = resolver.renderedHeader()
                out shouldBe ""
            }

            test(
                "emits forward declarations for explicit opaqueStruct while skipping default headerless StructRef",
            ) {
                val resolver = CIncludeResolver(selfHeader = "api.h", isHeaderFile = true)
                resolver.record(CType.opaqueStruct("Ctx", tagName = "ctx_s").ptr)
                resolver.record(CType.structRef("ManualType").ptr)
                resolver.finalizeResolution()

                val out = resolver.renderedHeader()
                out shouldBe "typedef struct ctx_s Ctx;\n\n"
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

                val out = resolver.renderedHeader()
                out shouldBe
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

                val out = resolver.renderedHeader()
                out shouldBe ""
            }

            test("rejects non-CType SymbolRef and blank header or struct names") {
                val resolver = CIncludeResolver()
                val foreignSymbol = object : dev.gateguardian.kodegen.core.SymbolRef {}
                shouldThrow<IllegalArgumentException> {
                    resolver.record(foreignSymbol)
                }
                shouldThrow<IllegalArgumentException> { resolver.registerLocalComposite(" ") }
                shouldThrow<IllegalArgumentException> { resolver.addSystemHeader("") }
                shouldThrow<IllegalArgumentException> { resolver.addLocalHeader("  ") }
            }

            test("emits pre-include defines before includes, deduplicates, and rejects conflicts") {
                val resolver = CIncludeResolver(selfHeader = "api/widget.h", isHeaderFile = false)
                resolver.addPreIncludeDefine("_POSIX_C_SOURCE", "200809L")
                resolver.addPreIncludeDefine("WIDGET_ENABLE_CALLBACKS", "1")
                resolver.addPreIncludeDefine("WIDGET_FLAG")
                resolver.addPreIncludeDefine("STBI_MALLOC(sz)", "my_malloc(sz)")
                resolver.addPreIncludeDefine("_POSIX_C_SOURCE", "200809L")
                resolver.record(CType.BOOL)
                resolver.finalizeResolution()

                resolver.renderedHeader() shouldBe
                    """
                    #define _POSIX_C_SOURCE 200809L
                    #define WIDGET_ENABLE_CALLBACKS 1
                    #define WIDGET_FLAG
                    #define STBI_MALLOC(sz) my_malloc(sz)

                    #include "api/widget.h"
                    #include <stdbool.h>


                    """.trimIndent()

                shouldThrow<IllegalArgumentException> {
                    resolver.addPreIncludeDefine("_POSIX_C_SOURCE", "199309L")
                }
                shouldThrow<IllegalArgumentException> { resolver.addPreIncludeDefine(" ") }
                shouldThrow<IllegalArgumentException> { resolver.addPreIncludeDefine("BAD\nNAME") }
                shouldThrow<IllegalArgumentException> { resolver.addPreIncludeDefine("A B") }
                shouldThrow<IllegalArgumentException> { resolver.addPreIncludeDefine(" FOO") }
                shouldThrow<IllegalArgumentException> { resolver.addPreIncludeDefine("FOO\tBAR") }
                shouldThrow<IllegalArgumentException> { resolver.addPreIncludeDefine("OK", "a\nb") }
            }

            test("preserves insertion order when sortLocalHeaders or sortSystemHeaders is false") {
                val resolver =
                    CIncludeResolver(
                        sortLocalHeaders = false,
                        sortSystemHeaders = false,
                    )
                resolver.addSystemHeader("winsock2.h")
                resolver.addSystemHeader("windows.h")
                resolver.addLocalHeader("zeta.h")
                resolver.addLocalHeader("alpha.h")
                resolver.record(CType.UINT32)
                resolver.finalizeResolution()

                resolver.renderedHeader() shouldBe
                    """
                    #include <winsock2.h>
                    #include <windows.h>
                    #include <stdint.h>
                    #include "zeta.h"
                    #include "alpha.h"


                    """.trimIndent()
            }
        }
    }
}
