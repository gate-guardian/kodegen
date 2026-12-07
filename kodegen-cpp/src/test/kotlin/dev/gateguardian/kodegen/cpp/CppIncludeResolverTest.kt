package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.core.SymbolRef
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private object CIncludeTestHelper {
    fun newHeaderResolver(): CppIncludeResolver = CppIncludeResolver(selfHeader = "user.hpp", isHeaderFile = true)
}

class CppIncludeResolverTest : FunSpec() {
    init {
        context("header mode") {
            test("groups forward declarations by namespace and drops when included by value") {
                val profile = CppType.classRef("Profile", namespace = "app::core", header = "profile.hpp")
                val node = CppType.structRef("Node", namespace = "app::core", header = "node.hpp")
                val meta = CppType.structRef("Meta", namespace = "", header = "meta.hpp")

                val resolver = CIncludeTestHelper.newHeaderResolver()
                resolver.record(CppType.VECTOR[CppType.UINT8])
                resolver.record(profile.constRef)
                resolver.record(node.ptr)
                resolver.record(meta)
                resolver.record(meta.ptr)
                resolver.finalizeResolution()

                val out = StringBuilder()
                resolver.emitHeader(out)
                out.toString() shouldBe
                    """
                    #include <cstdint>
                    #include <vector>
                    #include "meta.hpp"

                    namespace app::core {
                        struct Node;
                        class Profile;
                    }


                    """.trimIndent()
            }

            test("suppresses local class and self-header references") {
                val resolver =
                    CppIncludeResolver(selfHeader = "user.hpp", isHeaderFile = true, currentNamespace = "app")
                resolver.registerLocalClass("User")
                resolver.record(CppType.classRef("User", namespace = "app", header = "other.hpp").ptr)
                resolver.record(CppType.classRef("Helper", namespace = "app", header = "user.hpp").constRef)
                resolver.finalizeResolution()

                val out = StringBuilder()
                resolver.emitHeader(out)
                out.toString() shouldBe ""
            }

            test("emits forward declarations for explicit opaqueClass and opaqueStruct") {
                val resolver = CppIncludeResolver(selfHeader = "api.hpp", isHeaderFile = true)
                resolver.record(CppType.opaqueClass("Impl", namespace = "app::detail").ptr)
                resolver.record(CppType.opaqueStruct("Ctx").constRef)
                resolver.record(CppType.classRef("Manual").ptr)
                resolver.finalizeResolution()

                val out = StringBuilder()
                resolver.emitHeader(out)
                out.toString() shouldBe
                    """
                    struct Ctx;
                    namespace app::detail {
                        class Impl;
                    }


                    """.trimIndent()
            }

            test("includes EnumRef headers by default") {
                val defaultEnum = CppType.enumRef("DefaultMode", namespace = "app::core", header = "mode.hpp")
                val defaultResolver = CIncludeTestHelper.newHeaderResolver()
                defaultResolver.record(defaultEnum)
                defaultResolver.record(defaultEnum.constRef)
                defaultResolver.finalizeResolution()
                val defaultOut = StringBuilder()
                defaultResolver.emitHeader(defaultOut)
                defaultOut.toString() shouldBe
                    """
                    #include "mode.hpp"


                    """.trimIndent()
            }

            test("emits opaque enum forward declarations when opted in") {
                val resolver = CIncludeTestHelper.newHeaderResolver()
                val scopedDefault = CppType.opaqueEnum("Flags", namespace = "app::core")
                val scopedUint8 =
                    CppType.enumRef(
                        name = "Code",
                        namespace = "app::core",
                        header = "code.hpp",
                        underlyingType = CppType.UINT8,
                        forwardDeclare = true,
                    )
                val unscopedInt =
                    CppType.opaqueEnum(
                        name = "Legacy",
                        isScoped = false,
                        underlyingType = CppType.INT,
                    )
                val droppedEnum =
                    CppType.enumRef(
                        name = "Dropped",
                        namespace = "app::other",
                        header = "dropped.hpp",
                        underlyingType = CppType.INT64,
                        forwardDeclare = true,
                    )

                resolver.record(scopedDefault)
                resolver.record(scopedUint8.constRef)
                resolver.record(unscopedInt)
                resolver.record(droppedEnum.ptr)
                resolver.addLocalHeader("dropped.hpp")
                resolver.finalizeResolution()

                val out = StringBuilder()
                resolver.emitHeader(out)
                out.toString() shouldBe
                    """
                    #include <cstdint>
                    #include "dropped.hpp"

                    enum Legacy : int;
                    namespace app::core {
                        enum class Code : std::uint8_t;
                        enum class Flags;
                    }


                    """.trimIndent()
            }

            test("does not emit underlyingType header when enum forward decl is dropped and includes in source") {
                val headerResolver = CIncludeTestHelper.newHeaderResolver()
                headerResolver.registerLocalClass("LocalEnum", namespace = "app")
                val localExternal =
                    CppType.enumRef(
                        name = "LocalEnum",
                        namespace = "app",
                        header = "ext.hpp",
                        underlyingType = CppType.UINT8,
                        forwardDeclare = true,
                    )
                headerResolver.record(localExternal)
                headerResolver.finalizeResolution()
                val headerOut = StringBuilder()
                headerResolver.emitHeader(headerOut)
                headerOut.toString() shouldBe ""

                val sourceResolver = CppIncludeResolver(selfHeader = "api/user.hpp", isHeaderFile = false)
                sourceResolver.record(
                    CppType.enumRef(
                        name = "Code",
                        namespace = "app",
                        header = "code.hpp",
                        underlyingType = CppType.UINT8,
                        forwardDeclare = true,
                    ),
                )
                sourceResolver.finalizeResolution()
                val sourceOut = StringBuilder()
                sourceResolver.emitHeader(sourceOut)
                sourceOut.toString() shouldBe
                    """
                    #include "api/user.hpp"
                    #include "code.hpp"


                    """.trimIndent()
            }
        }

        context("source mode") {
            test("emits self-header first followed by sorted system and local headers") {
                val resolver = CppIncludeResolver(selfHeader = "api/user.hpp", isHeaderFile = false)
                resolver.record(CppType.STRING_VIEW)
                resolver.record(CppType.UINT64)
                resolver.record(CppType.classRef("Profile", namespace = "app", header = "profile.hpp").constRef)
                resolver.finalizeResolution()

                val out = StringBuilder()
                resolver.emitHeader(out)
                out.toString() shouldBe
                    """
                    #include "api/user.hpp"
                    #include <cstdint>
                    #include <string_view>
                    #include "profile.hpp"


                    """.trimIndent()
            }

            test("rejects non-CppType SymbolRef and blank header or class names") {
                val resolver = CppIncludeResolver()
                val foreign = object : SymbolRef {}
                shouldThrow<IllegalArgumentException> {
                    resolver.record(foreign)
                }
                shouldThrow<IllegalArgumentException> { resolver.registerLocalClass(" ") }
                shouldThrow<IllegalArgumentException> { resolver.addSystemHeader("") }
                shouldThrow<IllegalArgumentException> { resolver.addLocalHeader("  ") }
            }
        }
    }
}
