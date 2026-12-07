@file:OptIn(InternalKodegenApi::class)

package dev.gateguardian.kodegen.jvm

import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.testing.assertThrows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class JvmTypeTest {
    @Nested
    inner class IdentifierValidation {
        @ParameterizedTest
        @ValueSource(strings = ["Foo_1", "\$bar", "_"])
        fun `accepts valid identifier segments`(segment: String) {
            assertTrue(JvmType.isValidIdentSegment(segment))
        }

        @ParameterizedTest
        @ValueSource(strings = ["", "List<String>", "1abc", "a.b"])
        fun `rejects invalid identifier segments`(segment: String) {
            assertFalse(JvmType.isValidIdentSegment(segment))
        }
    }

    @Nested
    inner class ClassNames {
        @Test
        fun `parses top-level and nested class names`() {
            val linkerOpt = JvmType.parseClassName("java.lang.foreign.Linker.Option")
            assertEquals("java.lang.foreign", linkerOpt.packageName)
            assertEquals(listOf("Linker", "Option"), linkerOpt.simpleNames)
            assertEquals("Linker.Option", linkerOpt.relativeName)
            assertEquals("java.lang.foreign.Linker", linkerOpt.topLevelFqcn)

            val nested = JvmType.ClassName("com.example", "Outer").nested("Inner")
            assertEquals("com.example.Outer.Inner", nested.fqcn)

            val defaultPkgNested = JvmType.parseClassName("Outer.Inner")
            assertEquals("", defaultPkgNested.packageName)
            assertEquals(listOf("Outer", "Inner"), defaultPkgNested.simpleNames)
            assertEquals("Outer.Inner", defaultPkgNested.fqcn)
        }

        @Test
        fun `documents uppercase-boundary heuristic for capitalized package segments`() {
            val parsed = JvmType.parseClassName("com.Example.utils.Foo")
            assertEquals("com", parsed.packageName)
            assertEquals(listOf("Example", "utils", "Foo"), parsed.simpleNames)

            val explicit = JvmType.ClassName("com.Example.utils", "Foo")
            assertEquals("com.Example.utils", explicit.packageName)
            assertEquals(listOf("Foo"), explicit.simpleNames)
        }

        @Test
        fun `rejects generic syntax empty segments and invalid type variables`() {
            assertThrows<IllegalArgumentException> {
                JvmType.parseClassName("java.util.List<String>")
            }
            assertThrows<IllegalArgumentException> {
                JvmType.parseClassName(".Outer.Inner")
            }
            assertThrows<IllegalArgumentException> {
                JvmType.parseClassName("com.example.")
            }
            assertThrows<IllegalArgumentException> {
                JvmType.ClassName("com.example", "")
            }
            assertThrows<IllegalArgumentException> {
                JvmType.typeVar("T<U>")
            }
        }
    }

    @Nested
    inner class ComposedTypes {
        @Test
        fun `constructs parameterized nullable array and wildcard types`() {
            val list = JvmType.ClassName("java.util", "List")
            val typeVarT = JvmType.typeVar("T")
            val parameterized = list[JvmType.Wildcard.Out(typeVarT)]
            assertEquals(list, parameterized.raw)
            assertEquals(listOf(JvmType.Wildcard.Out(typeVarT)), parameterized.args)

            val nullable = list.nullable as JvmType.Nullable
            assertEquals(list, nullable.inner)

            val array = JvmType.ArrayType(JvmType.Primitive("int"))
            assertEquals("int", (array.component as JvmType.Primitive).name)

            assertEquals(JvmType.Wildcard.Star, JvmType.Wildcard.Star)
            assertEquals(typeVarT, JvmType.Wildcard.In(typeVarT).lowerBound)
        }
    }
}
