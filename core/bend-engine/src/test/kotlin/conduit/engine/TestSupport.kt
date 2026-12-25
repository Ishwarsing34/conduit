package conduit.engine

internal fun len(text: String): Length = requireNotNull(Length.parse(text)) { "bad length $text" }

internal fun angle(text: String): OffsetAngle = when (text) {
    "10" -> OffsetAngle.DEG_10
    "22.5" -> OffsetAngle.DEG_22_5
    "30" -> OffsetAngle.DEG_30
    "45" -> OffsetAngle.DEG_45
    "60" -> OffsetAngle.DEG_60
    else -> error("angle $text")
}

internal fun center(text: String): SaddleAngle = when (text) {
    "45" -> SaddleAngle.CENTER_45
    "60" -> SaddleAngle.CENTER_60
    else -> error("center angle $text")
}

private fun code(w: Warning) = when (w) {
    Warning.MARKS_MAY_BE_TOO_CLOSE -> "CLOSE"
    Warning.CLOSE_TO_PIPE_END -> "END"
    Warning.LONGER_THAN_STANDARD_PIPE -> "LONG"
}

/** Sixteenths joined by commas, then any warning codes such as ";CLOSE;LONG", or "ERROR". */
internal fun BendResult.summary(): String = when (this) {
    is BendResult.Rejected -> "ERROR"
    is BendResult.Layout -> marks.joinToString(",") { "${it.position.count}" } + Warning.entries.filter { it in warnings }.joinToString("") { ";" + code(it) }
}
