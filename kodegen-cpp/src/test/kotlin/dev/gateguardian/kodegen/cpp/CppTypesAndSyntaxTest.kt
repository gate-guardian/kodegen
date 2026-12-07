package dev.gateguardian.kodegen.cpp

import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class CppTypesAndSyntaxTest {
    @Nested
    inner class TypeFormatting {
        @Test
        fun `formats modern C++20 types refs pointers and nested STL templates`() {
            val user = CppType.classRef("User", namespace = "app::model", header = "user.hpp")
            assertEquals("const char* p", CppType.formatDeclarator(CppType.CONST_CHAR_PTR, "p"))
            assertEquals(
                "const char *p",
                CppType.formatDeclarator(CppType.CONST_CHAR_PTR, "p", CppPointerStyle.ATTACH_NAME),
            )
            assertEquals("const app::model::User& u", CppType.formatDeclarator(user.constRef, "u"))
            assertEquals("const User& u", CppType.formatDeclarator(user.constRef, "u", currentNamespace = "app::model"))
            assertEquals(
                "const app::model::User &u",
                CppType.formatDeclarator(user.constRef, "u", CppPointerStyle.ATTACH_NAME),
            )
            assertEquals("app::model::User&& u", CppType.formatDeclarator(user.rvalueRef, "u"))
            assertEquals(
                "std::vector<std::optional<app::model::User>>",
                CppType.formatType(CppType.VECTOR[CppType.OPTIONAL[user]]),
            )
            assertEquals(
                "std::span<const std::uint8_t>",
                CppType.formatType(CppType.SPAN[CppType.UINT8.const]),
            )
            assertEquals(
                "std::unique_ptr<app::model::User>",
                CppType.formatType(CppType.UNIQUE_PTR[user]),
            )

            val flags = CppType.enumRef("Flags", namespace = "app::model", header = "flags.hpp")
            assertEquals("app::model::Flags", CppType.formatType(flags))
            assertEquals("Flags", CppType.formatType(flags, currentNamespace = "app::model"))
            assertEquals("Status", CppType.formatType(CppType.opaqueEnum("Status")))

            assertThrows<IllegalArgumentException> {
                CppType.opaqueEnum("Legacy", isScoped = false)
            }
            assertThrows<IllegalArgumentException> {
                CppType.enumRef("Legacy", header = "legacy.hpp", isScoped = false, forwardDeclare = true)
            }
        }
    }

    @Nested
    inner class SyntaxEscaping {
        @ParameterizedTest(name = "[{index}] {0} -> {1}")
        @CsvSource(
            "namespace, namespace_",
            "concept, concept_",
            "co_await, co_await_",
            "normal_id, normal_id",
        )
        fun `escapes C++20 keywords with trailing underscore`(
            input: String,
            expected: String,
        ) {
            assertEquals(expected, CppSyntax.escapeIdent(input))
        }

        @Test
        fun `quotes special and control bytes using octal escapes`() {
            val input =
                buildString {
                    append("""a\b"c""")
                    append('\n')
                    append('\r')
                    append('\t')
                    append('\b')
                    append('\u000c')
                    append('\u0000')
                    append('\u001b')
                }
            assertEquals(
                """"a\\b\"c\n\r\t\b\f\000\033"""",
                CppEmitter().format("%S", input),
            )
        }
    }
}
