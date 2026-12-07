package dev.gateguardian.kodegen.testing

import dev.gateguardian.kodegen.core.SourceFile
import org.junit.jupiter.api.Assertions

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
        Assertions.assertEquals(normalized, actual)
    } else {
        Assertions.assertEquals(normalized, actual, message)
    }
}

fun assertSourceFile(
    actual: SourceFile,
    expectedPath: String,
    expectedContent: String,
    trailingNewLine: Boolean = true,
) {
    Assertions.assertEquals(expectedPath, actual.relativePath, "Unexpected relativePath")
    assertSourceEquals(
        expected = expectedContent,
        actual = actual.content,
        trailingNewLine = trailingNewLine,
        message = "Unexpected content for $expectedPath",
    )
}

inline fun <reified T : Throwable> assertThrows(noinline block: () -> Unit): T =
    Assertions.assertThrows(T::class.java) { block() }
