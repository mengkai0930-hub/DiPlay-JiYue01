package com.shilapi.xcertplay

import android.content.Context
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager
import com.shilapi.xcertplay.airplay.AirPlayDisplaySettings
import com.shilapi.xcertplay.airplay.AirPlayPhysicalSizeMm
import kotlin.math.roundToInt

/**
 * The visible part of the 35.6-inch 6K display used on cars such as the Jiyue 01, in the
 * head unit's own pixel coordinates. The whole panel is 6480x960; the centre third is 2160 wide.
 * The head unit also reserves a strip at the top and bottom for its own status and dock.
 */
internal data class Jiyue01Pane(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
) {
    val right: Int get() = left + width
    val bottom: Int get() = top + height
}

/**
 * Display compatibility profile for the Jiyue 01 / Simo head unit. The stock DiPlay display path
 * assumes the Android display is also the whole usable CarPlay screen and starts by hiding its
 * system bars. On this car that expands CarPlay across the integrated driver/centre/passenger
 * panel. The profile instead:
 *
 *  - leaves the car's own top and bottom bars visible (the persistence defaults follow this);
 *  - keeps a centred, even-width 2160-pixel pane when Android hands DiPlay a wider canvas;
 *  - reserves the strips occupied by the car's chrome on a full-height 960-pixel window;
 *  - reports the pane's physical width, so iOS does not size CarPlay for the 6480-pixel canvas.
 *
 * The geometry is pure and tested separately. Nothing here changes AirPlay's protocol, the
 * car's safety displays or any other vehicle subsystem.
 */
internal object Jiyue01Profile {
    private const val PREFS = "diplay_jiyue01"
    private const val KEY_ENABLED = "enabled"

    /** Width of the centre third of the 6480-wide integrated panel. */
    const val CENTER_PANE_WIDTH_PX = 2160

    /** Car-owned chrome measured on the 960-pixel-high panel: top 80 px, bottom dock 120 px. */
    const val TOP_RESERVED_PX = 80
    const val BOTTOM_RESERVED_PX = 120

    /** Below this height Android's decor already gave part of the panel back to the system bars. */
    private const val FULL_PANEL_MIN_HEIGHT_PX = 900
    private const val MIN_PANE_WIDTH_PX = 1200
    private const val MIN_PANE_HEIGHT_PX = 600
    private const val COMPOSITE_MIN_ASPECT = 5

    private val BUILD_MARKERS = listOf("jidu", "jiyue")
    private val JIYUE_PACKAGES = listOf(
        "com.jidu.capservice",
        "com.jidu.map",
        "com.jiduauto.app",
    )

    /**
     * A 6480x960-style integrated display reports a short side near 960 and an aspect of about
     * 6.75. Ordinary ultrawide BYD panels (1920x720, 2560x720, 1920x1080) do not match.
     */
    fun isSixKComposite(width: Int, height: Int): Boolean {
        val long = maxOf(width, height)
        val short = minOf(width, height)
        return short in 720..1440 && long >= short * COMPOSITE_MIN_ASPECT
    }

    /** True on a Jiyue-built head unit or one exposing the Jiyue CAP/map services. */
    fun detected(context: Context): Boolean {
        val identifiers = runCatching {
            listOf(Build.MANUFACTURER, Build.BRAND, Build.PRODUCT, Build.DEVICE, Build.MODEL)
                .map { it.lowercase() }
        }.getOrDefault(emptyList())
        if (identifiers.any { id -> BUILD_MARKERS.any(id::contains) }) return true

        val packageManager = context.packageManager
        for (name in JIYUE_PACKAGES) {
            val installed = runCatching { packageManager.getPackageInfo(name, 0) }.isSuccess
            if (installed) return true
        }
        val metrics = DisplayMetrics()
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay?.getRealMetrics(metrics)
        return isSixKComposite(metrics.widthPixels, metrics.heightPixels)
    }

    /**
     * Auto-detected on first use. Once the driver chooses a value it is kept, including an explicit
     * "off" on a detected car, so this never fights the switch in Settings.
     */
    fun enabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_ENABLED)) prefs.getBoolean(KEY_ENABLED, false) else detected(context)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    /**
     * The centre pane for a window, or null when this is not a screen shape the profile should
     * alter. Width becomes 2160 only when Android handed us a wider composite canvas; a normal
     * single-pane window keeps its own width. Both dimensions are even for the video decoder.
     */
    fun pane(windowWidth: Int, windowHeight: Int): Jiyue01Pane? =
        paneGeometry(windowWidth, windowHeight, topInsetPx = -1, bottomInsetPx = -1)

    /**
     * Insets-aware variant for the host view. [topInsetPx] and [bottomInsetPx] are the system-bar
     * insets Android already took out of the measured view. Only the part of the car's 80/120 px
     * chrome not already covered by those insets is removed again, so a half-inset window (for
     * example Android reports the dock but the top strip is an overlay) neither hides controls nor
     * loses the whole picture.
     */
    fun pane(windowWidth: Int, windowHeight: Int, topInsetPx: Int, bottomInsetPx: Int): Jiyue01Pane? =
        paneGeometry(windowWidth, windowHeight, topInsetPx.coerceAtLeast(0), bottomInsetPx.coerceAtLeast(0))

    private fun paneGeometry(windowWidth: Int, windowHeight: Int, topInsetPx: Int, bottomInsetPx: Int): Jiyue01Pane? {
        if (windowWidth < MIN_PANE_WIDTH_PX || windowHeight < MIN_PANE_HEIGHT_PX || windowWidth <= windowHeight) {
            return null
        }
        val targetWidth = if (windowWidth >= 3000) CENTER_PANE_WIDTH_PX else windowWidth
        val width = even(targetWidth).coerceAtLeast(2)
        val left = ((windowWidth - width) / 2).coerceAtLeast(0)

        val availableTop: Int
        val availableBottom: Int
        if (topInsetPx >= 0 || bottomInsetPx >= 0) {
            // Measured view already excludes the reported insets. Remove only what the car still
            // draws outside those insets.
            availableTop = (TOP_RESERVED_PX - topInsetPx.coerceAtMost(TOP_RESERVED_PX)).coerceAtLeast(0)
            availableBottom = windowHeight -
                (BOTTOM_RESERVED_PX - bottomInsetPx.coerceAtMost(BOTTOM_RESERVED_PX)).coerceAtLeast(0)
        } else {
            // No inset information (unit geometry, or called before the view is attached): infer from
            // the measured height. A full-height window gets both strips; an already shorter window
            // is assumed to have received them from Android's decor fit.
            val fullHeight = windowHeight >= FULL_PANEL_MIN_HEIGHT_PX
            availableTop = if (fullHeight) TOP_RESERVED_PX else 0
            availableBottom = windowHeight - if (fullHeight) BOTTOM_RESERVED_PX else 0
        }
        val height = even(availableBottom - availableTop).coerceAtLeast(2)
        val top = availableTop + (availableBottom - availableTop - height) / 2
        return Jiyue01Pane(left, top, width, height)
    }

    /**
     * The iPhone sizes its controls from the physical width. A 2160-pixel centre pane is about
     * 300 mm wide on the 6K panel; reporting the full 6480-pixel width relative to that reference
     * would make the pane look like only 100 mm. The user's configured width remains the logical
     * reference, so CarPlay's size controls keep working.
     */
    fun physicalSizeMm(widthPhysicalMm: Int, paneWidthPx: Int, paneHeightPx: Int): AirPlayPhysicalSizeMm {
        require(paneWidthPx > 0 && paneHeightPx > 0) { "Pane dimensions must be positive" }
        val width = AirPlayDisplaySettings.sanitizeWidthPhysicalMm(widthPhysicalMm)
        val height = (width.toDouble() * paneHeightPx / paneWidthPx).roundToInt()
            .coerceIn(AirPlayDisplaySettings.MIN_REPORTED_PHYSICAL_MM, AirPlayDisplaySettings.MAX_REPORTED_PHYSICAL_MM)
        return AirPlayPhysicalSizeMm(widthMm = width, heightMm = height)
    }

    private fun even(value: Int): Int = value / 2 * 2
}
