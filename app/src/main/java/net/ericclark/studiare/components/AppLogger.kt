package net.ericclark.studiare.components

import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * Centralized logging object.
 * - Logs to standard Android Logcat for debugging.
 * - Forwards non-fatal errors and critical logs to Firebase Crashlytics.
 */
object AppLogger {
    private const val TAG = "AppLogger"

    // Store the debug state locally so we don't reference BuildConfig in this file
    private var isDebug: Boolean = false

    // The default FirebaseApp is now initialized lazily, deferred until after the first Compose
    // frame draws (see MainActivity.onCreate()'s comment) rather than unconditionally before this
    // Activity even exists — so, unlike before, it's possible (if unlikely) for one of this
    // object's other methods to run before that deferred init has happened yet, e.g. from an
    // exception handler that fires very early. FirebaseCrashlytics.getInstance() throws
    // IllegalStateException in that case; every Crashlytics call below goes through this so the
    // Log.* calls still work regardless, and a stray early call is silently dropped instead of
    // crashing the app.
    private fun crashlyticsOrNull(): FirebaseCrashlytics? = try {
        FirebaseCrashlytics.getInstance()
    } catch (e: IllegalStateException) {
        null
    }

    /**
     * Initialize the logger.
     * @param isDebugBuild Pass BuildConfig.DEBUG from your Application or Activity here.

    fun init(isDebugBuild: Boolean) {
        this.isDebug = isDebugBuild
        // Configure Crashlytics based on the passed flag
        FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(!isDebugBuild)
    }
     */
    fun init(isDebugBuild: Boolean) {
        this.isDebug = isDebugBuild
        // Temporarily force it on for testing
        crashlyticsOrNull()?.setCrashlyticsCollectionEnabled(true)
    }

    fun setUserId(userId: String) {
        crashlyticsOrNull()?.setUserId(userId)
    }

    fun setCustomKey(key: String, value: String) {
        crashlyticsOrNull()?.setCustomKey(key, value)
    }

    fun d(tag: String, message: String) {
        // Use the local property, NOT BuildConfig
        if (isDebug) {
            Log.d(tag, message)
        }
    }

    fun i(tag: String, message: String) {
        Log.i(tag, message)
        // Optional: Log important info steps to Crashlytics logs (not as issues)
        crashlyticsOrNull()?.log("$tag: $message")
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        Log.w(tag, message, throwable)
        crashlyticsOrNull()?.log("WARNING: $tag: $message")
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        Log.e(tag, message, throwable)

        // Record non-fatal exception
        if (throwable != null) {
            crashlyticsOrNull()?.recordException(throwable)
        } else {
            // If there's no exception object, create one to capture the stack trace
            crashlyticsOrNull()?.recordException(Exception("$tag: $message"))
        }
    }
}