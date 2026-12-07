package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.testing.BraceEmitterContract
import dev.gateguardian.kodegen.testing.assertSourceFile
import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class CppEmitterTest {
    @Nested
    internal inner class Contract : BraceEmitterContract<CppEmitter> {
        override fun newEmitter(): CppEmitter = CppEmitter()

        override fun renderEmitter(emitter: CppEmitter): String = emitter.render()

        override fun emitDeclaration(emitter: CppEmitter) {
            emitter.function("demo", CppType.VOID) {}
        }

        override val expectedStatementTerminator: String = ";"
    }

    @Nested
    inner class FreeFormAndClasses {
        @Test
        fun `emits namespace enum class using alias RAII class and try-catch`() {
            val file =
                cppFile("include/codec.hpp") {
                    requireSystemHeader("utility")
                    includeGuard("APP_CODEC_HPP") {
                        namespace("app::codec") {
                            emitCodecDeclarations()
                        }
                    }
                }

            assertCodecHeader(file)
        }

        @Test
        fun `wraps cppFile in namespace when non-empty matching cppHeader and cppUnit`() {
            val user = CppType.classRef("User", namespace = "app::core")
            val file =
                cppFile("src/service.cpp", namespace = "app::core") {
                    fileHeader("Generated service")
                    function("make_user", user) {
                        ret("User{}")
                    }
                }

            assertSourceFile(
                file,
                "src/service.cpp",
                """
                // Generated service

                namespace app::core {

                    User make_user() {
                        return User{};
                    }

                } // namespace app::core
                """,
            )
        }

        private fun CppEmitter.emitCodecDeclarations() {
            usingAlias("ByteSpan", CppType.SPAN[CppType.UINT8.const])
            blankLine()
            enum("Status") {
                doc("Codec result code.")
                underlying(CppType.UINT8)
                entry("Ok", 0)
                entry("Invalid", 1)
            }
            blankLine()
            classDecl("Buffer") {
                doc("Owned byte buffer.")
                final()
                body {
                    publicSection {
                        constructor("Buffer") { defaulted() }
                        constructor("Buffer") {
                            explicit()
                            noexcept()
                            param(CppType.VECTOR[CppType.UINT8], "data")
                            memberInit("data_", "std::move(data)")
                            body {}
                        }
                        function("decode") {
                            nodiscard()
                            const()
                            returns("Status")
                            param(CppType.SPAN[CppType.UINT8.const], "input")
                            body {
                                tryBlock {
                                    stmt("parse(input)")
                                    ret("Status::Ok")
                                }.catch("std::exception&", "ex") {
                                    stmt("(void)ex")
                                    ret("Status::Invalid")
                                }.catchAll { ret("Status::Invalid") }
                            }
                        }
                    }
                    privateSection {
                        field(CppType.VECTOR[CppType.UINT8], "data_", "{}")
                    }
                }
            }
        }

        private fun assertCodecHeader(file: dev.gateguardian.kodegen.core.SourceFile) {
            assertSourceFile(
                file,
                "include/codec.hpp",
                """
                #include <cstdint>
                #include <span>
                #include <utility>
                #include <vector>

                #ifndef APP_CODEC_HPP
                #define APP_CODEC_HPP

                namespace app::codec {
                    using ByteSpan = std::span<const std::uint8_t>;

                    /// Codec result code.
                    enum class Status : std::uint8_t {
                        Ok = 0,
                        Invalid = 1
                    };

                    /// Owned byte buffer.
                    class Buffer final {
                    public:
                        Buffer() = default;
                        explicit Buffer(std::vector<std::uint8_t> data) noexcept : data_(std::move(data)) {
                        }
                        [[nodiscard]] Status decode(std::span<const std::uint8_t> input) const {
                            try {
                                parse(input);
                                return Status::Ok;
                            } catch (std::exception& ex) {
                                (void)ex;
                                return Status::Invalid;
                            } catch (...) {
                                return Status::Invalid;
                            }
                        }
                    private:
                        std::vector<std::uint8_t> data_ = {};
                    };
                } // namespace app::codec

                #endif // APP_CODEC_HPP
                """,
            )
        }

        @Test
        fun `escapes C++ keywords consistently across classes ctors methods params and ATTACH_NAME return`() {
            val file =
                cppFile("include/kw.hpp", pointerStyle = CppPointerStyle.ATTACH_NAME) {
                    namespace("app::new") {
                        enum("enum") { entry("default", 0) }
                        classDecl("new") {
                            body {
                                publicSection {
                                    constructor("new") { param(CppType.INT, "class") }
                                    function("operator==") {
                                        const()
                                        returns(CppType.BOOL)
                                        param(CppType.classRef("new_").constRef, "other")
                                        body { ret("true") }
                                    }
                                    function("name", CppType.CONST_CHAR_PTR) { ret("nullptr") }
                                }
                            }
                        }
                    }
                    constructorDef("new") {
                        param(CppType.INT, "class")
                        memberInit("switch", "class_")
                        body {}
                    }
                    methodDef("new", "delete") {
                        returns(CppType.CONST_CHAR_PTR)
                        body { ret("nullptr") }
                    }
                }

            assertSourceFile(
                file,
                "include/kw.hpp",
                """
                namespace app::new_ {
                    enum class enum_ {
                        default_ = 0
                    };
                    class new_ {
                    public:
                        new_(int class_);
                        bool operator==(const new_ &other) const {
                            return true;
                        }
                        const char *name() {
                            return nullptr;
                        }
                    };
                } // namespace app::new_
                new_::new_(int class_) : switch_(class_) {
                }
                const char *new_::delete_() {
                    return nullptr;
                }
                """,
            )
        }

        @Test
        fun `rejects conflicting defaulted deleted memberInit and body on constructors`() {
            val e = CppEmitter()
            assertThrows<IllegalArgumentException> {
                e.constructor("Box") {
                    defaulted()
                    deleted()
                }
            }
            assertThrows<IllegalArgumentException> {
                e.constructor("Box") {
                    defaulted()
                    body {}
                }
            }
            assertThrows<IllegalArgumentException> {
                e.constructor("Box") {
                    defaulted()
                    memberInit("x", "0")
                }
            }
            assertThrows<IllegalArgumentException> {
                e.constructor("Box") {
                    deleted()
                    body {}
                }
            }
            assertThrows<IllegalArgumentException> {
                e.constructorDef("Box") {
                    defaulted()
                    body {}
                }
            }
            assertThrows<IllegalArgumentException> {
                e.constructor("Box") {
                    memberInit("x", "0")
                }
            }
        }

        @Test
        fun `tracks namespace scope for symbol qualification and emits constructorDef and methodDef docs`() {
            val file =
                cppFile("include/scoped.hpp", isHeaderFile = true) {
                    fileHeader("Scoped C++ header")
                    namespace("app::new") {
                        classDecl("Box")
                        function("make", CppType.classRef("Box", namespace = "app::new_")) {
                            ret("Box{}")
                        }
                        namespace("inner") {
                            function("useOuter", CppType.classRef("Box", namespace = "app::new_")) {
                                ret("app::new_::Box{}")
                            }
                        }
                    }
                    constructorDef("Box") {
                        doc("Out-of-line ctor.")
                        body {}
                    }
                    methodDef("Box", "ping") {
                        doc("Out-of-line method.")
                        body {}
                    }
                }

            assertSourceFile(
                file,
                "include/scoped.hpp",
                """
                // Scoped C++ header

                namespace app::new_ {
                    class Box {
                    };
                    Box make() {
                        return Box{};
                    }
                    namespace inner {
                        app::new_::Box useOuter() {
                            return app::new_::Box{};
                        }
                    } // namespace inner
                } // namespace app::new_
                /// Out-of-line ctor.
                Box::Box() {
                }
                /// Out-of-line method.
                void Box::ping() {
                }
                """,
            )
        }
    }
}
