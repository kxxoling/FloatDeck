package app.floatdeck.gl

import app.floatdeck.data.PlacementMargins
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

/**
 * Unit tests for the default placement math in [FloatDeckRenderer]:
 *  - [FloatDeckRenderer.lockedGridPosition] fills the area left free by the
 *    lock-screen margins, outer card edges on the margin lines;
 *  - [FloatDeckRenderer.homeColumnPosition] keeps each home-screen column's
 *    outer edge on the side margin.
 */
class PortraitPlacementTest {
    private val layouts =
        listOf(
            listOf(4, 4, 4),
            listOf(5, 2, 5),
            listOf(3, 3, 3, 3),
        )
    private val defaults = PlacementMargins.DEFAULT

    // Card proportions on a landscape tablet-shaped screen and on an upright
    // phone-shaped one.
    private val landscapeCard = FloatDeckRenderer.lockedCardRatio(screenAspect = 1.5f)
    private val portraitCard = FloatDeckRenderer.lockedCardRatio(screenAspect = 0.45f)
    private val homeCardWidth = FloatDeckRenderer.homeCardRatio(screenAspect = 1.5f).first

    private fun lock(
        index: Int,
        rows: List<Int>,
        margins: PlacementMargins = defaults,
        card: Pair<Float, Float> = landscapeCard,
    ): Pair<Float, Float> = FloatDeckRenderer.lockedGridPosition(index, rows, margins, card.first, card.second)

    private fun column(
        isLeft: Boolean,
        sideIndex: Int,
        sideCount: Int,
        sideMargin: Float = defaults.homeSide,
    ): FloatArray = FloatDeckRenderer.homeColumnPosition(isLeft, sideIndex, sideCount, sideMargin, homeCardWidth)

    @Test
    fun `card proportions scale with the screen shape`() {
        assertEquals(0.24f * 0.85f, landscapeCard.second, 0.0001f)
        assertEquals(landscapeCard.second * 0.5f / 1.5f, landscapeCard.first, 0.0001f)
        // The same card is much wider relative to a narrow screen.
        assertEquals(landscapeCard.second * 0.5f / 0.45f, portraitCard.first, 0.0001f)

        val home = FloatDeckRenderer.homeCardRatio(screenAspect = 1.5f)
        assertEquals(0.24f * 0.64f, home.second, 0.0001f)
        assertEquals(home.second * 0.5f / 1.5f, home.first, 0.0001f)
    }

    @Test
    fun `locked grid fills the area left free by the margins`() {
        for (rows in layouts) {
            var index = 0
            for (cols in rows) {
                val first = lock(index, rows)
                val last = lock(index + cols - 1, rows)
                assertEquals(first.second, last.second, 0.0001f, "row starting at $index in $rows is not level")
                assertEquals(0.5f, (first.first + last.first) / 2f, 0.0001f, "row starting at $index in $rows is off-centre")
                index += cols
            }

            // The widest row's outer edges sit exactly on the side margins.
            val widest = rows.max()
            val widestStart = rows.indexOf(widest).let { row -> rows.take(row).sum() }
            assertEquals(defaults.lockSide, lock(widestStart, rows).first - landscapeCard.first / 2f, 0.0001f)
            assertEquals(
                1f - defaults.lockSide,
                lock(widestStart + widest - 1, rows).first + landscapeCard.first / 2f,
                0.0001f,
            )

            // The first and last rows' outer edges sit on the top/bottom margins.
            assertEquals(defaults.lockTop, lock(0, rows).second - landscapeCard.second / 2f, 0.0001f)
            assertEquals(
                1f - defaults.lockBottom,
                lock(rows.sum() - 1, rows).second + landscapeCard.second / 2f,
                0.0001f,
            )
        }
    }

    @Test
    fun `all rows share the pitch of the widest row`() {
        val rows = listOf(5, 2, 5)

        fun pitch(from: Int): Float = lock(from + 1, rows).first - lock(from, rows).first

        assertEquals(pitch(0), pitch(5), 0.0001f)
        assertEquals(pitch(0), pitch(7), 0.0001f)
    }

    @Test
    fun `default margins keep the rows of the hardcoded layout`() {
        for (rows in layouts) {
            assertTrue(abs(lock(0, rows).second - 0.25f) < 0.01f, "first row of $rows moved")
            assertTrue(abs(lock(rows.sum() - 1, rows).second - 0.75f) < 0.01f, "last row of $rows moved")
        }
        assertTrue(abs(lock(4, listOf(4, 4, 4)).second - 0.5f) < 0.01f)
    }

    @Test
    fun `a larger side margin packs the columns closer`() {
        val rows = listOf(4, 4, 4)

        fun pitch(sideMargin: Float): Float =
            lock(1, rows, PlacementMargins(lockSide = sideMargin)).first -
                lock(0, rows, PlacementMargins(lockSide = sideMargin)).first

        assertEquals((0.5f - landscapeCard.first) / 3f, pitch(0.25f), 0.0001f)
        assertEquals((0.2f - landscapeCard.first) / 3f, pitch(0.40f), 0.0001f)
    }

    @Test
    fun `an area too small for a card collapses onto its centre`() {
        val rows = listOf(4, 4, 4)

        // Narrower than one card on a phone-shaped screen: one pile in the middle.
        val narrow = PlacementMargins(lockSide = 0.45f)
        for (index in 0 until rows.sum()) {
            assertEquals(0.5f, lock(index, rows, narrow, portraitCard).first, 0.0001f)
        }

        // Shorter than one card: the rows collapse instead of spilling out.
        val flat = PlacementMargins(lockTop = 0.40f, lockBottom = 0.40f)
        for (index in 0 until rows.sum()) {
            assertEquals(0.50f, lock(index, rows, flat).second, 0.0001f)
        }
    }

    @Test
    fun `a single row sits in the middle of the area`() {
        val onlyRow = lock(0, listOf(1))
        assertEquals(0.5f, onlyRow.first, 0.0001f)
        assertEquals((defaults.lockTop + 1f - defaults.lockBottom) / 2f, onlyRow.second, 0.0001f)
    }

    @Test
    fun `home columns keep their outer edge on the side margin`() {
        for (sideCount in 1..8) {
            for (sideIndex in 0 until sideCount) {
                val left = column(true, sideIndex, sideCount)
                val right = column(false, sideIndex, sideCount)

                assertEquals(defaults.homeSide, left[0] - homeCardWidth / 2f, 0.0001f)
                assertEquals(1f - defaults.homeSide, right[0] + homeCardWidth / 2f, 0.0001f)

                // The two columns mirror each other and share each row's height.
                assertEquals(1f, left[0] + right[0], 0.0001f)
                assertEquals(left[1], right[1], 0f)
                assertTrue(
                    left[1] in FloatDeckRenderer.UNLOCKED_REGION_TOP..FloatDeckRenderer.UNLOCKED_REGION_BOTTOM,
                    "y out of the column span for index $sideIndex of $sideCount: ${left[1]}",
                )
            }
        }
    }

    @Test
    fun `the side margin moves the column one to one`() {
        // No halving: a 50% margin puts the column's outer edge at the screen centre.
        assertEquals(0.5f + homeCardWidth / 2f, column(true, 0, 6, sideMargin = 0.5f)[0], 0.0001f)
        assertEquals(0.5f - homeCardWidth / 2f, column(false, 0, 6, sideMargin = 0.5f)[0], 0.0001f)
        // A zero margin puts it flush against the screen edge.
        assertEquals(homeCardWidth / 2f, column(true, 0, 6, sideMargin = 0f)[0], 0.0001f)
    }

    @Test
    fun `home cards spread evenly down the fixed vertical span`() {
        val sideCount = 6
        val ys = (0 until sideCount).map { column(true, it, sideCount)[1] }
        assertEquals(FloatDeckRenderer.UNLOCKED_REGION_TOP, ys.first(), 0.0001f)
        assertEquals(FloatDeckRenderer.UNLOCKED_REGION_BOTTOM, ys.last(), 0.0001f)
        val steps = ys.zipWithNext().map { (a, b) -> b - a }
        assertTrue(steps.all { abs(it - steps.first()) < 0.0005f }, "uneven steps: $steps")
    }

    @Test
    fun `resting rotations and column split match the hardcoded values`() {
        assertEquals(-15f, FloatDeckRenderer.lockCardRotation(0, 12), 0f)
        assertEquals(12.5f, FloatDeckRenderer.lockCardRotation(11, 12), 0f)
        assertEquals(-7.2f, FloatDeckRenderer.homeColumnRotation(isLeft = true, sideIndex = 0), 0f)
        assertEquals(-3.6f, FloatDeckRenderer.homeColumnRotation(isLeft = true, sideIndex = 2), 0.0001f)
        assertEquals(7.2f, FloatDeckRenderer.homeColumnRotation(isLeft = false, sideIndex = 0), 0f)

        assertEquals(6, FloatDeckRenderer.leftColumnCount(12))
        assertEquals(7, FloatDeckRenderer.leftColumnCount(13))
        assertEquals(listOf(4, 4, 4), FloatDeckRenderer.previewLockRows(count = 12, isLandscape = true))
        assertEquals(listOf(4, 4, 4), FloatDeckRenderer.previewLockRows(count = 12, isLandscape = false))
    }
}
