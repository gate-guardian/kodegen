package dev.gateguardian.kodegen.rust

import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

private val invalidPathInputs =
    listOf(
        "&crate::User",
        "std::vec::Vec<u8>",
        "&str",
        "*const u8",
        "[u8]",
        "_",
        "crate::",
        "std::r#self::Foo",
        "foo bar",
    )

private val keywordEscapeCases =
    mapOf(
        "type" to "r#type",
        "match" to "r#match",
        "async" to "r#async",
        "gen" to "r#gen",
        "self" to "self_",
        "Self" to "Self_",
        "crate" to "crate_",
        "normal_name" to "normal_name",
    )

class RsTypesAndSyntaxTest : FunSpec() {
    init {
        context("type formatting") {
            test("formats primitives refs lifetimes pointers slices arrays tuples and fn ptrs") {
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

                assertSoftly {
                    resolver.renderSymbol(types[0]) shouldBe "u8"
                    resolver.renderSymbol(types[1]) shouldBe "&'a str"
                    resolver.renderSymbol(types[2]) shouldBe "&'buf mut [u8]"
                    resolver.renderSymbol(types[3]) shouldBe "[u8; 32]"
                    resolver.renderSymbol(types[4]) shouldBe "*const c_void"
                    resolver.renderSymbol(types[5]) shouldBe "*mut u8"
                    resolver.renderSymbol(types[6]) shouldBe "Option<Vec<String>>"
                    resolver.renderSymbol(types[7]) shouldBe "HashMap<String, Buffer>"
                    resolver.renderSymbol(types[8]) shouldBe "(u32, bool)"
                    resolver.renderSymbol(types[9]) shouldBe "(i64,)"
                    resolver.renderSymbol(types[10]) shouldBe "unsafe extern \"C\" fn(*const u8, usize) -> i32"
                }
            }

            withData(
                nameFn = { "rejects non-path syntax in RsType parse and coerce: $it" },
                invalidPathInputs,
            ) { bad ->
                shouldThrow<IllegalArgumentException> {
                    RsType.parse(bad)
                }
                shouldThrow<IllegalArgumentException> {
                    RsType.coerce(bad)
                }
            }

            test("accepts valid rust paths including raw identifiers and path keywords") {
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
                assertSoftly {
                    resolver.renderSymbol(valid[0]) shouldBe "Foo"
                    resolver.renderSymbol(valid[1]) shouldBe "Item"
                    resolver.renderSymbol(valid[2]) shouldBe "Bar"
                    resolver.renderSymbol(valid[3]) shouldBe "T"
                }
            }

            test("auto-escapes keyword path segments in path and parse while rejecting bare keywords in Path") {
                val autoPath = RsType.path("a::match")
                autoPath.segments shouldBe listOf("a", "r#match")
                autoPath.fullPath shouldBe "a::r#match"

                val multiKw = RsType.path("crate::type::match")
                multiKw.segments shouldBe listOf("crate", "r#type", "r#match")
                multiKw.fullPath shouldBe "crate::r#type::r#match"

                val idempotent = RsType.path("a::r#match")
                idempotent.segments shouldBe listOf("a", "r#match")

                val singleParsed = RsType.parse("match") as RsType.Path
                singleParsed.segments shouldBe listOf("r#match")

                val selfParsed = RsType.parse("Self") as RsType.Path
                selfParsed.segments shouldBe listOf("Self")

                shouldThrow<IllegalArgumentException> {
                    RsType.Path(listOf("a", "match"))
                }
            }
        }

        context("syntax escaping") {
            withData(
                nameFn = { "escapes Rust keyword using raw identifier or underscore: ${it.key} -> ${it.value}" },
                keywordEscapeCases.entries.toList(),
            ) { case ->
                RsSyntax.escapeIdent(case.key) shouldBe case.value
            }

            test("quotes special and control characters in Rust string literals") {
                val input =
                    buildString {
                        append("""a\b"c""")
                        append('\n')
                        append('\r')
                        append('\t')
                        append('\u0000')
                        append('\u001b')
                    }
                RsEmitter().format("%S", input) shouldBe """"a\\b\"c\n\r\t\0\u{1b}""""
            }
        }
    }
}
