package conduit.app

/** Editing rules for the number pad. The text is always something a person would write: "12", "12.5" or "12-3/8". */
object PadInput {
    val fractions: List<String> = (1..15).map { n ->
        var top = n; var bottom = 16
        while (top % 2 == 0) { top /= 2; bottom /= 2 }
        "$top/$bottom"
    }

    private fun whole(text: String) = when {
        "-" in text -> text.substringBefore("-")
        "/" in text -> ""
        else -> text.substringBefore(".")
    }

    fun digit(text: String, d: Char): String = when {
        "/" in text -> text
        "." in text -> if (text.substringAfter(".").length < 3) text + d else text
        text == "0" -> "$d"
        text.length < 3 -> text + d
        else -> text
    }

    fun point(text: String): String = if ("/" in text || "." in text) text else text.ifEmpty { "0" } + "."

    /** Tapping the fraction already chosen removes it. */
    fun fraction(text: String, f: String): String {
        val whole = whole(text).trimStart('0')
        val next = if (whole.isEmpty()) f else "$whole-$f"
        return if (next == text) whole else next
    }

    fun backspace(text: String): String = if ("/" in text) whole(text) else text.dropLast(1)
}
