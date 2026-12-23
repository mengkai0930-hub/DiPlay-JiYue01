package com.shilapi.xcertplay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.Log
import kmp.buquee.simo.companion.sdk.AdapterClient
import kmp.buquee.simo.companion.sdk.Wire

/**
 * Simo Companion SDK 1.2.1, Adapter channel only.
 *
 * The pack provided by the SimoUniverse author includes both adapter (appearance / host
 * requests) and optional playback. DiPlay's projection audio belongs to its own CarPlay
 * session, so this integration deliberately makes no playback, lyrics, or audio-focus claims.
 * It also claims no optional appearance bits: the projection picture and the two-screen Jiyue
 * layout remain owned by DiPlay. This makes DiPlay discoverable in the SimoUniverse companion
 * catalogue without giving the host control over its video or audio.
 *
 * One client lives for the whole application process. Binder work stays on a dedicated serial
 * worker, as required by the SDK.
 */
internal object SimoCompanionBridge {
    private const val TAG = "DiPlay-SimoCompanion"
    private const val CACHE_NAME = "diplay_simo_companion_adapter_v1"
    private const val CAPABILITIES = 0

    @Volatile private var started = false

    fun ensureStarted(context: Context) {
        if (started) return
        synchronized(this) {
            if (started) return
            started = true
            val app = context.applicationContext
            val thread = HandlerThread("diplay-simo-companion").apply { start() }
            val worker = Handler(thread.looper)
            lateinit var client: AdapterClient
            val listener = object : AdapterClient.Listener {
                override fun policy(policy: Bundle, cached: Boolean) {
                    // No appearance capability is advertised; DiPlay keeps its own Jiyue palette.
                }

                override fun diagnostics(policy: Bundle, cached: Boolean) {
                    // No shared-log diagnostics capability is advertised.
                }

                override fun lifecycle(id: String, command: String, args: Bundle) {
                    client.acknowledge(id, Wire.ResultCode.DENIED, Bundle().apply {
                        putString("reason", "unsupported_command")
                    })
                }

                override fun failure(reason: String) {
                    Log.w(TAG, "adapter failure=$reason")
                }
            }
            client = AdapterClient(
                app,
                worker,
                Wire.CompanionProtocol.HOST_PACKAGE,
                CAPABILITIES,
                CACHE_NAME,
                listener,
            )
            worker.post {
                Log.i(TAG, "adapter connect protocol=${Wire.CompanionProtocol.VERSION} capabilities=$CAPABILITIES")
                client.connect()
            }
        }
    }
}

/** PackageManager discovery anchor required by Simo Companion SDK 1.2.1. */
class SimoCompanionDiscoverService : Service() {
    override fun onCreate() {
        super.onCreate()
        SimoCompanionBridge.ensureStarted(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
