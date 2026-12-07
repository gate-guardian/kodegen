package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.core.CodeSnippet
import dev.gateguardian.kodegen.core.joinToSnippet
import dev.gateguardian.kodegen.testing.assertSourceFile
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class KtErgonomicsTest : FunSpec() {
    init {
        context("ergonomic modifiers and snippets") {
            test("orders additive modifier shortcuts canonically and supports CodeSnippet specs") {
                val file =
                    ktFile("dev.gateguardian.demo", "Shortcuts") {
                        classDecl("Base") {
                            open()
                            internal()
                            valParam<String>("name")
                        }
                        dataClass("Record") {
                            internal()
                            valParam<Int>("id")
                            body {
                                valProp("TAGS") {
                                    private()
                                    val items =
                                        listOf(CodeSnippet.of("%S", "a"), CodeSnippet.of("%S", "b")).joinToSnippet(", ")
                                    init(CodeSnippet.of("listOf(%C)", items))
                                }
                            }
                        }
                        classDecl("Child") {
                            final()
                            superCall("Base", CodeSnippet.of("%S", "child"))
                            body {
                                function("ping") {
                                    suspend()
                                    inline()
                                    private()
                                    returns<Int>()
                                    expr(CodeSnippet.of("%L + %L", 1, 2))
                                }
                                function("explicitThenAdditive") {
                                    modifiers(KtModifier.SUSPEND)
                                    internal()
                                    addModifier(KtModifier.OPERATOR)
                                    body {}
                                }
                                function("compactEmpty") {
                                    emptyBody()
                                }
                                function("tryCompactCatch") {
                                    body {
                                        tryBlock {
                                            stmt("risky()")
                                        }.catch<IllegalArgumentException>("_").finallyBlock {
                                            stmt("cleanup()")
                                        }
                                    }
                                }
                            }
                        }
                    }

                assertSourceFile(
                    file,
                    "dev/gateguardian/demo/Shortcuts.kt",
                    """
                    package dev.gateguardian.demo

                    internal open class Base(val name: String)
                    internal data class Record(val id: Int) {
                        private val TAGS = listOf("a", "b")
                    }
                    final class Child : Base("child") {
                        private suspend inline fun ping(): Int = 1 + 2
                        internal suspend operator fun explicitThenAdditive() {
                        }
                        fun compactEmpty() {}
                        fun tryCompactCatch() {
                            try {
                                risky()
                            } catch (_: IllegalArgumentException) {} finally {
                                cleanup()
                            }
                        }
                    }
                    """,
                )
            }
        }

        context("spec validation") {
            test("validates data class modifiers and full Kotlin modifier table") {
                val allModsSpec = KtClassSpec()
                for (mod in KtModifier.entries) {
                    allModsSpec.addModifier(mod)
                }
                allModsSpec.resolveModifiers().toSet() shouldBe
                    (KtModifier.entries.toSet() - setOf(KtModifier.PUBLIC, KtModifier.PROTECTED, KtModifier.PRIVATE))

                val e = KtEmitter("dev.gateguardian.demo")
                shouldThrow<IllegalArgumentException> {
                    e.classDecl("EmptyData") {
                        doc("should not be emitted")
                        modifiers(KtModifier.DATA)
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    e.classDecl("BareParamData") {
                        modifiers(KtModifier.DATA)
                        param<Int>("x")
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    e.dataClass("ForbiddenOpen") {
                        doc("should not be emitted")
                        modifiers(KtModifier.OPEN)
                        valParam<Int>("id")
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    e.dataClass("ForbiddenSealed") {
                        addModifier(KtModifier.SEALED)
                        valParam<Int>("id")
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    e.classDecl("AbstractData") {
                        doc("should not be emitted")
                        modifiers(KtModifier.DATA, KtModifier.ABSTRACT)
                        valParam<Int>("id")
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    validateClassModifiers(
                        "VarargData",
                        listOf(KtModifier.DATA),
                        listOf(KtParam("xs", KtTypes.INT, propKind = KtPropKind.VAL, isVararg = true)),
                    )
                }
                e.render() shouldBe "package dev.gateguardian.demo\n\n"

                e.classDecl("ExplicitData") {
                    modifiers(KtModifier.PUBLIC, KtModifier.DATA)
                    valParam<Int>("id")
                }
                e.render() shouldBe
                    """
                    package dev.gateguardian.demo

                    public data class ExplicitData(val id: Int)

                    """.trimIndent()
            }

            test("validates const/lateinit properties and emptyBody conflicts") {
                val e = KtEmitter("dev.gateguardian.demo")
                shouldThrow<IllegalArgumentException> {
                    e.varProp("BAD_CONST") {
                        doc("should not be emitted")
                        modifiers(KtModifier.CONST)
                        type<Int>()
                        init("1")
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    e.valProp("NO_INIT_CONST") {
                        const()
                        type<Int>()
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    e.valProp("BAD_LATEINIT") {
                        modifiers(KtModifier.LATEINIT)
                        type<String>()
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    e.varProp("INIT_LATEINIT") {
                        lateinit()
                        type<String>()
                        init("%S", "x")
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    e.varProp("RAW_CONST", KtTypes.INT, "1", listOf(KtModifier.CONST))
                }
                shouldThrow<IllegalArgumentException> {
                    e.valProp("RAW_LATEINIT", KtTypes.STRING, null, listOf(KtModifier.LATEINIT))
                }
                shouldThrow<IllegalArgumentException> {
                    e.function("bad1") {
                        emptyBody()
                        body {}
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    e.function("bad2") {
                        body {}
                        emptyBody()
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    e.function("bad3") {
                        emptyBody()
                        expr("1")
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    e.function("bad4") {
                        expr("1")
                        emptyBody()
                    }
                }
                e.render() shouldBe "package dev.gateguardian.demo\n\n"
            }
        }
    }
}
