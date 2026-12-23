package com.shilapi.xcertplay

import android.os.Handler
import android.view.Gravity
import android.view.View
import com.shilapi.xcertplay.airplay.AirPlayConfig
import com.shilapi.xcertplay.airplay.AirPlayIdentity
import com.shilapi.xcertplay.media.CarPlayVideoLayout
import java.util.concurrent.ExecutorService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
@LooperMode(LooperMode.Mode.PAUSED)
class CarPlayHostJiyue01Test {
    private lateinit var activity: CarPlayHostActivity
    private val sizeClass = Class.forName("com.shilapi.xcertplay.CarPlayHostActivity\$DisplaySize")

    @Before fun setUp() {
        activity = Robolectric.buildActivity(CarPlayHostActivity::class.java).get()
        set("airPlayIdentity", AirPlayIdentity.generate())
        set("hevcEnabled", false)
        set("displayScalePercent", 100)
        set("uiScalePercent", 100)
        set("widthPhysicalMm", 300)
        set("jiyue01Enabled", true)
        set("jiyue01Pane", Jiyue01Profile.pane(6480, 960))
    }

    @After fun tearDown() {
        (get("mainHandler") as Handler).removeCallbacksAndMessages(null)
        (get("teardownExecutor") as ExecutorService).shutdownNow()
        (get("airPlayCommandExecutor") as ExecutorService).shutdownNow()
        Jiyue01Profile.setEnabled(activity, false)
    }

    @Test fun theProfileNegotiatesTwoScreensWithDoublePhysicalWidth() {
        val config = createConfig(4320, 760)
        assertEquals(4320, config.main.widthPixels)
        assertEquals(760, config.main.heightPixels)
        assertEquals(600, config.main.widthPhysicalMm)
        assertEquals(106, config.main.heightPhysicalMm)
        assertNull(config.main.viewAreas)
        assertNull(get("pendingViewAreas"))
    }

    @Test fun videoAndTouchGeometryUseScreensTwoAndThree() {
        val pane = Jiyue01Profile.pane(6480, 960)!!
        set("sessionDisplay", CarPlaySessionDisplay(
            width = 4320,
            height = 760,
            rotation = 0,
            hideTopBar = false,
            hideBottomBar = false,
            windowWidth = 6480,
            windowHeight = 960,
            statusBarShown = true,
            jiyuePane = pane,
        ))
        assertEquals(CarPlayVideoLayout(2160f, 80f, 4320f, 760f), contentRect(6480, 960))
        // The requested task has its own bounds at x=2160..6480, so locally it starts at x=0.
        assertEquals(CarPlayVideoLayout(0f, 80f, 4320f, 760f), contentRect(4320, 960))
        // If the window later shrinks to screen 3 alone while the session still carries the
        // 4320-wide canvas, it is letterboxed inside that pane without horizontal distortion.
        assertEquals(CarPlayVideoLayout(0f, 270f, 2160f, 380f), contentRect(2160, 960))
        // A resized window letterboxes inside its pane instead of being stretched.
        val smaller = contentRect(1920, 960)!!
        assertEquals(0f, smaller.left, 0.01f)
        assertEquals(1920f, smaller.width, 0.01f)
        assertEquals(4320f / 760f * smaller.height, smaller.width, 0.05f)
        assertEquals(80f + (760f - smaller.height) / 2f, smaller.top, 0.05f)
    }

    @Test fun theHostWindowRequestsTheRightHandTwoScreenBounds() {
        Jiyue01Profile.setEnabled(activity, true)
        Jiyue01Profile.applyRequestedWindowBounds(activity)
        val attributes = activity.window.attributes
        assertEquals(4320, attributes.width)
        assertEquals(960, attributes.height)
        assertEquals(2160, attributes.x)
        assertEquals(0, attributes.y)
        assertEquals(Gravity.TOP or Gravity.START, attributes.gravity)
    }

    @Test fun theProfileKeepsSystemBarsAndIgnoresHarmansOptInBit() {
        set("jiyue01Enabled", true)
        set("harmanFullscreenEnabled", true)
        set("harmanFullscreenApplied", false)
        set("hideTopBar", false)
        set("hideBottomBar", false)
        invoke("applyFullscreenMode")
        val visibility = activity.window.decorView.systemUiVisibility
        assertEquals(0, visibility and View.SYSTEM_UI_FLAG_FULLSCREEN)
        assertEquals(0, visibility and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION)
        assertEquals(0, visibility and HarmanFullscreenCompat.OEM_FULLSCREEN_BIT)
        assertEquals(true, get("jiyue01Enabled"))
    }

    private fun createConfig(width: Int, height: Int): AirPlayConfig {
        val size = sizeClass
            .getDeclaredConstructor(Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            .apply { isAccessible = true }.newInstance(width, height)
        return activity.javaClass.getDeclaredMethod("createAirPlayConfig", sizeClass)
            .apply { isAccessible = true }.invoke(activity, size) as AirPlayConfig
    }

    private fun contentRect(width: Int, height: Int): CarPlayVideoLayout? =
        activity.javaClass.getDeclaredMethod(
            "contentRect", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
        ).apply { isAccessible = true }.invoke(activity, width, height) as CarPlayVideoLayout?

    private fun invoke(name: String): Any? = activity.javaClass.getDeclaredMethod(name)
        .apply { isAccessible = true }.invoke(activity)

    private fun get(name: String): Any? = activity.javaClass.getDeclaredField(name)
        .apply { isAccessible = true }.get(activity)

    private fun set(name: String, value: Any?) {
        activity.javaClass.getDeclaredField(name).apply { isAccessible = true }.set(activity, value)
    }
}
