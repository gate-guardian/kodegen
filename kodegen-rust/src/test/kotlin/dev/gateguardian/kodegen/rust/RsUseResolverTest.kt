package dev.gateguardian.kodegen.rust

import dev.gateguardian.kodegen.testing.assertSourceEquals
import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class RsUseResolverTest {
    @Nested
    inner class GroupingAndPrelude {
        @Test
        fun `groups uses into std-core external and crate sections while omitting prelude items`() {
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

    @Nested
    inner class CollisionsAndShadowing {
        @Test
        fun `qualifies colliding simple names and locally declared types without emitting uses`() {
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
            assertEquals("use std::sync::Arc;\n\n", header.toString())

            assertEquals("std::fmt::Result", resolver.renderSymbol(fmtResult))
            assertEquals("std::io::Result", resolver.renderSymbol(ioResult))
            assertEquals("my_crate::Error", resolver.renderSymbol(extError))
            assertEquals("Arc", resolver.renderSymbol(arc))
        }

        @Test
        fun `detects explicit requireUse collisions aliases and braced groups`() {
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
            assertEquals("std::fmt::Write", resolver.renderSymbol(fmtWrite))
            assertEquals("Write", resolver.renderSymbol(ioWrite))
            assertEquals("Read", resolver.renderSymbol(stdRead))
            assertEquals("other::Sink", resolver.renderSymbol(otherSink))
            assertEquals("other::sink", resolver.renderSymbol(otherMod))
            assertEquals("Serialize", resolver.renderSymbol(serdeSer))
        }

        @Test
        fun `rejects blank local type names and use paths`() {
            val resolver = RsUseResolver()
            assertThrows<IllegalArgumentException> { resolver.registerLocalType("") }
            assertThrows<IllegalArgumentException> { resolver.addUse("  ") }
        }

        @Test
        fun `normalizes r# prefix for local shadowing collisions and explicit use bindings`() {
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
            assertEquals("use other::r#type;\n\n", header.toString())

            assertEquals("other::r#match", resolver.renderSymbol(extMatch))
            assertEquals("alt::r#match", resolver.renderSymbol(extRawMatch))
            assertEquals("other::Self_", resolver.renderSymbol(extSelf))
            assertEquals("r#type", resolver.renderSymbol(matchedType))
            assertEquals("alt::r#type", resolver.renderSymbol(collidingType))
            assertEquals("a::r#async", resolver.renderSymbol(aAsync))
            assertEquals("b::r#async", resolver.renderSymbol(bRawAsync))
        }
    }
}
