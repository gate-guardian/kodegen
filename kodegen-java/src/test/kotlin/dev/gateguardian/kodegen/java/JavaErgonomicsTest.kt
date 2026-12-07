package dev.gateguardian.kodegen.java

import dev.gateguardian.kodegen.core.CodeSnippet
import dev.gateguardian.kodegen.core.joinToSnippet
import dev.gateguardian.kodegen.testing.assertSourceFile
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.io.IOException
import java.sql.SQLException

class JavaErgonomicsTest : FunSpec() {
    init {
        context("ergonomic modifiers and snippets") {
            test("preserves defaults and JLS order for additive modifier shortcuts") {
                val file =
                    javaFile("com.example", "ModifiersDemo") {
                        classDecl("ModifiersDemo") {
                            final()
                            sealed()
                            body {
                                field("CONST_LIST") {
                                    final()
                                    static()
                                    type(JavaTypes.parameterized(List::class, String::class))
                                    val items =
                                        listOf(CodeSnippet.of("%S", "a"), CodeSnippet.of("%S", "b")).joinToSnippet(", ")
                                    init(CodeSnippet.of("%T.of(%C)", List::class, items))
                                }
                                field("flag") {
                                    packagePrivate()
                                    volatile()
                                    type<Boolean>()
                                }
                                constructor("ModifiersDemo") {
                                    private()
                                }
                                method("emptyAction") {
                                    final()
                                    synchronized()
                                    emptyBody()
                                }
                                method("nativeHook") {
                                    native()
                                    throws<IOException>()
                                }
                                method("explicitToAdditive") {
                                    modifiers(JavaModifier.STATIC)
                                    protected()
                                    addModifier(JavaModifier.STRICTFP)
                                    body { ret() }
                                }
                            }
                        }
                    }

                assertSourceFile(
                    file,
                    "com/example/ModifiersDemo.java",
                    """
                    package com.example;

                    import java.io.IOException;
                    import java.util.List;

                    public sealed final class ModifiersDemo {
                        private static final List<String> CONST_LIST = List.of("a", "b");
                        volatile boolean flag;
                        private ModifiersDemo() {}
                        public final synchronized void emptyAction() {}
                        native void nativeHook() throws IOException;
                        protected static strictfp void explicitToAdditive() {
                            return;
                        }
                    }
                    """,
                )

                shouldThrow<IllegalArgumentException> {
                    JavaEmitter("com.example").method("bad") {
                        emptyBody()
                        body {}
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    JavaEmitter("com.example").method("bad") {
                        body {}
                        emptyBody()
                    }
                }
            }
        }

        context("multi-catch and compact empty bodies") {
            test("supports catchMulti and compact empty catch chaining") {
                val file =
                    javaFile("com.example", "CatchDemo") {
                        classDecl("CatchDemo") {
                            body {
                                method("run") {
                                    body {
                                        tryBlock {
                                            stmt("step()")
                                        }.catchMulti(IOException::class, SQLException::class, varName = "try") {
                                            stmt("log(try_)")
                                        }.catchMulti(
                                            "java.lang.Error",
                                            "java.lang.RuntimeException",
                                            varName = "ignored",
                                        ).finallyBlock {
                                            rawStmt("int mod = 10 % 3")
                                        }

                                        tryBlock {
                                            stmt("quiet()")
                                        }.catch<Throwable>("ignored")
                                    }
                                }
                            }
                        }
                        interfaceDecl("Marker") {
                            packagePrivate()
                        }
                        enum("EmptyEnum") {
                            packagePrivate()
                        }
                    }

                assertSourceFile(
                    file,
                    "com/example/CatchDemo.java",
                    """
                    package com.example;

                    import java.io.IOException;
                    import java.sql.SQLException;

                    public class CatchDemo {
                        public void run() {
                            try {
                                step();
                            } catch (IOException | SQLException try_) {
                                log(try_);
                            } catch (Error | RuntimeException ignored) {} finally {
                                int mod = 10 % 3;
                            }
                            try {
                                quiet();
                            } catch (Throwable ignored) {}
                        }
                    }
                    interface Marker {}
                    enum EmptyEnum {}
                    """,
                )

                val e = JavaEmitter("com.example")
                shouldThrow<IllegalArgumentException> {
                    e.tryBlock {}.catchMulti(emptyList()) {}
                }
                shouldThrow<IllegalArgumentException> {
                    e.tryBlock {}.catchMulti(listOf(JavaTypes.INT)) {}
                }
                shouldThrow<IllegalArgumentException> {
                    e.field("bad") {
                        type<Int>()
                        init("1 % 2")
                    }
                }

                val singleListEmitter = JavaEmitter("com.example")
                singleListEmitter
                    .tryBlock {
                        stmt("step()")
                    }.catchMulti(listOf(javaType<IOException>()))
                singleListEmitter.render() shouldBe
                    """
                    package com.example;

                    import java.io.IOException;

                    try {
                        step();
                    } catch (IOException e) {}

                    """.trimIndent()

                val allModsSpec = JavaClassSpec()
                for (mod in JavaModifier.entries) {
                    allModsSpec.addModifier(mod)
                }
                allModsSpec.resolveModifiers(JavaVisibility.PUBLIC).toSet() shouldBe
                    (JavaModifier.entries.toSet() - setOf(JavaModifier.PUBLIC, JavaModifier.PROTECTED))

                val invalidEmitter = JavaEmitter("com.example")
                shouldThrow<IllegalArgumentException> {
                    invalidEmitter.constructor("BadCtor") {
                        doc("should not be emitted")
                        modifiers(JavaModifier.STATIC)
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    invalidEmitter.constructor("BadCtor") {
                        modifiers(JavaModifier.FINAL)
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    invalidEmitter.constructor("BadCtor") {
                        modifiers(JavaModifier.ABSTRACT)
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    invalidEmitter.interfaceDecl("BadInterface") {
                        doc("should not be emitted")
                        modifiers(JavaModifier.FINAL)
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    invalidEmitter.enum("BadEnum") {
                        doc("should not be emitted")
                        modifiers(JavaModifier.FINAL)
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    invalidEmitter.enum("BadEnum") {
                        modifiers(JavaModifier.ABSTRACT)
                    }
                }
                invalidEmitter.render() shouldBe "package com.example;\n\n"

                val nestedStaticEmitter = JavaEmitter("com.example")
                nestedStaticEmitter.classDecl("Outer") {
                    body {
                        interfaceDecl("NestedIface") { static() }
                        enum("NestedEnum") { static() }
                        record("NestedRec") {
                            static()
                            component<Int>("x")
                        }
                    }
                }
                nestedStaticEmitter.render() shouldBe
                    """
                    package com.example;

                    public class Outer {
                        public static interface NestedIface {}
                        public static enum NestedEnum {}
                        public static record NestedRec(int x) {}
                    }

                    """.trimIndent()
            }
        }
    }
}
