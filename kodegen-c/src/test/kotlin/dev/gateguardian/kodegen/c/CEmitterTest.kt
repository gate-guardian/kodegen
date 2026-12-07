package dev.gateguardian.kodegen.c

import dev.gateguardian.kodegen.core.CodeSnippet
import dev.gateguardian.kodegen.testing.assertSourceFile
import dev.gateguardian.kodegen.testing.braceEmitterContract
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec

class CEmitterTest : FunSpec() {
    init {
        include(
            braceEmitterContract(
                newEmitter = { CEmitter() },
                renderEmitter = { it.render() },
                emitDeclaration = { it.function("demo", CType.VOID) {} },
                expectedStatementTerminator = ";",
            ),
        )

        context("free-form files") {
            test("emits free-form header with guards extern-C calling conventions labels and unused params") {
                val file =
                    cFile("demo.h", autoHeaders = false) {
                        doc("Line 1\nLine 2", "glob */ safe")
                        includeGuard("DEMO_H") {
                            includeSystem("stdint.h")
                            includeLocal("common.h")
                            define("DEMO_API_VERSION", "1")
                            blankLine()
                            externC {
                                emitDemoExternCBody()
                            }
                        }
                    }

                assertDemoHeader(file)
            }
        }

        context("structs, enums and typedefs") {
            test("emits regular structs self-referential structs enums and function-pointer typedefs") {
                val cb =
                    CType.fnPtr(
                        returnType = CType.VOID,
                        params = listOf(CParam(CType.VOID_PTR, "ctx"), CParam(CType.INT32, "code")),
                    )

                val file =
                    cFile("types.h") {
                        requireSystemHeader("errno.h")
                        requireLocalHeader("common.h")

                        struct("Pair", typedefName = "Pair") {
                            field(CType.INT32, "first")
                            field(CType.CONST_CHAR_PTR, "second")
                        }
                        blankLine()
                        struct("node_s", typedefName = "Node") {
                            field(CType.structRef("Node").ptr, "next")
                            field(cb, "on_event")
                        }
                        blankLine()
                        enum("op_mode_e", typedefName = "OpMode") {
                            entry("OP_MOD", "10 % 3")
                            entry("OP_NONE", 0)
                        }
                        blankLine()
                        typedef(cb, "NodeCallback")
                        typedef(cb[4], "NodeCallbackTable")
                    }

                assertSourceFile(
                    file,
                    "types.h",
                    """
                        #include <errno.h>
                        #include <stdint.h>
                        #include "common.h"

                        typedef struct Pair {
                            int32_t first;
                            const char *second;
                        } Pair;

                        typedef struct node_s Node;
                        struct node_s {
                            Node *next;
                            void (*on_event)(void *ctx, int32_t code);
                        };

                        typedef enum op_mode_e {
                            OP_MOD = 10 % 3,
                            OP_NONE = 0
                        } OpMode;

                        typedef void (*NodeCallback)(void *ctx, int32_t code);
                        typedef void (*NodeCallbackTable[4])(void *ctx, int32_t code);
                        """,
                )
            }

            test("escapes C keywords across declarations and keeps directives unindented") {
                val file =
                    cFile("kw.h", autoHeaders = false) {
                        indented {
                            includeSystem("stdint.h")
                            includeLocal("common.h")
                            define("FLAG")
                        }
                        struct("struct", typedefName = "switch") {
                            field(CType.UINT8[16], "register")
                        }
                        enum("enum", typedefName = "typedef") {
                            entry("default", 0)
                        }
                        typedef(CType.INT32, "return")
                        function("inline") {
                            returns(CType.INT32)
                            param(CType.INT32, "extern")
                            body {
                                voidUnused("extern")
                                gotoLabel("goto")
                                label("goto")
                                ret("0")
                            }
                        }
                    }

                assertSourceFile(
                    file,
                    "kw.h",
                    """
                        #include <stdint.h>
                        #include "common.h"
                        #define FLAG
                        typedef struct struct_ {
                            uint8_t register_[16];
                        } switch_;
                        typedef enum enum_ {
                            default_ = 0
                        } typedef_;
                        typedef int32_t return_;
                        int32_t inline_(int32_t extern_) {
                            (void)extern_;
                            goto goto_;
                        goto_:
                            return 0;
                        }
                        """,
                )
            }

            test("emits valid array pointers, functions returning fn ptrs, and nested fn ptrs") {
                val retFn = CType.fnPtr(returnType = CType.INT32, params = listOf(CParam(CType.VOID_PTR)))
                val nestedFn =
                    CType.fnPtr(
                        returnType = CType.fnPtr(returnType = CType.VOID, params = listOf(CParam(CType.INT))),
                    )

                val file =
                    cFile("complex.h") {
                        fileHeader("Complex C types")
                        struct("Holder") {
                            field(CType.INT32[4].ptr, "rows")
                            field(nestedFn, "nested")
                        }
                        typedef(CType.INT32[4].ptr, "Int4Ptr")
                        function("get_handler") {
                            returns(retFn)
                        }
                    }

                assertSourceFile(
                    file,
                    "complex.h",
                    """
                        /* Complex C types */

                        #include <stdint.h>

                        typedef struct Holder {
                            int32_t (*rows)[4];
                            void (*(*nested)(void))(int);
                        } Holder;
                        typedef int32_t (*Int4Ptr)[4];
                        int32_t (*get_handler(void))(void *);
                        """,
                )
            }

            test("supports packed structs, field alignment prefixes, union, unionVar, and staticAssert") {
                val cb = CType.fnPtr(CType.VOID, listOf(CParam(CType.INT32)))
                val file =
                    cFile("layout.c", isHeaderFile = false) {
                        requirePreIncludeDefine("_GNU_SOURCE")
                        struct("PackedHeader") {
                            pragmaPack(1)
                            field(CType.UINT8, "tag")
                            field(CType.UINT32, "len")
                        }
                        struct("SelfPacked") {
                            pragmaPack(4)
                            attribute("__attribute__((aligned(4)))")
                            field(CType.structRef("SelfPacked").ptr, "next")
                            field(CType.FLOAT[4], "vec", align = 16)
                            field(CType.VOID_PTR, "handle", specifierPrefix = "AC_ALIGNAS(16)")
                        }
                        union("Value") {
                            field(CType.INT64, "i64")
                            field(CType.DOUBLE, "f64")
                        }
                        staticAssert("sizeof(%T) == 5", "header size", CType.structRef("PackedHeader"))
                        staticAssert(
                            CodeSnippet.of("sizeof(%T) == 8", CType.structRef("Value")),
                            "union size",
                            keyword = "_Static_assert",
                        )
                        function("cast_fn") {
                            returns(cb)
                            param(CType.VOID_PTR, "raw")
                            body {
                                unionVar("caster") {
                                    field(CType.VOID_PTR, "ptr")
                                    field(cb, "fn")
                                }
                                stmt("caster.ptr = raw")
                                ret("caster.fn")
                            }
                        }
                    }

                assertSourceFile(
                    file,
                    "layout.c",
                    """
                        #define _GNU_SOURCE

                        #include <assert.h>
                        #include <stdint.h>

                        #pragma pack(push, 1)
                        typedef struct PackedHeader {
                            uint8_t tag;
                            uint32_t len;
                        } PackedHeader;
                        #pragma pack(pop)
                        typedef struct SelfPacked SelfPacked;
                        #pragma pack(push, 4)
                        struct __attribute__((aligned(4))) SelfPacked {
                            SelfPacked *next;
                            _Alignas(16) float vec[4];
                            AC_ALIGNAS(16) void *handle;
                        };
                        #pragma pack(pop)
                        typedef union Value {
                            int64_t i64;
                            double f64;
                        } Value;
                        static_assert(sizeof(PackedHeader) == 5, "header size");
                        _Static_assert(sizeof(Value) == 8, "union size");
                        void (*cast_fn(void *raw))(int32_t) {
                            union {
                                void *ptr;
                                void (*fn)(int32_t);
                            } caster;
                            caster.ptr = raw;
                            return caster.fn;
                        }
                        """,
                )

                val e = CEmitter()
                shouldThrow<IllegalArgumentException> {
                    e.struct("Bad") { pragmaPack(3) }
                }
                shouldThrow<IllegalArgumentException> {
                    e.struct("Bad") { field(CType.INT32, "x", align = 3) }
                }
                shouldThrow<IllegalArgumentException> {
                    e.struct("Bad") { field(CType.INT32, "x", specifierPrefix = " ") }
                }
                shouldThrow<IllegalArgumentException> {
                    e.struct("Bad") { attribute("") }
                }
                shouldThrow<IllegalArgumentException> {
                    e.staticAssert("1", "msg", keyword = " ")
                }
                shouldThrow<IllegalArgumentException> {
                    e.staticAssert("1", "msg", keyword = "bad\nkw")
                }
                shouldThrow<IllegalArgumentException> {
                    e.staticAssert("1", "msg", keyword = "a b")
                }
                shouldThrow<IllegalArgumentException> {
                    e.staticAssert("1", "msg", keyword = "123bad")
                }
                shouldThrow<IllegalArgumentException> {
                    e.staticAssert("1", "msg", keyword = "FOO(x)")
                }
            }

            test("registers local union and supports self-referential union in header") {
                val file =
                    cHeader("u.h", cppCompat = false) {
                        union("SelfUnion") {
                            field(CType.structRef("SelfUnion").ptr, "next")
                            field(CType.INT32, "tag")
                        }
                        function("use_union") {
                            param(CType.structRef("SelfUnion", header = "external_u.h").ptr, "u")
                            returns(CType.VOID)
                        }
                    }

                assertSourceFile(
                    file,
                    "u.h",
                    """
                        #pragma once

                        #include <stdint.h>

                        typedef union SelfUnion SelfUnion;
                        union SelfUnion {
                            SelfUnion *next;
                            int32_t tag;
                        };
                        void use_union(SelfUnion *u);
                        """,
                )
            }
        }
    }

    private fun assertDemoHeader(file: dev.gateguardian.kodegen.core.SourceFile) {
        assertSourceFile(
            file,
            "demo.h",
            """
                /*
                 * Line 1
                 * Line 2
                 * glob * / safe
                 */
                #ifndef DEMO_H
                #define DEMO_H

                #include <stdint.h>
                #include "common.h"
                #define DEMO_API_VERSION 1

                #ifdef __cplusplus
                extern "C" {
                #endif

                DEMO_EXPORT const char *demo_name(void);
                DEMO_EXPORT int32_t demo_zero(void) {
                    return 0;
                }
                /* Adds two integers safely * / guarded */
                DEMO_EXPORT int32_t demo_add(int32_t a, const int32_t *b) {
                    if (b == NULL) {
                        goto cleanup;
                    }
                    return a;
                cleanup:
                    return -1;
                }

                DEMO_EXPORT int32_t DEMO_CALL demo_abi_entry
                    (void *ctx, int32_t code) {
                    (void)ctx;
                    (void)code;
                    return 1;
                }

                #ifdef __cplusplus
                } /* extern "C" */
                #endif

                #endif /* DEMO_H */
                """,
        )
    }

    private fun CEmitter.emitDemoExternCBody() {
        function("demo_name") {
            returns(CType.CONST_CHAR_PTR)
            export("DEMO_EXPORT")
        }
        function("demo_zero", CType.INT32, exportMacro = "DEMO_EXPORT") {
            ret("0")
        }
        function("demo_add") {
            doc("Adds two integers safely */ guarded")
            export("DEMO_EXPORT")
            returns(CType.INT32)
            param(CType.INT32, "a")
            param(CType.INT32.ptr(constTarget = true), "b")
            body {
                ifBlock("b == NULL") {
                    gotoLabel("cleanup")
                }
                ret("a")
                label("cleanup")
                ret("-1")
            }
        }
        blankLine()
        function("demo_abi_entry") {
            export("DEMO_EXPORT")
            callingConvention("DEMO_CALL")
            returns("int32_t")
            param(CType.VOID_PTR, "ctx")
            param(CType.INT32, "code")
            multilineParams()
            body {
                voidUnused("ctx", "code")
                ret("1")
            }
        }
    }
}
