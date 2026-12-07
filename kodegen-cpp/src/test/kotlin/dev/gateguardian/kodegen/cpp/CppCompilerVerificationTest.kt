package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.testing.assertCommandSucceeds
import dev.gateguardian.kodegen.testing.assumeExecutable
import dev.gateguardian.kodegen.testing.writeSourceFiles
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class CppCompilerVerificationTest {
    @Test
    fun `generated C++ unit passes clang++ C++20 syntax check`(
        @TempDir tempDir: Path,
    ) {
        val clangpp = assumeExecutable("clang++")

        val statusRef =
            CppType.enumRef(
                name = "Status",
                namespace = "app::core",
                header = "status.hpp",
                underlyingType = CppType.UINT8,
                forwardDeclare = true,
            )
        val statusHeader =
            cppHeader("status.hpp", namespace = "app::core") {
                enum("Status") {
                    underlying(CppType.UINT8)
                    entry("Ok", 0)
                    entry("Invalid", 1)
                }
            }
        val unit =
            cppUnit("codec", namespace = "app::core") {
                fileHeader("Header\rSafe CR line")
                struct("Buffer") {
                    body {
                        field(CppType.opaqueClass("Impl", namespace = "app::detail").ptr, "impl", "nullptr")
                        field(CppType.UINT32, "len", "0")
                        field(statusRef, "status", "{}")
                    }
                }
                function("make_buffer") {
                    returns(CppType.classRef("Buffer", namespace = "app::core"))
                    body { ret("Buffer{nullptr, 0, Status::Ok}") }
                }
                function("last_status") {
                    returns(statusRef)
                    body { ret("Status::Ok") }
                }
            }

        val paths = writeSourceFiles(tempDir, unit.header, unit.source, statusHeader)
        assertCommandSucceeds(
            listOf(
                clangpp.toString(),
                "-std=c++20",
                "-Wall",
                "-Wextra",
                "-Werror",
                "-Wno-unused-command-line-argument",
                "-fsyntax-only",
                paths[1].toString(),
            ),
            tempDir,
        )
    }
}
