package dev.gateguardian.kodegen.zig

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ZigImportResolverTest : FunSpec() {
    init {
        context("deduplication and ordering") {
            test("emits std and builtin before packages and relative zig files sorted by alias") {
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
                header.toString() shouldBe
                    """
                    const builtin = @import("builtin");
                    const std = @import("std");
                    const zbor = @import("zbor");
                    const user = @import("model/user.zig");


                    """.trimIndent()
                resolver.renderSymbol(modelType) shouldBe "user.User"
                resolver.renderSymbol(extType) shouldBe "zbor.Parser"
            }

            test("rejects conflicting module bindings for the same alias") {
                val resolver = ZigImportResolver()
                resolver.requireImport("mod", "a.zig")
                shouldThrow<IllegalArgumentException> {
                    resolver.requireImport("mod", "b.zig")
                }
            }

            test("omits header imports when autoEmitImports is disabled") {
                val resolver = ZigImportResolver(autoEmitImports = false)
                resolver.record(ZigType.ALLOCATOR)
                resolver.finalizeResolution()

                val out = StringBuilder()
                resolver.emitHeader(out)
                out.toString() shouldBe ""
            }

            test("escapes keyword import aliases consistently between import decl and rendered symbol") {
                val resolver = ZigImportResolver()
                val sym = ZigType.imported("test.zig", "Foo")
                resolver.record(sym)
                resolver.finalizeResolution()

                val header = StringBuilder()
                resolver.emitHeader(header)
                header.toString() shouldBe
                    """
                    const @"test" = @import("test.zig");


                    """.trimIndent()
                resolver.renderSymbol(sym) shouldBe "@\"test\".Foo"
            }

            test("escapes hyphenated module aliases and quotes module paths in imports") {
                val resolver = ZigImportResolver()
                val hyphenMod = ZigType.imported("foo-bar.zig", "Foo")
                val quotedMod = ZigType.imported("dir\\mod\"v1.zig", "error")
                resolver.record(hyphenMod)
                resolver.record(quotedMod)
                resolver.finalizeResolution()

                val header = StringBuilder()
                resolver.emitHeader(header)
                header.toString() shouldBe
                    """
                    const @"dir\\mod\"v1" = @import("dir\\mod\"v1.zig");
                    const @"foo-bar" = @import("foo-bar.zig");


                    """.trimIndent()
                resolver.renderSymbol(hyphenMod) shouldBe "@\"foo-bar\".Foo"
                resolver.renderSymbol(quotedMod) shouldBe """@"dir\\mod\"v1".@"error${'"'}"""
            }
        }
    }
}
