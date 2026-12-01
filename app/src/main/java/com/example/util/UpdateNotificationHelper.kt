package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object UpdateNotificationHelper {
    private const val CHANNEL_ID = "hisab_app_updates"
    private const val NOTIFICATION_ID = 32001
    private const val TAG = "UpdateNotification"

    fun hasNotificationPermission(context: Context): Boolean {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.update_notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.update_notification_channel_desc)
                    enableVibration(true)
                    enableLights(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun showUpdateRequiredNotification(
        context: Context,
        strings: AppStrings,
        currentVersion: String,
        latestVersion: String,
        updateUrl: String,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false

        ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = runCatching {
            String.format(strings.updateNotificationBody, latestVersion, currentVersion)
        }.getOrElse {
            "${strings.updateRequiredDesc} ($currentVersion -> $latestVersion)"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("${strings.appTitle} — ${strings.updateNotificationTitle}")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)

        val cleanUrl = updateUrl.trim().ifBlank { AppConfig.DEFAULT_UPDATE_URL }
        if (cleanUrl.startsWith("https://", ignoreCase = true) ||
            cleanUrl.startsWith("http://", ignoreCase = true) ||
            cleanUrl.startsWith("market://", ignoreCase = true)
        ) {
            val updateIntent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val updatePendingIntent = PendingIntent.getActivity(
                context,
                1,
                updateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, strings.updateNowButton, updatePendingIntent)
        }

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS denied at runtime: ${se.message}")
            false
        } catch (e: Exception) {
            Log.w(TAG, "Failed posting update notification: ${e.message}")
            false
        }
    }

    fun cancelUpdateNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }
    }

    fun launchUpdateUrl(context: Context, rawUrl: String): Boolean {
        val primaryUrl = rawUrl.trim().ifBlank { AppConfig.DEFAULT_UPDATE_URL }
        val openedPrimary = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(primaryUrl)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }.isSuccess
        if (openedPrimary) return true

        return runCatching {
            val fallbackIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(AppConfig.DEFAULT_UPDATE_URL)
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(fallbackIntent)
        }.isSuccess
    }
}
