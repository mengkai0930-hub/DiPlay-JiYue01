package com.shilapi.xcertplay.update

import java.io.IOException
import java.net.URL
import java.net.URLConnection

/**
 * The lookup worked and found no release newer than the installed build. A download that meets this
 * reports "up to date"; it is told apart by type, never by comparing a translated message.
 */
internal class NoNewerReleaseException : IOException("No newer release")

/** This APK was built without its own release repository; it must never fall back to upstream BYD builds. */
internal class UpdateChannelNotConfiguredException : IOException("Update channel is not configured")

internal object UpdateReleaseLookup {
    fun latest(
        installedVersion: String,
        userAgent: String,
        openConnection: (URL) -> URLConnection = { it.openConnection() },
        channel: UpdateChannel? = UpdateChannel.configured(),
    ): UpdateRelease? {
        val target = channel ?: throw UpdateChannelNotConfiguredException()
        val json = UpdateClient.fetchText(
            target.apiReleasesUrl,
            "application/vnd.github+json",
            userAgent,
            openConnection,
        )
        val release = UpdateCatalog.parse(json) ?: return null
        return release.takeIf { UpdateVersion.isNewer(it.tagName, installedVersion) }
    }
}
