package conduit.engine

/** Insulated copper wire, THHN/THWN-2. Areas are in ten-thousandths of a square inch (PRD 4.5). */
public enum class Wire(internal val area: Long) {
    AWG_14(97), AWG_12(133), AWG_10(211), AWG_8(366), AWG_6(507), AWG_4(824), AWG_3(973), AWG_2(1158), AWG_1(1562),
    AWG_1_0(1855), AWG_2_0(2223), AWG_3_0(2679), AWG_4_0(3237),
}

public enum class PipeType { EMT, RIGID }

/** Inside areas are in thousandths of a square inch. */
public enum class PipeSize(private val emt: Long, private val rigid: Long) {
    HALF(304, 314), THREE_QUARTER(533, 549), ONE(864, 887), ONE_AND_QUARTER(1496, 1526), ONE_AND_HALF(2036, 2071), TWO(3356, 3408);

    internal fun area(type: PipeType): Long = if (type == PipeType.EMT) emt else rigid
}

/** How full one pipe size would be. [percentTenths] is rounded up, so it never looks emptier than it is. */
public data class PipeFill(val size: PipeSize, val percentTenths: Int, val fits: Boolean)

public data class FillResult(val wires: Int, val limitPercent: Int, val sizes: List<PipeFill>) {
    val smallest: PipeSize? get() = sizes.find { it.fits }?.size
}

public object ConduitFill {
    public const val MAX_PER_SIZE: Int = 99

    /** Fill for every pipe size. Null when there are no wires, or a count is out of range. */
    public fun check(type: PipeType, wires: Map<Wire, Int>): FillResult? {
        if (wires.values.any { it !in 0..MAX_PER_SIZE }) return null
        val count = wires.values.sum()
        if (count == 0) return null
        val limit = when (count) { 1 -> 53; 2 -> 31; else -> 40 }
        val used = wires.entries.sumOf { (wire, n) -> wire.area * n }
        return FillResult(count, limit, PipeSize.entries.map { size ->
            // Same units as used: ten-thousandths of a square inch.
            val inside = size.area(type) * 10
            PipeFill(size, ((used * 1000 + inside - 1) / inside).toInt(), used * 100 <= inside * limit)
        })
    }
}
