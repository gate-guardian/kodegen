package dev.gateguardian.kodegen.rust

import dev.gateguardian.kodegen.testing.assertSourceEquals
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class RsUseResolverTest : FunSpec() {
    init {
        context("grouping and prelude") {
            test("groups uses into std-core external and crate sections while omitting prelude items") {
                val resolver = RsUseResolver()
                resolver.record(RsType.OPTION[RsType.VEC[RsType.STRING]])
                resolver.record(RsType.C_VOID.constPtr)
                resolver.record(RsType.HASH_MAP[RsType.STRING, RsType.USIZE])
                resolver.record(RsType.path("serde::Serialize"))
                resolver.record(RsType.path("thiserror::Error"))
                resolver.record(RsType.path("crate::model::User"))
                resolver.record(RsType.path("super::helper::ctx"))
                resolver.finalizeResolution()

                val header = StringBuilder()
                resolver.emitHeader(header)
                assertSourceEquals(
                    """
                        use core::ffi::c_void;
                        use std::collections::HashMap;

                        use serde::Serialize;
                        use thiserror::Error;

                        use crate::model::User;
                        use super::helper::ctx;

                        """,
                    header.toString(),
                )
            }
        }

        context("collisions and shadowing") {
            test("qualifies colliding simple names and locally declared types without emitting uses") {
                val resolver = RsUseResolver()
                resolver.registerLocalType("Error")

                val fmtResult = RsType.path("std::fmt::Result")
                val ioResult = RsType.path("std::io::Result")
                val extError = RsType.path("my_crate::Error")
                val arc = RsType.ARC

                listOf(fmtResult, ioResult, extError, arc).forEach(resolver::record)
                resolver.finalizeResolution()

                val header = StringBuilder()
                resolver.emitHeader(header)
                header.toString() shouldBe "use std::sync::Arc;\n\n"

                resolver.renderSymbol(fmtResult) shouldBe "std::fmt::Result"
                resolver.renderSymbol(ioResult) shouldBe "std::io::Result"
                resolver.renderSymbol(extError) shouldBe "my_crate::Error"
                resolver.renderSymbol(arc) shouldBe "Arc"
            }

            test("detects explicit requireUse collisions aliases and braced groups") {
                val resolver = RsUseResolver()
                resolver.addUse("std::io::Write")
                resolver.addUse("std::io::Read as IoRead")
                resolver.addUse("crate::sink::{Sink, self}")
                resolver.addUse("serde::Serialize as _")

                val fmtWrite = RsType.path("std::fmt::Write")
                val ioWrite = RsType.path("std::io::Write")
                val stdRead = RsType.path("std::io::Read")
                val otherSink = RsType.path("other::Sink")
                val otherMod = RsType.path("other::sink")
                val serdeSer = RsType.path("serde::Serialize")

                listOf(fmtWrite, ioWrite, stdRead, otherSink, otherMod, serdeSer).forEach(resolver::record)
                resolver.finalizeResolution()

                val header = StringBuilder()
                resolver.emitHeader(header)
                assertSourceEquals(
                    """
                        use std::io::Read;
                        use std::io::Read as IoRead;
                        use std::io::Write;

                        use serde::Serialize;
                        use serde::Serialize as _;

                        use crate::sink::{Sink, self};

                        """,
                    header.toString(),
                )
                resolver.renderSymbol(fmtWrite) shouldBe "std::fmt::Write"
                resolver.renderSymbol(ioWrite) shouldBe "Write"
                resolver.renderSymbol(stdRead) shouldBe "Read"
                resolver.renderSymbol(otherSink) shouldBe "other::Sink"
                resolver.renderSymbol(otherMod) shouldBe "other::sink"
                resolver.renderSymbol(serdeSer) shouldBe "Serialize"
            }

            test("rejects blank local type names and use paths") {
                val resolver = RsUseResolver()
                shouldThrow<IllegalArgumentException> { resolver.registerLocalType("") }
                shouldThrow<IllegalArgumentException> { resolver.addUse("  ") }
            }

            test("normalizes r# prefix for local shadowing collisions and explicit use bindings") {
                val resolver = RsUseResolver()
                resolver.registerLocalType("r#match")
                resolver.registerLocalType("Self_")
                resolver.addUse("other::r#type")

                val extMatch = RsType.path("other::match")
                val extRawMatch = RsType.path("alt::r#match")
                val extSelf = RsType.path("other::Self_")
                val matchedType = RsType.path("other::type")
                val collidingType = RsType.path("alt::type")
                val aAsync = RsType.path("a::async")
                val bRawAsync = RsType.path("b::r#async")

                listOf(extMatch, extRawMatch, extSelf, matchedType, collidingType, aAsync, bRawAsync)
                    .forEach(resolver::record)
                resolver.finalizeResolution()

                val header = StringBuilder()
                resolver.emitHeader(header)
                header.toString() shouldBe "use other::r#type;\n\n"

                resolver.renderSymbol(extMatch) shouldBe "other::r#match"
                resolver.renderSymbol(extRawMatch) shouldBe "alt::r#match"
                resolver.renderSymbol(extSelf) shouldBe "other::Self_"
                resolver.renderSymbol(matchedType) shouldBe "r#type"
                resolver.renderSymbol(collidingType) shouldBe "alt::r#type"
                resolver.renderSymbol(aAsync) shouldBe "a::r#async"
                resolver.renderSymbol(bRawAsync) shouldBe "b::r#async"
            }
        }
    }
}
