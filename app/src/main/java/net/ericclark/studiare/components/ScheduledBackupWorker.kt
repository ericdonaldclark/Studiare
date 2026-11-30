package net.ericclark.studiare.components

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import net.ericclark.studiare.PreferenceManager
import kotlinx.coroutines.flow.first

/**
 * Used for both the periodic schedule and the manual "Back up now" one-time request — same code
 * path either way, so testing "Back up now" live exercises exactly what the schedule will run.
 * [EXTRA_IS_AUTOMATIC] distinguishes the two only for the result notification (see
 * [FlashcardViewModel.triggerScheduledBackupNow]/the periodic request in its init block) - a
 * manual run is already watched on-screen, so it never posts one regardless of the setting.
 */
class ScheduledBackupWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val summary = ScheduledBackupManager(applicationContext).runBackup()
        val isAutomatic = inputData.getBoolean(EXTRA_IS_AUTOMATIC, true)
        if (isAutomatic && PreferenceManager(applicationContext).backupNotificationsEnabledFlow.first()) {
            BackupResultNotifier.notify(applicationContext, summary)
        }
        return if (summary.success) Result.success() else Result.failure()
    }

    companion object {
        const val PERIODIC_WORK_NAME = "studiare_scheduled_backup"
        const val MANUAL_WORK_NAME = "studiare_manual_backup"
        const val EXTRA_IS_AUTOMATIC = "is_automatic"
    }
}
