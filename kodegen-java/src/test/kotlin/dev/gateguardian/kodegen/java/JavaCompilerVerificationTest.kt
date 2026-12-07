package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.jvm.JvmType
import dev.gateguardian.kodegen.testing.writeSourceFiles
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.Serializable
import java.nio.ByteBuffer
import java.nio.file.Path
import javax.tools.ToolProvider

class JavaCompilerVerificationTest {
    @Test
    fun `generated Java sources compile cleanly with javac`(
        @TempDir tempDir: Path,
    ) {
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

        val paths = writeSourceFiles(tempDir, serviceFile, boxFile)
        compileWithJavac(tempDir, paths)
    }

    @Test
    fun `generated JLS restricted type names and nullable primitives compile cleanly with javac`(
        @TempDir tempDir: Path,
    ) {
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
                tempDir,
                restrictedVarFile,
                restrictedRecordFile,
                restrictedIfaceFile,
                restrictedEnumFile,
                restrictedYieldFile,
            )
        compileWithJavac(tempDir, paths)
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
        assertTrue(rc == 0, "javac failed:\n${errBuf.toString(Charsets.UTF_8)}")
    }
}
