package dev.gateguardian.kodegen.kotlin

import dev.gateguardian.kodegen.jvm.JvmType
import dev.gateguardian.kodegen.testing.assertSourceFile
import dev.gateguardian.kodegen.testing.braceEmitterContract
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.file.Path

class KtEmitterTest : FunSpec() {
    init {
        include(
            braceEmitterContract(
                newEmitter = { KtEmitter("") },
                renderEmitter = { it.render() },
                emitDeclaration = { it.classDecl("Demo") { body {} } },
                expectedStatementTerminator = "",
            ),
        )

        context("declarations") {
            test("emits idiomatic data class with spec block reified types and stdlib omission") {
                assertUserModelFile(buildUserModelFile())
            }

            test("emits generics where-clause delegation companion object try-catch and reified varargs") {
                assertAdvancedFile(buildAdvancedFile())
            }
        }

        context("imports and shadowing") {
            test("qualifies shadowed java lang types while keeping AutoCloseable and kotlin types short") {
                val file =
                    ktFile("dev.gateguardian.demo", "ShadowCheck") {
                        function("probe", null) {
                            stmt("val a: %T? = null", java.lang.Deprecated::class)
                            stmt("val b: %T? = null", Deprecated::class)
                            stmt("val c: %T? = null", "java.lang.Object")
                            stmt("val l: %T? = null", "java.lang.Long")
                            stmt("val cl: %T? = null", java.lang.Cloneable::class)
                            stmt("val d: %T? = null", AutoCloseable::class)
                        }
                    }

                assertSourceFile(
                    file,
                    "dev/gateguardian/demo/ShadowCheck.kt",
                    """
                    package dev.gateguardian.demo

                    fun probe() {
                        val a: java.lang.Deprecated? = null
                        val b: Deprecated? = null
                        val c: java.lang.Object? = null
                        val l: java.lang.Long? = null
                        val cl: java.lang.Cloneable? = null
                        val d: AutoCloseable? = null
                    }
                    """,
                )
            }

            test("omits redundant imports for kotlin jvm package symbols like JvmStatic") {
                val file =
                    ktFile("dev.gateguardian.demo", "JvmPlatform") {
                        objectDecl("Helper") {
                            body {
                                function("ping") {
                                    annotate<JvmStatic>()
                                    body {}
                                }
                            }
                        }
                    }

                assertSourceFile(
                    file,
                    "dev/gateguardian/demo/JvmPlatform.kt",
                    """
                    package dev.gateguardian.demo

                    object Helper {
                        @JvmStatic
                        fun ping() {
                        }
                    }
                    """,
                )
            }
        }

        context("comments and annotations") {
            test("formats file headers sanitized kdoc and annotations inside specs") {
                val file =
                    ktFile("dev.gateguardian.demo", "Tagged") {
                        fileHeader("Header line 1\nHeader line 2")
                        classDecl("Tagged") {
                            doc("Covers src/**/*.kt")
                            annotation("dev.gateguardian.other.Tag", "\"100%\"")
                            body {}
                        }
                    }

                assertSourceFile(
                    file,
                    "dev/gateguardian/demo/Tagged.kt",
                    """
                    // Header line 1
                    // Header line 2
                    package dev.gateguardian.demo

                    import dev.gateguardian.other.Tag

                    /**
                     * Covers src/** /*.kt
                     */
                    @Tag("100%")
                    class Tagged {
                    }
                    """,
                )
            }
        }

        context("validation") {
            test("accepts string-based types without overload ambiguity alongside reified helpers") {
                val file =
                    ktFile("dev.gateguardian.demo", "StringTyped") {
                        classDecl("Sub") {
                            superCall("dev.gateguardian.other.Base")
                            superDelegate("dev.gateguardian.other.Svc", "impl")
                            body {
                                valProp("tag", "String")
                                function("accept") {
                                    varargParam("extra", "String")
                                    body {}
                                }
                            }
                        }
                    }

                assertSourceFile(
                    file,
                    "dev/gateguardian/demo/StringTyped.kt",
                    """
                    package dev.gateguardian.demo

                    import dev.gateguardian.other.Base
                    import dev.gateguardian.other.Svc

                    class Sub : Base(), Svc by impl {
                        val tag: String
                        fun accept(vararg extra: String) {
                        }
                    }
                    """,
                )
            }

            test("rejects KtFunSpec with both body and expr") {
                shouldThrow<IllegalArgumentException> {
                    KtEmitter("dev.gateguardian.demo").function("bad") {
                        body {}
                        expr("1")
                    }
                }
                shouldThrow<IllegalArgumentException> {
                    KtEmitter("dev.gateguardian.demo").function("bad") {
                        expr("1")
                        body {}
                    }
                }
            }

            test("rejects empty dataClass and emits bodyless classDecl and interface methods") {
                shouldThrow<IllegalArgumentException> {
                    KtEmitter("dev.gateguardian.demo").dataClass("Empty") {}
                }

                val bodyless =
                    ktFile("dev.gateguardian.demo", "Contracts") {
                        classDecl("MyError") {
                            valParam<String>("msg")
                            superCall("RuntimeException", "msg")
                        }
                        interfaceDecl("Service") {
                            body {
                                function("ping") {
                                    param<String>("in")
                                    returns<Boolean>()
                                }
                                function("handle", null) {
                                    tryBlock {
                                        ret("Unit")
                                    }.catch<Exception>("in") {
                                        stmt("_ = `in`")
                                    }
                                }
                            }
                        }
                    }

                assertSourceFile(
                    bodyless,
                    "dev/gateguardian/demo/Contracts.kt",
                    """
                    package dev.gateguardian.demo

                    class MyError(val msg: String) : RuntimeException(msg)
                    interface Service {
                        fun ping(`in`: String): Boolean
                        fun handle() {
                            try {
                                return Unit
                            } catch (`in`: Exception) {
                                _ = `in`
                            }
                        }
                    }
                    """,
                )
            }

            test("resolves array collisions against java sql Array and local classes") {
                val arraySqlCollision =
                    ktFile("dev.gateguardian.demo", "SqlArrays") {
                        function("probe", null) {
                            valProp("ktArr", ktType<Array<String>>())
                            valProp("sqlArr", "java.sql.Array")
                        }
                    }
                assertSourceFile(
                    arraySqlCollision,
                    "dev/gateguardian/demo/SqlArrays.kt",
                    """
                    package dev.gateguardian.demo

                    fun probe() {
                        val ktArr: Array<String>
                        val sqlArr: java.sql.Array
                    }
                    """,
                )

                val arrayLocalCollision =
                    ktFile("dev.gateguardian.demo", "LocalArrays") {
                        classDecl("Array")
                        classDecl("IntArray")
                        function("probe", null) {
                            valProp("ktArr", ktType<Array<String>>())
                            valProp("ints", JvmType.ArrayType(JvmType.Primitive("int")))
                        }
                    }
                assertSourceFile(
                    arrayLocalCollision,
                    "dev/gateguardian/demo/LocalArrays.kt",
                    """
                    package dev.gateguardian.demo

                    class Array
                    class IntArray
                    fun probe() {
                        val ktArr: kotlin.Array<String>
                        val ints: kotlin.IntArray
                    }
                    """,
                )
            }
        }
    }

    private fun buildUserModelFile() =
        ktFile("dev.gateguardian.demo", "UserModel") {
            fileHeader("GENERATED BY kodegen")
            dataClass("User") {
                doc("Domain user model.")
                valParam<Long>("id")
                valParam<String>("name")
                valParam<List<ByteBuffer>>("in")
                valParam<Path?>("homeDir", defaultValue = "null")
                body {
                    function("hasHome") {
                        returns<Boolean>()
                        expr("homeDir != null")
                    }
                    blankLine()
                    function("describe") {
                        param<String>("prefix")
                        returns<String>()
                        body {
                            ifBlock("homeDir == null") {
                                ret("%S", "none")
                            }.elseBlock {
                                ret("prefix + homeDir.toString()")
                            }
                        }
                    }
                }
            }
        }

    private fun assertUserModelFile(file: dev.gateguardian.kodegen.core.SourceFile) {
        assertSourceFile(
            file,
            "dev/gateguardian/demo/UserModel.kt",
            """
            // GENERATED BY kodegen
            package dev.gateguardian.demo

            import java.nio.ByteBuffer
            import java.nio.file.Path

            /**
             * Domain user model.
             */
            data class User(
                val id: Long,
                val name: String,
                val `in`: List<ByteBuffer>,
                val homeDir: Path? = null,
            ) {
                fun hasHome(): Boolean = homeDir != null

                fun describe(prefix: String): String {
                    if (homeDir == null) {
                        return "none"
                    } else {
                        return prefix + homeDir.toString()
                    }
                }
            }
            """,
        )
    }

    private fun buildAdvancedFile() =
        ktFile("dev.gateguardian.demo", "Advanced") {
            classDecl("Advanced") {
                typeParam(
                    "T",
                    KtTypes.COMPARABLE,
                    KtTypes.parse("java.io.Serializable"),
                    variance = KtVariance.OUT,
                )
                valParam("count", "Int", defaultValue = "n % 2")
                varParam("raw", "IntArray")
                superCall("dev.gateguardian.other.Base", "%S", "id")
                superType<Closeable>()
                superDelegate(
                    "dev.gateguardian.other.Service",
                    "%T()",
                    KtTypes.parse("dev.gateguardian.other.DefaultService"),
                )
                body {
                    emitAdvancedMembers()
                }
            }
        }

    private fun assertAdvancedFile(file: dev.gateguardian.kodegen.core.SourceFile) {
        assertSourceFile(
            file,
            "dev/gateguardian/demo/Advanced.kt",
            """
            package dev.gateguardian.demo

            import dev.gateguardian.other.Base
            import dev.gateguardian.other.DefaultService
            import dev.gateguardian.other.Service
            import java.io.Closeable
            import java.io.Serializable

            class Advanced<out T>(val count: Int = n % 2, var raw: IntArray) : Base("id"), Closeable, Service by DefaultService() where T : Comparable, T : Serializable {
                interface Contract {
                    fun ping(): Boolean = true
                }
                object Defaults {
                    /**
                     * Empty sentinel.
                     */
                    val EMPTY: String = ""
                }
                companion object {
                    var enabled: Boolean = true
                }
                inline fun <reified R : Number> `100% check`(items: Array<String>, vararg extra: String): String {
                    try {
                        return "Outer\${'$'}Inner \${'$'}{x}\u000c"
                    } catch (ex: IllegalStateException) {
                        throw ex
                    } finally {
                        done()
                    }
                }
            }
            """,
        )
    }

    private fun KtEmitter.emitAdvancedMembers() {
        interfaceDecl("Contract") {
            body {
                function("ping") {
                    returns<Boolean>()
                    expr("true")
                }
            }
        }
        objectDecl("Defaults") {
            body {
                valProp("EMPTY") {
                    doc("Empty sentinel.")
                    type<String>()
                    init("%S", "")
                }
            }
        }
        companionObject {
            varProp("enabled", KtTypes.BOOLEAN, "true")
        }
        function("`100% check`") {
            modifiers(KtModifier.INLINE)
            reifiedTypeParam("R", Number::class)
            param<Array<String>>("items")
            varargParam<String>("extra")
            returns<String>()
            body {
                tryBlock {
                    ret("%S", "Outer\$Inner \${x}\u000c")
                }.catch<IllegalStateException>("ex") {
                    stmt("throw ex")
                }.finallyBlock {
                    stmt("done()")
                }
            }
        }
    }
}
