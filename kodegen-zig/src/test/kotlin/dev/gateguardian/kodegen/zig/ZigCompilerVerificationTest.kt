package dev.gateguardian.kodegen.zig

import dev.gateguardian.kodegen.testing.assertCommandSucceeds
import dev.gateguardian.kodegen.testing.assumeExecutable
import dev.gateguardian.kodegen.testing.writeSourceFiles
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class ZigCompilerVerificationTest {
    @Test
    fun `generated Zig module passes zig ast-check`(
        @TempDir tempDir: Path,
    ) {
        val zig = assumeExecutable("zig")

        val file =
            zigFile("mod.zig") {
                fileHeader("Line 1\rSafe CR line")
                val dep = ZigType.imported("foo-bar.zig", "Item")
                fn("probe") {
                    pub()
                    param("ptr", ZigType.Pointer(ZigType.U8, allowZero = true))
                    param(
                        "cptr",
                        ZigType.Pointer(
                            ZigType.U8,
                            kind = ZigType.Pointer.Kind.MANY,
                            isConst = true,
                            sentinel = "0",
                            allowZero = true,
                        ),
                    )
                    param("item", dep)
                    returns(ZigType.U8.orError())
                    body {
                        errdefer("_ = item")
                        switch("ptr.*") {
                            branch("0", capture = "error") {
                                stmt("_ = @%S", "error")
                            }
                            elseBranch {}
                        }
                        stmt("_ = cptr")
                        ret("0")
                    }
                }
            }

        val paths = writeSourceFiles(tempDir, file)
        assertCommandSucceeds(listOf(zig.toString(), "ast-check", paths[0].toString()), tempDir)
    }
}
