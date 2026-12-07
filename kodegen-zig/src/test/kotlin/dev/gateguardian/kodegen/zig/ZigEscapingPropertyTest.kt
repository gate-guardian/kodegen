package dev.gateguardian.kodegen.zig

import dev.gateguardian.kodegen.testing.assertQuotedLiteral
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.Codepoint
import io.kotest.property.arbitrary.ascii
import io.kotest.property.arbitrary.printableAscii
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

class ZigEscapingPropertyTest : FunSpec() {
    init {
        test("%S literals are always well-formed: quoted, no raw control chars or quotes") {
            checkAll(Arb.string(0, 64, Codepoint.ascii())) { s ->
                assertQuotedLiteral(ZigEmitter().format("%S", s))
            }
        }

        test("escapeIdent leaves valid identifiers or wraps them as quoted idents") {
            checkAll(Arb.string(1..24, "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ_")) { s ->
                val escaped = ZigSyntax.escapeIdent(s)
                (escaped == s || escaped == "@\"$s\"") shouldBe true
            }
        }
    }
}
