package dev.gateguardian.kodegen.c

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

class CTypeFormatterTest {
    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class DeclaratorFormatting {
        @ParameterizedTest(name = "[{index}] {3}")
        @MethodSource("declaratorCases")
        fun `formats types and declarators across pointer styles arrays and function pointers`(
            type: CType,
            name: String,
            style: CPointerStyle,
            expected: String,
        ) {
            assertEquals(expected, CType.formatDeclarator(type, name, style))
        }

        @Test
        fun `formats unnamed types and property-operator shorthands directly`() {
            assertEquals("const char *", CType.formatType(CType.CHAR.const.ptr))
            assertEquals("const char*", CType.formatType(CType.CONST_CHAR_PTR, CPointerStyle.ATTACH_TYPE))
            assertEquals(CType.Array(CType.UINT8, 16), CType.UINT8[16])
            assertEquals("int32_t (*)(void)", CType.formatType(CType.fnPtr(CType.INT32)))
            assertEquals(
                "void (*const)(uint8_t)",
                CType.formatType(CType.fnPtr(CType.VOID, listOf(CParam(CType.UINT8)), constPtr = true)),
            )
        }

        fun declaratorCases(): Stream<Arguments> =
            Stream.concat(scalarAndPointerDeclaratorCases(), functionPointerDeclaratorCases())

        private fun scalarAndPointerDeclaratorCases(): Stream<Arguments> =
            Stream.of(
                Arguments.of(CType.CONST_CHAR_PTR, "ptr", CPointerStyle.ATTACH_NAME, "const char *ptr"),
                Arguments.of(CType.INT32, "value", CPointerStyle.ATTACH_NAME, "int32_t value"),
                Arguments.of(CType.UINT8[32], "digest", CPointerStyle.ATTACH_NAME, "uint8_t digest[32]"),
                Arguments.of(CType.CONST_CHAR_PTR.ptr, "out", CPointerStyle.ATTACH_NAME, "const char **out"),
                Arguments.of(
                    CType.CONST_CHAR_PTR.ptr(constTarget = true),
                    "p",
                    CPointerStyle.ATTACH_NAME,
                    "const char * const *p",
                ),
                Arguments.of(
                    CType.CHAR_PTR.ptr(constTarget = true),
                    "p",
                    CPointerStyle.ATTACH_NAME,
                    "char * const *p",
                ),
                Arguments.of(
                    CType.CHAR.ptr(constTarget = true, constPtr = true, restrict = true),
                    "p",
                    CPointerStyle.ATTACH_NAME,
                    "const char * const restrict p",
                ),
                Arguments.of(
                    CType.CONST_CHAR_PTR.ptr(constTarget = true),
                    "p",
                    CPointerStyle.ATTACH_TYPE,
                    "const char* const* p",
                ),
                Arguments.of(CType.INT32[4].ptr, "arrPtr", CPointerStyle.ATTACH_NAME, "int32_t (*arrPtr)[4]"),
                Arguments.of(
                    CType.INT32[3][4].ptr,
                    "matrixPtr",
                    CPointerStyle.ATTACH_NAME,
                    "int32_t (*matrixPtr)[4][3]",
                ),
                Arguments.of(
                    CType.INT32[4].const.ptr,
                    "constArrPtr",
                    CPointerStyle.ATTACH_NAME,
                    "const int32_t (*constArrPtr)[4]",
                ),
            )

        private fun functionPointerDeclaratorCases(): Stream<Arguments> {
            val cb =
                CType.fnPtr(
                    returnType = CType.INT32,
                    params = listOf(CParam(CType.VOID_PTR, "ctx"), CParam(CType.SIZE_T, "len")),
                )
            val voidFn = CType.fnPtr(returnType = CType.VOID)
            val nestedFn =
                CType.fnPtr(
                    returnType = CType.fnPtr(returnType = CType.VOID, params = listOf(CParam(CType.INT))),
                )
            return Stream.of(
                Arguments.of(cb, "handler", CPointerStyle.ATTACH_NAME, "int32_t (*handler)(void *ctx, size_t len)"),
                Arguments.of(
                    cb[4],
                    "handlers",
                    CPointerStyle.ATTACH_NAME,
                    "int32_t (*handlers[4])(void *ctx, size_t len)",
                ),
                Arguments.of(voidFn.ptr, "fnPtrPtr", CPointerStyle.ATTACH_NAME, "void (**fnPtrPtr)(void)"),
                Arguments.of(
                    voidFn.ptr(constPtr = true),
                    "constFnPtrPtr",
                    CPointerStyle.ATTACH_NAME,
                    "void (** const constFnPtrPtr)(void)",
                ),
                Arguments.of(
                    voidFn.const.ptr,
                    "ptrToConstFnPtr",
                    CPointerStyle.ATTACH_NAME,
                    "void (* const *ptrToConstFnPtr)(void)",
                ),
                Arguments.of(nestedFn, "fp", CPointerStyle.ATTACH_NAME, "void (*(*fp)(void))(int)"),
                Arguments.of(
                    CType.fnPtr(returnType = CType.VOID, params = listOf(CParam(CType.INT, "inline"))),
                    "cb",
                    CPointerStyle.ATTACH_NAME,
                    "void (*cb)(int inline_)",
                ),
            )
        }
    }

    @Nested
    inner class SyntaxEscaping {
        @ParameterizedTest(name = "[{index}] {0} -> {1}")
        @CsvSource(
            "restrict, restrict_",
            "inline, inline_",
            "nullptr, nullptr_",
            "normal, normal",
        )
        fun `escapes C11 and C23 keywords with trailing underscore`(
            input: String,
            expected: String,
        ) {
            assertEquals(expected, CSyntax.escapeIdent(input))
        }

        @Test
        fun `quotes control bytes using C octal and standard escapes`() {
            assertEquals(
                """"${'$'}HOME\b\f\0001\033"""",
                CEmitter().format("%S", "\$HOME\b\u000c\u00001\u001b"),
            )
        }
    }
}
