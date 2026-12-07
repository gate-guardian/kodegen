package dev.gateguardian.kodegen.testing

import dev.gateguardian.kodegen.core.SourceFile
import dev.gateguardian.kodegen.core.SymbolResolver
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe

fun normalizeSource(
    expected: String,
    trailingNewLine: Boolean = true,
): String {
    val body = expected.trimIndent()
    if (body.isEmpty()) return ""
    return if (trailingNewLine) "$body\n" else body
}

fun assertSourceEquals(
    expected: String,
    actual: String,
    trailingNewLine: Boolean = true,
    message: String? = null,
) {
    val normalized = normalizeSource(expected, trailingNewLine)
    if (message == null) {
        actual shouldBe normalized
    } else {
        withClue(message) { actual shouldBe normalized }
    }
}

fun assertSourceFile(
    actual: SourceFile,
    expectedPath: String,
    expectedContent: String,
    trailingNewLine: Boolean = true,
) {
    withClue("Unexpected relativePath") { actual.relativePath shouldBe expectedPath }
    assertSourceEquals(
        expected = expectedContent,
        actual = actual.content,
        trailingNewLine = trailingNewLine,
        message = "Unexpected content for $expectedPath",
    )
}

fun SymbolResolver.renderedHeader(): String = StringBuilder().also { emitHeader(it) }.toString()

fun SymbolResolver.assertHeaderEquals(
    expected: String,
    trailingNewLine: Boolean = true,
) = assertSourceEquals(expected, renderedHeader(), trailingNewLine)

/**
 * Asserts that [literal] is a well-formed double-quoted string literal: wrapped in `"`, with no
 * unescaped `"`, and no raw control characters (code < 0x20 or 0x7F) in the interior.
 */
fun assertQuotedLiteral(literal: String) {
    withClue("Expected a double-quoted literal: $literal") {
        (literal.length >= 2 && literal.first() == '"' && literal.last() == '"') shouldBe true
    }
    val interior = literal.substring(1, literal.length - 1)
    var i = 0
    while (i < interior.length) {
        val c = interior[i]
        if (c == '\\') {
            withClue("Truncated escape at end of literal: $literal") {
                (i + 1 < interior.length) shouldBe true
            }
            i += 2
            continue
        }
        withClue("Unescaped char '$c' (0x${Integer.toHexString(c.code)}) at index $i in $literal") {
            (c != '"' && c.code >= 0x20 && c.code != 0x7F) shouldBe true
        }
        i++
    }
}
