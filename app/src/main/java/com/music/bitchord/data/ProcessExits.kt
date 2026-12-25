package com.music.bitchord.data

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import com.music.bitchord.data.settings.AppSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Why the previous Sonara process ended, for Copy log.
 *
 * "It stops playing after a while" is reported from the run *after* the one
 * that stopped, so the log alone can't tell a phone that ended Sonara (low
 * memory, a battery manager) from a crash. Android 11 and later keeps the
 * answer, and this reads it once at start-up.
 */
object ProcessExits {

    fun record(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val app = context.applicationContext
        thread(name = "process-exits", isDaemon = true) {
            runCatching {
                val manager = app.getSystemService(ActivityManager::class.java) ?: return@runCatching
                val exits = manager.getHistoricalProcessExitReasons(app.packageName, 0, 16)
                    .filter { it.processName == app.packageName }
                val exit = exits.firstOrNull() ?: return@runCatching
                val text = describe(exit)
                TrackLog.previousExit = text
                TrackLog.i(TAG, "previous run ended: $text")
                // Older ones too: the phone keeps them across an update, so a
                // new build can explain crashes that happened before it.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    TrackLog.crashes = exits.filter { it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE }
                        .take(MAX_CRASHES)
                        .map { "${STAMP.format(Date(it.timestamp))} ${crashReport(it)}" }
                }
            }
        }
    }

    /**
     * What this phone allows Sonara to do in the background, and which output is chosen: what
     * decides whether a song survives the screen going off.
     */
    fun limits(context: Context): String = runCatching {
        val power = context.getSystemService(PowerManager::class.java)
        val activity = context.getSystemService(ActivityManager::class.java)
        val restricted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && activity?.isBackgroundRestricted == true
        "limits: battery=${if (power?.isIgnoringBatteryOptimizations(context.packageName) == true) "unrestricted" else "optimised"}" +
            " background=${if (restricted) "restricted" else "allowed"} powerSave=${power?.isPowerSaveMode == true}" +
            " bitPerfect=${AppSettings.bitPerfectMode.value} offload=${AppSettings.audioOffload.value}"
    }.getOrElse { "limits: unknown (${it.javaClass.simpleName})" }

    /**
     * Writes an uncaught exception to the log, and waits for it to reach the
     * disk, before the process dies of it.
     */
    fun catchCrashes() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                TrackLog.e(TAG, "Sonara crashed on ${thread.name}", error)
                TrackLog.drain(500, TimeUnit.MILLISECONDS)
            }
            previous?.uncaughtException(thread, error)
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun describe(exit: ApplicationExitInfo): String = buildString {
        append(reasonName(exit.reason))
        meaning(exit.reason)?.let { append(" ($it)") }
        append(" at ").append(STAMP.format(Date(exit.timestamp)))
        append(", while ").append(importanceName(exit.importance))
        if (exit.reason == ApplicationExitInfo.REASON_SIGNALED || exit.reason == ApplicationExitInfo.REASON_EXIT_SELF) {
            append(", status ").append(exit.status)
        }
        if (exit.pss > 0) append(", ${exit.pss / 1024} MB in use")
        exit.description?.takeIf { it.isNotBlank() }?.let { append(": ").append(it.take(300)) }
    }

    /** What Android recorded about a native crash, in [NativeCrashReport]'s words. */
    private fun crashReport(exit: ApplicationExitInfo): String = runCatching {
        val bytes = exit.traceInputStream?.use { it.readBytes() }
            ?: return@runCatching "the phone kept no crash report"
        NativeCrashReport.summarise(bytes) ?: "a crash report of ${bytes.size} bytes that could not be read"
    }.getOrElse { "the crash report could not be opened (${it.javaClass.simpleName})" }

    private fun reasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        ApplicationExitInfo.REASON_OTHER -> "OTHER"
        14 -> "FREEZER"
        15 -> "PACKAGE_STATE_CHANGE"
        16 -> "PACKAGE_UPDATED"
        else -> "UNKNOWN($reason)"
    }

    /** What a reader of a pasted log needs to know about the reason, in words. */
    private fun meaning(reason: Int): String? = when (reason) {
        ApplicationExitInfo.REASON_SIGNALED -> "ended by the system, often a phone's battery manager"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "the phone ran short of memory"
        ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE -> "Sonara crashed"
        ApplicationExitInfo.REASON_ANR -> "Sonara stopped responding"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "the system thought Sonara used too much battery or CPU"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "force-stopped, or cleared from recents by the phone"
        ApplicationExitInfo.REASON_OTHER -> "the phone gave another reason"
        else -> null
    }

    private fun importanceName(importance: Int): String = when {
        importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "on screen"
        importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "playing in the background"
        importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE -> "perceptible"
        importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "running a service"
        else -> "in the background, idle"
    }

    private val STAMP = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)
    private const val TAG = "Sonara"
    private const val MAX_CRASHES = 3
}
