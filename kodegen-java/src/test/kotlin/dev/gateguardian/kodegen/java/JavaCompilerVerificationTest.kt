package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.core.CodeSnippet
import dev.gateguardian.kodegen.core.joinToSnippet
import dev.gateguardian.kodegen.jvm.JvmType
import dev.gateguardian.kodegen.testing.writeSourceFiles
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.Serializable
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.sql.SQLException
import javax.tools.ToolProvider

class JavaCompilerVerificationTest : FunSpec() {
    init {
        val dir = tempdir().toPath()

        test("generated Java sources compile cleanly with javac") {
            val workDir = Files.createDirectory(dir.resolve("javac-basic"))
            val serviceFile =
                javaFile("com.example", "Service") {
                    fileHeader("Line 1\rStandalone CR comment")
                    interfaceDecl("Service") {
                        typeParam("T", Serializable::class)
                        body {
                            method("ping") {
                                returns<String>()
                                param<ByteBuffer>("buf")
                                throws<IOException>()
                            }
                        }
                    }
                }

            val boxFile =
                javaFile("com.example", "Box") {
                    classDecl("Box") {
                        modifiers(JavaModifier.PUBLIC, JavaModifier.ABSTRACT)
                        typeParam("T", Comparable::class)
                        implements<Serializable>()
                        body {
                            field("items") {
                                modifiers(JavaModifier.PRIVATE, JavaModifier.FINAL)
                                type(JavaTypes.parameterized(List::class, Int::class))
                                init("%T.of(1, 2)", List::class)
                            }
                            constructor("Box")
                            method("abstractStep") {
                                modifiers(JavaModifier.PUBLIC, JavaModifier.ABSTRACT)
                                returns<Unit>()
                                param(JvmType.parseClassName("java.util.List")[JavaTypes.INT], "nums")
                            }
                            method("size", JavaTypes.INT) {
                                ret("items.size()")
                            }
                            method("nativeHook") {
                                modifiers(JavaModifier.PROTECTED, JavaModifier.NATIVE)
                                throws<IOException>()
                            }
                        }
                    }
                }

            val paths = writeSourceFiles(workDir, serviceFile, boxFile)
            compileWithJavac(workDir, paths)
        }

        test("generated JLS restricted type names and nullable primitives compile cleanly with javac") {
            val workDir = Files.createDirectory(dir.resolve("javac-restricted"))
            val restrictedVarFile =
                javaFile("com.example", "var") {
                    classDecl("var") {
                        typeParam("yield")
                        body {
                            field(JavaTypes.INT.nullable, "record")
                            field(JvmType.parseClassName("java.util.List")[JavaTypes.INT.nullable], "nums")
                            constructor("var") {
                                param(JavaTypes.INT, "permits")
                                body { stmt("this.record = permits") }
                            }
                            method("sealed", JavaTypes.INT) {
                                ret("record")
                            }
                        }
                    }
                }
            val restrictedRecordFile =
                javaFile("com.example", "record") {
                    record("record") {
                        typeParam("permits")
                        component(JavaTypes.INT, "var")
                    }
                }
            val restrictedIfaceFile =
                javaFile("com.example", "sealed") {
                    interfaceDecl("sealed") {
                        typeParam("var")
                    }
                }
            val restrictedEnumFile =
                javaFile("com.example", "permits") {
                    enum("permits") {
                        body { rawLine("ITEM;") }
                    }
                }
            val restrictedYieldFile =
                javaFile("com.example", "yield") {
                    classDecl("yield") {
                        body {
                            method("permits", JavaTypes.INT) {
                                ret("1")
                            }
                        }
                    }
                }

            val paths =
                writeSourceFiles(
                    workDir,
                    restrictedVarFile,
                    restrictedRecordFile,
                    restrictedIfaceFile,
                    restrictedEnumFile,
                    restrictedYieldFile,
                )
            compileWithJavac(workDir, paths)
        }

        test("generated modifier shortcuts, multi-catch, snippets, and compact empty bodies compile with javac") {
            val workDir = Files.createDirectory(dir.resolve("javac-ergonomics"))
            val file =
                javaFile("com.example", "Ergonomics") {
                    classDecl("Ergonomics") {
                        final()
                        body {
                            field("ITEMS") {
                                static()
                                final()
                                type(JavaTypes.parameterized(List::class, String::class))
                                val args =
                                    listOf(
                                        CodeSnippet.of("%S", "x"),
                                        CodeSnippet.of("%S", "y"),
                                    ).joinToSnippet(", ")
                                init(CodeSnippet.of("%T.of(%C)", List::class, args))
                            }
                            constructor("Ergonomics") {
                                private()
                            }
                            method("noop") {
                                static()
                                emptyBody()
                            }
                            method("handle") {
                                static()
                                returns<Int>()
                                param<Boolean>("fail")
                                body {
                                    tryBlock {
                                        ifBlock("fail") {
                                            stmt("throw new %T(%S)", IOException::class, "io")
                                        }
                                        stmt("throw new %T(%S)", SQLException::class, "sql")
                                    }.catchMulti(IOException::class, SQLException::class, varName = "ignored")
                                    rawStmt("int mod = 10 % 3")
                                    ret("ITEMS.size() + mod")
                                }
                            }
                        }
                    }
                }

            val paths = writeSourceFiles(workDir, file)
            compileWithJavac(workDir, paths)
        }
    }
}

private fun compileWithJavac(
    tempDir: Path,
    paths: List<Path>,
) {
    val compiler =
        ToolProvider.getSystemJavaCompiler()
            ?: error("System JavaCompiler unavailable")
    val errBuf = ByteArrayOutputStream()
    val rc =
        compiler.run(
            null,
            null,
            errBuf,
            "-d",
            tempDir.resolve("out").toString(),
            *paths.map { it.toString() }.toTypedArray(),
        )
    withClue("javac failed:\n${errBuf.toString(Charsets.UTF_8)}") { rc shouldBe 0 }
}
