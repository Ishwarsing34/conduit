package conduit.engine

/** An exact fraction. Every operation throws [ArithmeticException] rather than overflow silently. */
internal class Fraction private constructor(val numerator: Long, val denominator: Long) : Comparable<Fraction> {
    operator fun plus(o: Fraction): Fraction = of(
        Math.addExact(Math.multiplyExact(numerator, o.denominator), Math.multiplyExact(o.numerator, denominator)),
        Math.multiplyExact(denominator, o.denominator),
    )

    operator fun minus(o: Fraction): Fraction = this + of(Math.negateExact(o.numerator), o.denominator)

    operator fun times(o: Fraction): Fraction = of(
        Math.multiplyExact(numerator, o.numerator),
        Math.multiplyExact(denominator, o.denominator),
    )

    override fun compareTo(other: Fraction): Int =
        Math.multiplyExact(numerator, other.denominator).compareTo(Math.multiplyExact(other.numerator, denominator))

    override fun equals(other: Any?): Boolean =
        other is Fraction && numerator == other.numerator && denominator == other.denominator

    override fun hashCode(): Int = 31 * numerator.hashCode() + denominator.hashCode()

    /** Nearest sixteenth; an exact half rounds up (PRD N2). */
    fun toSixteenths(): Long = Math.floorDiv(
        Math.addExact(Math.multiplyExact(numerator, 32L), denominator),
        Math.multiplyExact(denominator, 2L),
    )

    companion object {
        /** Square root of a² + b², rounded to the nearest 1/10,000; an exact half rounds up (PRD 4.3). */
        fun hypotenuse(a: Fraction, b: Fraction): Fraction {
            fun big(n: Long) = java.math.BigInteger.valueOf(n)
            // sqrt(top) / bottom, so 2 * 10,000 * sqrt(top) / bottom gives half units to round from.
            val top = (big(a.numerator) * big(b.denominator)).pow(2) + (big(b.numerator) * big(a.denominator)).pow(2)
            val bottom = big(a.denominator) * big(b.denominator)
            val halfUnits = floorSqrt(top * big(20_000).pow(2) / bottom.pow(2))
            return of((halfUnits.longValueExact() + 1) / 2, 10_000)
        }

        /** Newton's method. BigInteger.sqrt() is missing before Android 13, and we support Android 8. */
        private fun floorSqrt(n: java.math.BigInteger): java.math.BigInteger {
            if (n.signum() == 0) return n
            var x = java.math.BigInteger.ONE.shiftLeft((n.bitLength() + 1) / 2)
            while (true) {
                val next = (x + n / x).shiftRight(1)
                if (next >= x) return x
                x = next
            }
        }

        val ZERO: Fraction = of(0, 1)

        fun of(numerator: Long, denominator: Long): Fraction {
            require(denominator > 0) { "Denominator must be positive" }
            var a = if (numerator < 0) Math.negateExact(numerator) else numerator
            var b = denominator
            while (b != 0L) { val r = a % b; a = b; b = r }
            return Fraction(numerator / a, denominator / a)
        }
    }
}

/** A length typed by the user: above 0 and at most 240 inches (PRD N4). */
public class Length private constructor(internal val inches: Fraction) {
    /** Exact value as a reduced fraction of an inch, for storage. */
    public val numerator: Long get() = inches.numerator
    public val denominator: Long get() = inches.denominator

    override fun equals(other: Any?): Boolean = other is Length && inches == other.inches
    override fun hashCode(): Int = inches.hashCode()
    override fun toString(): String = "$numerator/$denominator in"

    public companion object {
        public const val MAX_INCHES: Int = 240
        private const val MAX_TEXT = 16
        // Finest inputs: 1/64 inch and 3 decimal places. Both divide 8000.
        private const val FINEST = 8000L
        private val WHOLE_OR_DECIMAL = Regex("([0-9]{1,3})(?:\\.([0-9]{1,3}))?")
        private val FRACTION = Regex("(?:([0-9]{1,3})[ -])?([0-9]{1,2})/([0-9]{1,2})")

        /** Returns null when the length is out of range or finer than the app supports. */
        public fun ofInches(numerator: Long, denominator: Long = 1): Length? {
            if (denominator !in 1..FINEST || FINEST % denominator != 0L) return null
            if (numerator <= 0 || numerator > MAX_INCHES * denominator) return null
            return Length(Fraction.of(numerator, denominator))
        }

        /** Reads "12", "12.375", "3/8", "12 3/8" or "12-3/8". Returns null for anything else. */
        public fun parse(text: String): Length? {
            if (text.length > MAX_TEXT) return null
            val t = text.trim()
            WHOLE_OR_DECIMAL.matchEntire(t)?.let { m ->
                val decimals = m.groupValues[2].padEnd(3, '0')
                return ofInches(m.groupValues[1].toLong() * 1000 + decimals.toLong(), 1000)
            }
            val m = FRACTION.matchEntire(t) ?: return null
            val whole = m.groupValues[1].ifEmpty { "0" }.toLong()
            val top = m.groupValues[2].toLong()
            val bottom = m.groupValues[3].toLong()
            if (bottom == 0L || top >= bottom) return null
            return ofInches(whole * bottom + top, bottom)
        }
    }
}

/** A tape-measure position in whole sixteenths of an inch. */
public data class Sixteenths(val count: Long) {
    /** For example 13-7/8, 40 or 3/16. */
    override fun toString(): String {
        val whole = count / 16
        var top = count % 16
        var bottom = 16L
        if (top == 0L) return "$whole"
        while (top % 2 == 0L) { top /= 2; bottom /= 2 }
        return if (whole == 0L) "$top/$bottom" else "$whole-$top/$bottom"
    }
}
