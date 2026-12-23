package com.shilapi.xcertplay.update

import com.shilapi.xcertplay.host.BuildConfig

/**
 * The public GitHub repository that hosts this Jiyue fork's own releases. It is compiled in from
 * -PupdateRepo=owner/repo (or DIPLAY_UPDATE_REPO), never taken from a release note or an APK URL.
 * Keeping the channel fixed in the installed app prevents the stock upstream updates from replacing
 * the Jiyue package and lets each new build keep following the same release feed.
 */
internal data class UpdateChannel(val owner: String, val repo: String) {
    val slug: String get() = "$owner/$repo"
    val apiReleasesUrl: String get() = "https://api.github.com/repos/$owner/$repo/releases?per_page=5"
    val releasesPageUrl: String get() = "https://github.com/$owner/$repo/releases"

    companion object {
        private val SLUG = Regex("^([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)$")
        private val GITHUB_URL_PREFIX = Regex("^https?://(www\\.)?github\\.com/", RegexOption.IGNORE_CASE)

        fun parse(raw: String?): UpdateChannel? {
            var value = raw?.trim().orEmpty()
            if (value.isEmpty()) return null
            value = value.replace(GITHUB_URL_PREFIX, "").trim('/')
            if (value.endsWith(".git", ignoreCase = true)) value = value.dropLast(4)
            val match = SLUG.matchEntire(value) ?: return null
            val owner = match.groupValues[1]
            val repo = match.groupValues[2]
            if (owner in setOf(".", "..") || repo in setOf(".", "..")) return null
            return UpdateChannel(owner, repo)
        }

        fun configured(): UpdateChannel? = parse(BuildConfig.UPDATE_REPO)
    }
}
