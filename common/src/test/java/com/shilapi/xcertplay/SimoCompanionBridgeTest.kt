package com.shilapi.xcertplay

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class SimoCompanionBridgeTest {
    @Test
    fun discoversAnAdapterOnlyCompanionWithoutClaimingPlaybackOrOptionalCapabilities() {
        val context: Context = RuntimeEnvironment.getApplication()
        val manager = context.packageManager
        val adapter = manager.queryIntentServices(
            Intent("kmp.buquee.simo.companion.adapter.DISCOVER").setPackage(context.packageName),
            PackageManager.GET_META_DATA,
        )
        assertEquals(1, adapter.size)
        val service = adapter.single().serviceInfo
        assertEquals(SimoCompanionDiscoverService::class.java.name, service.name)
        assertTrue(service.exported)
        assertEquals("1", service.metaData.get("kmp.buquee.simo.companion.adapter.PROTOCOL").toString())
        // Explicit zero: no chrome/theme/background/opacity/diagnostics/lifecycle/fullscreen claim.
        assertEquals("0", service.metaData.get("kmp.buquee.simo.companion.adapter.CAPABILITIES").toString())

        // DiPlay projects CarPlay audio itself; it must not enter the Host's media arbitration.
        val playback = manager.queryIntentServices(
            Intent("kmp.buquee.simo.companion.playback.DISCOVER").setPackage(context.packageName),
            PackageManager.GET_META_DATA,
        )
        assertTrue(playback.isEmpty())
    }
}
