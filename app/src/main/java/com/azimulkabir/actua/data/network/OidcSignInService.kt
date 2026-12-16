package com.azimulkabir.actua.data.network

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.diagnostics.DiagnosticsLog
import com.azimulkabir.actua.data.notifications.notificationLargeIcon
import com.azimulkabir.actua.data.preferences.withAppLanguage

/**
 * Keeps Actua's process running while the user finishes OpenID sign-in in the browser (#1917).
 *
 * The callback arrives on [OidcCallbackServer]'s loopback listener, which runs in this process. Once
 * the browser is in front, Android can freeze a background app's process, so the browser's request
 * to localhost is accepted by the kernel but never answered and the page loads forever. A short
 * foreground service holds the process out of the cached state for the sign-in window only. It does
 * no work of its own and stops as soon as the sign-in finishes, fails or is abandoned.
 */
class OidcSignInService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val started = runCatching {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE
                } else {
                    0
                },
            )
        }.onFailure { DiagnosticsLog.signInFailed(it) }.isSuccess
        DiagnosticsLog.signIn(if (started) "keep-alive service started" else "keep-alive service not started")
        if (!started) stopSelf()
        return START_NOT_STICKY
    }

    // A short service gets about three minutes. Sign-in can keep waiting after that; it simply loses
    // the protection against freezing, as it did before this service existed.
    override fun onTimeout(startId: Int) {
        DiagnosticsLog.signIn("keep-alive service timed out")
        stopForegroundAndSelf()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        DiagnosticsLog.signIn("keep-alive service timed out")
        stopForegroundAndSelf()
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(): android.app.Notification {
        val localized = withAppLanguage()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                localized.getString(R.string.openid_sign_in_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = localized.getString(R.string.openid_sign_in_channel_description)
                setShowBadge(false)
            },
        )
        val contentIntent = packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            ?.let { launch ->
                PendingIntent.getActivity(
                    this,
                    0,
                    launch,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_actua)
            .setLargeIcon(notificationLargeIcon())
            .setContentTitle(localized.getString(R.string.openid_sign_in_notification_title))
            .setContentText(localized.getString(R.string.complete_sign_in_browser))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "openid_sign_in"
        private const val NOTIFICATION_ID = 0x0D1C

        /** Starts the service. Call only while Actua is in the foreground, before opening the browser. */
        fun start(context: Context) {
            runCatching {
                context.startForegroundService(Intent(context, OidcSignInService::class.java))
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, OidcSignInService::class.java)) }
        }
    }
}
