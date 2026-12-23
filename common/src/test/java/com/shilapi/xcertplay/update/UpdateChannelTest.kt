package com.shilapi.xcertplay.update

import com.shilapi.xcertplay.host.BuildConfig
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URL
import java.util.concurrent.Executors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class UpdateChannelTest {
    @Test
    fun acceptsSlugAndPublicGithubUrlForms() {
        assertEquals("owner/DiPlay-JiYue01", UpdateChannel.parse("owner/DiPlay-JiYue01")?.slug)
        assertEquals("owner/DiPlay-JiYue01", UpdateChannel.parse(" https://github.com/owner/DiPlay-JiYue01/ ")?.slug)
        assertEquals("owner/DiPlay-JiYue01", UpdateChannel.parse("https://www.github.com/owner/DiPlay-JiYue01.git")?.slug)
    }

    @Test
    fun refusesMissingOrMalformedChannels() {
        for (raw in listOf(null, "", "   ", "owner", "owner/repo/extra", "https://gitlab.com/owner/repo",
            "owner/repo?token=secret", "owner/repo with space", "../repo", "owner/..")) {
            assertNull(raw, UpdateChannel.parse(raw))
        }
    }

    @Test
    fun buildsTheForkReleaseUrlsFromTheCompiledChannel() {
        val channel = UpdateChannel("my-owner", "DiPlay-JiYue01")
        assertEquals("my-owner/DiPlay-JiYue01", channel.slug)
        assertEquals("https://api.github.com/repos/my-owner/DiPlay-JiYue01/releases?per_page=5", channel.apiReleasesUrl)
        assertEquals("https://github.com/my-owner/DiPlay-JiYue01/releases", channel.releasesPageUrl)
        assertEquals(UpdateChannel.parse(BuildConfig.UPDATE_REPO), UpdateChannel.configured())
    }

    @Test
    fun unconfiguredBuildNeverFallsBackToUpstreamOrOpensTheNetwork() {
        var opened = false
        try {
            UpdateReleaseLookup.latest(
                installedVersion = "0.2.23-jiyue01.2",
                userAgent = "DiPlay/test",
                openConnection = {
                    opened = true
                    throw AssertionError("unconfigured lookup must not open a connection")
                },
                channel = null,
            )
            throw AssertionError("expected UpdateChannelNotConfiguredException")
        } catch (expected: UpdateChannelNotConfiguredException) {
            // Expected.
        }
        assertTrue(!opened)
    }

    @Test
    fun manualLookupUsesTheConfiguredRepositoryAndOffersTheNextForkRevision() {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.executor = Executors.newSingleThreadExecutor()
        server.createContext("/releases") { exchange ->
            val body = """
                [{"tag_name":"v0.2.23-jiyue01.3","draft":false,"body":"Fix in-car update button.","assets":[
                  {"name":"DiPlay-JiYue01-0.2.23-jiyue01.3.apk","browser_download_url":"https://github.com/my-owner/DiPlay-JiYue01/releases/download/v0.2.23-jiyue01.3/DiPlay-JiYue01-0.2.23-jiyue01.3.apk"},
                  {"name":"SHA256SUMS.txt","browser_download_url":"https://github.com/my-owner/DiPlay-JiYue01/releases/download/v0.2.23-jiyue01.3/SHA256SUMS.txt"}
                ]}]
            """.trimIndent().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val local = "http://${server.address.hostString}:${server.address.port}/releases"
            var requested: String? = null
            val release = UpdateReleaseLookup.latest(
                installedVersion = "0.2.23-jiyue01.2",
                userAgent = "DiPlay/test",
                openConnection = { url ->
                    requested = url.toString()
                    URL(local).openConnection()
                },
                channel = UpdateChannel("my-owner", "DiPlay-JiYue01"),
            )
            assertEquals("https://api.github.com/repos/my-owner/DiPlay-JiYue01/releases?per_page=5", requested)
            assertEquals("v0.2.23-jiyue01.3", release?.tagName)
            assertEquals("DiPlay-JiYue01-0.2.23-jiyue01.3.apk", release?.apkName)
            assertEquals("Fix in-car update button.", release?.releaseNotes)
        } finally {
            server.stop(0)
        }
    }
}
