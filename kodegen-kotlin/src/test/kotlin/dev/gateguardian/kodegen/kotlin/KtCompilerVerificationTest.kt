package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.core.CodeSnippet
import dev.gateguardian.kodegen.core.joinToSnippet
import dev.gateguardian.kodegen.testing.assertCommandSucceeds
import dev.gateguardian.kodegen.testing.toolchainVerifiedTest
import dev.gateguardian.kodegen.testing.writeSourceFiles
import io.kotest.core.spec.style.FunSpec

class KtCompilerVerificationTest : FunSpec() {
    init {
        toolchainVerifiedTest("generated Kotlin sources compile cleanly with kotlinc", "kotlinc") { workDir, kotlinc ->
            val modelFile =
                ktFile("demo", "Models") {
                    fileHeader("Line 1\rSafe comment")
                    dataClass("User") {
                        valParam<Long>("id")
                        valParam<String>("in")
                    }
                    classDecl("EmptyErr") {
                        valParam<String>("msg")
                        superCall("RuntimeException", "msg")
                    }
                    interfaceDecl("Service") {
                        body {
                            function("ping") {
                                param<String>("in")
                                returns<Boolean>()
                            }
                        }
                    }
                    classDecl("Array")
                    function("probe", null) {
                        valProp("ktArr", ktType<Array<String>>(), "arrayOf()")
                        valProp("sqlArr", "java.sql.Array?", "null")
                        valProp("cl", "java.lang.Cloneable?", "null")
                        tryBlock {
                            stmt("ktArr.size")
                            stmt("sqlArr?.hashCode()")
                            stmt("cl?.hashCode()")
                        }.catch<Exception>("in") {
                            stmt("`in`.message")
                        }
                    }
                    classDecl("Holder") {
                        internal()
                        body {
                            varProp("lateLabel") {
                                lateinit()
                                type<String>()
                            }
                            valProp("items") {
                                private()
                                type<List<String>>()
                                val args =
                                    listOf(
                                        CodeSnippet.of("%S", "a"),
                                        CodeSnippet.of("%S", "b"),
                                    ).joinToSnippet(", ")
                                init(CodeSnippet.of("listOf(%C)", args))
                            }
                            function("count") {
                                internal()
                                returns<Int>()
                                expr(CodeSnippet.of("items.size"))
                            }
                            function("noop") {
                                emptyBody()
                            }
                            function("quietCatch") {
                                body {
                                    tryBlock {
                                        stmt("noop()")
                                    }.catch<Exception>("ignored")
                                }
                            }
                        }
                    }
                    objectDecl("Constants") {
                        body {
                            valProp("VERSION") {
                                const()
                                type<Int>()
                                init("%L", 1)
                            }
                        }
                    }
                }

            val paths = writeSourceFiles(workDir, modelFile)
            val outJar = workDir.resolve("out.jar")
            assertCommandSucceeds(
                listOf(kotlinc.toString(), "-d", outJar.toString(), *paths.map { it.toString() }.toTypedArray()),
                workDir,
                timeoutSeconds = 60,
            )
        }
    }
}
