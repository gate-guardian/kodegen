package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.testing.assertCommandSucceeds
import dev.gateguardian.kodegen.testing.findExecutable
import dev.gateguardian.kodegen.testing.hasExecutable
import dev.gateguardian.kodegen.testing.writeSourceFiles
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import java.nio.file.Files

class CppCompilerVerificationTest : FunSpec() {
    init {
        val dir = tempdir().toPath()

        test("generated C++ unit passes clang++ C++20 syntax check")
            .config(enabledIf = { hasExecutable("clang++") }) {
                val clangpp = requireNotNull(findExecutable("clang++"))
                val workDir = Files.createDirectory(dir.resolve("cxx20"))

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

                val paths = writeSourceFiles(workDir, unit.header, unit.source, statusHeader)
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
                    workDir,
                )
            }
    }
}
