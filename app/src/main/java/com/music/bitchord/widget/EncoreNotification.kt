package com.music.bitchord.widget

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.music.bitchord.BuildConfig
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.whatsnew.WhatsNew
import com.music.bitchord.ui.encore.ENCORE

/**
 * Encore's notification: an update installs with Sonara closed, so this says that it worked and
 * who left a note. Tapping it opens Sonara, where Encore is waiting. Quiet, posted once per
 * update, gone once Encore has been read, and never posted without the notification permission.
 */
class EncoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        // The same test the screen uses: a newer build than the one that ran last.
        if (AppSettings.justUpdated.value) EncoreNotification.post(context.applicationContext)
    }
}

object EncoreNotification {
    private const val CHANNEL_ID = "encore"
    private const val NOTIFICATION_ID = 0x5E4C

    fun post(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, ENCORE, NotificationManager.IMPORTANCE_LOW))
            val text = context.getString(
                R.string.encore_subtitle,
                BuildConfig.VERSION_NAME,
                WhatsNew.forVersion(BuildConfig.VERSION_NAME).author,
            )
            manager.notify(
                NOTIFICATION_ID,
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification_logo)
                    .setContentTitle(ENCORE)
                    .setContentText(text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    .setContentIntent(
                        PendingIntent.getActivity(
                            context,
                            NOTIFICATION_ID,
                            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        ),
                    )
                    .setAutoCancel(true)
                    .build(),
            )
        }
    }

    fun cancel(context: Context) {
        runCatching { context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
    }
}
