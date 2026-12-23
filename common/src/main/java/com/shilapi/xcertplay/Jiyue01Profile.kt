package com.shilapi.xcertplay

import android.content.Context
import android.app.Activity
import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import com.shilapi.xcertplay.airplay.AirPlayDisplaySettings
import com.shilapi.xcertplay.airplay.AirPlayPhysicalSizeMm
import kotlin.math.roundToInt

/**
 * The visible part of the 35.6-inch 6K display used on cars such as the Jiyue 01, in the
 * head unit's own pixel coordinates. The whole panel is 6480x960, split left-to-right into three
 * nominal 2160-pixel columns (screens 1, 2 and 3). DiPlay targets screens 2 and 3 together, i.e.
 * x=2160..6480. The head unit also reserves a strip at the top and bottom for its own status and dock.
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
 *  - keeps the right-hand two-screen span, 4320 pixels wide (screens 2 + 3), even when Android
 *    hands the process a full 6480-pixel canvas or only asks for screen 3 alone;
 *  - asks Android for freeform launch bounds x=2160..6480 so the CarPlay task itself occupies
 *    screens 2 and 3 and leaves the driver display (screen 1) alone;
 *  - reserves the strips occupied by the car's chrome on a full-height 960-pixel window;
 *  - reports the pane's physical width, so iOS does not size CarPlay for the 6480-pixel canvas.
 *
 * The geometry is pure and tested separately. Nothing here changes AirPlay's protocol, the
 * car's safety displays or any other vehicle subsystem.
 */
internal object Jiyue01Profile {
    private const val PREFS = "diplay_jiyue01"
    private const val KEY_ENABLED = "enabled"

    /** Width of one nominal screen column; also the physical-size reference for one screen. */
    const val CENTER_PANE_WIDTH_PX = 2160
    /** Screens 2 + 3 together: two nominal columns (4320 px) spanning x=2160..6480. */
    const val TARGET_PANE_WIDTH_PX = 4320
    const val TARGET_LEFT_PX = CENTER_PANE_WIDTH_PX
    const val TARGET_RIGHT_PX = CENTER_PANE_WIDTH_PX + TARGET_PANE_WIDTH_PX
    const val PANEL_HEIGHT_PX = 960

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

    /** Android freeform task bounds for DiPlay on Jiyue: screens 2 and 3 only. */
    fun targetBounds(): Rect = Rect(TARGET_LEFT_PX, 0, TARGET_RIGHT_PX, PANEL_HEIGHT_PX)

    /**
     * Launch DiPlay's CarPlay screen in its own right-hand two-screen task. Activities that Android
     * refuses to launch with options fall back to the stock start in [OwnScreenStart].
     */
    fun launchOptions(context: Context, intent: Intent): Bundle? {
        if (!enabled(context)) return null
        val target = intent.component?.className ?: return null
        if (target != CarPlayHostActivity::class.java.name &&
            target != SameTaskCarPlayHostActivity::class.java.name) return null
        return ActivityOptions.makeBasic().setLaunchBounds(targetBounds()).toBundle()
    }

    /**
     * Some OEM launchers ignore launch options when reopening an existing CarPlay task. Request the
     * same bounds on the host's own Window before its content is attached; a WindowManager that does
     * not allow client resizing will simply keep its own frame and the renderer still follows it.
     */
    fun applyRequestedWindowBounds(activity: Activity) {
        if (!enabled(activity)) return
        val bounds = targetBounds()
        val window = activity.window
        val attributes = window.attributes
        if (attributes.width == bounds.width() && attributes.height == bounds.height() &&
            attributes.x == bounds.left && attributes.y == bounds.top &&
            attributes.gravity == (Gravity.TOP or Gravity.START)) return
        attributes.width = bounds.width()
        attributes.height = bounds.height()
        attributes.x = bounds.left
        attributes.y = bounds.top
        attributes.gravity = Gravity.TOP or Gravity.START
        window.attributes = attributes
    }

    /**
     * The visible CarPlay pane for a host window, or null when this is not a screen shape the
     * profile should alter. It targets the rightmost 4320 pixels: a 6480-wide full canvas yields
     * x=2160..6480, a 4320-wide requested task fills its own width, and a task still stuck on
     * screen 3 (2160 wide) remains fully usable there instead of spilling off its right edge.
     * Both dimensions are even for the video decoder.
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
        val targetWidth = if (windowWidth > TARGET_PANE_WIDTH_PX) TARGET_PANE_WIDTH_PX else windowWidth
        val width = even(targetWidth).coerceAtLeast(2)
        // Right-anchored: on the full 6K canvas this leaves screen 1 (x=0..2160) untouched.
        val left = (windowWidth - width).coerceAtLeast(0)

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
     * The iPhone sizes its controls from the physical width. The configured width is the logical
     * width of one 2160-pixel screen (default 300 mm). A 4320-pixel two-screen pane is therefore
     * about 600 mm wide, while its height stays the same physical screen height. Reporting 300 mm
     * for both would make the controls half their intended physical size on screens 2 + 3.
     */
    fun physicalSizeMm(widthPhysicalMm: Int, paneWidthPx: Int, paneHeightPx: Int): AirPlayPhysicalSizeMm {
        require(paneWidthPx > 0 && paneHeightPx > 0) { "Pane dimensions must be positive" }
        val oneScreenWidth = AirPlayDisplaySettings.sanitizeWidthPhysicalMm(widthPhysicalMm)
        val width = (oneScreenWidth.toDouble() * paneWidthPx / CENTER_PANE_WIDTH_PX).roundToInt()
            .coerceIn(AirPlayDisplaySettings.MIN_REPORTED_PHYSICAL_MM, AirPlayDisplaySettings.MAX_REPORTED_PHYSICAL_MM)
        val height = (width.toDouble() * paneHeightPx / paneWidthPx).roundToInt()
            .coerceIn(AirPlayDisplaySettings.MIN_REPORTED_PHYSICAL_MM, AirPlayDisplaySettings.MAX_REPORTED_PHYSICAL_MM)
        return AirPlayPhysicalSizeMm(widthMm = width, heightMm = height)
    }

    private fun even(value: Int): Int = value / 2 * 2
}
