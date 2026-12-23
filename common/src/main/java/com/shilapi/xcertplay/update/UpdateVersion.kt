package com.shilapi.xcertplay.update

import java.math.BigInteger

internal object UpdateVersion {
    // A missing pre-release part (0.2.23) outranks one (0.2.23-jiyue01.2). For equal cores,
    // dot-separated identifiers compare numerically where possible, so the fork's own build
    // revisions -jiyue01.2 < -jiyue01.3 < -jiyue01.10 work as expected.
    private val VERSION = Regex("(\\d+)\\.(\\d+)\\.(\\d+)(?:-([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*))?")

    private data class Parsed(val core: Triple<Int, Int, Int>, val preRelease: List<String>?)

    private fun parseDetailed(value: String): Parsed? {
        // tag_name comes from GitHub. A field wider than Int would throw in toInt().
        val match = VERSION.find(value) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].toIntOrNull() ?: return null
        val patch = match.groupValues[3].toIntOrNull() ?: return null
        val pre = match.groupValues[4].takeIf { it.isNotEmpty() }?.split('.')
        return Parsed(Triple(major, minor, patch), pre)
    }

    internal fun parse(value: String): Triple<Int, Int, Int>? = parseDetailed(value)?.core

    internal fun isNewer(remote: String, installed: String): Boolean {
        val target = parseDetailed(remote) ?: return false
        val current = parseDetailed(installed) ?: return true
        val coreOrder = when {
            target.core.first != current.core.first -> target.core.first.compareTo(current.core.first)
            target.core.second != current.core.second -> target.core.second.compareTo(current.core.second)
            target.core.third != current.core.third -> target.core.third.compareTo(current.core.third)
            else -> 0
        }
        if (coreOrder != 0) return coreOrder > 0
        val targetPre = target.preRelease
        val currentPre = current.preRelease
        if (targetPre == null && currentPre == null) return false
        // A final release is newer than a pre-release of the same numeric core.
        if (targetPre == null) return true
        if (currentPre == null) return false
        for (index in 0 until minOf(targetPre.size, currentPre.size)) {
            val order = compareIdentifier(targetPre[index], currentPre[index])
            if (order != 0) return order > 0
        }
        // 1.0-alpha.1 is newer than 1.0-alpha.
        return targetPre.size > currentPre.size
    }

    private fun compareIdentifier(left: String, right: String): Int {
        val leftNumber = left.digitsAsBigInteger()
        val rightNumber = right.digitsAsBigInteger()
        if (leftNumber != null && rightNumber != null) return leftNumber.compareTo(rightNumber)
        // SemVer: numeric identifiers have lower precedence than non-numeric ones.
        if (leftNumber != null) return -1
        if (rightNumber != null) return 1
        return left.compareTo(right)
    }

    private fun String.digitsAsBigInteger(): BigInteger? =
        if (isNotEmpty() && all { it in '0'..'9' }) runCatching { BigInteger(this) }.getOrNull() else null
}
