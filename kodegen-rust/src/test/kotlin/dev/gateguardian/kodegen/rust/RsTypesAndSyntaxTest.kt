package dev.gateguardian.kodegen.rust

import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class RsTypesAndSyntaxTest {
    @Nested
    inner class TypeFormatting {
        @Test
        fun `formats primitives refs lifetimes pointers slices arrays tuples and fn ptrs`() {
            val resolver = RsUseResolver(autoEmitUses = false)
            val customStruct = RsType.path("crate::model::Buffer")
            val types =
                listOf(
                    RsType.U8,
                    RsType.STR.ref("a"),
                    RsType.U8.slice.ref(lifetime = "buf", mutable = true),
                    RsType.U8[32],
                    RsType.C_VOID.constPtr,
                    RsType.U8.mutPtr,
                    RsType.OPTION[RsType.VEC[RsType.STRING]],
                    RsType.HASH_MAP[RsType.STRING, customStruct],
                    RsType.tuple(RsType.U32, RsType.BOOL),
                    RsType.tuple(RsType.I64),
                    RsType.fnPtr(
                        params = listOf(RsType.U8.constPtr, RsType.USIZE),
                        returnType = RsType.I32,
                        abi = "C",
                        isUnsafe = true,
                    ),
                )
            types.forEach(resolver::record)
            resolver.finalizeResolution()

            assertEquals("u8", resolver.renderSymbol(types[0]))
            assertEquals("&'a str", resolver.renderSymbol(types[1]))
            assertEquals("&'buf mut [u8]", resolver.renderSymbol(types[2]))
            assertEquals("[u8; 32]", resolver.renderSymbol(types[3]))
            assertEquals("*const c_void", resolver.renderSymbol(types[4]))
            assertEquals("*mut u8", resolver.renderSymbol(types[5]))
            assertEquals("Option<Vec<String>>", resolver.renderSymbol(types[6]))
            assertEquals("HashMap<String, Buffer>", resolver.renderSymbol(types[7]))
            assertEquals("(u32, bool)", resolver.renderSymbol(types[8]))
            assertEquals("(i64,)", resolver.renderSymbol(types[9]))
            assertEquals("unsafe extern \"C\" fn(*const u8, usize) -> i32", resolver.renderSymbol(types[10]))
        }

        @ParameterizedTest
        @ValueSource(
            strings = [
                "&crate::User",
                "std::vec::Vec<u8>",
                "&str",
                "*const u8",
                "[u8]",
                "_",
                "crate::",
                "std::r#self::Foo",
                "foo bar",
            ],
        )
        fun `rejects non-path syntax in RsType parse and coerce`(bad: String) {
            assertThrows<IllegalArgumentException> {
                RsType.parse(bad)
            }
            assertThrows<IllegalArgumentException> {
                RsType.coerce(bad)
            }
        }

        @Test
        fun `accepts valid rust paths including raw identifiers and path keywords`() {
            val resolver = RsUseResolver(autoEmitUses = false)
            val valid =
                listOf(
                    RsType.parse("crate::r#type::Foo"),
                    RsType.parse("self::Item"),
                    RsType.parse("super::Bar"),
                    RsType.parse("T"),
                )
            valid.forEach(resolver::record)
            resolver.finalizeResolution()
            assertEquals("Foo", resolver.renderSymbol(valid[0]))
            assertEquals("Item", resolver.renderSymbol(valid[1]))
            assertEquals("Bar", resolver.renderSymbol(valid[2]))
            assertEquals("T", resolver.renderSymbol(valid[3]))
        }

        @Test
        fun `auto-escapes keyword path segments in path and parse while rejecting bare keywords in Path`() {
            val autoPath = RsType.path("a::match")
            assertEquals(listOf("a", "r#match"), autoPath.segments)
            assertEquals("a::r#match", autoPath.fullPath)

            val multiKw = RsType.path("crate::type::match")
            assertEquals(listOf("crate", "r#type", "r#match"), multiKw.segments)
            assertEquals("crate::r#type::r#match", multiKw.fullPath)

            val idempotent = RsType.path("a::r#match")
            assertEquals(listOf("a", "r#match"), idempotent.segments)

            val singleParsed = RsType.parse("match") as RsType.Path
            assertEquals(listOf("r#match"), singleParsed.segments)

            val selfParsed = RsType.parse("Self") as RsType.Path
            assertEquals(listOf("Self"), selfParsed.segments)

            assertThrows<IllegalArgumentException> {
                RsType.Path(listOf("a", "match"))
            }
        }
    }

    @Nested
    inner class SyntaxEscaping {
        @ParameterizedTest(name = "[{index}] {0} -> {1}")
        @CsvSource(
            "type, r#type",
            "match, r#match",
            "async, r#async",
            "gen, r#gen",
            "self, self_",
            "Self, Self_",
            "crate, crate_",
            "normal_name, normal_name",
        )
        fun `escapes Rust keywords using raw identifiers or underscore`(
            input: String,
            expected: String,
        ) {
            assertEquals(expected, RsSyntax.escapeIdent(input))
        }

        @Test
        fun `quotes special and control characters in Rust string literals`() {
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
                """"a\\b\"c\n\r\t\0\u{1b}"""",
                RsEmitter().format("%S", input),
            )
        }
    }
}
