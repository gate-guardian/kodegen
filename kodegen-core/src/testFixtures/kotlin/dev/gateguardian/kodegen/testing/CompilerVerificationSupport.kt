package dev.gateguardian.kodegen.testing

import dev.gateguardian.kodegen.core.SourceFile
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

fun findExecutable(name: String): Path? {
    val pathEnv = System.getenv("PATH") ?: return null
    for (dir in pathEnv.split(File.pathSeparator)) {
        if (dir.isBlank()) continue
        val candidate = Path.of(dir, name)
        if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) {
            return candidate
        }
    }
    return null
}

fun hasExecutable(name: String): Boolean = findExecutable(name) != null

fun writeSourceFiles(
    root: Path,
    vararg files: SourceFile,
): List<Path> =
    files.map { sf ->
        val target = root.resolve(sf.relativePath)
        Files.createDirectories(target.parent)
        Files.writeString(target, sf.content)
        target
    }

fun assertCommandSucceeds(
    command: List<String>,
    workingDir: Path,
    timeoutSeconds: Long = 30,
) {
    val process =
        ProcessBuilder(command)
            .directory(workingDir.toFile())
            .redirectErrorStream(true)
            .start()
    val output = process.inputStream.bufferedReader().readText()
    val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
    if (!finished) {
        process.destroyForcibly()
        throw AssertionError("Command timed out after ${timeoutSeconds}s: ${command.joinToString(" ")}\n$output")
    }
    withClue("Command failed (${process.exitValue()}): ${command.joinToString(" ")}\n$output") {
        process.exitValue() shouldBe 0
    }
}
