package net.ericclark.studiare.components

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import net.ericclark.studiare.MainActivity
import net.ericclark.studiare.R

/**
 * Posts a one-shot notification reporting whether an automatic backup succeeded or failed -
 * gated by the "Backup notifications" toggle in Settings and only called for automatic runs (see
 * [ScheduledBackupWorker]'s `isAutomatic` check; a manual "Back up now" is already watched
 * on-screen). A single [Notification.Builder]/`notify()` call, not a foreground service, since
 * there's nothing ongoing to keep updating - unlike [net.ericclark.studiare.TimedSessionNotificationService].
 */
internal object BackupResultNotifier {
    private const val CHANNEL_ID = "BackupResultChannel_v1"
    private const val NOTIFICATION_ID = 4 // distinct from TimedSessionNotificationService's 2/3 and AudioStudyService's 1

    fun notify(context: Context, summary: BackupRunSummary) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        createNotificationChannel(context)

        val contentIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        val title = context.getString(
            if (summary.success) R.string.backup_notification_success_title else R.string.backup_notification_failure_title
        )
        val text = if (summary.success) {
            context.getString(R.string.backup_status_success)
        } else {
            context.getString(summary.failureReason.explanationStringRes())
        }

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setSmallIcon(R.drawable.studiare_solid)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        context.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, context.getString(R.string.backup_notification_channel_name), NotificationManager.IMPORTANCE_DEFAULT
            )
            channel.description = context.getString(R.string.backup_notification_channel_desc)
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }
}
