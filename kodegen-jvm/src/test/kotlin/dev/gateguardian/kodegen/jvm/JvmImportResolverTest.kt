package dev.gateguardian.kodegen.jvm

import dev.gateguardian.kodegen.testing.renderedHeader
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private object TestJvmDialect : JvmDialect {
    override val implicitPackages: Set<String> = setOf("rt", "java.lang")
    override val importTerminator: String = ";"

    override fun isShadowedByImplicit(candidate: JvmType.ClassName): Boolean =
        candidate.packageName == "java.lang" && candidate.topLevelSimpleName == "Deprecated"

    override fun implicitPriority(candidate: JvmType.ClassName): Int = if (candidate.packageName == "rt") 0 else 1

    override fun renderArray(
        component: JvmType,
        render: (JvmType) -> String,
    ): String = "${render(component)}[]"

    override fun renderNullable(
        inner: JvmType,
        render: (JvmType) -> String,
    ): String = "${render(inner)}?"

    override fun renderWildcard(
        wildcard: JvmType.Wildcard,
        render: (JvmType) -> String,
    ): String =
        when (wildcard) {
            JvmType.Wildcard.Star -> "*"
            is JvmType.Wildcard.Out -> "out ${render(wildcard.upperBound)}"
            is JvmType.Wildcard.In -> "in ${render(wildcard.lowerBound)}"
        }
}

class JvmImportResolverTest : FunSpec() {
    init {
        context("collision resolution") {
            test("honors dialect priorities local shadowing and collision qualification") {
                val resolver =
                    JvmImportResolver(
                        currentPackage = "com.app",
                        dialect = TestJvmDialect,
                    )
                resolver.registerLocalType("Local")
                resolver.registerNestedLocalType("Nested")

                val extLocal = JvmType.parseClassName("com.other.Local")
                val samePkgNested = JvmType.parseClassName("com.app.Nested")
                val extNested = JvmType.parseClassName("com.other.Nested")
                val javaDep = JvmType.parseClassName("java.lang.Deprecated")
                val rtDep = JvmType.parseClassName("rt.Deprecated")
                val extList = JvmType.parseClassName("java.util.List")
                val fooA = JvmType.parseClassName("com.a.Foo")
                val fooB = JvmType.parseClassName("com.b.Foo")

                val parameterized = extList[JvmType.Wildcard.Out(JvmType.typeVar("T"))]

                listOf(extLocal, samePkgNested, extNested, javaDep, rtDep, parameterized, fooA, fooB)
                    .forEach(resolver::record)
                resolver.finalizeResolution()

                val header = resolver.renderedHeader()
                header shouldBe "import java.util.List;\n\n"

                assertSoftly {
                    resolver.renderSymbol(extLocal) shouldBe "com.other.Local"
                    resolver.renderSymbol(samePkgNested) shouldBe "com.app.Nested"
                    resolver.renderSymbol(extNested) shouldBe "com.other.Nested"
                    resolver.renderSymbol(javaDep) shouldBe "java.lang.Deprecated"
                    resolver.renderSymbol(rtDep) shouldBe "Deprecated"
                    resolver.renderSymbol(parameterized) shouldBe "List<out T>"
                    resolver.renderSymbol(fooA) shouldBe "com.a.Foo"
                    resolver.renderSymbol(fooB) shouldBe "com.b.Foo"
                }
            }

            test("rejects blank local type names") {
                val resolver = JvmImportResolver(currentPackage = "com.app", dialect = TestJvmDialect)
                shouldThrow<IllegalArgumentException> { resolver.registerLocalType("   ") }
                shouldThrow<IllegalArgumentException> { resolver.registerNestedLocalType("") }
            }
        }
    }
}
