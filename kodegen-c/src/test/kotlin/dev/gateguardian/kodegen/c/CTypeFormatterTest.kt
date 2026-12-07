package dev.gateguardian.kodegen.c

import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

private data class DeclaratorCase(
    val type: CType,
    val name: String,
    val style: CPointerStyle,
    val expected: String,
) {
    override fun toString(): String = expected
}

private val declaratorCases: List<DeclaratorCase> =
    scalarAndPointerDeclaratorCases() + functionPointerDeclaratorCases()

private fun scalarAndPointerDeclaratorCases(): List<DeclaratorCase> =
    listOf(
        DeclaratorCase(CType.CONST_CHAR_PTR, "ptr", CPointerStyle.ATTACH_NAME, "const char *ptr"),
        DeclaratorCase(CType.INT32, "value", CPointerStyle.ATTACH_NAME, "int32_t value"),
        DeclaratorCase(CType.UINT8[32], "digest", CPointerStyle.ATTACH_NAME, "uint8_t digest[32]"),
        DeclaratorCase(CType.CONST_CHAR_PTR.ptr, "out", CPointerStyle.ATTACH_NAME, "const char **out"),
        DeclaratorCase(
            CType.CONST_CHAR_PTR.ptr(constTarget = true),
            "p",
            CPointerStyle.ATTACH_NAME,
            "const char * const *p",
        ),
        DeclaratorCase(
            CType.CHAR_PTR.ptr(constTarget = true),
            "p",
            CPointerStyle.ATTACH_NAME,
            "char * const *p",
        ),
        DeclaratorCase(
            CType.CHAR.ptr(constTarget = true, constPtr = true, restrict = true),
            "p",
            CPointerStyle.ATTACH_NAME,
            "const char * const restrict p",
        ),
        DeclaratorCase(
            CType.CONST_CHAR_PTR.ptr(constTarget = true),
            "p",
            CPointerStyle.ATTACH_TYPE,
            "const char* const* p",
        ),
        DeclaratorCase(CType.INT32[4].ptr, "arrPtr", CPointerStyle.ATTACH_NAME, "int32_t (*arrPtr)[4]"),
        DeclaratorCase(
            CType.INT32[3][4].ptr,
            "matrixPtr",
            CPointerStyle.ATTACH_NAME,
            "int32_t (*matrixPtr)[4][3]",
        ),
        DeclaratorCase(
            CType.INT32[4].const.ptr,
            "constArrPtr",
            CPointerStyle.ATTACH_NAME,
            "const int32_t (*constArrPtr)[4]",
        ),
    )

private fun functionPointerDeclaratorCases(): List<DeclaratorCase> {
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
    return listOf(
        DeclaratorCase(cb, "handler", CPointerStyle.ATTACH_NAME, "int32_t (*handler)(void *ctx, size_t len)"),
        DeclaratorCase(
            cb[4],
            "handlers",
            CPointerStyle.ATTACH_NAME,
            "int32_t (*handlers[4])(void *ctx, size_t len)",
        ),
        DeclaratorCase(voidFn.ptr, "fnPtrPtr", CPointerStyle.ATTACH_NAME, "void (**fnPtrPtr)(void)"),
        DeclaratorCase(
            voidFn.ptr(constPtr = true),
            "constFnPtrPtr",
            CPointerStyle.ATTACH_NAME,
            "void (** const constFnPtrPtr)(void)",
        ),
        DeclaratorCase(
            voidFn.const.ptr,
            "ptrToConstFnPtr",
            CPointerStyle.ATTACH_NAME,
            "void (* const *ptrToConstFnPtr)(void)",
        ),
        DeclaratorCase(nestedFn, "fp", CPointerStyle.ATTACH_NAME, "void (*(*fp)(void))(int)"),
        DeclaratorCase(
            CType.fnPtr(returnType = CType.VOID, params = listOf(CParam(CType.INT, "inline"))),
            "cb",
            CPointerStyle.ATTACH_NAME,
            "void (*cb)(int inline_)",
        ),
    )
}

private val keywordEscapeCases =
    mapOf(
        "restrict" to "restrict_",
        "inline" to "inline_",
        "nullptr" to "nullptr_",
        "normal" to "normal",
    )

class CTypeFormatterTest : FunSpec() {
    init {
        context("declarator formatting") {
            withData(declaratorCases) { case ->
                CType.formatDeclarator(case.type, case.name, case.style) shouldBe case.expected
            }

            test("formats unnamed types and property-operator shorthands directly") {
                CType.formatType(CType.CHAR.const.ptr) shouldBe "const char *"
                CType.formatType(CType.CONST_CHAR_PTR, CPointerStyle.ATTACH_TYPE) shouldBe "const char*"
                CType.UINT8[16] shouldBe CType.Array(CType.UINT8, 16)
                CType.formatType(CType.fnPtr(CType.INT32)) shouldBe "int32_t (*)(void)"
                CType.formatType(
                    CType.fnPtr(CType.VOID, listOf(CParam(CType.UINT8)), constPtr = true),
                ) shouldBe "void (*const)(uint8_t)"
            }

            test("formats public function declarators with calling convention and multiline params") {
                val params = listOf(CParam(CType.VOID_PTR, "ctx"), CParam(CType.SIZE_T, "inline"))
                CType.formatFunctionDeclarator(
                    returnType = CType.INT32,
                    name = "api_open",
                    params = params,
                    callingConvention = "API_CALL",
                ) shouldBe "int32_t API_CALL api_open(void *ctx, size_t inline_)"

                CType.formatFunctionDeclarator(
                    returnType = CType.CONST_CHAR_PTR,
                    name = "api_name",
                    style = CPointerStyle.ATTACH_TYPE,
                ) shouldBe "const char* api_name(void)"

                CType.formatFunctionDeclarator(
                    returnType = CType.VOID,
                    name = "api_entry",
                    params = listOf(CParam(CType.INT32, "a")),
                    multilineParams = true,
                ) shouldBe "void api_entry\n    (int32_t a)"
            }
        }

        context("syntax escaping") {
            withData(
                nameFn = { "escapes C11 and C23 keyword with trailing underscore: ${it.key} -> ${it.value}" },
                keywordEscapeCases.entries.toList(),
            ) { case ->
                CSyntax.escapeIdent(case.key) shouldBe case.value
            }

            test("quotes control bytes using C octal and standard escapes") {
                CEmitter().format("%S", "\$HOME\b\u000c\u00001\u001b") shouldBe
                    """"${'$'}HOME\b\f\0001\033""""
            }
        }
    }
}
