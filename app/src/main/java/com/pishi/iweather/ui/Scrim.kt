package com.pishi.iweather.ui

/**
 * DSG-02: adaptive hero scrim.
 *
 * [sceneBrightness] is a declared estimate (0 = darkest illustration,
 * 1 = brightest) of each scene's artwork luminance — the illustrations are
 * fixed assets, so a per-scene estimate is stable; it is not a measured
 * pixel value and is labelled as an estimate wherever it is reported.
 * [scrimAlpha] maps brightness to the scrim strength on the text side with a
 * floor, so hero text keeps a guaranteed minimum contrast backing even over
 * the darkest night scene, and a cap so bright scenes are darkened enough
 * without hiding the artwork.
 */
object Scrim {
    const val FLOOR_ALPHA = 0.38f
    const val CAP_ALPHA = 0.78f

    fun sceneBrightness(scene: SceneKind, night: Boolean): Float {
        val day = when (scene) {
            SceneKind.CLEAR -> 0.85f
            SceneKind.HOT -> 0.95f
            SceneKind.PARTLY_CLOUDY -> 0.78f
            SceneKind.CLOUDY -> 0.68f
            SceneKind.OVERCAST -> 0.58f
            SceneKind.FOG -> 0.72f
            SceneKind.DRIZZLE -> 0.55f
            SceneKind.RAIN -> 0.48f
            SceneKind.HEAVY_RAIN -> 0.40f
            SceneKind.THUNDERSTORM -> 0.34f
            SceneKind.HAIL -> 0.45f
            SceneKind.SLEET -> 0.55f
            SceneKind.SNOW -> 0.82f
            SceneKind.BLIZZARD -> 0.70f
            SceneKind.WINDY -> 0.66f
            SceneKind.DUST -> 0.62f
        }
        // Night artwork is the same composition rendered dark; snow/fog still
        // catch light, storms stay darkest. One scale keeps ordering intact.
        return if (night) day * 0.32f else day
    }

    /** Monotonic in brightness, clamped to [FLOOR_ALPHA, CAP_ALPHA]. Pure. */
    fun scrimAlpha(brightness: Float): Float {
        val b = brightness.coerceIn(0f, 1f)
        return FLOOR_ALPHA + (CAP_ALPHA - FLOOR_ALPHA) * b
    }

    fun alphaFor(scene: SceneKind, night: Boolean): Float =
        scrimAlpha(sceneBrightness(scene, night))
}
