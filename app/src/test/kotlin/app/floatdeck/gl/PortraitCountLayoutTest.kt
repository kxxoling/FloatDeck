package app.floatdeck.gl

import app.floatdeck.data.PlacementMargins
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.random.Random

/**
 * Unit tests for the layouts that follow the portrait count in
 * [FloatDeckRenderer], on the lock screen and on the home screen.
 *
 * Lock screen:
 *  - [FloatDeckRenderer.lockLayoutFor] keeps the curated layouts for counts
 *    that fill one exactly and synthesizes an even layout for every other
 *    count;
 *  - [FloatDeckRenderer.rowColumnFor] wraps indices beyond a layout's
 *    capacity instead of collapsing them onto its first slot;
 *  - [FloatDeckRenderer.lockedGridPosition] gives every card its own slot
 *    and never throws, whatever the count.
 *
 * Home screen: each side is a single column that spreads its cards over the
 * fixed vertical span, so it holds any count. The tests pin that: every card
 * on screen with its own spot, evenly spread, and never a throw.
 *
 * Regression guard: lock layouts used to be picked regardless of the count,
 * so a template with 13 portraits stacked every card beyond the 12 curated
 * slots onto the first one.
 */
class PortraitCountLayoutTest {
    private val orientations = listOf(false, true)

    /** Cards per row at most in a synthesized lock layout, per orientation. */
    private val columns = mapOf(false to 4, true to 5)
    private val curated =
        mapOf(
            false to listOf(listOf(4, 4, 4), listOf(3, 3, 3, 3)),
            true to listOf(listOf(4, 4, 4), listOf(5, 2, 5)),
        )

    /** Counts the layouts are designed for. Outside them only "never throws" is promised. */
    private val supported = 4..FloatDeckRenderer.LAYOUT_MAX_PORTRAITS
    private val defaults = PlacementMargins.DEFAULT
    private val epsilon = 0.0001f

    // Card proportions on a landscape tablet-shaped screen and on an upright
    // phone-shaped one.
    private val landscapeCard = FloatDeckRenderer.lockedCardRatio(screenAspect = 1.5f)
    private val portraitCard = FloatDeckRenderer.lockedCardRatio(screenAspect = 0.45f)

    private fun card(isLandscape: Boolean): Pair<Float, Float> = if (isLandscape) landscapeCard else portraitCard

    private fun homeCard(isLandscape: Boolean): Pair<Float, Float> =
        FloatDeckRenderer.homeCardRatio(if (isLandscape) 1.5f else 2f / 3f)

    /** Every layout the renderer may pick for [count], sampled over fixed seeds. */
    private fun layoutsFor(
        count: Int,
        isLandscape: Boolean,
    ): Set<List<Int>> = (1..20).map { FloatDeckRenderer.lockLayoutFor(count, isLandscape, Random(it)).rows }.toSet()

    private fun slots(rows: List<Int>): List<Pair<Int, Int>> =
        (0 until rows.sum()).map { FloatDeckRenderer.rowColumnFor(it, rows) }

    private fun positions(
        rows: List<Int>,
        isLandscape: Boolean,
        margins: PlacementMargins = defaults,
    ): List<Pair<Float, Float>> {
        val card = card(isLandscape)
        return (0 until rows.sum()).map {
            FloatDeckRenderer.lockedGridPosition(it, rows, margins, card.first, card.second)
        }
    }

    /** Home-screen (x, y) of every card for [count] portraits, as the left and then the right column. */
    private fun homeColumns(
        count: Int,
        isLandscape: Boolean,
    ): List<List<Pair<Float, Float>>> {
        val (width, _) = homeCard(isLandscape)
        val left = FloatDeckRenderer.leftColumnCount(count)
        return listOf(left, count - left).mapIndexed { side, size ->
            (0 until size).map { index ->
                val position =
                    FloatDeckRenderer.homeColumnPosition(side == 0, index, size, defaults.homeSide, width)
                Pair(position[0], position[1])
            }
        }
    }

    /** Top and bottom edges of a card centred at [spot], as ratios of the screen height. */
    private fun verticalEdges(
        spot: Pair<Float, Float>,
        isLandscape: Boolean,
    ): Pair<Float, Float> {
        val (_, height) = card(isLandscape)
        return Pair(spot.second - height / 2f, spot.second + height / 2f)
    }

    /** Whether a card centred at [spot] lies entirely inside the area the default margins leave free. */
    private fun insideMargins(
        spot: Pair<Float, Float>,
        isLandscape: Boolean,
    ): Boolean {
        val (width, _) = card(isLandscape)
        val (top, bottom) = verticalEdges(spot, isLandscape)
        return listOf(
            spot.first - width / 2f >= defaults.lockSide - epsilon,
            spot.first + width / 2f <= 1f - defaults.lockSide + epsilon,
            top >= defaults.lockTop - epsilon,
            bottom <= 1f - defaults.lockBottom + epsilon,
        ).all { it }
    }

    // ------------------------------------------------------------------
    // Lock screen
    // ------------------------------------------------------------------

    @Test
    fun `counts that fill a curated layout keep it`() {
        for (isLandscape in orientations) {
            for (rows in curated.getValue(isLandscape)) {
                val count = rows.sum()
                val kept = layoutsFor(count, isLandscape)
                val filling = curated.getValue(isLandscape).filter { it.sum() == count }

                assertTrue(kept.all { it in filling }, "count=$count: $kept is not a curated layout for it")
                assertTrue(rows in kept, "count=$count: $rows is never picked")
            }
        }
    }

    @Test
    fun `every other count gets an even layout, never a partially filled curated one`() {
        for (count in 1..supported.last) {
            for (isLandscape in orientations) {
                if (curated.getValue(isLandscape).any { it.sum() == count }) continue

                val widest = columns.getValue(isLandscape)
                for (rows in layoutsFor(count, isLandscape)) {
                    assertEquals(count, rows.sum(), "cards dropped or slots invented: $rows")
                    assertEquals(ceil(count / widest.toDouble()).toInt(), rows.size, "more rows than needed: $rows")
                    assertTrue(rows.max() - rows.min() <= 1, "rows differ by more than one card: $rows")
                    assertTrue(rows.max() <= widest, "row wider than $widest cards: $rows")
                    assertTrue(rows.zipWithNext().all { (a, b) -> a >= b }, "wider rows must come first: $rows")
                }
            }
        }
    }

    @Test
    fun `every card gets its own slot`() {
        for (count in 0..200) {
            for (isLandscape in orientations) {
                for (rows in layoutsFor(count, isLandscape)) {
                    assertEquals(count, slots(rows).toSet().size, "count=$count: shared slot in $rows")
                }
            }
        }
    }

    @Test
    fun `every card gets its own spot on the lock screen`() {
        for (count in supported) {
            for (isLandscape in orientations) {
                for (rows in layoutsFor(count, isLandscape)) {
                    val distinct = positions(rows, isLandscape).toSet().size
                    assertEquals(count, distinct, "count=$count: cards overlap in $rows")
                }
            }
        }
    }

    @Test
    fun `supported counts stay inside the lock margins and fill the area`() {
        for (count in supported) {
            for (isLandscape in orientations) {
                for (rows in layoutsFor(count, isLandscape)) {
                    val spots = positions(rows, isLandscape)
                    for (spot in spots) {
                        assertTrue(insideMargins(spot, isLandscape), "count=$count: card outside the margins")
                    }

                    // The outer rows sit on the top and bottom margin lines, as on any other count.
                    if (rows.size > 1) {
                        val (top, _) = verticalEdges(spots.first(), isLandscape)
                        val (_, bottom) = verticalEdges(spots.last(), isLandscape)
                        assertEquals(defaults.lockTop, top, epsilon, "count=$count: top row off the top margin")
                        assertEquals(1f - defaults.lockBottom, bottom, epsilon, "count=$count: bottom row off")
                    }
                }
            }
        }
    }

    @Test
    fun `every lock-screen row is level and centred`() {
        for (count in supported) {
            for (isLandscape in orientations) {
                for (rows in layoutsFor(count, isLandscape)) {
                    val spots = positions(rows, isLandscape)
                    var start = 0
                    for (length in rows) {
                        val row = spots.subList(start, start + length)
                        val centre = (row.first().first + row.last().first) / 2f
                        assertEquals(0.5f, centre, epsilon, "count=$count: a row is off-centre in $rows")
                        val level = row.all { abs(it.second - row.first().second) < epsilon }
                        assertTrue(level, "count=$count: a row is not level in $rows")
                        start += length
                    }
                }
            }
        }
    }

    @Test
    fun `no portraits gives an empty lock layout and never throws`() {
        for (count in listOf(0, -1, Int.MIN_VALUE)) {
            for (isLandscape in orientations) {
                assertEquals(setOf(emptyList<Int>()), layoutsFor(count, isLandscape), "count=$count")
                assertEquals(emptyList<Int>(), FloatDeckRenderer.previewLockRows(count, isLandscape), "count=$count")
            }
        }

        // Nothing to place, but a caller may still ask for a slot or a position.
        for (index in listOf(0, 7, -7)) {
            assertEquals(Pair(0, 0), FloatDeckRenderer.rowColumnFor(index, emptyList()))
            for (isLandscape in orientations) {
                val card = card(isLandscape)
                assertEquals(
                    Pair(0.5f, (defaults.lockTop + 1f - defaults.lockBottom) / 2f),
                    FloatDeckRenderer.lockedGridPosition(index, emptyList(), defaults, card.first, card.second),
                    "index=$index",
                )
            }
        }
    }

    @Test
    fun `lock counts outside the design range never throw`() {
        val counts = listOf(1, 2, 3, supported.last + 1, 17, 100, 101, 1_000, 10_000)
        for (count in counts) {
            for (isLandscape in orientations) {
                val rows = FloatDeckRenderer.lockLayoutFor(count, isLandscape, Random(1)).rows
                assertEquals(count, rows.sum(), "count=$count: cards dropped in a ${rows.size}-row layout")
                assertEquals(count, slots(rows).toSet().size, "count=$count: shared slot")
                assertEquals(count, positions(rows, isLandscape).size, "count=$count: a position failed to resolve")
            }
        }
    }

    @Test
    fun `rowColumnFor resolves slots and wraps what does not fit`() {
        val rows = listOf(4, 4, 4)
        assertEquals(Pair(0, 0), FloatDeckRenderer.rowColumnFor(0, rows))
        assertEquals(Pair(1, 1), FloatDeckRenderer.rowColumnFor(5, rows))
        assertEquals(Pair(2, 3), FloatDeckRenderer.rowColumnFor(11, rows))

        // Beyond capacity: wraps around, so a stale layout spreads the surplus instead of piling it on (0, 0).
        assertEquals(Pair(0, 0), FloatDeckRenderer.rowColumnFor(12, rows))
        assertEquals(Pair(0, 1), FloatDeckRenderer.rowColumnFor(13, rows))
        assertEquals(Pair(2, 3), FloatDeckRenderer.rowColumnFor(23, rows))
        assertEquals(Pair(2, 3), FloatDeckRenderer.rowColumnFor(-1, rows))
    }

    @Test
    fun `the preview draws a lock layout the wallpaper may pick`() {
        for (count in 0..supported.last) {
            for (isLandscape in orientations) {
                val preview = FloatDeckRenderer.previewLockRows(count, isLandscape)
                assertTrue(preview in layoutsFor(count, isLandscape), "count=$count: preview rows $preview")
            }
        }
    }

    // ------------------------------------------------------------------
    // Home screen
    // ------------------------------------------------------------------

    @Test
    fun `home columns give every card its own spot`() {
        for (count in supported) {
            for (isLandscape in orientations) {
                val spots = homeColumns(count, isLandscape).flatten()
                assertEquals(count, spots.toSet().size, "count=$count: cards share a spot")
            }
        }
    }

    @Test
    fun `supported counts keep home cards on screen`() {
        for (count in supported) {
            for (isLandscape in orientations) {
                val (width, height) = homeCard(isLandscape)
                for ((x, y) in homeColumns(count, isLandscape).flatten()) {
                    assertTrue(x - width / 2f >= defaults.homeSide - epsilon, "count=$count: past the side margin")
                    assertTrue(x + width / 2f <= 1f - defaults.homeSide + epsilon, "count=$count: past the side margin")
                    assertTrue(y - height / 2f >= -epsilon, "count=$count: past the top of the screen")
                    assertTrue(y + height / 2f <= 1f + epsilon, "count=$count: past the bottom of the screen")
                }
            }
        }
    }

    @Test
    fun `home columns spread their cards evenly and mirror each other`() {
        val top = FloatDeckRenderer.UNLOCKED_REGION_TOP
        val bottom = FloatDeckRenderer.UNLOCKED_REGION_BOTTOM
        for (count in supported) {
            for (isLandscape in orientations) {
                val (left, right) = homeColumns(count, isLandscape)
                for (column in listOf(left, right)) {
                    if (column.size < 2) continue
                    assertEquals(top, column.first().second, epsilon, "count=$count: column starts off the span")
                    assertEquals(bottom, column.last().second, epsilon, "count=$count: column ends off the span")
                    val steps = column.zipWithNext().map { (a, b) -> b.second - a.second }
                    assertTrue(steps.all { abs(it - steps.first()) < epsilon }, "count=$count: uneven steps $steps")
                }
                for (index in right.indices) {
                    assertEquals(1f, left[index].first + right[index].first, epsilon, "count=$count: not mirrored")
                }
            }
        }
    }

    @Test
    fun `up to the design limit no home card hides more than a third of the next`() {
        val (_, height) = homeCard(isLandscape = false)
        for (count in supported) {
            for (isLandscape in orientations) {
                for (column in homeColumns(count, isLandscape)) {
                    val steps = column.zipWithNext().map { (a, b) -> b.second - a.second }
                    assertTrue(
                        steps.all { it >= height * (2f / 3f) - epsilon },
                        "count=$count: cards hide more than a third of the next one",
                    )
                }
            }
        }
    }

    @Test
    fun `home columns never throw, whatever the count`() {
        val counts = listOf(0, -1, Int.MIN_VALUE, 1, 2, 3, supported.last + 1, 17, 100, 101, 1_000, 10_000)
        for (count in counts) {
            for (isLandscape in orientations) {
                for ((x, y) in homeColumns(count, isLandscape).flatten()) {
                    assertTrue(x.isFinite() && y.isFinite(), "count=$count: position is not a number")
                }
            }
        }

        // A side may be asked for a slot it has no card for: an empty side, or one past the end.
        for (size in listOf(0, 1, 8)) {
            for (index in listOf(0, size)) {
                val position = FloatDeckRenderer.homeColumnPosition(true, index, size, defaults.homeSide, 0.1f)
                assertTrue(position.all { it.isFinite() }, "side with $size cards: position is not a number")
            }
        }

        // Far beyond the design range every card still gets its own spot, crowded as it is.
        for (isLandscape in orientations) {
            assertEquals(100, homeColumns(100, isLandscape).flatten().toSet().size)
        }
    }
}
