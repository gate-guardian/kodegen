package dev.gateguardian.kodegen.core

internal class TemplateScanState(
    val template: String,
    val args: Array<out Any>,
) {
    var relativeIdx = 0
    var usedRelative = false
    var usedPositional = false
    val usedMask = BooleanArray(args.size)
}
