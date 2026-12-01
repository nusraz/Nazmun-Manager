package com.example.util

import com.example.BuildConfig

object AppConfig {
    val CURRENT_VERSION_NAME: String
        get() = BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V").ifBlank { "1.0" }

    val CURRENT_VERSION_CODE: Long
        get() = BuildConfig.VERSION_CODE.toLong().coerceAtLeast(1L)

    val CURRENT_VERSION_NUMERIC: Long
        get() = parseVersionNumeric(CURRENT_VERSION_NAME)

    val VERSION_LABEL: String
        get() = formatVersionLabel(BuildConfig.VERSION_NAME)

    val DEFAULT_UPDATE_URL: String
        get() = "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"

    fun formatVersionLabel(rawVersion: String): String {
        val raw = rawVersion.trim()
        if (raw.isBlank()) return "V1.0"
        return if (raw.startsWith("v", ignoreCase = true)) {
            "V${raw.drop(1)}"
        } else {
            "V$raw"
        }
    }

    /**
     * Converts semantic version names like "3.2", "V3.2", "3.2.1", "3.10" into a
     * strictly comparable Long integer: major * 1_000_000 + minor * 1_000 + patch.
     */
    fun parseVersionNumeric(rawVersion: String): Long {
        val cleaned = rawVersion.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isBlank()) return 1L

        val segments = cleaned.split('.')
            .mapNotNull { part ->
                part.trim().takeWhile { it.isDigit() }.toLongOrNull()
            }
        if (segments.isEmpty()) return 1L

        val major = segments.getOrElse(0) { 0L }.coerceIn(0L, 9999L)
        val minor = segments.getOrElse(1) { 0L }.coerceIn(0L, 999L)
        val patch = segments.getOrElse(2) { 0L }.coerceIn(0L, 999L)
        val encoded = major * 1_000_000L + minor * 1_000L + patch
        return encoded.coerceAtLeast(1L)
    }

    fun isUpdateRequired(
        installedNumeric: Long,
        installedCode: Long,
        requiredNumeric: Long,
        requiredCode: Long,
    ): Boolean {
        if (requiredNumeric <= 0L && requiredCode <= 0L) return false
        if (requiredNumeric > installedNumeric) return true
        if (requiredNumeric < installedNumeric) return false
        return requiredCode > installedCode
    }

    fun isUpdateRequired(requiredNumeric: Long, requiredCode: Long): Boolean =
        isUpdateRequired(
            installedNumeric = CURRENT_VERSION_NUMERIC,
            installedCode = CURRENT_VERSION_CODE,
            requiredNumeric = requiredNumeric,
            requiredCode = requiredCode
        )

    fun isCurrentBuildNewerThan(remoteNumeric: Long, remoteCode: Long): Boolean {
        if (remoteNumeric <= 0L && remoteCode <= 0L) return true
        if (CURRENT_VERSION_NUMERIC > remoteNumeric) return true
        if (CURRENT_VERSION_NUMERIC < remoteNumeric) return false
        return CURRENT_VERSION_CODE > remoteCode
    }
}
