package com.example.util

import com.example.BuildConfig

object AppConfig {
    val VERSION_LABEL: String
        get() {
            val raw = BuildConfig.VERSION_NAME.trim()
            return if (raw.startsWith("v", ignoreCase = true)) {
                "V${raw.drop(1)}"
            } else {
                "V$raw"
            }
        }
}
