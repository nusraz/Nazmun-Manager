package com.example.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
@Immutable
data class AppReleaseConfig(
    val minVersionName: String = "",
    val minVersionNumeric: Long = 0L,
    val minVersionCode: Long = 0L,
    val latestVersionName: String = "",
    val updateUrl: String = "",
    val releaseNotes: String = "",
    val updatedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)
