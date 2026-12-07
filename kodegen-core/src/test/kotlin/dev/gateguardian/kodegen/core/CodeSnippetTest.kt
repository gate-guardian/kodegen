package dev.gateguardian.kodegen.core

import dev.gateguardian.kodegen.testing.assertSourceEquals
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class CodeSnippetTest : FunSpec() {
    init {
        context("construction and composition") {
            test("EMPTY and blank constructors report emptiness accurately") {
                CodeSnippet.EMPTY.isEmpty() shouldBe true
                CodeSnippet.EMPTY.isNotEmpty() shouldBe false
                CodeSnippet.raw("").isEmpty() shouldBe true
                CodeSnippet.of("").isEmpty() shouldBe true
                codeSnippet {}.isEmpty() shouldBe true
                emptyList<CodeSnippet>().joinToSnippet(", ").isEmpty() shouldBe true
            }

            test("raw and joinToSnippet never parse percent characters in literals or separators") {
                val joined =
                    listOf(
                        CodeSnippet.raw("a % b"),
                        CodeSnippet.of("%L", "c"),
                    ).joinToSnippet(separator = " % ", prefix = "(", suffix = ")")

                val e = TestBraceEmitter()
                e.stmt(joined)
                assertSourceEquals("(a % b % c);", e.render())
            }

            test("composes positional outer templates with relative inner snippets without conflict") {
                val arg1 = CodeSnippet.of("%T.class", "java.lang.String")
                val arg2 = CodeSnippet.of("%T.class", "java.nio.ByteBuffer")
                val argsList = listOf(arg1, arg2).joinToSnippet(", ")
                val descriptor = CodeSnippet.of("%T.of(%C)", "java.lang.foreign.FunctionDescriptor", argsList)

                val e = TestBraceEmitter()
                e.stmt("%1T mh = %1T.lookup(%2C, %3S)", "java.lang.invoke.MethodHandle", descriptor, "open")

                assertSourceEquals(
                    """
                    use java.lang.String
                    use java.lang.foreign.FunctionDescriptor
                    use java.lang.invoke.MethodHandle
                    use java.nio.ByteBuffer

                    MethodHandle mh = MethodHandle.lookup(FunctionDescriptor.of(String.class, ByteBuffer.class), "open");
                    """,
                    e.render(),
                )
            }

            test("codeSnippet builder mixes add, addRaw, and nested snippets") {
                val inner = CodeSnippet.of("%T", "pkg.Foo")
                val built =
                    codeSnippet {
                        add("%1L(%2C, %1L)", "call", inner)
                        addRaw(" % 2")
                    }
                val e = TestBraceEmitter()
                e.emit(built).line()
                e.line(CodeSnippet.raw("done"))
                e.ret(CodeSnippet.of("%T.of(%S)", "pkg.Box", "ok"))

                assertSourceEquals(
                    """
                    use pkg.Box
                    use pkg.Foo

                    call(Foo, call) % 2
                    done
                    return Box.of("ok");
                    """,
                    e.render(),
                )
            }

            test("supports CodeSnippet overloads on control flow blocks and chain") {
                val e = TestBraceEmitter()
                e
                    .ifBlock(CodeSnippet.of("%T.check(%L)", "pkg.Guard", "x")) {
                        ret(CodeSnippet.of("%L", 1))
                    }.elseIf(CodeSnippet.of("%T.ready()", "pkg.Guard")) {
                        ret(CodeSnippet.of("%L", 2))
                    }.chain(CodeSnippet.of("catch (%T ex)", "pkg.Failure")) {
                        stmt("throw ex")
                    }.chainEmpty(CodeSnippet.of("finally"))

                assertSourceEquals(
                    """
                    use pkg.Failure
                    use pkg.Guard

                    if (Guard.check(x)) {
                        return 1;
                    } else if (Guard.ready()) {
                        return 2;
                    } catch (Failure ex) {
                        throw ex;
                    } finally {}
                    """,
                    e.render(),
                )
            }

            test("format() expands %C without symbols and rejects %C containing %T") {
                val e = TestBraceEmitter()
                val nested = CodeSnippet.of("%L + %S", 1, "hi")
                e.format("wrap(%C)", nested) shouldBe """wrap(1 + "hi")"""

                val withSym = CodeSnippet.of("%T", "pkg.Foo")
                shouldThrow<IllegalArgumentException> {
                    e.format("wrap(%C)", withSym)
                }.message!! shouldContain "%T"
            }

            test("prepareChain reports readable snippet preview and joinToSnippet keeps EMPTY positions") {
                val e = TestBraceEmitter()
                e.ifBlock("ok") { stmt("a()") }
                e.stmt("gap()")
                val chainEx =
                    shouldThrow<IllegalStateException> {
                        e.chain(CodeSnippet.of("catch (%T ex)", "pkg.Ex")) {}
                    }
                chainEx.message!! shouldContain "catch (%T ex)"

                val emptyChainEx =
                    shouldThrow<IllegalStateException> {
                        e.chainEmpty(CodeSnippet.EMPTY)
                    }
                emptyChainEx.message!! shouldContain "<empty snippet>"

                val items = listOf(CodeSnippet.of("%L", "a"), CodeSnippet.EMPTY, CodeSnippet.of("%L", "b"))
                val out = TestBraceEmitter()
                out.stmt("raw: %C", items.joinToSnippet(", "))
                out.stmt("filtered: %C", items.filter(CodeSnippet::isNotEmpty).joinToSnippet(", "))
                assertSourceEquals(
                    """
                    raw: a, , b;
                    filtered: a, b;
                    """,
                    out.render(),
                )
            }
        }

        context("eager validation") {
            test("rejects malformed snippet templates and non-CodeSnippet arguments for %C at construction time") {
                shouldThrow<IllegalArgumentException> {
                    CodeSnippet.of("%C", "not a snippet")
                }.message!! shouldContain "%C"

                shouldThrow<IllegalArgumentException> {
                    CodeSnippet.of("%1L %L", "a", "b")
                }

                shouldThrow<IllegalArgumentException> {
                    CodeSnippet.of("a % b")
                }.message!! shouldContain "%%"
            }

            test("equality and hashCode reflect segment structure") {
                val a = CodeSnippet.of("%L", 1)
                val b = CodeSnippet.of("%L", 1)
                val c = CodeSnippet.raw("1")
                (a == b) shouldBe true
                a.hashCode() shouldBe b.hashCode()
                (a == c) shouldBe false
            }
        }
    }
}
