package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.testing.assertCommandSucceeds
import dev.gateguardian.kodegen.testing.assumeExecutable
import dev.gateguardian.kodegen.testing.writeSourceFiles
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class KtCompilerVerificationTest {
    @Test
    fun `generated Kotlin sources compile cleanly with kotlinc`(
        @TempDir tempDir: Path,
    ) {
        val kotlinc = assumeExecutable("kotlinc")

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
            }

        val paths = writeSourceFiles(tempDir, modelFile)
        val outJar = tempDir.resolve("out.jar")
        assertCommandSucceeds(
            listOf(kotlinc.toString(), "-d", outJar.toString(), *paths.map { it.toString() }.toTypedArray()),
            tempDir,
            timeoutSeconds = 60,
        )
    }
}
