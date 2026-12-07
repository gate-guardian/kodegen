package dev.gateguardian.kodegen.rust

import dev.gateguardian.kodegen.testing.assertCommandSucceeds
import dev.gateguardian.kodegen.testing.findExecutable
import dev.gateguardian.kodegen.testing.hasExecutable
import dev.gateguardian.kodegen.testing.writeSourceFiles
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import java.nio.file.Files

class RsCompilerVerificationTest : FunSpec() {
    init {
        val dir = tempdir().toPath()

        test("generated Rust crate passes rustc 2024 edition check")
            .config(enabledIf = { hasExecutable("rustc") }) {
                val rustc = requireNotNull(findExecutable("rustc"))
                val workDir = Files.createDirectory(dir.resolve("rustc2024"))

                val file =
                    rsFile("lib.rs") {
                        fileHeader("Line 1\rSafe CR line")
                        requireUse("std::io::Error")
                        mod("match", visibility = RsVisibility.PUB) {
                            struct("type") {
                                pub()
                            }
                        }
                        struct("type") {
                            pub()
                            field("inner", RsType.path("self::match::type"), visibility = RsVisibility.PUB)
                        }
                        enum("Msg") {
                            pub()
                            repr("u8")
                            unitVariant("Ping", discriminant = "1")
                            tupleVariant("Code", RsType.I32)
                            structVariant("Err") {
                                field("reason", RsType.STRING)
                            }
                        }
                        trait("Formatter") {
                            pub()
                            lifetime("a")
                            superTrait(RsType.path("core::fmt::Debug"))
                            superTrait("'a")
                            body {
                                fn("write_out") {
                                    selfParam(RsSelfParam.REF)
                                    param("out", RsType.path("std::fmt::Error").ref)
                                    param("sink", RsType.path("std::io::Error").ref)
                                }
                            }
                        }
                    }

                val paths = writeSourceFiles(workDir, file)
                assertCommandSucceeds(
                    listOf(
                        rustc.toString(),
                        "--edition",
                        "2024",
                        "--crate-type",
                        "lib",
                        "--emit=metadata",
                        "--out-dir",
                        workDir.toString(),
                        paths[0].toString(),
                    ),
                    workDir,
                )
            }
    }
}
