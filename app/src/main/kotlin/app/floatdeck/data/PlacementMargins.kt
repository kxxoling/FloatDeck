package app.floatdeck.data

/**
 * Portrait placement margins: how much free space to leave between the
 * screen edges and the portrait cards, as 0..1 fractions of the screen
 * width (horizontal margins) or height (vertical ones).
 *
 * Lock screen: the grid fills the area left free by [lockTop], [lockBottom]
 * and [lockSide] (left and right share one margin), so the outer cards'
 * edges sit on the margin lines. Home screen: the outer edge of each column
 * sits [homeSide] away from its screen edge.
 *
 * [DEFAULT] keeps the layout close to the hardcoded one used before the
 * margins became a setting.
 */
data class PlacementMargins(
    val lockTop: Float = LOCK_TOP,
    val lockBottom: Float = LOCK_BOTTOM,
    val lockSide: Float = LOCK_SIDE,
    val homeSide: Float = HOME_SIDE,
) {
    companion object {
        const val LOCK_TOP = 0.15f
        const val LOCK_BOTTOM = 0.15f
        const val LOCK_SIDE = 0.25f
        const val HOME_SIDE = 0.02f

        val DEFAULT = PlacementMargins()

        /** SharedPreferences keys the settings mirror for the wallpaper service. */
        const val PREF_LOCK_TOP = "placement_margin_lock_top"
        const val PREF_LOCK_BOTTOM = "placement_margin_lock_bottom"
        const val PREF_LOCK_SIDE = "placement_margin_lock_side"
        const val PREF_HOME_SIDE = "placement_margin_home_side"
    }
}
