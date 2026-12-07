package dev.gateguardian.kodegen.zig

import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

private val identEscapeCases =
    mapOf(
        "type" to "type",
        "error" to "@\"error\"",
        "opaque" to "@\"opaque\"",
        "inline" to "@\"inline\"",
        "suspend" to "@\"suspend\"",
        "foo-bar" to "@\"foo-bar\"",
        "1bad" to "@\"1bad\"",
        "normal_ident" to "normal_ident",
    )

class ZigTypesAndSyntaxTest : FunSpec() {
    init {
        context("type formatting") {
            test("formats optionals error unions pointers slices arrays and callconv fn types") {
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

                assertSoftly {
                    resolver.renderSymbol(types[0]) shouldBe "usize"
                    resolver.renderSymbol(types[1]) shouldBe "?[*:0]const u8"
                    resolver.renderSymbol(types[2]) shouldBe "!usize"
                    resolver.renderSymbol(types[3]) shouldBe "ParseError!bool"
                    resolver.renderSymbol(types[4]) shouldBe "*u8"
                    resolver.renderSymbol(types[5]) shouldBe "[*]const u8"
                    resolver.renderSymbol(types[6]) shouldBe "[*c]anyopaque"
                    resolver.renderSymbol(types[7]) shouldBe "[]const u8"
                    resolver.renderSymbol(types[8]) shouldBe "[:0]const u8"
                    resolver.renderSymbol(types[9]) shouldBe "[16]u8"
                    resolver.renderSymbol(types[10]) shouldBe
                        "fn (ctx: ?*anyopaque, buf: []const u8) callconv(.c) c_int"
                }
            }

            test("formats allowzero after pointer sigil and validates pointer combinations") {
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

                assertSoftly {
                    resolver.renderSymbol(singleAllowZero) shouldBe "*allowzero u8"
                    resolver.renderSymbol(constSingleAllowZero) shouldBe "*allowzero const u8"
                    resolver.renderSymbol(sentinelManyAllowZero) shouldBe "[*:0]allowzero const u8"
                }

                shouldThrow<IllegalArgumentException> {
                    ZigType.Pointer(ZigType.U8, kind = ZigType.Pointer.Kind.C, allowZero = true)
                }
                shouldThrow<IllegalArgumentException> {
                    ZigType.Pointer(ZigType.U8, kind = ZigType.Pointer.Kind.SINGLE, sentinel = "0")
                }
            }
        }

        context("syntax escaping") {
            withData(
                nameFn = { "escapes Zig keyword or non-identifier name: ${it.key} -> ${it.value}" },
                identEscapeCases.entries.toList(),
            ) { case ->
                ZigSyntax.escapeIdent(case.key) shouldBe case.value
            }

            test("escapes embedded quotes in identifiers and rejects empty or NUL identifiers") {
                ZigSyntax.escapeIdent("""a"b""") shouldBe """@"a\"b${'"'}"""
                shouldThrow<IllegalArgumentException> { ZigSyntax.escapeIdent("") }
                shouldThrow<IllegalArgumentException> { ZigSyntax.escapeIdent("a\u0000b") }
            }

            test("quotes special and control bytes using Zig hex escapes") {
                val input =
                    buildString {
                        append("""a\b"c""")
                        append('\n')
                        append('\r')
                        append('\t')
                        append('\u0000')
                        append('\u001b')
                    }
                ZigEmitter().format("%S", input) shouldBe """"a\\b\"c\n\r\t\x00\x1b""""
            }
        }
    }
}
