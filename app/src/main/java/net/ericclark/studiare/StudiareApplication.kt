package net.ericclark.studiare

import android.app.Application
import androidx.work.Configuration
import kotlinx.coroutines.launch

// Pairs with AndroidManifest.xml's removal of WorkManager's default androidx.startup
// initializer — without that removal, WorkManager still eagerly initializes itself before this
// class even exists, making this Configuration.Provider a no-op. Together, the two switch
// WorkManager to on-demand initialization: it only sets up on the first real
// WorkManager.getInstance(...) call (already deep inside coroutines at every existing call site,
// not on the cold-start critical path), instead of unconditionally on every launch.
class StudiareApplication : Application(), Configuration.Provider {
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()

        // Pre-warm Room on a background thread as early as possible — FlashcardViewModel's own
        // first real query already runs on Dispatchers.IO (not blocking the main thread directly),
        // but it still can't start until MainActivity/the ViewModel exist. Opening the actual
        // SQLite connection (and running the version-check/migration path) here instead means
        // that cost is already paid, or at least well underway, in parallel with Compose's own
        // startup work, rather than entirely afterward. Measured (see the project's plan file):
        // this alone didn't move cold-start load time, since neither Room nor DataStore access
        // turned out to be the actual bottleneck — kept anyway since it's harmless and may still
        // help on a slower device or a colder page/disk cache than this emulator's.
        Thread {
            net.ericclark.studiare.data.AppDatabase.getDatabase(this).openHelper.writableDatabase
        }.start()

        // Same reasoning as Room's pre-warm above, for the "settings" DataStore instead.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            prewarmDataStore(this@StudiareApplication)
        }
    }
}
