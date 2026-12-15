package com.music.bitchord.desktop

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.system.exitProcess

/**
 * Brings a Windows install up to the newest release with nobody clicking through an installer.
 *
 * The release's MSI is fetched into `%LOCALAPPDATA%\Sonara Updates` (resuming a broken download),
 * and its SHA-256 has to match the line for it in the same release's `SHA256SUMS.txt` before
 * anything is run. Then Windows Installer puts it in silently: `msiexec /i … /qn`. The build is a
 * per-user MSI, so no administrator prompt appears either.
 *
 * It installs either when asked ("Restart to update", which reopens Sonara afterwards) or on
 * its own when Sonara is quit with a checked installer waiting, so an update needs no action at
 * all. Nothing is written to Temp and no script is dropped and run: only Windows' own `cmd` and
 * `msiexec` are started, on a file whose hash is already known to be the published one — the
 * shape of a normal installer, not of the droppers antivirus engines look for.
 *
 * A copy that was not installed by the MSI (the portable zip), and macOS and Linux, keep the old
 * behaviour: the download opens in the browser.
 */
internal object DesktopUpdater {

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Available(val info: DesktopUpdateChecker.UpdateInfo) : State
        data class Downloading(
            val info: DesktopUpdateChecker.UpdateInfo,
            val bytes: Long,
            val total: Long,
            val bytesPerSecond: Long,
        ) : State {
            val fraction: Float? get() = if (total > 0) (bytes.toFloat() / total).coerceIn(0f, 1f) else null
        }
        data class Verifying(val info: DesktopUpdateChecker.UpdateInfo) : State
        data class Ready(val info: DesktopUpdateChecker.UpdateInfo, val installer: File) : State
        data class Installing(val info: DesktopUpdateChecker.UpdateInfo) : State
        data class Failed(val info: DesktopUpdateChecker.UpdateInfo?, val message: String) : State
    }

    private const val KEY_AUTO = "desktop_auto_update"
    private const val KEY_PENDING_VERSION = "desktop_update_pending_version"
    private const val KEY_PENDING_LOG = "desktop_update_pending_log"
    private const val KEY_FAILED_VERSION = "desktop_update_failed_version"
    private const val KEY_FAILED_COUNT = "desktop_update_failed_count"

    /** After this many silent installs of one version have not taken, the next one shows its UI. */
    private const val SILENT_ATTEMPTS = 2
    private const val RECHECK_MS = 6L * 60 * 60 * 1000
    private val OLE_MAGIC = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte())

    private val persistence by lazy { DesktopPersistence() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null
    private var started = false

    @Volatile
    private var installLaunched = false

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    /** The version the update dialog is open for; null once it is put away. */
    private val _prompt = MutableStateFlow<String?>(null)
    val prompt: StateFlow<String?> = _prompt.asStateFlow()
    private var prompted: String? = null

    private val _autoUpdate by lazy { MutableStateFlow(persistence.boolean(KEY_AUTO, true)) }
    val autoUpdate: StateFlow<Boolean> get() = _autoUpdate

    /** A failed install's own words, kept so the dialog and Settings can point at them. */
    @Volatile
    var lastInstallLog: File? = null
        private set

    /** Whether this copy can update itself: Windows, installed from the per-user MSI. */
    val installsInPlace: Boolean by lazy {
        DesktopPlatform.isWindows &&
            isMsiInstall(System.getProperty("jpackage.app-path"), System.getenv("LOCALAPPDATA"))
    }

    fun setAutoUpdate(on: Boolean) {
        persistence.saveBoolean(KEY_AUTO, on)
        _autoUpdate.value = on
        if (on) (state.value as? State.Available)?.let { download(it.info) }
    }

    /** Once per run: reads how the last install went, then checks now and every few hours. */
    fun start() {
        if (started) return
        started = true
        reviewLastInstall()
        Runtime.getRuntime().addShutdownHook(Thread(::installOnQuit, "sonara-update-on-quit"))
        scope.launch {
            while (isActive) {
                if (state.value.let { it is State.Idle || it is State.UpToDate || it is State.Failed }) check()
                delay(RECHECK_MS)
            }
        }
    }

    fun checkNow() {
        val s = state.value
        if (s is State.Checking || s is State.Downloading || s is State.Verifying || s is State.Installing) return
        scope.launch { check(userAsked = true) }
    }

    private suspend fun check(userAsked: Boolean = false) {
        val before = state.value
        _state.value = State.Checking
        val info = runCatching { DesktopUpdateChecker.check() }.getOrNull()
        if (info == null) {
            _state.value = if (before is State.Ready) before else State.UpToDate
            return
        }
        if (before is State.Ready && before.info.version == info.version) {
            _state.value = before
            return
        }
        _state.value = State.Available(info)
        if (userAsked || prompted != info.version) {
            prompted = info.version
            _prompt.value = info.version
        }
        if (installsInPlace && info.windowsMsiUrl != null && autoUpdate.value) download(info)
    }

    fun dismissPrompt() {
        _prompt.value = null
    }

    fun showPrompt() {
        when (val s = state.value) {
            is State.Available -> _prompt.value = s.info.version
            is State.Downloading -> _prompt.value = s.info.version
            is State.Verifying -> _prompt.value = s.info.version
            is State.Ready -> _prompt.value = s.info.version
            is State.Failed -> _prompt.value = s.info?.version ?: ""
            else -> Unit
        }
    }

    /** What the Download button does where in-place updating is not possible: the browser. */
    fun openInBrowser(info: DesktopUpdateChecker.UpdateInfo) {
        DesktopExternalLinks.open(info.downloadUrl ?: info.releaseUrl)
    }

    fun download(info: DesktopUpdateChecker.UpdateInfo) {
        val url = info.windowsMsiUrl
        if (!installsInPlace || url == null) {
            openInBrowser(info)
            return
        }
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            _state.value = State.Downloading(info, 0, 0, 0)
            _state.value = try {
                State.Ready(info, fetchInstaller(info, url))
            } catch (cancelled: CancellationException) {
                State.Available(info)
            } catch (failure: Exception) {
                DesktopTrackLog.log("update: ${info.version} failed: ${failure.message}")
                State.Failed(info, failure.message ?: failure.javaClass.simpleName)
            }
        }
    }

    /** Stops a download; the part already fetched is kept, and the next one carries on from it. */
    fun cancelDownload() {
        downloadJob?.cancel()
    }

    /**
     * Set by the app to stop the audio engine and media controls before quitting: exitProcess
     * would unload FFmpeg and WASAPI under a thread still inside them.
     */
    @Volatile
    var beforeExit: () -> Unit = {}

    /** Installs the checked MSI now and opens Sonara again afterwards. */
    fun restartToUpdate() {
        val ready = state.value as? State.Ready ?: return
        _state.value = State.Installing(ready.info)
        if (!launchInstaller(ready, relaunch = true)) {
            _state.value = State.Failed(ready.info, "Windows would not start the installer.")
            return
        }
        runCatching(beforeExit)
        exitProcess(0)
    }

    /** Quitting with a checked update waiting installs it, silently, on the way out. */
    private fun installOnQuit() {
        if (installLaunched || !autoUpdate.value) return
        val ready = state.value as? State.Ready ?: return
        if (!silentAllowed(ready.info.version)) return
        launchInstaller(ready, relaunch = false)
    }

    private fun silentAllowed(version: String): Boolean =
        persistence.string(KEY_FAILED_VERSION) != version ||
            persistence.string(KEY_FAILED_COUNT).toIntOrNull().let { (it ?: 0) < SILENT_ATTEMPTS }

    /** Whether the next install of [version] runs with its UI, after silent ones have failed. */
    fun showsInstallerUi(version: String): Boolean = !silentAllowed(version)

    private fun launchInstaller(ready: State.Ready, relaunch: Boolean): Boolean {
        if (installLaunched) return true
        val log = File(ready.installer.parentFile, "install-${ready.info.version}.log")
        val appPath = System.getProperty("jpackage.app-path")?.let(::File)
        val freshPath = System.getenv("LOCALAPPDATA")?.let { File(it, "Sonara${File.separator}Sonara.exe") }
        val relaunchTargets = if (relaunch) listOfNotNull(freshPath, appPath).distinct() else emptyList()
        val command = installCommand(
            msi = ready.installer,
            log = log,
            silent = silentAllowed(ready.info.version),
            relaunch = relaunchTargets,
        )
        persistence.saveString(KEY_PENDING_VERSION, ready.info.version)
        persistence.saveString(KEY_PENDING_LOG, log.path)
        return runCatching {
            ProcessBuilder(command)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            installLaunched = true
            DesktopTrackLog.log("update: installing ${ready.info.version} (relaunch=$relaunch)")
        }.onFailure {
            persistence.saveString(KEY_PENDING_VERSION, "")
            DesktopTrackLog.log("update: could not start msiexec: ${it.message}")
        }.isSuccess
    }

    /** Whether the install started last run took; a failed one is counted, so it is not retried forever. */
    private fun reviewLastInstall() {
        val pending = persistence.string(KEY_PENDING_VERSION).takeIf { it.isNotBlank() } ?: return
        persistence.saveString(KEY_PENDING_VERSION, "")
        val log = persistence.string(KEY_PENDING_LOG).takeIf { it.isNotBlank() }?.let(::File)
        if (!DesktopUpdateChecker.isNewer(pending, DesktopUpdateChecker.currentVersion)) {
            DesktopTrackLog.log("update: now on $pending")
            persistence.saveString(KEY_FAILED_VERSION, "")
            persistence.saveString(KEY_FAILED_COUNT, "0")
            // The installer has done its work; the next update downloads its own.
            updatesDirectory()?.listFiles()?.forEach { it.delete() }
            return
        }
        val count = if (persistence.string(KEY_FAILED_VERSION) == pending) {
            (persistence.string(KEY_FAILED_COUNT).toIntOrNull() ?: 0) + 1
        } else {
            1
        }
        persistence.saveString(KEY_FAILED_VERSION, pending)
        persistence.saveString(KEY_FAILED_COUNT, count.toString())
        lastInstallLog = log?.takeIf { it.isFile }
        DesktopTrackLog.log("update: $pending did not install (attempt $count); log ${log?.path}")
    }

    /** For tests: where installers go instead of %LOCALAPPDATA%. */
    internal var directoryOverride: File? = null

    private fun updatesDirectory(): File? =
        directoryOverride ?: System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }?.let { File(it, "Sonara Updates") }

    internal suspend fun fetchInstaller(info: DesktopUpdateChecker.UpdateInfo, url: String): File {
        val dir = updatesDirectory() ?: throw IOException("Windows did not say where local app data lives.")
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Could not create ${dir.path}.")
        val name = installerFileName(url) ?: throw IOException("The release's installer is not an MSI.")
        val target = File(dir, name)
        val part = File(dir, "$name.part")
        // Earlier versions' installers and halves are of no further use.
        dir.listFiles()?.filter { it.name != target.name && it.name != part.name && !it.name.endsWith(".log") }
            ?.forEach { it.delete() }

        val expected = publishedSha256(url, name)
            ?: throw IOException("The release has no checksum for $name, so it was not installed.")
        if (target.isFile) {
            _state.value = State.Verifying(info)
            if (sha256(target) == expected) return target
            target.delete()
        }
        downloadTo(info, url, part)
        _state.value = State.Verifying(info)
        val actual = sha256(part)
        if (actual != expected) {
            part.delete()
            throw IOException("The download did not match its published checksum, so it was thrown away.")
        }
        if (!part.inputStream().use { input -> input.readNBytes(OLE_MAGIC.size).contentEquals(OLE_MAGIC) }) {
            part.delete()
            throw IOException("The download is not a Windows Installer package.")
        }
        if (!part.renameTo(target)) throw IOException("Could not move the installer into place.")
        return target
    }

    private suspend fun downloadTo(info: DesktopUpdateChecker.UpdateInfo, url: String, part: File) {
        var attempts = 0
        while (true) {
            try {
                downloadOnce(info, url, part)
                return
            } catch (io: IOException) {
                // A dropped connection resumes from what is on disk; three in a row is a real failure.
                if (++attempts >= 3) throw io
                delay(2_000L * attempts)
            }
        }
    }

    private suspend fun downloadOnce(info: DesktopUpdateChecker.UpdateInfo, url: String, part: File) {
        val have = if (part.isFile) part.length() else 0L
        val connection = open(url).apply {
            if (have > 0) setRequestProperty("Range", "bytes=$have-")
        }
        try {
            val code = connection.responseCode
            val resumed = code == HttpURLConnection.HTTP_PARTIAL && have > 0
            if (code != HttpURLConnection.HTTP_OK && !resumed) {
                if (code == 416) part.delete() // the part is longer than the file: start over
                throw IOException("The download server answered $code.")
            }
            val offset = if (resumed) have else 0L
            val length = connection.contentLengthLong
            val total = if (length > 0) offset + length else -1L
            var bytes = offset
            var lastEmit = 0L
            var windowStart = System.nanoTime()
            var windowBytes = 0L
            var speed = 0L
            connection.inputStream.use { input ->
                FileOutputStream(part, resumed).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        kotlin.coroutines.coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        bytes += read
                        windowBytes += read
                        val now = System.nanoTime()
                        val elapsed = now - windowStart
                        if (elapsed >= 1_000_000_000L) {
                            val current = windowBytes * 1_000_000_000L / elapsed
                            speed = if (speed == 0L) current else (speed * 3 + current) / 4
                            windowStart = now
                            windowBytes = 0
                        }
                        if (now - lastEmit >= 150_000_000L) {
                            lastEmit = now
                            _state.value = State.Downloading(info, bytes, total, speed)
                        }
                    }
                }
            }
            if (total > 0 && bytes != total) throw IOException("The download stopped at $bytes of $total bytes.")
            _state.value = State.Downloading(info, bytes, if (total > 0) total else bytes, speed)
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "Sonara-Updater/${DesktopUpdateChecker.currentVersion}")
        }

    /** The hash published beside [url] in the release's SHA256SUMS.txt. */
    private fun publishedSha256(url: String, name: String): String? = runCatching {
        val connection = open(sumsUrlFor(url))
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            parseSha256Sums(connection.inputStream.bufferedReader().readText(), name)
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    // --- The parts with no I/O, tested in DesktopUpdaterTest. ---

    /** `…/releases/download/v2.2.2/Sonara-2.2.2-windows-x64.msi` → `…/releases/download/v2.2.2/SHA256SUMS.txt`. */
    internal fun sumsUrlFor(installerUrl: String): String =
        installerUrl.substringBefore('?').substringBeforeLast('/') + "/SHA256SUMS.txt"

    internal fun installerFileName(url: String): String? =
        url.substringBefore('?').substringAfterLast('/')
            .takeIf { it.endsWith(".msi", ignoreCase = true) && it.none { c -> c == '\\' || c == '"' || c == '%' || c == '&' } }

    /** The hash on [name]'s line of a `sha256sum` listing (`<hex>  <name>`, or `<hex> *<name>`). */
    internal fun parseSha256Sums(text: String, name: String): String? =
        text.lineSequence()
            .map { it.trim() }
            .mapNotNull { line ->
                val hash = line.substringBefore(' ').lowercase(Locale.ROOT)
                val file = line.substringAfter(' ').trim().removePrefix("*")
                if (file == name && hash.length == 64 && hash.all { it in '0'..'9' || it in 'a'..'f' }) hash else null
            }
            .firstOrNull()

    /**
     * Whether [appPath] (jpackage's `jpackage.app-path`, the running Sonara.exe) is the per-user
     * MSI install, which lives in `%LOCALAPPDATA%\<name>\`. The portable zip can be anywhere else.
     */
    internal fun isMsiInstall(appPath: String?, localAppData: String?): Boolean {
        if (appPath.isNullOrBlank() || localAppData.isNullOrBlank()) return false
        // Strings rather than File, so the test reads Windows paths the same on any host.
        fun norm(path: String) = path.replace('/', '\\').trimEnd('\\').lowercase(Locale.ROOT)
        val parent = norm(appPath).substringBeforeLast('\\', "").substringBeforeLast('\\', "")
        return parent.isNotEmpty() && parent == norm(localAppData)
    }

    /**
     * The command that installs [msi] and, once it is done, opens the first of [relaunch] that
     * exists. `start /wait` holds `cmd` until Windows Installer finishes; MSIRMSHUTDOWN=1 lets the
     * Restart Manager close Sonara if it is still holding its files when the installer gets there.
     */
    internal fun installCommand(msi: File, log: File, silent: Boolean, relaunch: List<File>): List<String> {
        val ui = if (silent) "/qn" else "/qb"
        val install = "start \"\" /wait msiexec.exe /i \"${msi.path}\" $ui /norestart MSIRMSHUTDOWN=1 /l*v \"${log.path}\""
        val reopen = when (relaunch.size) {
            0 -> ""
            1 -> " & start \"\" \"${relaunch[0].path}\""
            else -> relaunch.dropLast(1).foldRight("start \"\" \"${relaunch.last().path}\"") { candidate, otherwise ->
                "if exist \"${candidate.path}\" (start \"\" \"${candidate.path}\") else ($otherwise)"
            }.let { " & $it" }
        }
        return listOf("cmd.exe", "/d", "/s", "/c", "\"$install$reopen\"")
    }

    /** "12.4 MB of 340 MB · 3.1 MB/s". */
    internal fun progressLabel(bytes: Long, total: Long, bytesPerSecond: Long): String {
        fun mb(value: Long) = String.format(Locale.ROOT, if (value < 100L * 1024 * 1024) "%.1f MB" else "%.0f MB", value / 1_048_576.0)
        val amount = if (total > 0) "${mb(bytes)} / ${mb(total)}" else mb(bytes)
        return if (bytesPerSecond > 0) "$amount · ${mb(bytesPerSecond)}/s" else amount
    }
}
