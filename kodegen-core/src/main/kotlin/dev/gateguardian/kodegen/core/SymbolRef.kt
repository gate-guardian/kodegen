package dev.gateguardian.kodegen.core

/**
 * Marker interface for language-specific symbol or type references emitted via `%T`.
 */
public interface SymbolRef

/**
 * Language-specific dependency collector and renderer (e.g. imports, includes, forward declarations).
 */
public interface SymbolResolver {
    public fun record(ref: SymbolRef)

    /** Called once after Pass 1 completes and before Pass 2 begins. */
    public fun finalizeResolution() {}

    public fun renderSymbol(ref: SymbolRef): String

    public fun emitHeader(out: StringBuilder)
}

/**
 * Marks kodegen DSL receiver scopes to prevent accidental leaking across nested blocks.
 */
@DslMarker
public annotation class KodegenDsl
