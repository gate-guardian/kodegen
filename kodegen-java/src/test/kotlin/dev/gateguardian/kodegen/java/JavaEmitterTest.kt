package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.jvm.JvmAnnotation
import dev.gateguardian.kodegen.jvm.JvmType
import dev.gateguardian.kodegen.testing.BraceEmitterContract
import dev.gateguardian.kodegen.testing.assertSourceFile
import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.io.IOException
import java.io.Serializable
import java.nio.ByteBuffer
import java.nio.file.Path

class JavaEmitterTest {
    @Nested
    internal inner class Contract : BraceEmitterContract<JavaEmitter> {
        override fun newEmitter(): JavaEmitter = JavaEmitter("")

        override fun renderEmitter(emitter: JavaEmitter): String = emitter.render()

        override fun emitDeclaration(emitter: JavaEmitter) {
            emitter.classDecl("Demo")
        }

        override val expectedStatementTerminator: String = ";"
    }

    @Nested
    inner class Declarations {
        @Test
        fun `emits class with spec blocks reified types try-catch-finally and native method`() {
            val file =
                javaFile("com.example", "Box") {
                    classDecl("Box") {
                        typeParam("T", Comparable::class, Serializable::class)
                        body {
                            emitBoxFieldsAndCtor()
                            emitBoxMethods()
                        }
                    }
                }

            assertSourceFile(
                file,
                "com/example/Box.java",
                """
                package com.example;

                import java.io.IOException;
                import java.io.Serializable;
                import java.lang.foreign.Arena;
                import java.nio.ByteBuffer;
                import java.util.List;

                public class Box<T extends Comparable & Serializable> {
                    private static final int VER = 1;
                    static {
                        System.loadLibrary("box");
                    }
                    public <E extends Number> Box(E seed) throws IOException {
                        this.seed = seed;
                    }
                    static <U> List<ByteBuffer> alloc(U head, String... tags) {
                        try (Arena arena = Arena.ofConfined()) {
                            return List.of();
                        } catch (RuntimeException ex) {
                            throw ex;
                        } finally {
                            cleanup();
                        }
                    }
                    static native <R> R nativeTag(long ptr);
                }
                """,
            )
        }

        private fun JavaEmitter.emitBoxFieldsAndCtor() {
            field("VER") {
                modifiers(JavaModifier.PRIVATE, JavaModifier.STATIC, JavaModifier.FINAL)
                type<Int>()
                init("%1L", 1)
            }
            staticBlock {
                stmt("System.loadLibrary(%S)", "box")
            }
            constructor("Box") {
                typeParam("E", Number::class)
                param("E", "seed")
                throws<IOException>()
                body {
                    stmt("this.seed = seed")
                }
            }
        }

        private fun JavaEmitter.emitBoxMethods() {
            method("alloc") {
                modifiers(JavaModifier.STATIC)
                returns<List<ByteBuffer>>()
                typeParam("U")
                param("U", "head")
                varargParam<String>("tags")
                body {
                    tryBlock("%1T arena = %1T.ofConfined()", "java.lang.foreign.Arena") {
                        ret("%T.of()", List::class)
                    }.catch<RuntimeException>("ex") {
                        stmt("throw ex")
                    }.finallyBlock {
                        stmt("cleanup()")
                    }
                }
            }
            method("nativeTag") {
                modifiers(JavaModifier.STATIC, JavaModifier.NATIVE)
                typeParam("R")
                returns(JvmType.typeVar("R"))
                param<Long>("ptr")
            }
        }

        @Test
        fun `emits interface and enum declarations`() {
            val ifaceFile =
                javaFile("com.example", "Service") {
                    interfaceDecl("Service") {
                        typeParam("T")
                        extends<AutoCloseable>()
                        extends<Serializable>()
                        body {
                            method("ping") {
                                returns<String>()
                                param<ByteBuffer>("buf")
                            }
                        }
                    }
                }
            assertSourceFile(
                ifaceFile,
                "com/example/Service.java",
                """
                package com.example;

                import java.io.Serializable;
                import java.nio.ByteBuffer;

                public interface Service<T> extends AutoCloseable, Serializable {
                    String ping(ByteBuffer buf);
                }
                """,
            )

            val enumFile =
                javaFile("com.example", "Mode") {
                    enum("Mode") {
                        implements<Serializable>()
                        body {
                            rawLine("FAST,")
                            rawLine("SAFE;")
                        }
                    }
                }
            assertSourceFile(
                enumFile,
                "com/example/Mode.java",
                """
                package com.example;

                import java.io.Serializable;

                public enum Mode implements Serializable {
                    FAST,
                    SAFE;
                }
                """,
            )
        }

        @Test
        fun `emits compact record with external collisions and record with body and param annotation`() {
            val compact =
                javaFile(packageName = "com.example", className = "Pair") {
                    record("Pair") {
                        component("com.a.Foo", "first")
                        component("com.b.Foo", "second")
                    }
                }
            assertSourceFile(
                compact,
                "com/example/Pair.java",
                """
                package com.example;

                public record Pair(com.a.Foo first, com.b.Foo second) {}
                """,
            )

            val withBody =
                javaFile("com.example", "Entry") {
                    record("Entry") {
                        component<String>(
                            "key",
                            annotations =
                                listOf(
                                    JvmAnnotation(JvmType.parseClassName("org.jspecify.annotations.NonNull")),
                                ),
                        )
                        implements<Serializable>()
                        body {
                            method("upper", javaType<String>()) {
                                ret("key.toUpperCase()")
                            }
                        }
                    }
                }
            assertSourceFile(
                withBody,
                "com/example/Entry.java",
                """
                package com.example;

                import java.io.Serializable;
                import org.jspecify.annotations.NonNull;

                public record Entry(@NonNull String key) implements Serializable {
                    public String upper() {
                        return key.toUpperCase();
                    }
                }
                """,
            )
        }

        @Test
        fun `escapes Java keyword identifiers and emits native method with throws`() {
            val file =
                javaFile("com.example", "class") {
                    classDecl("class") {
                        body {
                            field(JavaTypes.INT, "default")
                            constructor("class") {
                                param(JavaTypes.INT, "switch")
                            }
                            method("new") {
                                returns<Unit>()
                                param(JavaTypes.BOOLEAN, "final")
                                body {
                                    tryBlock {
                                        ret()
                                    }.catch<RuntimeException>("try") {
                                        stmt("throw try_")
                                    }
                                }
                            }
                            method("open") {
                                modifiers(JavaModifier.PRIVATE, JavaModifier.STATIC, JavaModifier.NATIVE)
                                throws<IOException>()
                            }
                        }
                    }
                }

            assertSourceFile(
                file,
                "com/example/class_.java",
                """
                package com.example;

                import java.io.IOException;

                public class class_ {
                    private int default_;
                    public class_(int switch_) {
                    }
                    public void new_(boolean final_) {
                        try {
                            return;
                        } catch (RuntimeException try_) {
                            throw try_;
                        }
                    }
                    private static native void open() throws IOException;
                }
                """,
            )
        }
    }

    @Nested
    inner class ImportsAndCollisions {
        @Test
        fun `resolves local same-package nested and external collisions independently of order`() {
            val file =
                javaFile("com.example", "Path") {
                    classDecl("Path") {
                        modifiers(JavaModifier.FINAL)
                        body {
                            line("private static final %T OPT =", "java.lang.foreign.Linker.Option")
                            indented(2) {
                                stmt("%1T.critical(%2L)", "java.lang.foreign.Linker.Option", false)
                            }
                            stmt("%T entry = null", Map.Entry::class)
                            stmt("%T nioPath = null", Path::class)
                            stmt("%T otherFirst = null", "com.other.Helper")
                            stmt("%T localSecond = null", "com.example.Helper")
                            stmt("%T a = null", "com.a.Foo")
                            stmt("%T b = null", "com.b.Foo")
                            classDecl("Builder") {
                                body {
                                    field("com.example.Builder", "samePkg")
                                    field("com.other.Builder", "otherPkg")
                                }
                            }
                        }
                    }
                }

            assertSourceFile(
                file,
                "com/example/Path.java",
                """
                package com.example;

                import java.lang.foreign.Linker;
                import java.util.Map;

                final class Path {
                    private static final Linker.Option OPT =
                            Linker.Option.critical(false);
                    Map.Entry entry = null;
                    java.nio.file.Path nioPath = null;
                    com.other.Helper otherFirst = null;
                    Helper localSecond = null;
                    com.a.Foo a = null;
                    com.b.Foo b = null;
                    public class Builder {
                        private com.example.Builder samePkg;
                        private com.other.Builder otherPkg;
                    }
                }
                """,
            )
        }
    }

    @Nested
    inner class CommentsAndAnnotations {
        @Test
        fun `formats file headers sanitized doc comments and annotations inside specs`() {
            val file =
                javaFile("com.example", "QuerySpec") {
                    fileHeader("Line 1\nLine 2")
                    classDecl("QuerySpec") {
                        doc("Matches src/**/*.java", "", "and handles %L")
                        annotation("com.example.Query", "\"LIKE '%foo%'\"")
                    }
                }

            assertSourceFile(
                file,
                "com/example/QuerySpec.java",
                """
                // Line 1
                // Line 2
                package com.example;

                /**
                 * Matches src/** /*.java
                 *
                 * and handles %L
                 */
                @Query("LIKE '%foo%'")
                public class QuerySpec {
                }
                """,
            )
        }
    }

    @Nested
    inner class Validation {
        @Test
        fun `rejects non-last varargParam in methods and missing field type`() {
            val e = JavaEmitter("com.example")
            assertThrows<IllegalArgumentException> {
                e.method("bad") {
                    varargParam<String>("a")
                    param<Int>("b")
                    body {}
                }
            }
            assertThrows<IllegalArgumentException> {
                e.field("NO_TYPE") {}
            }
        }

        @Test
        fun `rejects invalid JavaTypeParam identifier and primitive typeParam bounds`() {
            assertThrows<IllegalArgumentException> {
                JavaTypeParam("1Bad")
            }
            assertThrows<IllegalArgumentException> {
                JavaTypeParam("T", listOf(JavaTypes.INT))
            }
            assertThrows<IllegalArgumentException> {
                JavaEmitter("com.example").classDecl("Bad") {
                    typeParam("T", Int::class)
                }
            }
        }

        @Test
        fun `escapes JLS restricted class and interface type identifiers while preserving member names`() {
            val classFile =
                javaFile("com.example", "var") {
                    classDecl("var") {
                        typeParam("yield")
                        body {
                            field(JavaTypes.INT, "record")
                            constructor("var") {
                                param(JavaTypes.INT, "permits")
                            }
                            method("sealed", JavaTypes.INT) {
                                ret("record")
                            }
                        }
                    }
                }
            assertSourceFile(
                classFile,
                "com/example/var_.java",
                """
                package com.example;

                public class var_<yield_> {
                    private int record;
                    public var_(int permits) {
                    }
                    public int sealed() {
                        return record;
                    }
                }
                """,
            )

            val ifaceFile =
                javaFile("com.example", "yield") {
                    interfaceDecl("yield") {
                        typeParam("permits")
                    }
                }
            assertSourceFile(
                ifaceFile,
                "com/example/yield_.java",
                """
                package com.example;

                public interface yield_<permits_> {
                }
                """,
            )
        }

        @Test
        fun `escapes JLS restricted enum and record type identifiers`() {
            val enumFile =
                javaFile("com.example", "sealed") {
                    enum("sealed") {
                        body { rawLine("A;") }
                    }
                }
            assertSourceFile(
                enumFile,
                "com/example/sealed_.java",
                """
                package com.example;

                public enum sealed_ {
                    A;
                }
                """,
            )

            val recordFile =
                javaFile("com.example", "record") {
                    record("record") {
                        component(JavaTypes.INT, "var")
                    }
                }
            assertSourceFile(
                recordFile,
                "com/example/record_.java",
                """
                package com.example;

                public record record_(int var) {}
                """,
            )
        }

        @Test
        fun `boxes primitive Nullable types and renders reference Nullable without question mark`() {
            val file =
                javaFile("com.example", "Integer") {
                    classDecl("Integer") {
                        body {
                            val rawList = JvmType.parseClassName("java.util.List")
                            field(JavaTypes.INT.nullable, "boxedInt")
                            field(JvmType.ClassName("java.lang", "String").nullable, "nullableStr")
                            field(rawList[JavaTypes.INT.nullable], "ints")
                            field(rawList[JvmType.Wildcard.Out(JavaTypes.INT.nullable)], "wild")
                        }
                    }
                }
            assertSourceFile(
                file,
                "com/example/Integer.java",
                """
                package com.example;

                import java.util.List;

                public class Integer {
                    private java.lang.Integer boxedInt;
                    private String nullableStr;
                    private List<java.lang.Integer> ints;
                    private List<? extends java.lang.Integer> wild;
                }
                """,
            )
        }

        @Test
        fun `validates javaFile className and public top-level type matching`() {
            assertThrows<IllegalArgumentException> {
                javaFile("com.example", "") {}
            }
            assertThrows<IllegalArgumentException> {
                javaFile("com.example", "Foo.java") {}
            }
            assertThrows<IllegalArgumentException> {
                javaFile("com.example", "a/Foo") {}
            }
            assertThrows<IllegalArgumentException> {
                javaFile("com.example", "Foo") {
                    classDecl("Bar")
                }
            }
            assertThrows<IllegalArgumentException> {
                javaFile("com.example", "Foo") {
                    classDecl("Foo")
                    classDecl("Bar")
                }
            }

            val pkgPrivate =
                javaFile("com.example", "Helpers") {
                    classDecl("HelperOne") {
                        modifiers()
                    }
                }
            assertSourceFile(
                pkgPrivate,
                "com/example/Helpers.java",
                """
                package com.example;

                class HelperOne {
                }
                """,
            )

            val pkgInfo =
                javaFile("com.example", "package-info") {
                    doc("Package docs.")
                }
            assertSourceFile(
                pkgInfo,
                "com/example/package-info.java",
                """
                package com.example;

                /**
                 * Package docs.
                 */
                """,
            )
        }
    }
}
