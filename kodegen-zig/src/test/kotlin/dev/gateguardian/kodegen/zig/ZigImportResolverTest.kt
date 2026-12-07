package dev.gateguardian.kodegen.zig

import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class ZigImportResolverTest {
    @Nested
    inner class DeduplicationAndOrdering {
        @Test
        fun `emits std and builtin before packages and relative zig files sorted by alias`() {
            val resolver = ZigImportResolver()
            val modelType = ZigType.imported("model/user.zig", "User")
            val extType = ZigType.imported("zbor", "Parser")

            resolver.requireImport("builtin", "builtin")
            resolver.record(ZigType.ALLOCATOR)
            resolver.record(ZigType.ALLOCATOR) // duplicate std import deduplicated
            resolver.record(modelType)
            resolver.record(extType)
            resolver.finalizeResolution()

            val header = StringBuilder()
            resolver.emitHeader(header)
            assertEquals(
                """
                const builtin = @import("builtin");
                const std = @import("std");
                const zbor = @import("zbor");
                const user = @import("model/user.zig");


                """.trimIndent(),
                header.toString(),
            )
            assertEquals("user.User", resolver.renderSymbol(modelType))
            assertEquals("zbor.Parser", resolver.renderSymbol(extType))
        }

        @Test
        fun `rejects conflicting module bindings for the same alias`() {
            val resolver = ZigImportResolver()
            resolver.requireImport("mod", "a.zig")
            assertThrows<IllegalArgumentException> {
                resolver.requireImport("mod", "b.zig")
            }
        }

        @Test
        fun `omits header imports when autoEmitImports is disabled`() {
            val resolver = ZigImportResolver(autoEmitImports = false)
            resolver.record(ZigType.ALLOCATOR)
            resolver.finalizeResolution()

            val out = StringBuilder()
            resolver.emitHeader(out)
            assertEquals("", out.toString())
        }

        @Test
        fun `escapes keyword import aliases consistently between import decl and rendered symbol`() {
            val resolver = ZigImportResolver()
            val sym = ZigType.imported("test.zig", "Foo")
            resolver.record(sym)
            resolver.finalizeResolution()

            val header = StringBuilder()
            resolver.emitHeader(header)
            assertEquals(
                """
                const @"test" = @import("test.zig");


                """.trimIndent(),
                header.toString(),
            )
            assertEquals("@\"test\".Foo", resolver.renderSymbol(sym))
        }

        @Test
        fun `escapes hyphenated module aliases and quotes module paths in imports`() {
            val resolver = ZigImportResolver()
            val hyphenMod = ZigType.imported("foo-bar.zig", "Foo")
            val quotedMod = ZigType.imported("dir\\mod\"v1.zig", "error")
            resolver.record(hyphenMod)
            resolver.record(quotedMod)
            resolver.finalizeResolution()

            val header = StringBuilder()
            resolver.emitHeader(header)
            assertEquals(
                """
                const @"dir\\mod\"v1" = @import("dir\\mod\"v1.zig");
                const @"foo-bar" = @import("foo-bar.zig");


                """.trimIndent(),
                header.toString(),
            )
            assertEquals("@\"foo-bar\".Foo", resolver.renderSymbol(hyphenMod))
            assertEquals("""@"dir\\mod\"v1".@"error${'"'}""", resolver.renderSymbol(quotedMod))
        }
    }
}
