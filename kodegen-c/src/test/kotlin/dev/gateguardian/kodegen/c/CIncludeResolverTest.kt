package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class CIncludeResolverTest {
    @Nested
    inner class HeaderMode {
        @Test
        fun `emits forward declarations for pointer-only structs and promotes to include when used by value`() {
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
            assertEquals(
                """
                #include <stdint.h>
                #include "meta.h"

                typedef struct profile_s Profile;


                """.trimIndent(),
                out.toString(),
            )
        }

        @Test
        fun `suppresses self-header and locally declared struct forward declarations`() {
            val resolver = CIncludeResolver(selfHeader = "node.h", isHeaderFile = true)
            resolver.registerLocalStruct("Node")
            resolver.record(CType.structRef("Node", header = "external_node.h").ptr())
            resolver.record(CType.structRef("SelfType", header = "node.h").ptr())
            resolver.finalizeResolution()

            val out = StringBuilder()
            resolver.emitHeader(out)
            assertEquals("", out.toString())
        }

        @Test
        fun `emits forward declarations for explicit opaqueStruct while skipping default headerless StructRef`() {
            val resolver = CIncludeResolver(selfHeader = "api.h", isHeaderFile = true)
            resolver.record(CType.opaqueStruct("Ctx", tagName = "ctx_s").ptr)
            resolver.record(CType.structRef("ManualType").ptr)
            resolver.finalizeResolution()

            val out = StringBuilder()
            resolver.emitHeader(out)
            assertEquals("typedef struct ctx_s Ctx;\n\n", out.toString())
        }
    }

    @Nested
    inner class SourceMode {
        @Test
        fun `emits self-header first followed by sorted system and local headers without forward decls`() {
            val resolver = CIncludeResolver(selfHeader = "api/widget.h", isHeaderFile = false)
            resolver.record(CType.symbol("memset", "string.h"))
            resolver.record(CType.BOOL)
            resolver.record(CType.structRef("Profile", header = "profile.h").ptr())
            resolver.record(CType.structRef("Meta", header = "meta.h"))
            resolver.finalizeResolution()

            val out = StringBuilder()
            resolver.emitHeader(out)
            assertEquals(
                """
                #include "api/widget.h"
                #include <stdbool.h>
                #include <string.h>
                #include "meta.h"
                #include "profile.h"


                """.trimIndent(),
                out.toString(),
            )
        }

        @Test
        fun `emits nothing when autoEmitHeaders is disabled`() {
            val resolver = CIncludeResolver(autoEmitHeaders = false)
            resolver.record(CType.INT32)
            resolver.finalizeResolution()

            val out = StringBuilder()
            resolver.emitHeader(out)
            assertEquals("", out.toString())
        }

        @Test
        fun `rejects non-CType SymbolRef and blank header or struct names`() {
            val resolver = CIncludeResolver()
            val foreignSymbol = object : dev.gateguardian.kodegen.core.SymbolRef {}
            assertThrows<IllegalArgumentException> {
                resolver.record(foreignSymbol)
            }
            assertThrows<IllegalArgumentException> { resolver.registerLocalStruct(" ") }
            assertThrows<IllegalArgumentException> { resolver.addSystemHeader("") }
            assertThrows<IllegalArgumentException> { resolver.addLocalHeader("  ") }
        }
    }
}
