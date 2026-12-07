package dev.gateguardian.kodegen.jvm

import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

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

class JvmImportResolverTest {
    @Nested
    inner class CollisionResolution {
        @Test
        fun `honors dialect priorities local shadowing and collision qualification`() {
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

            val header = StringBuilder()
            resolver.emitHeader(header)
            assertEquals("import java.util.List;\n\n", header.toString())

            assertEquals("com.other.Local", resolver.renderSymbol(extLocal))
            assertEquals("com.app.Nested", resolver.renderSymbol(samePkgNested))
            assertEquals("com.other.Nested", resolver.renderSymbol(extNested))
            assertEquals("java.lang.Deprecated", resolver.renderSymbol(javaDep))
            assertEquals("Deprecated", resolver.renderSymbol(rtDep))
            assertEquals("List<out T>", resolver.renderSymbol(parameterized))
            assertEquals("com.a.Foo", resolver.renderSymbol(fooA))
            assertEquals("com.b.Foo", resolver.renderSymbol(fooB))
        }

        @Test
        fun `rejects blank local type names`() {
            val resolver = JvmImportResolver(currentPackage = "com.app", dialect = TestJvmDialect)
            assertThrows<IllegalArgumentException> { resolver.registerLocalType("   ") }
            assertThrows<IllegalArgumentException> { resolver.registerNestedLocalType("") }
        }
    }
}
