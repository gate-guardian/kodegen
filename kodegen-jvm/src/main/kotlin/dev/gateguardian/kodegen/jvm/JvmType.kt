package dev.gateguardian.kodegen.jvm

import dev.gateguardian.kodegen.core.InternalKodegenApi
import dev.gateguardian.kodegen.core.SymbolRef

private fun isValidJvmIdentSegment(segment: String): Boolean =
    segment.isNotEmpty() &&
        Character.isJavaIdentifierStart(segment[0]) &&
        (1 until segment.length).all { Character.isJavaIdentifierPart(segment[it]) }

/**
 * Type-safe JVM annotation reference carrying a [JvmType] (for automatic import resolution) and optional arguments.
 */
public data class JvmAnnotation(
    public val type: JvmType,
    public val args: List<String> = emptyList(),
)

/**
 * Dialect-neutral JVM type AST shared across JVM-targeted languages (Java, Kotlin, etc.).
 */
public sealed interface JvmType : SymbolRef {
    public data class Primitive(
        public val name: String,
    ) : JvmType

    public data class TypeVariable(
        public val name: String,
    ) : JvmType {
        init {
            require(isValidJvmIdentSegment(name)) { "Invalid type variable name: $name" }
        }
    }

    public data class ClassName(
        public val packageName: String,
        public val simpleNames: List<String>,
    ) : JvmType {
        init {
            require(packageName.isEmpty() || packageName.split('.').all(::isValidJvmIdentSegment)) {
                "Invalid packageName '$packageName' for ClassName($simpleNames)"
            }
            require(simpleNames.isNotEmpty() && simpleNames.all(::isValidJvmIdentSegment)) {
                "Invalid simpleNames $simpleNames for ClassName('$packageName'). " +
                    "Use [...] for generic types."
            }
        }

        public constructor(packageName: String, firstSimpleName: String, vararg nestedNames: String) :
            this(packageName, listOf(firstSimpleName, *nestedNames))

        public val topLevelSimpleName: String get() = simpleNames.first()

        public val relativeName: String get() = simpleNames.joinToString(".")

        public val topLevelFqcn: String
            get() = if (packageName.isEmpty()) topLevelSimpleName else "$packageName.$topLevelSimpleName"

        public val fqcn: String
            get() = if (packageName.isEmpty()) relativeName else "$packageName.$relativeName"

        public fun nested(name: String): ClassName = ClassName(packageName, simpleNames + name)

        public operator fun get(vararg typeArgs: JvmType): Parameterized = Parameterized(this, typeArgs.toList())
    }

    public data class Parameterized(
        public val raw: ClassName,
        public val args: List<JvmType>,
    ) : JvmType {
        init {
            require(args.isNotEmpty()) { "Parameterized type requires at least one type argument" }
        }
    }

    public data class ArrayType(
        public val component: JvmType,
    ) : JvmType

    /**
     * Nullable type wrapper.
     *
     * Rendering is dialect-dependent: Kotlin renders `T?`, whereas Java renders reference types
     * as-is (without `?`) and boxes primitive [inner] types via `JavaDialect.normalizeNullable`.
     */
    public data class Nullable(
        public val inner: JvmType,
    ) : JvmType

    public sealed interface Wildcard : JvmType {
        public data object Star : Wildcard

        public data class Out(
            public val upperBound: JvmType,
        ) : Wildcard

        public data class In(
            public val lowerBound: JvmType,
        ) : Wildcard
    }

    public val nullable: JvmType get() = if (this is Nullable) this else Nullable(this)

    public fun arrayOf(): ArrayType = ArrayType(this)

    public companion object {
        @InternalKodegenApi
        public fun isValidIdentSegment(segment: String): Boolean = isValidJvmIdentSegment(segment)

        public fun typeVar(name: String): TypeVariable = TypeVariable(name)

        public fun of(cls: Class<*>): JvmType =
            when {
                cls.isArray -> {
                    ArrayType(of(cls.componentType))
                }

                cls.isPrimitive -> {
                    Primitive(cls.name)
                }

                else -> {
                    var top = cls
                    val names = ArrayDeque<String>()
                    var cur: Class<*>? = cls
                    while (cur != null) {
                        names.addFirst(cur.simpleName)
                        top = cur
                        cur = cur.enclosingClass
                    }
                    ClassName(top.packageName, names.toList())
                }
            }

        /**
         * Parses a class or nested-class FQCN such as `"java.util.List"`
         * or `"java.lang.foreign.Linker.Option"`.
         *
         * Uses a standard capitalization heuristic (like JavaPoet/KotlinPoet): the first dot-separated
         * segment starting with an uppercase character is treated as the top-level class boundary,
         * and subsequent segments become nested class names. For packages with uppercase segments
         * (e.g. `"com.Example.utils.Foo"`), construct [ClassName] directly with an explicit
         * `packageName` instead.
         */
        public fun parseClassName(fqcn: String): ClassName {
            val trimmed = fqcn.trim()
            require(trimmed.isNotEmpty()) { "Class name must not be blank" }
            require(!trimmed.startsWith(".") && !trimmed.endsWith(".")) {
                "Class name must not start or end with '.': '$fqcn'"
            }
            val split = findClassBoundary(trimmed)
            return if (split < 0) {
                ClassName("", trimmed.split('.'))
            } else {
                val pkg = trimmed.substring(0, split)
                val rel = trimmed.substring(split + 1)
                ClassName(pkg, rel.split('.'))
            }
        }

        private fun findClassBoundary(fqcn: String): Int {
            var boundary = if (fqcn[0].isUpperCase()) -1 else fqcn.lastIndexOf('.')
            if (boundary > 0) {
                var start = 0
                var dot = fqcn.indexOf('.', start)
                while (dot >= 0 && dot + 1 < fqcn.length) {
                    if (fqcn[dot + 1].isUpperCase()) {
                        boundary = dot
                        break
                    }
                    start = dot + 1
                    dot = fqcn.indexOf('.', start)
                }
            }
            return boundary
        }
    }
}
