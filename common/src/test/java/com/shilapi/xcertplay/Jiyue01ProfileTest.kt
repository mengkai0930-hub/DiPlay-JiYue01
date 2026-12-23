package com.shilapi.xcertplay

import android.content.Context
import android.content.pm.PackageInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
@LooperMode(LooperMode.Mode.PAUSED)
class Jiyue01ProfileTest {
    @Test fun onlyTheSixKCompositeDisplayIsDetectedByShape() {
        assertTrue(Jiyue01Profile.isSixKComposite(6480, 960))
        assertTrue(Jiyue01Profile.isSixKComposite(960, 6480))
        assertFalse(Jiyue01Profile.isSixKComposite(2160, 960))
        assertFalse(Jiyue01Profile.isSixKComposite(2560, 720))
        assertFalse(Jiyue01Profile.isSixKComposite(1920, 1080))
        assertFalse(Jiyue01Profile.isSixKComposite(0, 0))
    }

    @Test fun fullSixKWindowNegotiatesOnlyTheCentreThird() {
        assertEquals(Jiyue01Pane(left = 2160, top = 80, width = 2160, height = 760), Jiyue01Profile.pane(6480, 960))
    }

    @Test fun widerAcceptedWindowsKeepTheSameCentrePane() {
        val pane = Jiyue01Profile.pane(3900, 960)
        assertEquals(2160, pane!!.width)
        assertEquals(870, pane.left)
        assertEquals(80, pane.top)
        assertEquals(760, pane.height)
    }

    @Test fun aSinglePaneWindowKeepsItsWidthAndStillClearsCarChrome() {
        assertEquals(Jiyue01Pane(left = 0, top = 80, width = 2160, height = 760), Jiyue01Profile.pane(2160, 960))
        assertEquals(Jiyue01Pane(left = 0, top = 80, width = 2032, height = 760), Jiyue01Profile.pane(2032, 960))
        assertEquals(Jiyue01Pane(left = 0, top = 80, width = 2182, height = 760), Jiyue01Profile.pane(2183, 960))
    }

    @Test fun insetsAndroidAlreadyAppliedAreNotSubtractedTwice() {
        // 2160x880 with the top 80 px already consumed by the status bar: only the 120 px dock
        // remains to reserve. A fully inset 760 px view needs no further vertical reservation.
        assertEquals(Jiyue01Pane(left = 0, top = 0, width = 2160, height = 760),
            Jiyue01Profile.pane(2160, 880, topInsetPx = 80, bottomInsetPx = 0))
        assertEquals(Jiyue01Pane(left = 0, top = 0, width = 2160, height = 760),
            Jiyue01Profile.pane(2160, 760, topInsetPx = 80, bottomInsetPx = 120))
    }

    @Test fun aPartlyReportedChromeStillLeavesRoomForTheUnreportedStrip() {
        // The dock is a real navigation inset, while the top chrome is an overlay Android did not
        // inset for: keep the top 80 px free in the measured 760 px view.
        assertEquals(Jiyue01Pane(left = 0, top = 80, width = 2160, height = 680),
            Jiyue01Profile.pane(2160, 760, topInsetPx = 0, bottomInsetPx = 120))
    }

    @Test fun smallOrPortraitWindowsAreLeftToTheStockPath() {
        assertNull(Jiyue01Profile.pane(800, 480))
        assertNull(Jiyue01Profile.pane(960, 2160))
    }

    @Test fun thePaneReportsItsLogicalPhysicalWidthNotAFractionOfSixK() {
        val physical = Jiyue01Profile.physicalSizeMm(300, 2160, 760)
        assertEquals(300, physical.widthMm)
        assertEquals(106, physical.heightMm)
        assertEquals(88, Jiyue01Profile.physicalSizeMm(250, 2160, 760).heightMm)
    }

    @Test
    @Config(sdk = [29])
    fun jiyueServicesEnableTheProfileAndKeepTheCarsOwnBarsByDefault() {
        val context: Context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("diplay_jiyue01", Context.MODE_PRIVATE).edit().clear().commit()
        val airplay = "xcertplay_airplay"
        context.getSharedPreferences(airplay, Context.MODE_PRIVATE).edit().clear().commit()

        assertFalse(Jiyue01Profile.enabled(context))
        assertTrue(AirPlayPersistence.loadHideTopBar(context))
        assertTrue(AirPlayPersistence.loadHideBottomBar(context))

        shadowOf(context.packageManager).installPackage(PackageInfo().apply {
            packageName = "com.jidu.capservice"
        })
        assertTrue(Jiyue01Profile.detected(context))
        assertTrue(Jiyue01Profile.enabled(context))
        assertFalse(AirPlayPersistence.loadHideTopBar(context))
        assertFalse(AirPlayPersistence.loadHideBottomBar(context))

        // An explicit choice wins over auto-detection, and an explicit bar preference still wins
        // over the profile default, so neither switch becomes impossible to change.
        Jiyue01Profile.setEnabled(context, false)
        assertFalse(Jiyue01Profile.enabled(context))
        assertTrue(AirPlayPersistence.loadHideTopBar(context))
        Jiyue01Profile.setEnabled(context, true)
        AirPlayPersistence.saveHideTopBar(context, true)
        assertTrue(AirPlayPersistence.loadHideTopBar(context))
    }
}
