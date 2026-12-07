package dev.gateguardian.kodegen.zig

import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class ZigTypesAndSyntaxTest {
    @Nested
    inner class TypeFormatting {
        @Test
        fun `formats optionals error unions pointers slices arrays and callconv fn types`() {
            val resolver = ZigImportResolver(autoEmitImports = false)
            val errSet = ZigType.raw("ParseError")
            val types =
                listOf(
                    ZigType.USIZE,
                    ZigType.C_STR.optional,
                    ZigType.USIZE.orError(),
                    ZigType.BOOL.orError(errSet),
                    ZigType.U8.ptr,
                    ZigType.U8.constManyPtr,
                    ZigType.ANYOPAQUE.cPtr,
                    ZigType.U8.constSlice,
                    ZigType.U8.sentinelSlice("0"),
                    ZigType.U8[16],
                    ZigType.fnType(
                        params =
                            listOf(
                                ZigParam("ctx", ZigType.ANYOPAQUE.ptr.optional),
                                ZigParam("buf", ZigType.U8.constSlice),
                            ),
                        returnType = ZigType.C_INT,
                        callingConvention = ".c",
                    ),
                )
            types.forEach(resolver::record)
            resolver.finalizeResolution()

            assertEquals("usize", resolver.renderSymbol(types[0]))
            assertEquals("?[*:0]const u8", resolver.renderSymbol(types[1]))
            assertEquals("!usize", resolver.renderSymbol(types[2]))
            assertEquals("ParseError!bool", resolver.renderSymbol(types[3]))
            assertEquals("*u8", resolver.renderSymbol(types[4]))
            assertEquals("[*]const u8", resolver.renderSymbol(types[5]))
            assertEquals("[*c]anyopaque", resolver.renderSymbol(types[6]))
            assertEquals("[]const u8", resolver.renderSymbol(types[7]))
            assertEquals("[:0]const u8", resolver.renderSymbol(types[8]))
            assertEquals("[16]u8", resolver.renderSymbol(types[9]))
            assertEquals(
                "fn (ctx: ?*anyopaque, buf: []const u8) callconv(.c) c_int",
                resolver.renderSymbol(types[10]),
            )
        }

        @Test
        fun `formats allowzero after pointer sigil and validates pointer combinations`() {
            val resolver = ZigImportResolver(autoEmitImports = false)
            val singleAllowZero = ZigType.Pointer(ZigType.U8, allowZero = true)
            val constSingleAllowZero =
                ZigType.Pointer(
                    ZigType.U8,
                    kind = ZigType.Pointer.Kind.SINGLE,
                    isConst = true,
                    allowZero = true,
                )
            val sentinelManyAllowZero =
                ZigType.Pointer(
                    ZigType.U8,
                    kind = ZigType.Pointer.Kind.MANY,
                    isConst = true,
                    sentinel = "0",
                    allowZero = true,
                )
            listOf(singleAllowZero, constSingleAllowZero, sentinelManyAllowZero).forEach(resolver::record)
            resolver.finalizeResolution()

            assertEquals("*allowzero u8", resolver.renderSymbol(singleAllowZero))
            assertEquals("*allowzero const u8", resolver.renderSymbol(constSingleAllowZero))
            assertEquals("[*:0]allowzero const u8", resolver.renderSymbol(sentinelManyAllowZero))

            assertThrows<IllegalArgumentException> {
                ZigType.Pointer(ZigType.U8, kind = ZigType.Pointer.Kind.C, allowZero = true)
            }
            assertThrows<IllegalArgumentException> {
                ZigType.Pointer(ZigType.U8, kind = ZigType.Pointer.Kind.SINGLE, sentinel = "0")
            }
        }
    }

    @Nested
    inner class SyntaxEscaping {
        @ParameterizedTest(name = "[{index}] {0} -> {1}")
        @CsvSource(
            "type, type",
            "error, @\"error\"",
            "opaque, @\"opaque\"",
            "inline, @\"inline\"",
            "suspend, @\"suspend\"",
            "foo-bar, @\"foo-bar\"",
            "1bad, @\"1bad\"",
            "normal_ident, normal_ident",
        )
        fun `escapes Zig keywords and non-identifier names using quoted identifier syntax`(
            input: String,
            expected: String,
        ) {
            assertEquals(expected, ZigSyntax.escapeIdent(input))
        }

        @Test
        fun `escapes embedded quotes in identifiers and rejects empty or NUL identifiers`() {
            assertEquals("""@"a\"b${'"'}""", ZigSyntax.escapeIdent("""a"b"""))
            assertThrows<IllegalArgumentException> { ZigSyntax.escapeIdent("") }
            assertThrows<IllegalArgumentException> { ZigSyntax.escapeIdent("a\u0000b") }
        }

        @Test
        fun `quotes special and control bytes using Zig hex escapes`() {
            val input =
                buildString {
                    append("""a\b"c""")
                    append('\n')
                    append('\r')
                    append('\t')
                    append('\u0000')
                    append('\u001b')
                }
            assertEquals(
                """"a\\b\"c\n\r\t\x00\x1b"""",
                ZigEmitter().format("%S", input),
            )
        }
    }
}
