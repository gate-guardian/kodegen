package dev.gateguardian.kodegen.core

/**
 * Pure in-memory representation of a generated source file (`relativePath` + rendered `content`).
 */
public data class SourceFile(
    public val relativePath: String,
    public val content: String,
) {
    init {
        require(relativePath.isNotBlank()) { "relativePath must not be blank" }
        require(relativePath == relativePath.trim()) {
            "relativePath must not have leading or trailing whitespace: '$relativePath'"
        }
        require('\u0000' !in relativePath) { "relativePath must not contain NUL bytes" }
        require('\\' !in relativePath) { "relativePath must use '/' separators: '$relativePath'" }
        require(!relativePath.startsWith("/") && !relativePath.endsWith("/")) {
            "relativePath must be relative without leading or trailing '/': '$relativePath'"
        }
        require(':' !in relativePath) { "relativePath must not contain drive letters or colons: '$relativePath'" }
        val segments = relativePath.split('/')
        require(segments.none { it.isEmpty() || it == "." || it == ".." }) {
            "relativePath must not contain empty, '.', or '..' segments: '$relativePath'"
        }
    }
}
