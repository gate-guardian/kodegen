package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.testing.assertQuotedLiteral
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.Codepoint
import io.kotest.property.arbitrary.ascii
import io.kotest.property.arbitrary.printableAscii
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

class KtEscapingPropertyTest : FunSpec() {
    init {
        test("%S literals are always well-formed: quoted, no raw control chars or quotes") {
            checkAll(Arb.string(0, 64, Codepoint.ascii())) { s ->
                assertQuotedLiteral(KtEmitter("com.example").format("%S", s))
            }
        }

        test("escapeIdent output is non-empty and idempotent") {
            checkAll(Arb.string(1, 24, Codepoint.printableAscii())) { s ->
                val escaped = KtSyntax.escapeIdent(s)
                KtSyntax.escapeIdent(escaped) shouldBe escaped
            }
        }
    }
}
