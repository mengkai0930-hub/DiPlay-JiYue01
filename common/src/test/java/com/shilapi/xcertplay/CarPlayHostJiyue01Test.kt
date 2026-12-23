package com.shilapi.xcertplay

import android.os.Handler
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
    }

    @Test fun theProfileNegotiatesTheCentrePaneWithLogicalPhysicalSize() {
        val config = createConfig(2160, 760)
        assertEquals(2160, config.main.widthPixels)
        assertEquals(760, config.main.heightPixels)
        assertEquals(300, config.main.widthPhysicalMm)
        assertEquals(106, config.main.heightPhysicalMm)
        assertNull(config.main.viewAreas)
        assertNull(get("pendingViewAreas"))
    }

    @Test fun videoAndTouchGeometryUseTheSameCentredPane() {
        val pane = Jiyue01Profile.pane(6480, 960)!!
        set("sessionDisplay", CarPlaySessionDisplay(
            width = 2160,
            height = 760,
            rotation = 0,
            hideTopBar = false,
            hideBottomBar = false,
            windowWidth = 6480,
            windowHeight = 960,
            statusBarShown = true,
            jiyuePane = pane,
        ))
        assertEquals(CarPlayVideoLayout(2160f, 80f, 2160f, 760f), contentRect(6480, 960))
        // If Android already gave DiPlay only the centre window, it keeps that width and only
        // leaves the car's top and bottom strips free.
        assertEquals(CarPlayVideoLayout(0f, 80f, 2160f, 760f), contentRect(2160, 960))
        // A resized single-pane window letterboxes inside its pane instead of being stretched.
        val smaller = contentRect(1920, 960)!!
        assertEquals(0f, smaller.left, 0.01f)
        assertEquals(1920f, smaller.width, 0.01f)
        assertEquals(2160f / 760f * smaller.height, smaller.width, 0.05f)
        assertEquals(80f + (760f - smaller.height) / 2f, smaller.top, 0.05f)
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
