package dev.gateguardian.kodegen.cpp

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

private val keywordEscapeCases =
    mapOf(
        "namespace" to "namespace_",
        "concept" to "concept_",
        "co_await" to "co_await_",
        "normal_id" to "normal_id",
    )

class CppTypesAndSyntaxTest : FunSpec() {
    init {
        context("type formatting") {
            test("formats modern C++20 types refs pointers and nested STL templates") {
                val user = CppType.classRef("User", namespace = "app::model", header = "user.hpp")
                CppType.formatDeclarator(CppType.CONST_CHAR_PTR, "p") shouldBe "const char* p"
                CppType.formatDeclarator(CppType.CONST_CHAR_PTR, "p", CppPointerStyle.ATTACH_NAME) shouldBe
                    "const char *p"
                CppType.formatDeclarator(user.constRef, "u") shouldBe "const app::model::User& u"
                CppType.formatDeclarator(user.constRef, "u", currentNamespace = "app::model") shouldBe
                    "const User& u"
                CppType.formatDeclarator(user.constRef, "u", CppPointerStyle.ATTACH_NAME) shouldBe
                    "const app::model::User &u"
                CppType.formatDeclarator(user.rvalueRef, "u") shouldBe "app::model::User&& u"
                CppType.formatType(CppType.VECTOR[CppType.OPTIONAL[user]]) shouldBe
                    "std::vector<std::optional<app::model::User>>"
                CppType.formatType(CppType.SPAN[CppType.UINT8.const]) shouldBe
                    "std::span<const std::uint8_t>"
                CppType.formatType(CppType.UNIQUE_PTR[user]) shouldBe
                    "std::unique_ptr<app::model::User>"

                val flags = CppType.enumRef("Flags", namespace = "app::model", header = "flags.hpp")
                CppType.formatType(flags) shouldBe "app::model::Flags"
                CppType.formatType(flags, currentNamespace = "app::model") shouldBe "Flags"
                CppType.formatType(CppType.opaqueEnum("Status")) shouldBe "Status"

                shouldThrow<IllegalArgumentException> {
                    CppType.opaqueEnum("Legacy", isScoped = false)
                }
                shouldThrow<IllegalArgumentException> {
                    CppType.enumRef("Legacy", header = "legacy.hpp", isScoped = false, forwardDeclare = true)
                }
            }
        }

        context("syntax escaping") {
            withData(
                nameFn = { "escapes C++20 keyword with trailing underscore: ${it.key} -> ${it.value}" },
                keywordEscapeCases.entries.toList(),
            ) { case ->
                CppSyntax.escapeIdent(case.key) shouldBe case.value
            }

            test("quotes special and control bytes using octal escapes") {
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
                CppEmitter().format("%S", input) shouldBe """"a\\b\"c\n\r\t\b\f\000\033""""
            }
        }
    }
}
