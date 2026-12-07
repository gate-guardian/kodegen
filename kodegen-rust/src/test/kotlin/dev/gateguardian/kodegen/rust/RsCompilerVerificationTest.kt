package dev.gateguardian.kodegen.rust

import dev.gateguardian.kodegen.testing.assertCommandSucceeds
import dev.gateguardian.kodegen.testing.toolchainVerifiedTest
import dev.gateguardian.kodegen.testing.writeSourceFiles
import io.kotest.core.spec.style.FunSpec

class RsCompilerVerificationTest : FunSpec() {
    init {
        toolchainVerifiedTest("generated Rust crate passes rustc 2024 edition check", "rustc") { workDir, rustc ->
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
