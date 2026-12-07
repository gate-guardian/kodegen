@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.jvm

import dev.gateguardian.kodegen.core.InternalKodegenApi
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

private val validIdentSegments = listOf("Foo_1", "\$bar", "_")

private val invalidIdentSegments = listOf("", "List<String>", "1abc", "a.b")

class JvmTypeTest : FunSpec() {
    init {
        context("identifier validation") {
            withData(nameFn = { "accepts valid identifier segment: $it" }, validIdentSegments) { segment ->
                JvmType.isValidIdentSegment(segment) shouldBe true
            }

            withData(nameFn = { "rejects invalid identifier segment: $it" }, invalidIdentSegments) { segment ->
                JvmType.isValidIdentSegment(segment) shouldBe false
            }
        }

        context("class names") {
            test("parses top-level and nested class names") {
                val linkerOpt = JvmType.parseClassName("java.lang.foreign.Linker.Option")
                linkerOpt.packageName shouldBe "java.lang.foreign"
                linkerOpt.simpleNames shouldBe listOf("Linker", "Option")
                linkerOpt.relativeName shouldBe "Linker.Option"
                linkerOpt.topLevelFqcn shouldBe "java.lang.foreign.Linker"

                val nested = JvmType.ClassName("com.example", "Outer").nested("Inner")
                nested.fqcn shouldBe "com.example.Outer.Inner"

                val defaultPkgNested = JvmType.parseClassName("Outer.Inner")
                defaultPkgNested.packageName shouldBe ""
                defaultPkgNested.simpleNames shouldBe listOf("Outer", "Inner")
                defaultPkgNested.fqcn shouldBe "Outer.Inner"
            }

            test("documents uppercase-boundary heuristic for capitalized package segments") {
                val parsed = JvmType.parseClassName("com.Example.utils.Foo")
                parsed.packageName shouldBe "com"
                parsed.simpleNames shouldBe listOf("Example", "utils", "Foo")

                val explicit = JvmType.ClassName("com.Example.utils", "Foo")
                explicit.packageName shouldBe "com.Example.utils"
                explicit.simpleNames shouldBe listOf("Foo")
            }

            test("rejects generic syntax empty segments and invalid type variables") {
                shouldThrow<IllegalArgumentException> {
                    JvmType.parseClassName("java.util.List<String>")
                }
                shouldThrow<IllegalArgumentException> {
                    JvmType.parseClassName(".Outer.Inner")
                }
                shouldThrow<IllegalArgumentException> {
                    JvmType.parseClassName("com.example.")
                }
                shouldThrow<IllegalArgumentException> {
                    JvmType.ClassName("com.example", "")
                }
                shouldThrow<IllegalArgumentException> {
                    JvmType.typeVar("T<U>")
                }
            }
        }

        context("composed types") {
            test("constructs parameterized nullable array and wildcard types") {
                val list = JvmType.ClassName("java.util", "List")
                val typeVarT = JvmType.typeVar("T")
                val parameterized = list[JvmType.Wildcard.Out(typeVarT)]
                parameterized.raw shouldBe list
                parameterized.args shouldBe listOf(JvmType.Wildcard.Out(typeVarT))

                val nullable = list.nullable as JvmType.Nullable
                nullable.inner shouldBe list

                val array = JvmType.ArrayType(JvmType.Primitive("int"))
                (array.component as JvmType.Primitive).name shouldBe "int"

                JvmType.Wildcard.Star shouldBe JvmType.Wildcard.Star
                JvmType.Wildcard.In(typeVarT).lowerBound shouldBe typeVarT
            }
        }
    }
}
