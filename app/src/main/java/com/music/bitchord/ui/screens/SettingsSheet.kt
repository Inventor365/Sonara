package com.music.bitchord.ui.screens

import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.wear.WatchInstaller
import android.content.Context
import androidx.annotation.StringRes
import android.content.Intent
import android.media.AudioFormat
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ScrollState
import androidx.compose.material.icons.Icons
import com.music.bitchord.ui.theme.themeEdge
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explicit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.WebAssetOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Wifi
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import com.music.bitchord.data.DataUsageTracker
import com.music.bitchord.data.AutoClearCacheInterval
import com.music.bitchord.data.AutoClearCacheSizeLimit
import com.music.bitchord.data.lyrics.translationLanguageName
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.music.bitchord.ui.components.DecoderFormatHeader
import com.music.bitchord.ui.components.ReorderableDecoderList
import com.music.bitchord.ui.components.IosSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.music.bitchord.ui.components.reveal
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import kotlin.math.abs
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import com.music.bitchord.AppIcon
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import com.music.bitchord.ui.components.PillSegmentedControl
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.components.languageDisplayNameRes
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.SearchField
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.performance.resolvePerformanceRefreshRate
import com.music.bitchord.ui.performance.RefreshRatePolicy
import com.music.bitchord.ui.performance.RefreshRatePreference
import com.music.bitchord.ui.performance.supportedPerformanceRefreshRates
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.scrobbling.LastFM
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.DownloadMode
import com.music.bitchord.data.settings.ExternalDownloaderApp
import com.music.bitchord.data.settings.NetworkTransport
import com.music.bitchord.data.settings.OutputPcmMode
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.playback.AudioOutputStatus
import com.music.bitchord.playback.ExternalLinks
import com.music.bitchord.playback.AudioDecoders
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.data.settings.AutomixPerformanceMode
import com.music.bitchord.playback.smart.AutomixModels
import com.music.bitchord.R
import com.music.bitchord.data.sources.AtmosOutput
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.DownloadQuality
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.data.settings.SpatialMode
import com.music.bitchord.data.settings.AppFont
import com.music.bitchord.data.settings.AudioFocusOption
import com.music.bitchord.data.settings.PlayerTheme
import com.music.bitchord.data.stats.Backup
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.ui.player.fullBleedArtworkAvailable
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.material.icons.rounded.Grain
import java.util.Locale
import com.music.bitchord.ui.sonara.MonoStyle
import com.music.bitchord.ui.components.pressScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.modes.ModeController
import com.music.bitchord.data.modes.DataSaverSetting
import com.music.bitchord.data.modes.LowPowerSetting
import com.music.bitchord.data.modes.ModeVideo
import com.music.bitchord.data.modes.ModeTrigger
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BatteryAlert

/**
 * Grouped settings, in the shape phones have taught people to expect: inset
 * cards of rows, a leading glyph per row, the current value on the right, and a
 * plain-language footer under any group whose effect isn't obvious from its
 * title. Anything with more than two choices opens a sheet rather than pushing
 * a row of chips into the layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    /** The window's width, for the gates that depend on it. */
    windowWidth: Dp,
    signedIn: Boolean,
    account: Account?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onAccountScrobbling: () -> Unit,
    onEqualizer: () -> Unit,
    onOpenReplay: () -> Unit,
    /** Opens [DriveBackupScreen], under Backup and Restore. */
    onDriveBackup: () -> Unit,
    onLyricsSources: () -> Unit,
    onTranslationLanguage: () -> Unit,
    onSources: () -> Unit,
    onListenTogether: () -> Unit,
    onWearOs: () -> Unit,
    onSpotifyCanvasAuth: () -> Unit,
    onAppLanguage: () -> Unit,
    onEditSignatureApi: () -> Unit,
    /** Opens the app-wide proxy editor, under Network. */
    onEditProxy: () -> Unit = {},
    /**
     * Asks before [mode] is turned on: it hands volume to the DAC at full
     * scale. Shown in the app's frosted alert, which needs the app's blur.
     */
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    /** Asks before a DAC with no settable volume may play at full scale. */
    onConfirmFixedVolume: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    /**
     * The category this page is, or null for the main page — which lists the
     * categories rather than their rows, until something is typed into its
     * search field.
     */
    section: SettingsCategory? = null,
    /** Opens one category as a page of its own. */
    onOpenSection: (SettingsCategory) -> Unit = {},
    /** Opens a choice with more options than its row can show, as a page. */
    onOpenChoice: (SettingsChoiceKind) -> Unit = {},
    onPickDownloadFolder: () -> Unit = {},
    onResetDownloadFolder: () -> Unit = {},
) {
    val context = LocalContext.current

    val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
    val cellularQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
    val networkTransport by AppSettings.networkTransport.collectAsStateWithLifecycle()
    val crossfade by AppSettings.crossfadeSeconds.collectAsStateWithLifecycle()
    val smartFade by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val automixModels by AutomixModels.state.collectAsStateWithLifecycle()
    val automixPerformance by AppSettings.automixPerformanceMode.collectAsStateWithLifecycle()
    val skipSilence by AppSettings.skipSilence.collectAsStateWithLifecycle()
    val playbackSpeed by AppSettings.playbackSpeed.collectAsStateWithLifecycle()
    val sleepTimerFadeOut by AppSettings.sleepTimerFadeOut.collectAsStateWithLifecycle()
    val audioFocusOption by AppSettings.audioFocusOption.collectAsStateWithLifecycle()
    val rememberShuffleState by AppSettings.rememberShuffleState.collectAsStateWithLifecycle()
    val dolbyAtmos by AppSettings.dolbyAtmos.collectAsStateWithLifecycle()
    val directSourceStream by AppSettings.directSourceStream.collectAsStateWithLifecycle()
    // Route-dependent, so observed rather than read once. The decoder check is
    // only half the answer; AtmosOutput also watches speakers, wired
    // headphones, Bluetooth and HDMI, and keeps generic Spatializer support
    // out of the Atmos verdict.
    val atmosOutput by AtmosOutput.state.collectAsStateWithLifecycle()
    val dolbyAtmosSupported = atmosOutput.supported
    val spatialMode by AppSettings.spatialMode.collectAsStateWithLifecycle()
    val eightDRotationSeconds by AppSettings.eightDRotationSeconds.collectAsStateWithLifecycle()
    val eightDIntensity by AppSettings.eightDIntensity.collectAsStateWithLifecycle()
    val autoPlayRecognizedSong by AppSettings.autoPlayRecognizedSong.collectAsStateWithLifecycle()
    val nerdStats by AppSettings.showNerdStats.collectAsStateWithLifecycle()
    val bestPart by AppSettings.showBestPart.collectAsStateWithLifecycle()
    val listenTogetherButton by AppSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    val externalLinks by AppSettings.externalLinks.collectAsStateWithLifecycle()
    val keepScreenOn by AppSettings.keepScreenOn.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimationPref.collectAsStateWithLifecycle()
    val navLabels by AppSettings.showNavLabels.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlurPref.collectAsStateWithLifecycle()
    val disableBlendEffects by AppSettings.disableBlendEffects.collectAsStateWithLifecycle()
    val liquidGlass by AppSettings.liquidGlass.collectAsStateWithLifecycle()
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val progressiveBlur by AppSettings.progressiveBlur.collectAsStateWithLifecycle()
    val liquidGlassSupported = isGlassSupported()
    val lyricsBlur by AppSettings.lyricsBlur.collectAsStateWithLifecycle()
    val lyricsGlowStyle by AppSettings.lyricsGlowStyle.collectAsStateWithLifecycle()
    val lyricsBloom by AppSettings.lyricsBloom.collectAsStateWithLifecycle()
    val animatedCanvas by AppSettings.animatedCanvasPref.collectAsStateWithLifecycle()
    val disableArtistVideo by AppSettings.disableArtistVideo.collectAsStateWithLifecycle()
    val canvasOverCellular by AppSettings.canvasOverCellular.collectAsStateWithLifecycle()
    val signatureApiEnabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()
    val signatureApiUrl by AppSettings.signatureApiUrl.collectAsStateWithLifecycle()
    val proxyEnabled by AppSettings.proxyEnabled.collectAsStateWithLifecycle()
    val proxyProtocol by AppSettings.proxyProtocol.collectAsStateWithLifecycle()
    val proxyHost by AppSettings.proxyHost.collectAsStateWithLifecycle()
    val proxyPort by AppSettings.proxyPort.collectAsStateWithLifecycle()
    val fullBleedArtwork by AppSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val extendAnimatedArtwork by AppSettings.extendAnimatedArtwork.collectAsStateWithLifecycle()
    val fullBleedDetailArtwork by AppSettings.fullBleedDetailArtwork.collectAsStateWithLifecycle()
    val disableDetailGradients by AppSettings.disableDetailGradients.collectAsStateWithLifecycle()
    val showTotalDuration by AppSettings.showTotalDuration.collectAsStateWithLifecycle()
    val playerTheme by AppSettings.playerTheme.collectAsStateWithLifecycle()
    val playerStyle by AppSettings.playerStyle.collectAsStateWithLifecycle()
    val syncedLyrics by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val hideLyricsPreview by AppSettings.hideLyricsPreview.collectAsStateWithLifecycle()
    val lyricsSources by AppSettings.lyricsSources.collectAsStateWithLifecycle()
    val flacDecoderOrder by AppSettings.flacDecoderOrder.collectAsStateWithLifecycle()
    val flacDecodersEnabled by AppSettings.flacDecodersEnabled.collectAsStateWithLifecycle()
    val aacDecoderOrder by AppSettings.aacDecoderOrder.collectAsStateWithLifecycle()
    val aacDecodersEnabled by AppSettings.aacDecodersEnabled.collectAsStateWithLifecycle()
    val opusDecoderOrder by AppSettings.opusDecoderOrder.collectAsStateWithLifecycle()
    val opusDecodersEnabled by AppSettings.opusDecodersEnabled.collectAsStateWithLifecycle()
    val mp3DecoderOrder by AppSettings.mp3DecoderOrder.collectAsStateWithLifecycle()
    val mp3DecodersEnabled by AppSettings.mp3DecodersEnabled.collectAsStateWithLifecycle()
    val vorbisDecoderOrder by AppSettings.vorbisDecoderOrder.collectAsStateWithLifecycle()
    val vorbisDecodersEnabled by AppSettings.vorbisDecodersEnabled.collectAsStateWithLifecycle()
    val translationLanguage by AppSettings.translationLanguage.collectAsStateWithLifecycle()
    val theme by AppSettings.themeMode.collectAsStateWithLifecycle()
    val appTheme by AppSettings.appTheme.collectAsStateWithLifecycle()
    val themeIconOn by AppSettings.themeIcon.collectAsStateWithLifecycle()
    val appFont by AppSettings.appFont.collectAsStateWithLifecycle()
    val sessionId by AppSettings.audioSessionId.collectAsStateWithLifecycle()
    val outputPcmMode by AppSettings.outputPcmMode.collectAsStateWithLifecycle()
    val preferUsbDac by AppSettings.preferUsbDac.collectAsStateWithLifecycle()
    val bitPerfectMode by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
    val bitPerfectStatus by BitPerfectOutput.status.collectAsStateWithLifecycle()
    val bitPerfectReady by BitPerfectOutput.ready.collectAsStateWithLifecycle()
    val dacVolume by BitPerfectOutput.hardwareVolume.collectAsStateWithLifecycle()
    val usbAllowFixedVolume by AppSettings.usbAllowFixedVolume.collectAsStateWithLifecycle()
    val usbAttenuateStartupVolume by AppSettings.usbAttenuateStartupVolume.collectAsStateWithLifecycle()
    val convertForLimitedDac by AppSettings.convertForLimitedDac.collectAsStateWithLifecycle()
    val loudnessNormalization by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val loudnessOffOnSpeaker by AppSettings.loudnessOffOnSpeaker.collectAsStateWithLifecycle()
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()
    val playingFormat by NerdStats.current.collectAsStateWithLifecycle()
    val playingDolbyAtmos = playingFormat?.isDolbyAtmos == true
    val cacheLimitBytes by AppSettings.audioCacheLimitBytes.collectAsStateWithLifecycle()
    val showCacheFolder by AppSettings.showCacheFolder.collectAsStateWithLifecycle()
    val downloadQuality by AppSettings.downloadQuality.collectAsStateWithLifecycle()
    val downloadMode by AppSettings.downloadMode.collectAsStateWithLifecycle()
    val externalDownloaderApp by AppSettings.externalDownloaderApp.collectAsStateWithLifecycle()
    val externalDownloaderPackage by AppSettings.externalDownloaderPackage.collectAsStateWithLifecycle()
    var showCustomDownloaderPackageDialog by remember { mutableStateOf(false) }
    val wifiOnlyDownloads by AppSettings.wifiOnlyDownloads.collectAsStateWithLifecycle()
    val exportDownloads by AppSettings.exportDownloads.collectAsStateWithLifecycle()
    val autoDownloadPlaylists by AppSettings.autoDownloadPlaylists.collectAsStateWithLifecycle()
    val customDownloadFolderLabel by AppSettings.customDownloadFolderLabel.collectAsStateWithLifecycle()
    val sponsorBlock by AppSettings.sponsorBlock.collectAsStateWithLifecycle()
    val downloadPreferLossless by AppSettings.downloadPreferLossless.collectAsStateWithLifecycle()
    val syncDownloadedPlaylists by AppSettings.syncDownloadedPlaylists.collectAsStateWithLifecycle()
    val downloadLikedSongs by AppSettings.downloadLikedSongs.collectAsStateWithLifecycle()
    val stopOnTaskRemoved by AppSettings.stopOnTaskRemoved.collectAsStateWithLifecycle()
    val hideVolumeBar by AppSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val hideStatusBarInPlayer by AppSettings.hideStatusBarInPlayer.collectAsStateWithLifecycle()
    val hideStatusBarAppWide by AppSettings.hideStatusBarAppWide.collectAsStateWithLifecycle()
    val hideSongStatus by AppSettings.hideSongStatus.collectAsStateWithLifecycle()
    val autoPlayOnBluetoothConnection by AppSettings.autoPlayOnBluetoothConnection.collectAsStateWithLifecycle()
    val hidePlayerHandle by AppSettings.hidePlayerHandle.collectAsStateWithLifecycle()
    val showQueueHistory by AppSettings.showQueueHistory.collectAsStateWithLifecycle()
    val swipeToPlayNext by AppSettings.swipeToPlayNext.collectAsStateWithLifecycle()
    val dontRepeatSuggestions by AppSettings.dontRepeatSuggestions.collectAsStateWithLifecycle()
    val blockExplicit by AppSettings.blockExplicit.collectAsStateWithLifecycle()
    val preferMusicOnly by AppSettings.preferMusicOnly.collectAsStateWithLifecycle()
    val squareVideoThumbnails by AppSettings.squareVideoThumbnails.collectAsStateWithLifecycle()
    val hideRecents by AppSettings.hideRecents.collectAsStateWithLifecycle()
    val incognitoMode by AppSettings.incognitoMode.collectAsStateWithLifecycle()
    val hideHomeVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val hideTopPicks by AppSettings.hideTopPicks.collectAsStateWithLifecycle()
    val hideHomeMoods by AppSettings.hideHomeMoods.collectAsStateWithLifecycle()
    val hideTrending by AppSettings.hideTrending.collectAsStateWithLifecycle()
    val hideHomeNewReleases by AppSettings.hideHomeNewReleases.collectAsStateWithLifecycle()
    val zenMode by AppSettings.zenMode.collectAsStateWithLifecycle()
    val homeSpeedDial by AppSettings.homeSpeedDial.collectAsStateWithLifecycle()
    val smartVersionAlignment by AppSettings.smartVersionAlignment.collectAsStateWithLifecycle()
    val filterNonMusicAudio by AppSettings.filterNonMusicAudio.collectAsStateWithLifecycle()
    val localMusicFolderUri by AppSettings.localMusicFolderUri.collectAsStateWithLifecycle()
    val highPerformanceMode by AppSettings.highPerformanceMode.collectAsStateWithLifecycle()
    val refreshRatePreference by AppSettings.refreshRatePreference.collectAsStateWithLifecycle()
    val modePrefs by ModeController.preferences.collectAsStateWithLifecycle()
    val modesActive by ModeController.active.collectAsStateWithLifecycle()
    val audioOffload by AppSettings.audioOffload.collectAsStateWithLifecycle()
    val performanceRefreshRate by AppSettings.performanceRefreshRate.collectAsStateWithLifecycle()
    val currentDisplay = LocalView.current.display
    val supportedRefreshRates = remember(currentDisplay) {
        currentDisplay.supportedPerformanceRefreshRates()
    }
    val selectedPerformanceRefreshRate = remember(currentDisplay, performanceRefreshRate) {
        currentDisplay.resolvePerformanceRefreshRate(performanceRefreshRate)
    }

    LaunchedEffect(selectedPerformanceRefreshRate, performanceRefreshRate) {
        if (selectedPerformanceRefreshRate != performanceRefreshRate) {
            AppSettings.setPerformanceRefreshRate(selectedPerformanceRefreshRate)
        }
    }

    // Scrobbling states
    val lastfmEnabled by AppSettings.lastfmEnabled.collectAsStateWithLifecycle()
    val lastfmUsername by AppSettings.lastfmUsername.collectAsStateWithLifecycle()
    val lastfmSessionKey by AppSettings.lastfmSessionKey.collectAsStateWithLifecycle()
    val lastfmScrobbleEnabled by AppSettings.lastfmScrobbleEnabled.collectAsStateWithLifecycle()
    val lastfmNowPlayingEnabled by AppSettings.lastfmNowPlaying.collectAsStateWithLifecycle()
    val scrobbleMinDuration by AppSettings.scrobbleMinDuration.collectAsStateWithLifecycle()
    val scrobbleDelayPercent by AppSettings.scrobbleDelayPercent.collectAsStateWithLifecycle()
    val scrobbleDelaySeconds by AppSettings.scrobbleDelaySeconds.collectAsStateWithLifecycle()
    val listenBrainzEnabled by AppSettings.listenBrainzEnabled.collectAsStateWithLifecycle()
    val listenBrainzToken by AppSettings.listenBrainzToken.collectAsStateWithLifecycle()

    val replayGenres by AppSettings.replayGenres.collectAsStateWithLifecycle()

    // Read here so the row can say "In a party · ABC123" rather than making
    // somebody open the screen to find out whether they are still in one.
    val party by ListenTogether.state.collectAsStateWithLifecycle()
    val equalizerOn by AppSettings.equalizerEnabled.collectAsStateWithLifecycle()
    val onMeteredNetwork by AppSettings.meteredConnection.collectAsStateWithLifecycle()
    val modeDevice by ModeController.device.collectAsStateWithLifecycle()

    // Filters the rows below — see [SettingsSearch]. Blank shows everything,
    // exactly as if the field weren't there.
    // Saveable so a search survives a trip into one of the pages it found.
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // What the last export or import did, shown on the row that did it rather
    // than as a toast: a backup is the one action here whose outcome nobody can
    // check by looking at the app afterwards. Held per direction, or an import's
    // result reports itself under the word "Export".
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var importStatus by remember { mutableStateOf<String?>(null) }
    var confirmImport by remember { mutableStateOf(false) }
    var confirmClearSongCache by remember { mutableStateOf(false) }
    var confirmResetApp by remember { mutableStateOf(false) }
    var confirmDeleteAutomixModel by remember { mutableStateOf(false) }
    var showPerformanceWarning by remember { mutableStateOf(false) }
    var showPerformanceConfirmation by remember { mutableStateOf(false) }
    val backupScope = rememberCoroutineScope()

    val batterySettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        // Back from the battery page: set to Unrestricted there, that was the only thing in
        // the way, so the mode simply goes on; otherwise ask, as before.
        if (batteryUnrestricted(context)) AppSettings.setHighPerformanceMode(true) else showPerformanceConfirmation = true
    }
    val localMusicFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { folder ->
        if (folder == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                folder,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        AppSettings.setLocalMusicFolderUri(folder.toString())
    }

    /**
     * Both halves go through the system document picker rather than a path of
     * this app's own choosing. That is what puts the file somewhere the user can
     * actually find it — Drive, Files, a folder they already back up — and it
     * means neither direction needs a storage permission, since the grant
     * arrives with the document they picked.
     */
    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { target ->
        if (target == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            exportStatus = Backup.exportTo(context, target).fold(
                onSuccess = { months ->
                    context.getString(R.string.export_succeeded, context.countOfMonths(months))
                },
                onFailure = {
                    context.getString(R.string.export_failed, it.message ?: context.getString(R.string.unknown_error))
                },
            )
        }
    }
    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            importStatus = Backup.importFrom(context, source).fold(
                onSuccess = {
                    context.getString(R.string.import_succeeded, context.countOfMonths(it.months), it.from)
                },
                onFailure = {
                    context.getString(R.string.import_failed, it.message ?: context.getString(R.string.unknown_error))
                },
            )
        }
    }
    var showListenBrainzTokenDialog by remember { mutableStateOf(false) }
    var showLastfmLoginDialog by remember { mutableStateOf(false) }
    val scrobbleScope = rememberCoroutineScope()

    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }

    // Made fresh on every pass rather than remembered: it tallies the rows
    // that answered to the query, and that tally has to start from zero each
    // time the query changes.
    //
    // A category page shows all of its rows, so it searches for nothing. The
    // main page searches every category at once: typed into, it lays out the
    // rows that answer from all of them, as the single page Settings once was.
    val search = SettingsSearch(if (section == null) searchQuery else "", inPage = section != null)
    val searching = section == null && searchQuery.isNotBlank()
    fun shows(category: SettingsCategory) = section == category || searching
    val watchAvailable = remember { WatchInstaller.available(context) }

    // What is left after a keystroke is a different list, and the offset the
    // last one was scrolled to means nothing in it.
    val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.isScrollInProgress }.collect { scrolling: Boolean ->
            if (scrolling) focusManager.clearFocus()
        }
    }
    var isFirstSearchComposition by remember { mutableStateOf(true) }
    LaunchedEffect(searchQuery) {
        if (isFirstSearchComposition) {
            // Skip the initial composition — on Activity recreation, and on
            // coming back from a page opened here: rememberSaveable already
            // restored the scroll position and the query it belongs to.
            isFirstSearchComposition = false
        } else {
            isFirstSearchComposition = false
            scrollState.scrollTo(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(contentPadding),
    ) {
        SettingsPageTitle(stringResource(section?.title ?: R.string.settings))
        if (section == null) {
            SearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onSubmit = {},
                placeholder = stringResource(R.string.settings_search_hint),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
            )

            // Mochy's "Recommended for you": two settings not set up yet, the ones that fit
            // the moment (on mobile data, battery low, headphones in) ahead of the rest.
            if (!searching) {
                val headphones = remember { headphonesConnected(context) }
                val batteryLow = (modeDevice.batteryPercent ?: 100) <= 30 && !modeDevice.charging
                RecommendedSettings(
                    listOf(
                        SettingTip(
                            R.string.rec_data_saver, SettingsCategory.PERFORMANCE.title, SfIcons.SignalCellularAlt, TileColors.Green,
                            applies = modePrefs.dataSaver == DataSaverSetting.OFF, timely = onMeteredNetwork == true,
                        ) { onOpenSection(SettingsCategory.PERFORMANCE) },
                        SettingTip(
                            R.string.rec_low_power, SettingsCategory.PERFORMANCE.title, SfIcons.Performance, TileColors.Yellow,
                            applies = modePrefs.lowPower == LowPowerSetting.OFF, timely = batteryLow,
                        ) { onOpenSection(SettingsCategory.PERFORMANCE) },
                        SettingTip(
                            R.string.rec_equalizer, SettingsCategory.PLAYBACK.title, SfIcons.GraphicEq, TileColors.Red,
                            applies = !equalizerOn, timely = headphones,
                        ) { onEqualizer() },
                        SettingTip(
                            R.string.rec_crossfade, SettingsCategory.PLAYBACK.title, SfIcons.Waves, TileColors.Pink,
                            applies = crossfade == 0 && !smartFade,
                        ) { onOpenSection(SettingsCategory.PLAYBACK) },
                        SettingTip(
                            R.string.rec_skip_silence, SettingsCategory.PLAYBACK.title, SfIcons.VolumeOff, TileColors.Gray,
                            applies = !skipSilence,
                        ) { onOpenSection(SettingsCategory.PLAYBACK) },
                        SettingTip(
                            R.string.rec_player_style, SettingsCategory.APPEARANCE.title, SfIcons.PlayCircle, TileColors.Indigo,
                            applies = playerStyle == com.music.bitchord.data.settings.PlayerStyle.CLASSIC,
                        ) { onOpenSection(SettingsCategory.APPEARANCE) },
                        SettingTip(
                            R.string.rec_theme, SettingsCategory.APPEARANCE.title, SfIcons.Appearance, TileColors.Purple,
                            applies = appTheme == com.music.bitchord.ui.theme.ThemeId.SONARA,
                        ) { onOpenSection(SettingsCategory.APPEARANCE) },
                        SettingTip(
                            R.string.rec_scrobble, R.string.account_integrations, SfIcons.History, TileColors.Red,
                            applies = lastfmSessionKey.isBlank(),
                        ) { onAccountScrobbling() },
                        SettingTip(
                            R.string.rec_listen_together, R.string.listen_together, SfIcons.Groups, TileColors.Green,
                            applies = signedIn && !party.inParty,
                        ) { onListenTogether() },
                    ),
                )
            }

            SearchableSettingsGroup(search) {
                val accountTitle = stringResource(R.string.account_integrations)
                // What the row opens is the scrobbling screen, so the services it
                // signs into are worth typing at this field even though none of
                // them is named on the row itself.
                // The listener's own card leads the page, as a phone's settings lead with
                // its owner: their picture, name and address, and the way into the account.
                row(accountTitle, account?.name, account?.email, "scrobbling", "last.fm", "listenbrainz") {
                    AccountCard(
                        signedIn = signedIn,
                        account = account,
                        onSignIn = onAccountScrobbling,
                        onClick = onAccountScrobbling,
                        grouped = true,
                        caption = accountTitle,
                    )
                }
                // Sits with the account rather than with Playback: a party is up to
                // five signed-in people, and being signed in is the whole of what
                // the row needs before it will do anything.
                val listenTogetherTitle = stringResource(R.string.listen_together)
                row(listenTogetherTitle, "jam", "party", "sync", "friends") {
                    SettingsRow(
                        icon = SfIcons.Groups,
                        tile = TileColors.Green,
                        title = listenTogetherTitle,
                        subtitle = party.code?.let {
                            stringResource(R.string.listen_together_in_party, it)
                        } ?: stringResource(R.string.listen_together_subtitle),
                        badge = party.members.size.takeIf { party.inParty && it > 1 }?.toString(),
                        onClick = onListenTogether,
                    )
                }
            }

            // The row that used to sit at the top of this group was called
            // "Lossless / HQ Audio" and toggled `SourceRegistry.setModuleEnabled` —
            // it switched the *module source* on and off, not lossless. Sources
            // above lists that as the module's own row now. Lossless itself is no
            // longer a setting at all — see
            // [SourceResolver.requestForNow][com.music.bitchord.data.sources.SourceResolver.requestForNow].
            SearchableSettingsGroup(search, header = stringResource(R.string.audio_quality)) {
                val sourceTitle = stringResource(R.string.source)
                val sourceSubtitle = stringResource(R.string.sources_subtitle)
                row(sourceTitle, sourceSubtitle, "addon", "lossless") {
                    SettingsRow(
                        icon = SfIcons.Extension,
                        tile = TileColors.Purple,
                        title = sourceTitle,
                        subtitle = sourceSubtitle,
                        onClick = onSources,
                    )
                }
                // One line on purpose: it qualifies the row above rather than
                // being a setting of its own, so it reads as part of Sources.
                val directSourceTitle = stringResource(R.string.direct_source_stream)
                // Drawn like the animated-cover cellular line: no icon, no divider.
                row(directSourceTitle, "addon", "direct", "prefetch", "read-ahead", divided = false) {
                    // Off for the length of a party: holding every fetch until a
                    // track is about to play would leave this phone behind the
                    // others at each sync — see [DirectSourceGate.isActive].
                    SettingsSubRow(
                        title = directSourceTitle,
                        checked = directSourceStream && !party.inParty,
                        onCheckedChange = AppSettings::setDirectSourceStream,
                        subtitle = stringResource(R.string.direct_source_stream_in_party).takeIf { party.inParty },
                        enabled = !party.inParty,
                    )
                }
                val onWifiTitle = stringResource(R.string.on_wifi)
                row(onWifiTitle, "wi-fi", "streaming quality") {
                    SettingsRow(
                        icon = SfIcons.Wifi,
                        tile = TileColors.Blue,
                        title = onWifiTitle,
                        badge = stringResource(R.string.connected).takeIf { networkTransport == NetworkTransport.WIFI },
                        value = wifiQuality.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_QUALITY_WIFI) },
                    )
                }
                val onMobileDataTitle = stringResource(R.string.on_mobile_data)
                row(onMobileDataTitle, "cellular", "streaming quality") {
                    SettingsRow(
                        icon = SfIcons.SignalCellularAlt,
                        tile = TileColors.Green,
                        title = onMobileDataTitle,
                        badge = stringResource(R.string.connected).takeIf { networkTransport == NetworkTransport.CELLULAR },
                        value = cellularQuality.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_QUALITY_CELLULAR) },
                    )
                }
                // Sits with the quality ceilings rather than with Playback: it
                // decides which version of a track gets fetched, the same question
                // the two rows above answer, and not how one is played back.
                //
                // Greyed rather than hidden where this device and the current
                // output path can't play Atmos. A missing row reads as a feature
                // the app doesn't have; a disabled one with a reason under it is
                // the difference between "BitChord has no Atmos" and "this phone
                // can't play it here", and only the second is true right now. The
                // stored preference is left untouched either way — see
                // [AppSettings.dolbyAtmos]. The row follows the route because
                // [AtmosOutput] observes output changes.
                val dolbyAtmosTitle = stringResource(R.string.dolby_atmos)
                row(dolbyAtmosTitle, "surround", "e-ac-3") {
                    BypassedByBitPerfect(bitPerfectReady) {
                        SettingsRow(
                            iconPainter = painterResource(R.drawable.ic_dolby_atmos),
                            title = dolbyAtmosTitle,
                            subtitle = stringResource(
                                if (dolbyAtmosSupported) {
                                    R.string.dolby_atmos_subtitle
                                } else {
                                    R.string.dolby_atmos_unavailable
                                },
                            ),
                            enabled = dolbyAtmosSupported,
                            trailing = {
                                IosSwitch(
                                    checked = dolbyAtmos && dolbyAtmosSupported,
                                    onCheckedChange = { on ->
                                        if (dolbyAtmosSupported) AppSettings.setDolbyAtmos(on)
                                    },
                                    enabled = dolbyAtmosSupported,
                                )
                            },
                            onClick = {
                                if (dolbyAtmosSupported) AppSettings.setDolbyAtmos(!dolbyAtmos)
                            },
                        )
                    }
                }
            }

            // The categories, each a page of its own — until there is a query,
            // when their rows answer here instead (below).
            if (!searching) {
                SettingsCategoryGrid(onOpen = onOpenSection)
                if (watchAvailable) {
                    SettingsGroup {
                        WearOsSettingsRow(onClick = onWearOs)
                    }
                }
            }
        }

        // Its own group rather than rows bolted onto the two above, because a
        // download is not a third kind of connection. The ceilings answer "what
        // does this minute cost"; these answer "what am I keeping, and when may
        // it be fetched" — and those two questions only make sense read
        // together, which is what puts them side by side here.
        if (shows(SettingsCategory.DOWNLOADS)) SearchableSettingsGroup(search, header = stringResource(R.string.downloads)) {
            val downloadModeTitle = stringResource(R.string.download_mode)
            row(downloadModeTitle, "download", "external", "seal", "ytdlnis") {
                SettingsRow(
                    icon = SfIcons.Download,
                    title = downloadModeTitle,
                    subtitle = stringResource(
                        if (downloadMode == DownloadMode.IN_APP) R.string.download_mode_in_app_desc
                        else R.string.download_mode_external_desc
                    ),
                    value = stringResource(
                        if (downloadMode == DownloadMode.IN_APP) R.string.download_mode_in_app
                        else R.string.download_mode_external
                    ),
                    onClick = { onOpenChoice(SettingsChoiceKind.DOWNLOAD_MODE) },
                )
            }
            if (downloadMode == DownloadMode.EXTERNAL) {
                val externalDownloaderTitle = stringResource(R.string.external_downloader_app)
                row(externalDownloaderTitle, "seal", "ytdlnis", "downloader", divided = false) {
                    SettingsRow(
                        icon = SfIcons.Download,
                        title = externalDownloaderTitle,
                        value = externalDownloaderApp.displayName(context),
                        onClick = { onOpenChoice(SettingsChoiceKind.EXTERNAL_DOWNLOADER_APP) },
                    )
                }
                if (externalDownloaderApp == ExternalDownloaderApp.OTHER) {
                    val packageTitle = stringResource(R.string.external_downloader_package)
                    row(packageTitle, "package", "custom", divided = false) {
                        SettingsRow(
                            icon = Icons.Rounded.Link,
                            title = packageTitle,
                            subtitle = externalDownloaderPackage.ifBlank { stringResource(R.string.external_downloader_custom_package_subtitle) },
                            onClick = { showCustomDownloaderPackageDialog = true },
                        )
                    }
                }
            }
            val downloadQualityTitle = stringResource(R.string.download_quality)
            row(downloadQualityTitle, "offline", "lossless") {
                SettingsRow(
                    icon = SfIcons.Download,
                    title = downloadQualityTitle,
                    subtitle = stringResource(R.string.download_quality_subtitle, downloadQuality.perTrack),
                    value = downloadQuality.localizedLabel(),
                    onClick = { onOpenChoice(SettingsChoiceKind.DOWNLOAD_QUALITY) },
                )
            }
            // Reads as part of Download quality above it, not as a setting
            // of its own — same treatment as Play animated cover over
            // cellular gets under Animated cover art.
            val downloadWifiOnlyTitle = stringResource(R.string.download_wifi_only)
            row(downloadWifiOnlyTitle, "wi-fi", "cellular", divided = false) {
                SettingsSubRow(
                    title = downloadWifiOnlyTitle,
                    checked = wifiOnlyDownloads,
                    onCheckedChange = AppSettings::setWifiOnlyDownloads,
                    badge = stringResource(R.string.blocking).takeIf {
                        wifiOnlyDownloads && networkTransport != NetworkTransport.WIFI &&
                            networkTransport != NetworkTransport.OFFLINE
                    },
                )
            }
            val autoDownloadTitle = stringResource(R.string.auto_download_playlists)
            row(autoDownloadTitle, "playlist", "new songs", divided = false) {
                SettingsSubRow(
                    title = autoDownloadTitle,
                    checked = autoDownloadPlaylists,
                    onCheckedChange = AppSettings::setAutoDownloadPlaylists,
                )
            }
            val exportDownloadsTitle = stringResource(R.string.export_compatible_downloads)
            row(exportDownloadsTitle, "music folder") {
                SettingsSubRow(
                    title = exportDownloadsTitle,
                    checked = exportDownloads,
                    onCheckedChange = AppSettings::setExportDownloads,
                    subtitle = "Music/BitChord".takeIf { exportDownloads && customDownloadFolderLabel == null },
                )
            }
            val downloadFolderTitle = stringResource(R.string.download_folder)
            val downloadFolderSubtitle = customDownloadFolderLabel
                ?: if (exportDownloads) "Music/BitChord" else stringResource(R.string.download_folder_app_storage)
            row(downloadFolderTitle, "folder", "sd card", "usb", "downloads", "custom", "path") {
                SettingsRow(
                    icon = SfIcons.Folder,
                    title = downloadFolderTitle,
                    subtitle = downloadFolderSubtitle,
                    onClick = onPickDownloadFolder,
                )
            }
            if (customDownloadFolderLabel != null) {
                val resetFolderTitle = stringResource(R.string.reset_download_folder)
                row(resetFolderTitle, "reset", "folder", "default", divided = false) {
                    SettingsRow(
                        icon = SfIcons.Folder,
                        title = resetFolderTitle,
                        subtitle = stringResource(R.string.reset_download_folder_subtitle),
                        onClick = onResetDownloadFolder,
                    )
                }
            }
            val downloadPreferLosslessTitle = stringResource(R.string.download_prefer_lossless)
            row(downloadPreferLosslessTitle, "lossless", "flac", "quality", "independent") {
                SettingsSubRow(
                    title = downloadPreferLosslessTitle,
                    subtitle = stringResource(R.string.download_prefer_lossless_subtitle),
                    checked = downloadPreferLossless,
                    onCheckedChange = AppSettings::setDownloadPreferLossless,
                )
            }
            val syncPlaylistsTitle = stringResource(R.string.sync_downloaded_playlists)
            row(syncPlaylistsTitle, "playlist", "new songs", "background", "automatic") {
                SettingsSubRow(
                    title = syncPlaylistsTitle,
                    checked = syncDownloadedPlaylists,
                    onCheckedChange = AppSettings::setSyncDownloadedPlaylists,
                    subtitle = stringResource(R.string.sync_downloaded_playlists_subtitle),
                )
            }
            val downloadLikedTitle = stringResource(R.string.download_liked_songs)
            row(downloadLikedTitle, "liked", "favorites", "offline", "automatic") {
                SettingsSubRow(
                    title = downloadLikedTitle,
                    checked = downloadLikedSongs,
                    onCheckedChange = AppSettings::setDownloadLikedSongs,
                    subtitle = stringResource(R.string.download_liked_songs_subtitle),
                )
            }
        }

        if (shows(SettingsCategory.PLAYBACK)) SearchableSettingsGroup(
            search,
            header = stringResource(R.string.playback),
            footer = stringResource(R.string.bit_perfect_bypassed_footer).takeIf { bitPerfectReady },
        ) {
            val outputPrecisionTitle = stringResource(R.string.output_precision)
            row(outputPrecisionTitle, "pcm", "bit depth", "sample rate", "dac") {
                SettingsRow(
                    icon = SfIcons.GraphicEq,
                    title = outputPrecisionTitle,
                    subtitle = buildString {
                        append(outputStatus.sink)
                        append(" · ")
                        append(outputStatus.deviceName)
                        (outputStatus.actualSampleRateHz ?: outputStatus.sampleRatesHz.firstOrNull())
                            ?.let { append(" · ${it / 1000.0} kHz") }
                        append(" · ")
                        append(AudioOutputStatus.encodingLabel(outputStatus))
                    },
                )
                SegmentedControl(
                    options = OutputPcmMode.entries.map(OutputPcmMode::label),
                    selectedIndex = OutputPcmMode.entries.indexOf(outputPcmMode),
                    onSelect = { AppSettings.setOutputPcmMode(OutputPcmMode.entries[it]) },
                    modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val preferUsbDacTitle = stringResource(R.string.prefer_usb_dac)
            row(preferUsbDacTitle, "headphone", "output") {
                SettingsSubRow(
                    title = preferUsbDacTitle,
                    checked = preferUsbDac,
                    onCheckedChange = AppSettings::setPreferUsbDac,
                    badge = stringResource(R.string.connected).takeIf { outputStatus.isUsb },
                )
            }
            val bitPerfectTitle = stringResource(R.string.bit_perfect_output)
            row(bitPerfectTitle, "usb", "dac", "exclusive", "hi-res", "bitperfect") {
                // The mode and the device it names can both be long, so they
                // go under the title rather than beside it, where they left
                // the title and status no room.
                SettingsRow(
                    icon = SfIcons.Usb,
                    title = bitPerfectTitle,
                    subtitleContent = {
                        Column {
                            Text(
                                text = bitPerfectSubtitle(bitPerfectMode, bitPerfectStatus),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = bitPerfectMode.localizedLabel(),
                                modifier = Modifier.padding(top = 2.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    onClick = { onOpenChoice(SettingsChoiceKind.BIT_PERFECT) },
                )
            }
            // The DAC's own attenuator: the only volume direct USB has, since
            // nothing upstream may scale a sample. It and the row after it
            // belong to Bit-perfect output, so neither is divided from it.
            dacVolume?.let { volume ->
                val dacVolumeTitle = stringResource(R.string.dac_volume)
                row(dacVolumeTitle, "volume", "usb", "dac", divided = false) {
                    SliderRow(
                        icon = SfIcons.VolumeUp,
                        title = dacVolumeTitle,
                        subtitle = stringResource(R.string.dac_volume_subtitle),
                        value = "%.1f dB".format(volume.currentDb),
                        sliderValue = volume.currentDb.toFloat(),
                        onSliderValue = { BitPerfectOutput.setHardwareVolume(it.toDouble()) },
                        valueRange = volume.minDb.toFloat()..volume.maxDb.toFloat(),
                        steps = 0,
                    )
                }
            }
            if (bitPerfectMode == BitPerfectMode.USB_DIRECT) {
                val fixedVolumeTitle = stringResource(R.string.usb_allow_fixed_volume)
                row(fixedVolumeTitle, "volume", "usb", "dac", divided = false) {
                    SettingsSubRow(
                        title = fixedVolumeTitle,
                        subtitle = stringResource(R.string.usb_allow_fixed_volume_subtitle),
                        checked = usbAllowFixedVolume,
                        onCheckedChange = { on ->
                            if (on) onConfirmFixedVolume() else AppSettings.setUsbAllowFixedVolume(false)
                        },
                    )
                }
                val attenuateTitle = stringResource(R.string.usb_attenuate_startup_volume)
                row(attenuateTitle, "volume", "usb", "dac", "auto", "decrease", "attenuate", "safe", divided = false) {
                    SettingsSubRow(
                        title = attenuateTitle,
                        subtitle = stringResource(R.string.usb_attenuate_startup_volume_subtitle),
                        checked = usbAttenuateStartupVolume,
                        onCheckedChange = AppSettings::setUsbAttenuateStartupVolume,
                    )
                }
            }
            if (bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isSupported) {
                val convertTitle = stringResource(R.string.convert_for_limited_dac)
                row(convertTitle, "convert", "resample", "usb", "dac", "bitperfect", divided = false) {
                    SettingsSubRow(
                        title = convertTitle,
                        subtitle = stringResource(R.string.convert_for_limited_dac_subtitle),
                        checked = convertForLimitedDac,
                        onCheckedChange = AppSettings::setConvertForLimitedDac,
                    )
                }
            }
            val hideSystemVolumePanel by AppSettings.hideSystemVolumePanelInPlayer.collectAsStateWithLifecycle()
            val hideSystemVolumeTitle = stringResource(R.string.hide_system_volume_panel)
            row(hideSystemVolumeTitle, "volume", "system", "panel", "hud", "slider", "player") {
                SettingsRow(
                    icon = SfIcons.VolumeUp,
                    title = hideSystemVolumeTitle,
                    subtitle = stringResource(R.string.hide_system_volume_panel_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideSystemVolumePanel,
                            onCheckedChange = AppSettings::setHideSystemVolumePanelInPlayer,
                        )
                    },
                    onClick = { AppSettings.setHideSystemVolumePanelInPlayer(!hideSystemVolumePanel) },
                )
            }
            val loudnessTitle = stringResource(R.string.loudness_normalization)
            row(loudnessTitle, "loudness", "volume", "normalize", "replaygain", "lufs") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.VolumeUp,
                        title = loudnessTitle,
                        subtitle = stringResource(R.string.loudness_normalization_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = loudnessNormalization,
                                onCheckedChange = AppSettings::setLoudnessNormalization,
                            )
                        },
                        onClick = { AppSettings.setLoudnessNormalization(!loudnessNormalization) },
                    )
                }
            }
            val sponsorBlockTitle = stringResource(R.string.sponsor_block)
            row(sponsorBlockTitle, "sponsorblock", "skip", "intro", "outro", "non-music") {
                SettingsRow(
                    icon = SfIcons.PlayCircle,
                    title = sponsorBlockTitle,
                    subtitle = stringResource(R.string.sponsor_block_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = sponsorBlock,
                            onCheckedChange = AppSettings::setSponsorBlock,
                        )
                    },
                    onClick = { AppSettings.setSponsorBlock(!sponsorBlock) },
                )
            }
            val loudnessSpeakerTitle = stringResource(R.string.loudness_off_on_speaker)
            row(loudnessSpeakerTitle, "loudness", "speaker", "normalize") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsSubRow(
                        title = loudnessSpeakerTitle,
                        checked = loudnessOffOnSpeaker,
                        onCheckedChange = AppSettings::setLoudnessOffOnSpeaker,
                    )
                }
            }
            // Automix decides its own length from each pair of tracks —
            // tempo, key, structure — so it replaces the manual slider rather
            // than needing it set to anything first.
            if (!smartFade) {
                val crossfadeTitle = stringResource(R.string.crossfade)
                row(crossfadeTitle, "fade", "gapless") {
                    BypassedByBitPerfect(bitPerfectReady) {
                        SliderRow(
                            icon = SfIcons.Waves,
                            title = crossfadeTitle,
                            subtitle = stringResource(R.string.crossfade_subtitle),
                            value = if (crossfade == 0) stringResource(R.string.off) else "${crossfade}s",
                            sliderValue = crossfade.toFloat(),
                            onSliderValue = { AppSettings.setCrossfadeSeconds(it.roundToInt()) },
                            valueRange = 0f..12f,
                            steps = 11,
                        )
                    }
                }
            }
            val automixTitle = stringResource(R.string.automix)
            val artTransitionTitle = stringResource(R.string.automix_art_transition)
            val miniArtTransitionTitle = stringResource(R.string.automix_mini_art_transition)
            row(
                automixTitle, "crossfade", "smart fade", "mix",
                artTransitionTitle.takeIf { smartFade }, miniArtTransitionTitle.takeIf { smartFade },
            ) {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.AutoAwesome,
                        title = automixTitle,
                        subtitle = stringResource(
                            if (smartFade) R.string.automix_enabled_subtitle else R.string.automix_disabled_subtitle,
                        ),
                        trailing = {
                            IosSwitch(
                                checked = smartFade,
                                onCheckedChange = AppSettings::setSmartFadeEnabled,
                            )
                        },
                        onClick = { AppSettings.setSmartFadeEnabled(!smartFade) },
                    )
                    if (smartFade) {
                        val artwork by AppSettings.autoMixArtwork.collectAsStateWithLifecycle()
                        SettingsSubRow(
                            title = artTransitionTitle,
                            subtitle = stringResource(R.string.automix_art_transition_subtitle),
                            checked = artwork.artTransition,
                            onCheckedChange = AppSettings::setAutoMixArtTransition,
                            enabled = !bitPerfectReady,
                            subtitleEndPadding = 12.dp,
                        )
                        SettingsSubRow(
                            title = miniArtTransitionTitle,
                            subtitle = stringResource(R.string.automix_mini_art_transition_subtitle),
                            checked = artwork.miniPlayerTransition,
                            onCheckedChange = AppSettings::setAutoMixMiniPlayerTransition,
                            enabled = !bitPerfectReady,
                            titleMaxLines = 2,
                            subtitleEndPadding = 12.dp,
                        )
                    }
                }
            }
            // The weights Automix analyses with live outside the APK (see
            // AutomixModels): switching Automix on fetches them by itself,
            // and this row lets them be fetched ahead of time, retried after
            // a failure, or removed to free the space.
            val automixModelTitle = stringResource(R.string.automix_model)
            row(automixModelTitle, "automix", "model", "download", "storage", "free space") {
                val modelMb = (AutomixModels.totalBytes / 1_000_000).toInt()
                when (val model = automixModels) {
                    is AutomixModels.State.Downloading -> SettingsRow(
                        icon = SfIcons.Download,
                        title = automixModelTitle,
                        subtitle = stringResource(
                            R.string.automix_models_downloading,
                            modelMb,
                            (model.fraction * 100).toInt(),
                        ),
                    )
                    // The action sits under the description rather than on the
                    // right, where it squeezed the title and the text.
                    AutomixModels.State.Failed -> SettingsRow(
                        icon = SfIcons.Download,
                        title = automixModelTitle,
                        subtitleContent = {
                            SubtitleWithAction(
                                stringResource(R.string.automix_models_failed),
                                stringResource(R.string.retry),
                            )
                        },
                        onClick = AutomixModels::download,
                        trailing = {},
                    )
                    AutomixModels.State.Ready -> SettingsRow(
                        icon = SfIcons.Downloaded,
                        title = automixModelTitle,
                        subtitleContent = {
                            SubtitleWithAction(
                                stringResource(R.string.automix_model_ready, modelMb),
                                stringResource(R.string.delete),
                                actionColor = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = { confirmDeleteAutomixModel = true },
                        trailing = {},
                    )
                    AutomixModels.State.Missing -> SettingsRow(
                        icon = SfIcons.Download,
                        title = automixModelTitle,
                        subtitleContent = {
                            SubtitleWithAction(
                                stringResource(R.string.automix_model_missing),
                                stringResource(R.string.automix_model_download, modelMb),
                            )
                        },
                        onClick = AutomixModels::download,
                        trailing = {},
                    )
                }
            }
            val automixPerformanceTitle = stringResource(R.string.automix_performance)
            row(automixPerformanceTitle, "cpu", "battery") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.Tune,
                        title = automixPerformanceTitle,
                        subtitle = stringResource(R.string.automix_performance_subtitle),
                        value = automixPerformance.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUTOMIX_PERFORMANCE) },
                    )
                }
            }
            val skipSilenceTitle = stringResource(R.string.skip_silence)
            row(skipSilenceTitle, "silence") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.VolumeOff,
                        title = skipSilenceTitle,
                        // Silence skipping is Media3's own processor, and
                        // `DefaultAudioSink.configure` appends that processor list
                        // only on its 16-bit branch — the float branch gets the
                        // format converter and nothing else. So on a float track
                        // this switch really does nothing, and the row says so
                        // rather than letting someone toggle it and wonder. The
                        // equaliser is unaffected: it runs upstream of that sink.
                        subtitle = if (outputStatus.actualEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            stringResource(R.string.skip_silence_float_subtitle)
                        } else {
                            stringResource(R.string.skip_silence_subtitle)
                        },
                        trailing = {
                            IosSwitch(
                                checked = skipSilence,
                                onCheckedChange = AppSettings::setSkipSilence,
                            )
                        },
                        onClick = { AppSettings.setSkipSilence(!skipSilence) },
                    )
                }
            }
            val speedTitle = stringResource(R.string.playback_speed)
            row(speedTitle, "speed", "playback", "tempo", "rate") {
                SliderRow(
                    icon = SfIcons.Performance,
                    title = speedTitle,
                    subtitle = stringResource(R.string.playback_speed_subtitle),
                    value = "${(playbackSpeed * 100).roundToInt() / 100f}x",
                    sliderValue = playbackSpeed,
                    onSliderValue = { AppSettings.setPlaybackSpeed((it * 20).roundToInt() / 20f) },
                    valueRange = AppSettings.MIN_PLAYBACK_SPEED..AppSettings.MAX_PLAYBACK_SPEED,
                    steps = 29,
                )
            }
            val sleepTimerFadeOutTitle = stringResource(R.string.sleep_timer_fade_out)
            row(sleepTimerFadeOutTitle, "sleep", "timer", "fade") {
                SettingsRow(
                    icon = SfIcons.SleepTimer,
                    title = sleepTimerFadeOutTitle,
                    subtitle = stringResource(R.string.sleep_timer_fade_out_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = sleepTimerFadeOut,
                            onCheckedChange = AppSettings::setSleepTimerFadeOut,
                        )
                    },
                    onClick = { AppSettings.setSleepTimerFadeOut(!sleepTimerFadeOut) },
                )
            }
            val autoPlayOnBluetoothConnectionTitle = stringResource(R.string.auto_play_on_bluetooth_connection)
            row(autoPlayOnBluetoothConnectionTitle, "bluetooth", "auto", "play") {
                SettingsRow(
                    icon = BitChordIcons.BluetoothBroadcast,
                    title = autoPlayOnBluetoothConnectionTitle,
                    subtitle = stringResource(R.string.auto_play_on_bluetooth_connection_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = autoPlayOnBluetoothConnection,
                            onCheckedChange = AppSettings::setAutoPlayOnBluetoothConnection,
                        )
                    },
                    onClick = { AppSettings.setAutoPlayOnBluetoothConnection(!autoPlayOnBluetoothConnection) },
                )
            }
            val audioFocusTitle = stringResource(R.string.audio_focus)
            row(audioFocusTitle, "focus", "call", "pause", "background", "sound") {
                SettingsRow(
                    icon = SfIcons.VolumeUp,
                    title = audioFocusTitle,
                    subtitle = when (audioFocusOption) {
                        AudioFocusOption.AUTO_PAUSE -> stringResource(R.string.audio_focus_auto_pause_subtitle)
                        AudioFocusOption.KEEP_PLAYING -> stringResource(R.string.audio_focus_keep_playing_subtitle)
                    },
                    value = when (audioFocusOption) {
                        AudioFocusOption.AUTO_PAUSE -> stringResource(R.string.audio_focus_auto_pause)
                        AudioFocusOption.KEEP_PLAYING -> stringResource(R.string.audio_focus_keep_playing)
                    },
                    onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_FOCUS) },
                )
            }
            val rememberShuffleTitle = stringResource(R.string.remember_shuffle_state)
            row(rememberShuffleTitle, "shuffle", "order", "album", "playlist") {
                SettingsRow(
                    icon = SfIcons.Shuffle,
                    title = rememberShuffleTitle,
                    subtitle = stringResource(R.string.remember_shuffle_state_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = rememberShuffleState,
                            onCheckedChange = AppSettings::setRememberShuffleState,
                        )
                    },
                    onClick = { AppSettings.setRememberShuffleState(!rememberShuffleState) },
                )
            }
            val spatialAudioTitle = stringResource(R.string.spatial_audio)
            row(spatialAudioTitle, "surround", "3d", "8d") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.SurroundSound,
                        title = spatialAudioTitle,
                        subtitle = when {
                            playingDolbyAtmos -> stringResource(R.string.spatial_audio_atmos_subtitle)
                            spatialMode == SpatialMode.EIGHT_D -> stringResource(R.string.spatial_audio_8d_subtitle)
                            else -> stringResource(R.string.spatial_audio_subtitle)
                        },
                    )
                    SegmentedControl(
                        options = listOf(
                            stringResource(R.string.off),
                            stringResource(R.string.spatial_audio),
                            stringResource(R.string.spatial_audio_8d),
                        ),
                        selectedIndex = SpatialMode.entries.indexOf(spatialMode),
                        onSelect = { AppSettings.setSpatialMode(SpatialMode.entries[it]) },
                        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                    if (spatialMode == SpatialMode.EIGHT_D) {
                        SliderRow(
                            icon = SfIcons.Clock,
                            title = stringResource(R.string.eight_d_rotation_speed),
                            value = "${eightDRotationSeconds.roundToInt()}s",
                            sliderValue = eightDRotationSeconds,
                            onSliderValue = { AppSettings.setEightDRotationSeconds(it) },
                            valueRange = AppSettings.MIN_EIGHT_D_ROTATION_SECONDS..
                                AppSettings.MAX_EIGHT_D_ROTATION_SECONDS,
                            steps = 15,
                        )
                        SliderRow(
                            icon = SfIcons.Waves,
                            title = stringResource(R.string.eight_d_intensity),
                            value = "$eightDIntensity%",
                            sliderValue = eightDIntensity.toFloat(),
                            onSliderValue = { AppSettings.setEightDIntensity(it.roundToInt()) },
                            valueRange = 0f..100f,
                            steps = 99,
                        )
                    }
                }
            }
            val autoPlayRecognizedSongTitle = stringResource(R.string.auto_play_recognized_song)
            row(autoPlayRecognizedSongTitle, "recognize", "recognition", "autoplay", "song") {
                SettingsRow(
                    icon = SfIcons.PlayCircle,
                    title = autoPlayRecognizedSongTitle,
                    subtitle = stringResource(R.string.auto_play_recognized_song_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = autoPlayRecognizedSong,
                            onCheckedChange = AppSettings::setAutoPlayRecognizedSong,
                        )
                    },
                    onClick = {
                        AppSettings.setAutoPlayRecognizedSong(!autoPlayRecognizedSong)
                    },
                )
            }
            // The system panel is not listed here as well. A device with a
            // Dolby or Dirac panel has something BitChord cannot reproduce and
            // keeps its row — but one level in, at the foot of the equaliser
            // screen, rather than as a second equaliser entry alongside ours.
            val equalizerTitle = stringResource(R.string.equalizer)
            row(equalizerTitle, "eq", "bass", "treble") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.Tune,
                        title = equalizerTitle,
                        subtitle = stringResource(R.string.equalizer_subtitle),
                        onClick = onEqualizer,
                    )
                }
            }
        }

        // Which decoder the player reaches for, per format — one card each.
        // ALAC answers from FFmpeg by policy (see `withoutUnreliablePlatformDecoders`)
        // rather than from a platform decoder, so no list here would ever take
        // effect; ADPCM and PCM have no platform decoder to choose between.
        // A format the device exposes nothing for is skipped, so an OS update
        // that removes a decoder takes its card away rather than leaving an
        // empty one.
        val decoderSavedOrders = mapOf(
            AudioDecoders.Format.FLAC.key to flacDecoderOrder,
            AudioDecoders.Format.AAC.key to aacDecoderOrder,
            AudioDecoders.Format.OPUS.key to opusDecoderOrder,
            AudioDecoders.Format.MP3.key to mp3DecoderOrder,
            AudioDecoders.Format.VORBIS.key to vorbisDecoderOrder,
        )
        val decoderSavedEnabledSets = mapOf(
            AudioDecoders.Format.FLAC.key to flacDecodersEnabled,
            AudioDecoders.Format.AAC.key to aacDecodersEnabled,
            AudioDecoders.Format.OPUS.key to opusDecodersEnabled,
            AudioDecoders.Format.MP3.key to mp3DecodersEnabled,
            AudioDecoders.Format.VORBIS.key to vorbisDecodersEnabled,
        )
        if (shows(SettingsCategory.AUDIO_DECODERS)) {
            AudioDecoders.Format.entries.forEach { format ->
                val entries = AudioDecoders.displayEntries(format, decoderSavedOrders.getValue(format.key))
                if (entries.isEmpty()) return@forEach
                val enabled = AudioDecoders.displayEnabled(format, decoderSavedEnabledSets.getValue(format.key))
                // No card header: on a section page it is suppressed, and
                // [DecoderFormatHeader] already names the format inside the
                // card. Leaving it out also keeps the card's default top
                // spacing, so the format cards don't sit flush on each other.
                SearchableSettingsGroup(search) {
                    val keywords = mutableListOf("decoder", "codec", format.key)
                    if (format == AudioDecoders.Format.FLAC) keywords += "samsung"
                    row(format.label, *keywords.toTypedArray()) {
                        DecoderFormatHeader(label = format.label)
                        ReorderableDecoderList(
                            format = format,
                            entries = entries,
                            enabled = enabled,
                            onReorder = { AppSettings.setDecoderOrderFor(format.key, it.map(AudioDecoders.Entry::name)) },
                            onToggle = { entry ->
                                val next = if (entry.name in enabled) {
                                    // The last one enabled can't be unticked: an
                                    // empty set reads as "decode nothing", and the
                                    // player answers that by playing through the
                                    // system's own order instead.
                                    if (enabled.size <= 1) return@ReorderableDecoderList
                                    enabled - entry.name
                                } else {
                                    enabled + entry.name
                                }
                                AppSettings.setDecoderOrderFor(format.key, entries.map { it.name })
                                AppSettings.setDecodersEnabledFor(format.key, next)
                            },
                        )
                    }
                    if (format == AudioDecoders.Format.FLAC &&
                        outputPcmMode == OutputPcmMode.FLOAT_32 &&
                        entries.any { it.kind == AudioDecoders.Kind.SAMSUNG && it.name in enabled }
                    ) {
                        row(format.label, "decoder", "samsung", "float", divided = false) {
                            Text(
                                text = stringResource(R.string.flac_decoder_samsung_float_warning),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = ROW_INSET, vertical = 9.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            SearchableSettingsGroup(
                search,
                footer = stringResource(R.string.flac_decoder_list_order),
            ) {
                // The top decoder plays first; unticked ones are skipped —
                // see the footer. One reset for all formats rather than five.
                row(stringResource(R.string.reset_to_default), "decoder", "reset", "default", divided = false) {
                    SettingsRow(
                        title = stringResource(R.string.reset_to_default),
                        onClick = AppSettings::resetAudioDecoderSettings,
                        // Acts in place rather than opening anything, so no
                        // chevron — the same suppression the Automix model
                        // rows use for their inline actions.
                        trailing = {},
                    )
                }
            }
        }

        if (shows(SettingsCategory.CONTENT_PREFERENCES)) SearchableSettingsGroup(search, header = stringResource(R.string.content_preferences)) {
            val replaceVideosTitle = stringResource(R.string.prefer_music_only)
            row(replaceVideosTitle, "video", "audio", "music video", "convert", "song", "replace", "track") {
                SettingsRow(
                    icon = SfIcons.Video,
                    title = replaceVideosTitle,
                    subtitle = stringResource(R.string.prefer_music_only_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = preferMusicOnly,
                            onCheckedChange = AppSettings::setPreferMusicOnly,
                        )
                    },
                    onClick = { AppSettings.setPreferMusicOnly(!preferMusicOnly) },
                )
            }
            val hideRecentsTitle = stringResource(R.string.hide_recents)
            row(hideRecentsTitle, "recents", "recent", "history", "feed", "home") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hideRecentsTitle,
                    trailing = {
                        IosSwitch(
                            checked = hideRecents,
                            onCheckedChange = AppSettings::setHideRecents,
                        )
                    },
                    onClick = { AppSettings.setHideRecents(!hideRecents) },
                )
            }
            val incognitoTitle = stringResource(R.string.incognito_mode)
            row(incognitoTitle, "incognito", "private", "history", "stats", "scrobble", "recommendations") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = incognitoTitle,
                    subtitle = stringResource(R.string.incognito_mode_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = incognitoMode,
                            onCheckedChange = AppSettings::setIncognitoMode,
                        )
                    },
                    onClick = { AppSettings.setIncognitoMode(!incognitoMode) },
                )
            }
            val homeSpeedDialTitle = stringResource(R.string.speed_dial)
            row(homeSpeedDialTitle, "speed dial", "listen again", "most played", "grid", "home", "feed") {
                SettingsRow(
                    icon = SfIcons.Apps,
                    title = homeSpeedDialTitle,
                    subtitle = stringResource(R.string.speed_dial_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = homeSpeedDial,
                            onCheckedChange = AppSettings::setHomeSpeedDial,
                        )
                    },
                    onClick = { AppSettings.setHomeSpeedDial(!homeSpeedDial) },
                )
            }
            val zenModeTitle = stringResource(R.string.zen_mode)
            row(zenModeTitle, "zen", "calm", "minimal", "clean", "focus", "home", "feed") {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = zenModeTitle,
                    subtitle = stringResource(R.string.zen_mode_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = zenMode,
                            onCheckedChange = AppSettings::setZenMode,
                        )
                    },
                    onClick = { AppSettings.setZenMode(!zenMode) },
                )
            }
            val preferredLanguagesTitle = stringResource(R.string.preferred_music_languages)
            row(preferredLanguagesTitle, "language", "hindi", "tamil", "telugu", "malayalam", "kannada", "punjabi", "bengali", "marathi", "english") {
                PreferredLanguagesRow(preferredLanguagesTitle)
            }
            val hideHomeVideosTitle = stringResource(R.string.hide_home_videos)
            row(hideHomeVideosTitle, "video", "music video", "feed", "home") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hideHomeVideosTitle,
                    subtitle = stringResource(R.string.hide_home_videos_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideHomeVideos,
                            onCheckedChange = AppSettings::setHideHomeVideos,
                        )
                    },
                    onClick = { AppSettings.setHideHomeVideos(!hideHomeVideos) },
                )
            }
            val blockedFeedItems by AppSettings.blockedFeedItems.collectAsStateWithLifecycle()
            var showBlockedFeedDialog by remember { mutableStateOf(false) }
            val hiddenFeedItemsTitle = stringResource(R.string.hidden_feed_items)
            row(hiddenFeedItemsTitle, "hide", "block", "filter", "artist", "album", "track", "feed", "home") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hiddenFeedItemsTitle,
                    subtitle = stringResource(R.string.hidden_feed_items_subtitle),
                    value = if (blockedFeedItems.isEmpty()) stringResource(R.string.hidden_feed_items_empty) else "${blockedFeedItems.size}",
                    onClick = { showBlockedFeedDialog = true },
                )
            }
            if (showBlockedFeedDialog) {
                AlertDialog(
                    onDismissRequest = { showBlockedFeedDialog = false },
                    title = { Text(hiddenFeedItemsTitle) },
                    text = {
                        if (blockedFeedItems.isEmpty()) {
                            Text(stringResource(R.string.hidden_feed_items_empty))
                        } else {
                            androidx.compose.foundation.layout.Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                            ) {
                                blockedFeedItems.forEach { entry ->
                                    SettingsRow(
                                        title = entry.title,
                                        subtitle = entry.subtitle.takeIf { it.isNotBlank() },
                                        value = stringResource(R.string.unhide),
                                        onClick = { AppSettings.unblockFeedItem(entry.key) },
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showBlockedFeedDialog = false }) {
                            Text(stringResource(R.string.close))
                        }
                    },
                    dismissButton = if (blockedFeedItems.isNotEmpty()) {
                        {
                            TextButton(onClick = { AppSettings.clearBlockedFeedItems() }) {
                                Text(stringResource(R.string.clear_all))
                            }
                        }
                    } else null,
                )
            }
            val hideTopPicksTitle = stringResource(R.string.hide_top_picks)
            row(hideTopPicksTitle, "top picks", "recommendations", "feed", "home") {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = hideTopPicksTitle,
                    trailing = {
                        IosSwitch(
                            checked = hideTopPicks,
                            onCheckedChange = AppSettings::setHideTopPicks,
                        )
                    },
                    onClick = { AppSettings.setHideTopPicks(!hideTopPicks) },
                )
            }
            val hideHomeMoodsTitle = stringResource(R.string.hide_home_moods)
            row(hideHomeMoodsTitle, "mood", "moods", "find your mood", "feed", "home") {
                SettingsRow(
                    icon = SfIcons.Star,
                    title = hideHomeMoodsTitle,
                    trailing = {
                        IosSwitch(
                            checked = hideHomeMoods,
                            onCheckedChange = AppSettings::setHideHomeMoods,
                        )
                    },
                    onClick = { AppSettings.setHideHomeMoods(!hideHomeMoods) },
                )
            }
            val hideHomeNewReleasesTitle = stringResource(R.string.hide_home_new_releases)
            row(hideHomeNewReleasesTitle, "new releases", "albums", "singles", "feed", "home") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hideHomeNewReleasesTitle,
                    subtitle = stringResource(R.string.hide_home_new_releases_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideHomeNewReleases,
                            onCheckedChange = AppSettings::setHideHomeNewReleases,
                        )
                    },
                    onClick = { AppSettings.setHideHomeNewReleases(!hideHomeNewReleases) },
                )
            }
            val hideTrendingTitle = stringResource(R.string.hide_trending)
            row(hideTrendingTitle, "trending", "feed", "home", "recommendations") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hideTrendingTitle,
                    subtitle = stringResource(R.string.hide_trending_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideTrending,
                            onCheckedChange = AppSettings::setHideTrending,
                        )
                    },
                    onClick = { AppSettings.setHideTrending(!hideTrending) },
                )
            }
            val squareVideoThumbnailsTitle = stringResource(R.string.square_video_thumbnails)
            row(squareVideoThumbnailsTitle, "video", "thumbnail", "cover", "artwork", "player") {
                SettingsRow(
                    icon = SfIcons.Apps,
                    title = squareVideoThumbnailsTitle,
                    subtitle = stringResource(R.string.square_video_thumbnails_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = squareVideoThumbnails,
                            onCheckedChange = AppSettings::setSquareVideoThumbnails,
                        )
                    },
                    onClick = { AppSettings.setSquareVideoThumbnails(!squareVideoThumbnails) },
                )
            }
        }

        if (shows(SettingsCategory.APPEARANCE)) SearchableSettingsGroup(search, header = stringResource(R.string.appearance)) {
            // The look itself — Sonara, Vice or Doom — as live previews.
            val appThemeTitle = stringResource(R.string.app_theme_title)
            row(appThemeTitle, "theme", "vice", "doom", "sonara", "style", "look") {
                SettingsRow(icon = Icons.Rounded.Palette, title = appThemeTitle)
                com.music.bitchord.ui.theme.ThemePickerRow(Modifier.padding(bottom = 14.dp))
            }
            val themeIconTitle = stringResource(R.string.theme_icon_title)
            row(themeIconTitle, "icon", "launcher", "home screen") {
                SettingsRow(
                    icon = SfIcons.Apps,
                    title = themeIconTitle,
                    subtitle = stringResource(R.string.theme_icon_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = themeIconOn,
                            onCheckedChange = { on ->
                                AppSettings.setThemeIcon(on)
                                com.music.bitchord.ThemeIcons.follow(context, appTheme)
                            },
                        )
                    },
                    onClick = {
                        AppSettings.setThemeIcon(!themeIconOn)
                        com.music.bitchord.ThemeIcons.follow(context, appTheme)
                    },
                )
            }
            val themeTitle = stringResource(R.string.theme_mode_title)
            row(themeTitle, "dark mode", "light mode") {
                // Vice and Doom are dark-only: the setting is kept for Sonara, and says so.
                SettingsRow(
                    icon = Icons.Rounded.Brightness4,
                    title = themeTitle,
                    subtitle = if (appTheme.tokens.darkOnly) stringResource(R.string.theme_mode_dark_only) else null,
                )
                SegmentedControl(
                    options = ThemeMode.entries.map { it.localizedLabel() },
                    selectedIndex = ThemeMode.entries.indexOf(theme),
                    onSelect = { AppSettings.setThemeMode(ThemeMode.entries[it]) },
                    enabled = !appTheme.tokens.darkOnly,
                    modifier = Modifier
                        .alpha(if (appTheme.tokens.darkOnly) 0.45f else 1f)
                        .padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val fontTitle = stringResource(R.string.font)
            row(fontTitle, "typeface", "sf pro", "legacy") {
                SettingsRow(
                    icon = SfIcons.Font,
                    title = fontTitle,
                    subtitle = appFont.description(),
                    value = appFont.localizedLabel(),
                    onClick = { onOpenChoice(SettingsChoiceKind.FONT) },
                )
            }
            val reduceAnimationTitle = stringResource(R.string.reduce_animation)
            row(reduceAnimationTitle, "motion") {
                SettingsRow(
                    icon = SfIcons.MotionPhotosOff,
                    title = reduceAnimationTitle,
                    subtitle = stringResource(R.string.reduce_animation_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = reduceAnimation,
                            onCheckedChange = AppSettings::setReduceAnimation,
                        )
                    },
                    onClick = { AppSettings.setReduceAnimation(!reduceAnimation) },
                )
            }
            val reduceDynamicBlurTitle = stringResource(R.string.reduce_dynamic_blur)
            row(reduceDynamicBlurTitle, "blur", "performance") {
                SettingsRow(
                    icon = SfIcons.BlurOff,
                    title = reduceDynamicBlurTitle,
                    subtitle = stringResource(R.string.reduce_dynamic_blur_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = reduceDynamicBlur,
                            onCheckedChange = AppSettings::setReduceDynamicBlur,
                        )
                    },
                    onClick = { AppSettings.setReduceDynamicBlur(!reduceDynamicBlur) },
                )
            }
            val disableBlendEffectsTitle = stringResource(R.string.disable_blend_effects)
            row(disableBlendEffectsTitle, "blend", "blending", "colour", "color", "tint", "player", "menu") {
                SettingsRow(
                    icon = SfIcons.Gradient,
                    title = disableBlendEffectsTitle,
                    subtitle = stringResource(R.string.disable_blend_effects_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = disableBlendEffects,
                            onCheckedChange = AppSettings::setDisableBlendEffects,
                        )
                    },
                    onClick = { AppSettings.setDisableBlendEffects(!disableBlendEffects) },
                )
            }
            val liquidGlassTitle = stringResource(R.string.liquid_glass)
            row(liquidGlassTitle, "glass", "blur") {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = liquidGlassTitle,
                    subtitle = stringResource(
                        if (liquidGlassSupported) {
                            R.string.liquid_glass_subtitle
                        } else {
                            R.string.liquid_glass_unavailable
                        },
                    ),
                    enabled = liquidGlassSupported,
                    trailing = {
                        IosSwitch(
                            checked = liquidGlass,
                            onCheckedChange = AppSettings::setLiquidGlass,
                            enabled = liquidGlassSupported,
                        )
                    },
                    onClick = { AppSettings.setLiquidGlass(!liquidGlass) },
                )
            }
            // One line each, like Direct Source Stream under Sources, and only
            // while Liquid Glass is on: they qualify the glass rather than standing
            // on their own. Progressive Blur has its own switch because it costs
            // frames of its own. Reduce dynamic blur turns it off.
            if (liquidGlass && liquidGlassSupported) {
                val glassPerformanceTitle = stringResource(R.string.glass_performance)
                row(glassPerformanceTitle, "glass", "performance", "refraction", "frosted", "lag", divided = false) {
                    SettingsSubRow(
                        title = glassPerformanceTitle,
                        checked = glassPerformance,
                        onCheckedChange = AppSettings::setGlassPerformance,
                    )
                }
                val progressiveBlurTitle = stringResource(R.string.progressive_blur)
                row(progressiveBlurTitle, "blur", "status bar", "top", divided = false) {
                    SettingsSubRow(
                        title = progressiveBlurTitle,
                        checked = progressiveBlur,
                        onCheckedChange = AppSettings::setProgressiveBlur,
                    )
                }
            }
            val navLabelsTitle = stringResource(R.string.show_nav_labels)
            row(navLabelsTitle, "navigation", "tabs", "bar", "labels", "icons") {
                SettingsRow(
                    icon = Icons.Rounded.Title,
                    title = navLabelsTitle,
                    subtitle = stringResource(R.string.show_nav_labels_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = navLabels,
                            onCheckedChange = AppSettings::setShowNavLabels,
                        )
                    },
                    onClick = { AppSettings.setShowNavLabels(!navLabels) },
                )
            }
            // Left out where the player won't honour it: a window too wide for
            // the player to fill and too narrow to stand a page beside it keeps
            // the sleeve either way. A docked pane is a phone's width, so it does
            // honour it — see [fullBleedArtworkAvailable].
            if (fullBleedArtworkAvailable(windowWidth)) {
                val fullScreenCoverArtTitle = stringResource(R.string.full_screen_cover_art)
                row(fullScreenCoverArtTitle, "artwork", "player") {
                    SettingsRow(
                        icon = SfIcons.Fullscreen,
                        title = fullScreenCoverArtTitle,
                        subtitle = stringResource(R.string.full_screen_cover_art_subtitle),
                        enabled = !extendAnimatedArtwork,
                        trailing = {
                            IosSwitch(
                                checked = fullBleedArtwork,
                                enabled = !extendAnimatedArtwork,
                                onCheckedChange = AppSettings::setFullBleedArtwork,
                            )
                        },
                        onClick = if (extendAnimatedArtwork) null else ({ AppSettings.setFullBleedArtwork(!fullBleedArtwork) }),
                    )
                }
            }
            // Listed at every width: the page itself keeps the framed sleeve
            // wherever a square the window's width wouldn't fit — see
            // [ReleaseHeader].
            val fullScreenDetailCoverTitle = stringResource(R.string.full_screen_detail_cover)
            row(fullScreenDetailCoverTitle, "artwork", "album", "playlist", "cover") {
                SettingsRow(
                    icon = SfIcons.Fullscreen,
                    title = fullScreenDetailCoverTitle,
                    subtitle = stringResource(R.string.full_screen_detail_cover_subtitle),
                    enabled = !extendAnimatedArtwork,
                    trailing = {
                        IosSwitch(
                            checked = fullBleedDetailArtwork,
                            enabled = !extendAnimatedArtwork,
                            onCheckedChange = AppSettings::setFullBleedDetailArtwork,
                        )
                    },
                    onClick = if (extendAnimatedArtwork) null else ({ AppSettings.setFullBleedDetailArtwork(!fullBleedDetailArtwork) }),
                )
            }
            val extendAnimatedArtworkTitle = stringResource(R.string.extend_animated_artwork)
            row(extendAnimatedArtworkTitle, "animated", "canvas", "video", "artwork") {
                SettingsRow(
                    icon = SfIcons.Fullscreen,
                    title = extendAnimatedArtworkTitle,
                    subtitle = stringResource(R.string.extend_animated_artwork_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = extendAnimatedArtwork,
                            onCheckedChange = AppSettings::setExtendAnimatedArtwork,
                        )
                    },
                    onClick = { AppSettings.setExtendAnimatedArtwork(!extendAnimatedArtwork) },
                )
            }
            val disableDetailGradientsTitle = stringResource(R.string.disable_detail_gradients)
            row(disableDetailGradientsTitle, "gradient", "album", "playlist", "detail", "background", "light") {
                SettingsRow(
                    icon = SfIcons.Gradient,
                    title = disableDetailGradientsTitle,
                    subtitle = stringResource(R.string.disable_detail_gradients_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = disableDetailGradients,
                            onCheckedChange = AppSettings::setDisableDetailGradients,
                        )
                    },
                    onClick = { AppSettings.setDisableDetailGradients(!disableDetailGradients) },
                )
            }
            val playerThemeTitle = stringResource(R.string.player_theme)
            row(playerThemeTitle, "background", "player", "mesh", "gradient", "legacy", "simple", "blur") {
                SettingsRow(
                    icon = SfIcons.Gradient,
                    title = playerThemeTitle,
                    subtitle = playerTheme.description(),
                )
                SegmentedControl(
                    options = PlayerTheme.entries.map { it.localizedLabel() },
                    selectedIndex = PlayerTheme.entries.indexOf(playerTheme),
                    onSelect = { AppSettings.setPlayerTheme(PlayerTheme.entries[it]) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val replayTutorialTitle = stringResource(R.string.replay_tutorial)
            row(replayTutorialTitle, "tutorial", "tour", "gestures", "basics", "help", "welcome") {
                SettingsRow(
                    icon = SfIcons.Info,
                    title = replayTutorialTitle,
                    subtitle = stringResource(R.string.replay_tutorial_subtitle),
                    onClick = { AppSettings.replayTutorial.value = true },
                )
            }
            val playerStyleTitle = stringResource(R.string.player_style)
            val styleNames = com.music.bitchord.data.settings.PlayerStyle.entries.map { stringResource(it.nameRes) }
            row(playerStyleTitle, "player", "style", "cover", "layout", "mochy", *styleNames.toTypedArray()) {
                SettingsRow(
                    icon = SfIcons.Fullscreen,
                    title = playerStyleTitle,
                    subtitle = stringResource(playerStyle.subtitleRes),
                )
                PlayerStylePicker(
                    selected = playerStyle,
                    onSelect = AppSettings::setPlayerStyle,
                    modifier = Modifier.padding(bottom = 14.dp),
                )
            }
            val animatedCoverArtTitle = stringResource(R.string.animated_cover_art)
            // Carries the keywords of the rows that only appear once it is on,
            // so searching "spotify" with animated covers switched off turns up
            // the switch that brings the Spotify row back rather than nothing.
            row(animatedCoverArtTitle, "canvas", "video", "spotify") {
                SettingsRow(
                    icon = SfIcons.Animation,
                    title = animatedCoverArtTitle,
                    subtitle = stringResource(R.string.animated_cover_art_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = animatedCanvas,
                            onCheckedChange = AppSettings::setAnimatedCanvas,
                        )
                    },
                    onClick = { AppSettings.setAnimatedCanvas(!animatedCanvas) },
                )
            }
            val disableArtistVideoTitle = stringResource(R.string.disable_artist_video)
            row(disableArtistVideoTitle, "artist", "video", "motion") {
                SettingsRow(
                    icon = SfIcons.Video,
                    title = disableArtistVideoTitle,
                    subtitle = stringResource(R.string.disable_artist_video_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = disableArtistVideo,
                            onCheckedChange = AppSettings::setDisableArtistVideo,
                        )
                    },
                    onClick = { AppSettings.setDisableArtistVideo(!disableArtistVideo) },
                )
            }
            // Reads as part of the Animated cover art option above it, not
            // as a separate setting. Nothing to narrow while the clip itself
            // is off. Defaults to off: a clip loops for as long as its track
            // plays, so on cellular this is not a one-time video cost but
            // that cost repeated on every loop — see AppSettings.canvasOverCellular.
            if (animatedCanvas) {
                val coverCellularTitle = stringResource(R.string.animated_cover_cellular)
                row(coverCellularTitle, "canvas", "cellular", divided = false) {
                    SettingsSubRow(
                        title = coverCellularTitle,
                        checked = canvasOverCellular,
                        onCheckedChange = AppSettings::setCanvasOverCellular,
                    )
                }
            }
            if (animatedCanvas) {
                val spotifyCanvasTitle = stringResource(R.string.integrate_spotify_canvas)
                row(spotifyCanvasTitle, "spotify", "canvas", divided = false) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onSpotifyCanvasAuth)
                            .padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = spotifyCanvasTitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Chevron()
                    }
                }
            }
            val artistSignaturesTitle = stringResource(R.string.artist_signatures)
            row(artistSignaturesTitle, "signature", "artist", "logo") {
                SettingsRow(
                    icon = SfIcons.Draw,
                    title = artistSignaturesTitle,
                    subtitle = stringResource(R.string.artist_signatures_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = signatureApiEnabled,
                            onCheckedChange = AppSettings::setSignatureApiEnabled,
                        )
                    },
                    onClick = { AppSettings.setSignatureApiEnabled(!signatureApiEnabled) },
                )
            }
            if (signatureApiEnabled) {
                val signatureUrlTitle = stringResource(R.string.artist_signatures_url)
                row(signatureUrlTitle, "signature", "api", "url", divided = false) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onEditSignatureApi)
                            .padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = signatureApiUrl.ifBlank {
                                stringResource(R.string.artist_signatures_unconfigured)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Chevron()
                    }
                }
            }
            // This row replaced the old "Synced lyrics" switch, which is still
            // the setting that turns the lookup itself off. Someone who switched
            // that off before the change would be left without lyrics and no
            // row to bring them back, so the line counts as hidden while
            // either is set, and showing it turns lyrics back on too.
            val lyricsHidden = hideLyricsPreview || !syncedLyrics
            val setLyricsHidden: (Boolean) -> Unit = { hide ->
                AppSettings.setHideLyricsPreview(hide)
                if (!hide && !syncedLyrics) AppSettings.setSyncedLyrics(true)
            }
            val hideLyricsTitle = stringResource(R.string.hide_lyrics_preview)
            row(hideLyricsTitle, "lyrics", "hide", "preview", "synced", "translation", "lrclib") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hideLyricsTitle,
                    subtitle = stringResource(R.string.hide_lyrics_preview_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lyricsHidden,
                            onCheckedChange = setLyricsHidden,
                        )
                    },
                    onClick = { setLyricsHidden(!lyricsHidden) },
                )
            }
            // Nothing to choose between while the feature is off, and the
            // sources are third-party services being reached on the user's
            // connection — which is the part worth being able to narrow.
            if (syncedLyrics) {
                // Off by default: the session's title is what cars and Bluetooth devices show,
                // so a lyric there only ever goes up with none of them listening.
                val lyricsInNowPlaying by AppSettings.lyricsInNowPlaying.collectAsStateWithLifecycle()
                val nowPlayingLyricsTitle = stringResource(R.string.lyrics_in_now_playing)
                row(nowPlayingLyricsTitle, "lyrics", "notification", "lock screen", "car", "bluetooth") {
                    SettingsRow(
                        icon = SfIcons.Notes,
                        title = nowPlayingLyricsTitle,
                        subtitle = stringResource(R.string.lyrics_in_now_playing_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = lyricsInNowPlaying,
                                onCheckedChange = AppSettings::setLyricsInNowPlaying,
                            )
                        },
                        onClick = { AppSettings.setLyricsInNowPlaying(!lyricsInNowPlaying) },
                    )
                }
                val carLyricsRomanized by AppSettings.carLyricsRomanized.collectAsStateWithLifecycle()
                val carLyricsRomanizedTitle = stringResource(R.string.car_lyrics_romanized)
                row(carLyricsRomanizedTitle, "lyrics", "car", "android auto", "romanize", "karaoke", "sing") {
                    SettingsRow(
                        icon = SfIcons.Font,
                        title = carLyricsRomanizedTitle,
                        subtitle = stringResource(R.string.car_lyrics_romanized_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = carLyricsRomanized,
                                onCheckedChange = AppSettings::setCarLyricsRomanized,
                            )
                        },
                        onClick = { AppSettings.setCarLyricsRomanized(!carLyricsRomanized) },
                    )
                }
                val lyricsBlurTitle = stringResource(R.string.blur_unfocused_lyrics)
                row(lyricsBlurTitle, "lyrics", "blur") {
                    SettingsRow(
                        icon = SfIcons.BlurOn,
                        title = lyricsBlurTitle,
                        subtitle = stringResource(R.string.blur_unfocused_lyrics_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = lyricsBlur,
                                onCheckedChange = AppSettings::setLyricsBlur,
                            )
                        },
                        onClick = { AppSettings.setLyricsBlur(!lyricsBlur) },
                    )
                }
                val lyricsGlowTitle = stringResource(R.string.lyrics_glow)
                row(lyricsGlowTitle, "lyrics", "glow", "bloom") {
                    SettingsRow(
                        icon = SfIcons.AutoAwesome,
                        title = lyricsGlowTitle,
                        subtitle = stringResource(R.string.lyrics_glow_subtitle),
                    )
                    SegmentedControl(
                        options = listOf(
                            stringResource(R.string.lyrics_glow_held),
                            stringResource(R.string.lyrics_glow_line),
                            stringResource(R.string.lyrics_glow_off),
                        ),
                        selectedIndex = com.music.bitchord.data.settings.LyricsGlowStyle.entries.indexOf(lyricsGlowStyle),
                        onSelect = { AppSettings.setLyricsGlowStyle(com.music.bitchord.data.settings.LyricsGlowStyle.entries[it]) },
                        modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                    if (lyricsGlowStyle != com.music.bitchord.data.settings.LyricsGlowStyle.OFF) {
                        SliderRow(
                            icon = SfIcons.AutoAwesome,
                            title = stringResource(R.string.lyrics_bloom),
                            value = "${(lyricsBloom * 100).roundToInt()}%",
                            sliderValue = lyricsBloom,
                            onSliderValue = AppSettings::setLyricsBloom,
                            valueRange = 0f..1f,
                            steps = 0,
                        )
                    }
                }
                val lyricsSourcesTitle = stringResource(R.string.lyrics_sources)
                row(lyricsSourcesTitle, "lyrics", "lrclib") {
                    SettingsRow(
                        icon = SfIcons.Language,
                        title = lyricsSourcesTitle,
                        subtitle = lyricsSources
                            .sortedBy { it.ordinal }
                            .joinToString(", ") { it.label }
                            .ifEmpty { stringResource(R.string.no_lyrics_sources_enabled) },
                        trailing = { Chevron() },
                        onClick = onLyricsSources,
                    )
                }
                val translationLanguageTitle = stringResource(R.string.translation_language)
                row(translationLanguageTitle, "lyrics", "translate") {
                    SettingsRow(
                        icon = SfIcons.Translate,
                        title = translationLanguageTitle,
                        subtitle = if (translationLanguage.isBlank()) {
                            stringResource(R.string.translation_language_subtitle)
                        } else {
                            translationLanguageName(
                                translationLanguage,
                                AppCompatDelegate.getApplicationLocales().get(0) ?: Locale.getDefault(),
                            )
                        },
                        trailing = { Chevron() },
                        onClick = onTranslationLanguage,
                    )
                }
            }
        }

        // Winter's effects, one switch each, only while Winter is the theme. Each shows what is
        // in force — the listener's choice, or the device tier's default until they make one.
        // Christmas, Vice and Doom share the same switches under their own names: the first is each
        // look's lights (aurora, fairy lights, neon, the storm), the second what falls or sways.
        val christmas = appTheme == com.music.bitchord.ui.theme.ThemeId.CHRISTMAS
        val vice = appTheme == com.music.bitchord.ui.theme.ThemeId.VICE
        val doom = appTheme == com.music.bitchord.ui.theme.ThemeId.DOOM
        val winter = appTheme == com.music.bitchord.ui.theme.ThemeId.WINTER
        if (shows(SettingsCategory.APPEARANCE) && (winter || christmas || vice || doom)) {
            val tier = remember { com.music.bitchord.ui.performance.DeviceTier.of(context) }
            val winterPrefs by AppSettings.winterEffects.collectAsStateWithLifecycle()
            val inForce = com.music.bitchord.ui.performance.WinterEffectsPolicy.chosen(winterPrefs, tier)
            SearchableSettingsGroup(
                search,
                header = stringResource(
                    when {
                        christmas -> R.string.christmas_effects
                        vice -> R.string.vice_effects
                        doom -> R.string.doom_effects
                        else -> R.string.winter_effects
                    },
                ),
                footer = stringResource(R.string.winter_effects_footer),
                keepHeaderInPage = true,
            ) {
                @Composable
                fun effectRow(title: String, on: Boolean, subtitle: String? = null, set: (Boolean) -> com.music.bitchord.ui.performance.WinterEffectPrefs) {
                    SettingsRow(
                        title = title,
                        subtitle = subtitle,
                        trailing = { IosSwitch(checked = on, onCheckedChange = { AppSettings.setWinterEffects(set(it)) }) },
                        onClick = { AppSettings.setWinterEffects(set(!on)) },
                    )
                }
                val lowTierNote = if (tier == com.music.bitchord.ui.performance.DeviceTier.LOW) stringResource(R.string.winter_effects_low_tier) else null
                val auroraTitle = stringResource(
                    when {
                        christmas -> R.string.christmas_effect_lights
                        vice -> R.string.vice_effect_lights
                        doom -> R.string.doom_effect_storm
                        else -> R.string.winter_effect_aurora
                    },
                )
                row(auroraTitle, "aurora", "northern lights", "fairy lights", "twinkle", "neon", "lightning", "storm", "winter", "christmas") {
                    effectRow(auroraTitle, inForce.aurora, lowTierNote) { winterPrefs.copy(aurora = it) }
                }
                val snowTitle = stringResource(
                    when {
                        vice -> R.string.vice_effect_palms
                        doom -> R.string.doom_effect_ash
                        else -> R.string.winter_effect_snow
                    },
                )
                row(snowTitle, "snow", "palms", "ash", "winter") { effectRow(snowTitle, inForce.snow) { winterPrefs.copy(snow = it) } }
                val starsTitle = stringResource(
                    when {
                        christmas -> R.string.christmas_effect_stars
                        vice -> R.string.vice_effect_stars
                        doom -> R.string.doom_effect_embers
                        else -> R.string.winter_effect_stars
                    },
                )
                row(starsTitle, "stars", "shooting", "sleigh", "plane", "embers", "winter", "christmas") { effectRow(starsTitle, inForce.stars) { winterPrefs.copy(stars = it) } }
                val glassTitle = stringResource(R.string.winter_effect_glass)
                row(glassTitle, "glass", "blur", "winter") { effectRow(glassTitle, inForce.glass) { winterPrefs.copy(glass = it) } }
                val frostTitle = stringResource(R.string.winter_effect_frost)
                if (winter || christmas) row(frostTitle, "frost", "ice", "winter") { effectRow(frostTitle, inForce.frost) { winterPrefs.copy(frost = it) } }
                // Not an effect but the scene: light mode stays light all day unless this is on.
                val nightAfterSunset by AppSettings.winterNightSkyAfterSunset.collectAsStateWithLifecycle()
                val nightTitle = stringResource(R.string.winter_night_after_sunset)
                if (winter) row(nightTitle, "night", "sunset", "dark", "winter") {
                    SettingsRow(
                        title = nightTitle,
                        subtitle = stringResource(R.string.winter_night_after_sunset_subtitle),
                        trailing = {
                            IosSwitch(checked = nightAfterSunset, onCheckedChange = AppSettings::setWinterNightSkyAfterSunset)
                        },
                        onClick = { AppSettings.setWinterNightSkyAfterSunset(!nightAfterSunset) },
                    )
                }
            }
        }

        // Space's effects, one switch each, only while Space is the theme. Each shows what is in
        // force — the listener's choice, or the device tier's default — and takes effect live.
        if (shows(SettingsCategory.APPEARANCE) && appTheme == com.music.bitchord.ui.theme.ThemeId.SPACE) {
            val tier = remember { com.music.bitchord.ui.performance.DeviceTier.of(context) }
            val spacePrefs by AppSettings.spaceEffects.collectAsStateWithLifecycle()
            val inForce = com.music.bitchord.ui.performance.WinterEffectsPolicy.chosenSpace(spacePrefs, tier)
            SearchableSettingsGroup(
                search,
                header = stringResource(R.string.space_effects),
                footer = stringResource(R.string.winter_effects_footer),
                keepHeaderInPage = true,
            ) {
                @Composable
                fun effectRow(title: String, on: Boolean, subtitle: String? = null, set: (Boolean) -> com.music.bitchord.ui.performance.SpaceEffectPrefs) {
                    SettingsRow(
                        title = title,
                        subtitle = subtitle,
                        trailing = { IosSwitch(checked = on, onCheckedChange = { AppSettings.setSpaceEffects(set(it)) }) },
                        onClick = { AppSettings.setSpaceEffects(set(!on)) },
                    )
                }
                val lowTierNote = if (tier == com.music.bitchord.ui.performance.DeviceTier.LOW) stringResource(R.string.winter_effects_low_tier) else null
                val holeTitle = stringResource(R.string.space_effect_black_hole)
                row(holeTitle, "black hole", "disk", "space") {
                    effectRow(holeTitle, inForce.blackHole, lowTierNote) { spacePrefs.copy(blackHole = it) }
                }
                val infallTitle = stringResource(R.string.space_effect_infall)
                row(infallTitle, "matter", "flare", "space") { effectRow(infallTitle, inForce.infall) { spacePrefs.copy(infall = it) } }
                val meteorTitle = stringResource(R.string.space_effect_shooting_stars)
                row(meteorTitle, "meteor", "shooting", "stars", "space") {
                    effectRow(meteorTitle, inForce.shootingStars) { spacePrefs.copy(shootingStars = it) }
                }
                // How often they fall: rare (about one a minute) to a meteor shower. Live.
                val rateTitle = stringResource(R.string.space_meteor_frequency)
                val rateNames = listOf(
                    stringResource(R.string.space_meteor_rare),
                    stringResource(R.string.space_meteor_occasional),
                    stringResource(R.string.space_meteor_normal),
                    stringResource(R.string.space_meteor_frequent),
                    stringResource(R.string.space_meteor_shower),
                )
                if (inForce.shootingStars) {
                    row(rateTitle, "meteor", "frequency", "shower", "shooting", "space") {
                        SliderRow(
                            icon = androidx.compose.material.icons.Icons.Rounded.AutoAwesome,
                            title = rateTitle,
                            value = rateNames[inForce.meteorRate],
                            sliderValue = inForce.meteorRate.toFloat(),
                            onSliderValue = { v ->
                                val level = v.roundToInt().coerceIn(0, com.music.bitchord.ui.theme.MeteorRates.LEVELS - 1)
                                if (level != inForce.meteorRate) AppSettings.setSpaceEffects(spacePrefs.copy(meteorRate = level))
                            },
                            valueRange = 0f..(com.music.bitchord.ui.theme.MeteorRates.LEVELS - 1).toFloat(),
                            steps = com.music.bitchord.ui.theme.MeteorRates.LEVELS - 2,
                        )
                    }
                }
                // Stars drifting slowly across the sky, all the time: how many, none to 300. Live.
                val movingTitle = stringResource(R.string.space_moving_stars)
                val offLabel = stringResource(R.string.space_moving_stars_off)
                row(movingTitle, "moving", "drifting", "stars", "count", "space") {
                    SliderRow(
                        icon = androidx.compose.material.icons.Icons.Rounded.Grain,
                        title = movingTitle,
                        value = if (inForce.movingStars == 0) offLabel else inForce.movingStars.toString(),
                        sliderValue = inForce.movingStars.toFloat(),
                        onSliderValue = { v ->
                            val n = (v / 10f).roundToInt() * 10
                            if (n != inForce.movingStars) AppSettings.setSpaceEffects(spacePrefs.copy(movingStars = n))
                        },
                        valueRange = 0f..com.music.bitchord.ui.theme.MAX_MOVING_STARS.toFloat(),
                        steps = com.music.bitchord.ui.theme.MAX_MOVING_STARS / 10 - 1,
                    )
                }
                val twinkleTitle = stringResource(R.string.space_effect_twinkle)
                row(twinkleTitle, "twinkle", "stars", "space") { effectRow(twinkleTitle, inForce.stars) { spacePrefs.copy(twinkle = it) } }
                val galaxyTitle = stringResource(R.string.space_effect_galaxies)
                row(galaxyTitle, "galaxy", "nebula", "drift", "space") { effectRow(galaxyTitle, inForce.galaxies) { spacePrefs.copy(galaxies = it) } }
                val glassTitle = stringResource(R.string.space_effect_glass)
                row(glassTitle, "glass", "refraction", "blur", "bar", "space") { effectRow(glassTitle, inForce.glass) { spacePrefs.copy(glass = it) } }
                // Off by default: the Player keeps the app's own minimal backdrop.
                val playerHoleTitle = stringResource(R.string.space_effect_player_hole)
                row(playerHoleTitle, "player", "black hole", "background", "space") {
                    effectRow(playerHoleTitle, inForce.playerHole, stringResource(R.string.space_effect_player_hole_subtitle)) {
                        spacePrefs.copy(playerHole = it)
                    }
                }
                // The disk that answers the music is the Player's black hole: only with it on.
                if (inForce.playerHole) {
                    val audioTitle = stringResource(R.string.space_effect_audio)
                    row(audioTitle, "audio", "music", "player", "space") { effectRow(audioTitle, inForce.audioReactive) { spacePrefs.copy(audioReactive = it) } }
                }
                // The sky is real astrophotography: who took it, under which licence.
                val creditsTitle = stringResource(R.string.space_credits)
                var showCredits by remember { mutableStateOf(false) }
                row(creditsTitle, "credits", "licence", "license", "eso", "hubble", "webb", "nasa", "space") {
                    SettingsRow(title = creditsTitle, onClick = { showCredits = true })
                }
                if (showCredits) {
                    AlertDialog(
                        onDismissRequest = { showCredits = false },
                        title = { Text(creditsTitle) },
                        text = { Text(stringResource(R.string.space_credits_body), style = MaterialTheme.typography.bodyMedium) },
                        confirmButton = { TextButton(onClick = { showCredits = false }) { Text(stringResource(android.R.string.ok)) } },
                    )
                }
            }
        }

        if (shows(SettingsCategory.PERFORMANCE)) SearchableSettingsGroup(search, header = stringResource(R.string.performance)) {
            val audioOffloadTitle = stringResource(R.string.audio_offload)
            row(audioOffloadTitle, "offload", "dsp", "battery", "power", "hardware") {
                SettingsRow(
                    icon = SfIcons.Performance,
                    title = audioOffloadTitle,
                    subtitle = stringResource(R.string.audio_offload_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = audioOffload,
                            onCheckedChange = AppSettings::setAudioOffload,
                        )
                    },
                    onClick = { AppSettings.setAudioOffload(!audioOffload) },
                )
            }
            val highPerformanceModeTitle = stringResource(R.string.high_performance_mode)
            row(highPerformanceModeTitle, "frame rate", "refresh rate", "hz", "battery", "smooth") {
                SettingsRow(
                    icon = SfIcons.Performance,
                    title = highPerformanceModeTitle,
                    subtitle = if (modesActive.highPerformanceSuspended) {
                        stringResource(R.string.high_performance_suspended)
                    } else if (highPerformanceMode) {
                        stringResource(R.string.high_performance_active, supportedRefreshRates.max())
                    } else {
                        stringResource(R.string.high_performance_subtitle)
                    },
                    trailing = {
                        IosSwitch(
                            checked = highPerformanceMode,
                            onCheckedChange = { enabled ->
                                when {
                                    !enabled -> AppSettings.setHighPerformanceMode(false)
                                    // Already Unrestricted: nothing to warn about a second time.
                                    batteryUnrestricted(context) -> AppSettings.setHighPerformanceMode(true)
                                    else -> showPerformanceWarning = true
                                }
                            },
                        )
                    },
                    onClick = {
                        when {
                            highPerformanceMode -> AppSettings.setHighPerformanceMode(false)
                            batteryUnrestricted(context) -> AppSettings.setHighPerformanceMode(true)
                            else -> showPerformanceWarning = true
                        }
                    },
                )
            }
            // Adaptive plus only the rates this display really has: a 90 Hz choice on a
            // 60/120 Hz panel would be a promise the screen cannot keep.
            val refreshRateTitle = stringResource(R.string.refresh_rate)
            row(refreshRateTitle, "hz", "frame rate", "adaptive", "smooth", "120", "90", "60") {
                val options = remember(supportedRefreshRates) { RefreshRatePolicy.options(supportedRefreshRates) }
                val adaptiveLabel = stringResource(R.string.refresh_rate_adaptive)
                SettingsRow(
                    icon = SfIcons.FrameRate,
                    title = refreshRateTitle,
                    subtitle = when {
                        highPerformanceMode -> stringResource(R.string.refresh_rate_held_by_high_performance, supportedRefreshRates.max())
                        refreshRatePreference == RefreshRatePreference.ADAPTIVE -> stringResource(R.string.refresh_rate_adaptive_subtitle)
                        else -> null
                    },
                    enabled = !highPerformanceMode,
                )
                SegmentedControl(
                    options = options.map { it.hz?.let { hz -> "$hz Hz" } ?: adaptiveLabel },
                    selectedIndex = options.indexOf(refreshRatePreference).coerceAtLeast(0),
                    onSelect = { index -> AppSettings.setRefreshRatePreference(options[index]) },
                    modifier = Modifier
                        .alpha(if (highPerformanceMode) 0.45f else 1f)
                        .padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
        }

        // Data Saver: what it limits, each limit adjustable. The listener's own quality and
        // video settings stay as they are underneath; see [ModeController].
        if (shows(SettingsCategory.PERFORMANCE)) SearchableSettingsGroup(
            search,
            header = stringResource(R.string.data_saver),
            footer = stringResource(R.string.data_saver_footer),
            keepHeaderInPage = true,
        ) {
            val dataSaverTitle = stringResource(R.string.data_saver)
            row(dataSaverTitle, "data", "cellular", "mobile data", "metered") {
                SettingsRow(
                    icon = Icons.Rounded.DataSaverOn,
                    title = dataSaverTitle,
                    subtitle = modeStatus(modesActive.dataSaver),
                )
                SegmentedControl(
                    options = listOf(
                        stringResource(R.string.off),
                        stringResource(R.string.mode_on),
                        stringResource(R.string.data_saver_mobile_only),
                    ),
                    selectedIndex = modePrefs.dataSaver.ordinal,
                    onSelect = { i -> ModeController.update { it.copy(dataSaver = DataSaverSetting.entries[i]) } },
                    modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            if (modePrefs.dataSaver != DataSaverSetting.OFF) {
                val capTitle = stringResource(R.string.data_saver_audio_cap)
                row(capTitle, "audio", "quality", "bitrate") {
                    SettingsRow(icon = SfIcons.SignalCellularAlt, title = capTitle)
                    val caps = listOf(AudioQuality.LOW, AudioQuality.MEDIUM)
                    SegmentedControl(
                        options = caps.map { it.localizedLabel() },
                        selectedIndex = caps.indexOf(modePrefs.dataSaverAudioCap).coerceAtLeast(0),
                        onSelect = { i -> ModeController.update { it.copy(dataSaverAudioCap = caps[i]) } },
                        modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                }
                val videoTitle = stringResource(R.string.mode_music_video)
                row(videoTitle, "video", "banner") {
                    SettingsRow(icon = SfIcons.Video, title = videoTitle)
                    SegmentedControl(
                        options = listOf(stringResource(R.string.mode_video_banner), "360p"),
                        selectedIndex = modePrefs.dataSaverVideo.ordinal,
                        onSelect = { i -> ModeController.update { it.copy(dataSaverVideo = ModeVideo.entries[i]) } },
                        modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                }
            }
        }

        // Low Power Mode: manual, or automatic at a battery level / with the system's saver.
        if (shows(SettingsCategory.PERFORMANCE)) SearchableSettingsGroup(
            search,
            header = stringResource(R.string.low_power_mode),
            footer = stringResource(R.string.low_power_footer),
            keepHeaderInPage = true,
        ) {
            val lowPowerTitle = stringResource(R.string.low_power_mode)
            row(lowPowerTitle, "battery", "power", "saver") {
                SettingsRow(
                    icon = Icons.Rounded.BatterySaver,
                    title = lowPowerTitle,
                    subtitle = modeStatus(modesActive.lowPower),
                )
                SegmentedControl(
                    options = listOf(
                        stringResource(R.string.off),
                        stringResource(R.string.mode_on),
                        stringResource(R.string.mode_auto),
                    ),
                    selectedIndex = modePrefs.lowPower.ordinal,
                    onSelect = { i -> ModeController.update { it.copy(lowPower = LowPowerSetting.entries[i]) } },
                    modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            if (modePrefs.lowPower == LowPowerSetting.AUTO) {
                val followTitle = stringResource(R.string.low_power_follow_system)
                row(followTitle, "battery saver", "system") {
                    SettingsRow(
                        icon = Icons.Rounded.BatterySaver,
                        title = followTitle,
                        trailing = {
                            IosSwitch(
                                checked = modePrefs.lowPowerFollowsSystem,
                                onCheckedChange = { on -> ModeController.update { it.copy(lowPowerFollowsSystem = on) } },
                            )
                        },
                        onClick = { ModeController.update { it.copy(lowPowerFollowsSystem = !it.lowPowerFollowsSystem) } },
                    )
                }
                val thresholdTitle = stringResource(R.string.low_power_threshold)
                row(thresholdTitle, "battery", "percent") {
                    SettingsRow(icon = Icons.Rounded.BatteryAlert, title = thresholdTitle)
                    val levels = listOf(0, 15, 20, 30)
                    SegmentedControl(
                        options = levels.map { if (it == 0) stringResource(R.string.mode_never) else "$it%" },
                        selectedIndex = levels.indexOf(modePrefs.lowPowerBatteryThreshold).coerceAtLeast(0),
                        onSelect = { i -> ModeController.update { it.copy(lowPowerBatteryThreshold = levels[i]) } },
                        modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                }
            }
            if (modePrefs.lowPower != LowPowerSetting.OFF) {
                val videoTitle = stringResource(R.string.mode_music_video)
                row(videoTitle, "video", "banner") {
                    SettingsRow(icon = SfIcons.Video, title = videoTitle)
                    SegmentedControl(
                        options = listOf(stringResource(R.string.mode_video_banner), "360p"),
                        selectedIndex = modePrefs.lowPowerVideo.ordinal,
                        onSelect = { i -> ModeController.update { it.copy(lowPowerVideo = ModeVideo.entries[i]) } },
                        modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                }
                // A suggestion, never applied by the mode: the theme is the listener's.
                if (theme != ThemeMode.DARK) {
                    val oledTitle = stringResource(R.string.low_power_use_dark)
                    row(oledTitle, "oled", "dark", "theme") {
                        SettingsRow(
                            icon = SfIcons.Appearance,
                            title = oledTitle,
                            subtitle = stringResource(R.string.low_power_oled_tip),
                            onClick = { AppSettings.setThemeMode(ThemeMode.DARK) },
                        )
                    }
                }
            }
        }

        if (shows(SettingsCategory.LOCAL_MUSIC)) SearchableSettingsGroup(search, header = stringResource(R.string.local_music)) {
            val localMusicFolderTitle = stringResource(R.string.local_music_folder)
            row(localMusicFolderTitle, "folder", "offline", "files") {
                SettingsRow(
                    icon = SfIcons.Folder,
                    title = localMusicFolderTitle,
                    subtitle = LocalMediaRepository.selectedFolderLabel(localMusicFolderUri)
                        ?: stringResource(R.string.all_audio_folders),
                    onClick = { localMusicFolderPicker.launch(null) },
                )
            }
            if (localMusicFolderUri.isNotBlank()) {
                val useAllAudioFoldersTitle = stringResource(R.string.use_all_audio_folders)
                row(useAllAudioFoldersTitle, "folder") {
                    SettingsRow(
                        icon = SfIcons.LibraryMusic,
                        title = useAllAudioFoldersTitle,
                        subtitle = stringResource(R.string.use_all_audio_folders_subtitle),
                        onClick = { AppSettings.setLocalMusicFolderUri("") },
                    )
                }
            }
            val filterNonMusicAudioTitle = stringResource(R.string.filter_non_music_audio)
            row(filterNonMusicAudioTitle, "podcast", "recording") {
                SettingsRow(
                    icon = SfIcons.FilterAlt,
                    title = filterNonMusicAudioTitle,
                    subtitle = stringResource(R.string.filter_non_music_audio_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = filterNonMusicAudio,
                            onCheckedChange = AppSettings::setFilterNonMusicAudio,
                        )
                    },
                    onClick = { AppSettings.setFilterNonMusicAudio(!filterNonMusicAudio) },
                )
            }
        }

        val cacheDisabled = cacheLimitBytes == AppSettings.DISABLED_CACHE_LIMIT_BYTES
        val cacheUnlimited = !cacheDisabled && cacheLimitBytes == AppSettings.UNLIMITED_CACHE_LIMIT_BYTES
        // The slider's last stop, one step past the largest fixed size, is
        // "Unlimited" — see [AppSettings.setAudioCacheLimitBytes].
        val cacheLimitMb = if (cacheDisabled) 0 else if (cacheUnlimited) CACHE_UNLIMITED_STOP_MB else (cacheLimitBytes / (1024 * 1024)).toInt()
        val unlimitedLabel = stringResource(R.string.song_cache_unlimited)
        val autoClearIntervalDays by AppSettings.autoClearCacheIntervalDays.collectAsStateWithLifecycle()
        val autoClearMaxMb by AppSettings.autoClearCacheMaxMb.collectAsStateWithLifecycle()
        val disabledLabel = stringResource(R.string.song_cache_disabled)
        val cacheLimitLabel = when {
            cacheDisabled -> disabledLabel
            cacheUnlimited -> unlimitedLabel
            else -> formatCacheSize(cacheLimitMb)
        }
        if (shows(SettingsCategory.STORAGE)) SearchableSettingsGroup(search, header = stringResource(R.string.storage)) {
            val showCacheFolderTitle = stringResource(R.string.show_cache_folder)
            row(showCacheFolderTitle, "cache", "cached songs", "library", "folder") {
                SettingsRow(
                    icon = SfIcons.Cached,
                    title = showCacheFolderTitle,
                    subtitle = stringResource(R.string.show_cache_folder_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = showCacheFolder,
                            onCheckedChange = AppSettings::setShowCacheFolder,
                        )
                    },
                    onClick = { AppSettings.setShowCacheFolder(!showCacheFolder) },
                )
            }
            val songCacheLimitTitle = stringResource(R.string.song_cache_limit)
            row(songCacheLimitTitle, "cache", "space", "unlimited") {
                SliderRow(
                    icon = SfIcons.Storage,
                    title = songCacheLimitTitle,
                    subtitle = when {
                        cacheDisabled -> stringResource(R.string.song_cache_disabled_subtitle)
                        cacheUnlimited -> stringResource(R.string.song_cache_unlimited_subtitle)
                        cacheLimitMb > CACHE_WARNING_MB ->
                            stringResource(R.string.song_cache_large_subtitle, cacheLimitLabel)
                        else -> stringResource(R.string.song_cache_limit_subtitle)
                    },
                    value = cacheLimitLabel,
                    // Snap every slider position to an exact 512 MB step so the label and track always align.
                    sliderValue = if (cacheLimitMb == 0) CACHE_STEP_MB * 0.1f else cacheLimitMb.toFloat(),
                    onSliderValue = { raw ->
                        val snapped = (raw / CACHE_STEP_MB + 0.5f).toInt() * CACHE_STEP_MB
                        AppSettings.setAudioCacheLimitBytes(snapped.toLong() * 1024 * 1024)
                    },
                    valueRange = 0f..CACHE_UNLIMITED_STOP_MB.toFloat(),
                    // Number of interior tick marks (21 steps → 22 positions: Disabled … Unlimited).
                    steps = 21,
                )
            }
            val clearSongCacheTitle = stringResource(R.string.clear_song_cache)
            row(clearSongCacheTitle, "cache", "free space") {
                SettingsRow(
                    icon = SfIcons.DeleteSweep,
                    title = clearSongCacheTitle,
                    subtitle = stringResource(R.string.clear_song_cache_subtitle),
                    onClick = { confirmClearSongCache = true },
                )
            }
            val clearImageCacheTitle = stringResource(R.string.clear_image_cache)
            row(clearImageCacheTitle, "cache", "artwork", "free space") {
                SettingsRow(
                    icon = SfIcons.DeleteSweep,
                    title = clearImageCacheTitle,
                    subtitle = stringResource(R.string.clear_image_cache_subtitle),
                    onClick = {
                        val loader = SingletonImageLoader.get(context)
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                        Toast.makeText(context, context.getString(R.string.image_cache_cleared), Toast.LENGTH_SHORT).show()
                    },
                )
            }
            val dataUsageSummary by DataUsageTracker.summary.collectAsStateWithLifecycle()
            var showDataUsageDialog by remember { mutableStateOf(false) }
            val dataUsageTitle = stringResource(R.string.data_usage)
            row(dataUsageTitle, "data", "usage", "bandwidth", "wifi", "mobile", "cellular", "network") {
                SettingsRow(
                    icon = SfIcons.SignalCellularAlt,
                    title = dataUsageTitle,
                    subtitle = stringResource(R.string.data_usage_subtitle),
                    value = DataUsageTracker.formatBytes(dataUsageSummary.last30Days.totalBytes),
                    onClick = {
                        DataUsageTracker.sampleAppTraffic(force = true)
                        DataUsageTracker.flush()
                        showDataUsageDialog = true
                    },
                )
            }
            if (showDataUsageDialog) {
                AlertDialog(
                    onDismissRequest = { showDataUsageDialog = false },
                    title = { Text(dataUsageTitle) },
                    text = {
                        androidx.compose.foundation.layout.Column {
                            SettingsRow(
                                title = stringResource(R.string.data_usage_today),
                                subtitle = stringResource(R.string.data_usage_stream_download, DataUsageTracker.formatBytes(dataUsageSummary.today.streamingBytes), DataUsageTracker.formatBytes(dataUsageSummary.today.downloadBytes)),
                                value = DataUsageTracker.formatBytes(dataUsageSummary.today.totalBytes),
                                onClick = {},
                            )
                            SettingsRow(
                                title = stringResource(R.string.data_usage_last_7_days),
                                subtitle = stringResource(R.string.data_usage_stream_download, DataUsageTracker.formatBytes(dataUsageSummary.last7Days.streamingBytes), DataUsageTracker.formatBytes(dataUsageSummary.last7Days.downloadBytes)),
                                value = DataUsageTracker.formatBytes(dataUsageSummary.last7Days.totalBytes),
                                onClick = {},
                            )
                            SettingsRow(
                                title = stringResource(R.string.data_usage_last_30_days),
                                subtitle = stringResource(R.string.data_usage_wifi_mobile, DataUsageTracker.formatBytes(dataUsageSummary.last30Days.wifiBytes), DataUsageTracker.formatBytes(dataUsageSummary.last30Days.mobileBytes)),
                                value = DataUsageTracker.formatBytes(dataUsageSummary.last30Days.totalBytes),
                                onClick = {},
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showDataUsageDialog = false }) {
                            Text(stringResource(R.string.close))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { DataUsageTracker.reset() }) {
                            Text(stringResource(R.string.reset))
                        }
                    },
                )
            }
            val autoClearScheduleTitle = stringResource(R.string.auto_clear_cache_schedule)
            val currentInterval = AutoClearCacheInterval.fromDays(autoClearIntervalDays)
            row(autoClearScheduleTitle, "cache", "auto", "clear", "schedule", "cleanup", "storage") {
                SettingsRow(
                    icon = SfIcons.Cached,
                    title = autoClearScheduleTitle,
                    subtitle = stringResource(R.string.auto_clear_cache_schedule_subtitle),
                    value = when (currentInterval) {
                        AutoClearCacheInterval.OFF -> stringResource(R.string.off)
                        AutoClearCacheInterval.EVERY_3_DAYS -> stringResource(R.string.cache_clear_every_3_days)
                        AutoClearCacheInterval.WEEKLY -> stringResource(R.string.cache_clear_weekly)
                        AutoClearCacheInterval.MONTHLY -> stringResource(R.string.cache_clear_monthly)
                    },
                    onClick = { AppSettings.setAutoClearCacheIntervalDays(currentInterval.next().days) },
                )
            }
            val autoClearSizeTitle = stringResource(R.string.auto_clear_cache_size_limit)
            val currentSizeLimit = AutoClearCacheSizeLimit.fromMb(autoClearMaxMb)
            row(autoClearSizeTitle, "cache", "auto", "clear", "limit", "size", "storage") {
                SettingsRow(
                    icon = SfIcons.Storage,
                    title = autoClearSizeTitle,
                    subtitle = stringResource(R.string.auto_clear_cache_size_limit_subtitle),
                    value = if (currentSizeLimit == AutoClearCacheSizeLimit.UNLIMITED) unlimitedLabel else currentSizeLimit.label,
                    onClick = { AppSettings.setAutoClearCacheMaxMb(currentSizeLimit.next().maxMb) },
                )
            }
        }

        // Only in a build that carries the watch app — see app/build.gradle.kts.
        // On the main page it is listed with the categories; here it answers
        // a search.
        if (searching && watchAvailable) {
            SearchableSettingsGroup(search) {
                row(stringResource(R.string.wear_os_section), "watch", "wear os", "galaxy watch", "pixel watch", "install") {
                    WearOsSettingsRow(onClick = onWearOs)
                }
            }
        }

        if (shows(SettingsCategory.NETWORK)) SearchableSettingsGroup(search, header = stringResource(R.string.network)) {
            val proxyTitle = stringResource(R.string.proxy)
            row(proxyTitle, "proxy", "http", "https", "socks5", "network", "connection") {
                SettingsRow(
                    icon = SfIcons.Dns,
                    title = proxyTitle,
                    subtitle = when {
                        !proxyEnabled -> stringResource(R.string.proxy_off)
                        proxyHost.isBlank() || proxyPort == 0 -> stringResource(R.string.proxy_not_configured)
                        else -> {
                            val host = if (proxyHost.contains(':')) "[$proxyHost]" else proxyHost
                            "${proxyProtocol.name} · $host:$proxyPort"
                        }
                    },
                    value = stringResource(if (proxyEnabled) R.string.proxy_on else R.string.off),
                    onClick = onEditProxy,
                )
            }
        }

        if (shows(SettingsCategory.YOUR_DATA)) SearchableSettingsGroup(search, header = stringResource(R.string.your_data)) {
            val replayTitle = stringResource(R.string.replay)
            row(replayTitle, "stats", "history", "wrapped") {
                SettingsRow(
                    icon = SfIcons.BarChart,
                    title = replayTitle,
                    subtitle = stringResource(R.string.replay_subtitle),
                    onClick = onOpenReplay,
                )
            }
            val workOutGenresTitle = stringResource(R.string.work_out_genres)
            row(workOutGenresTitle, "genre", "replay") {
                SettingsRow(
                    icon = SfIcons.LocalOffer,
                    title = workOutGenresTitle,
                    subtitle = if (replayGenres) {
                        stringResource(R.string.replay_genres_enabled_subtitle)
                    } else {
                        stringResource(R.string.replay_genres_disabled_subtitle)
                    },
                    trailing = {
                        IosSwitch(
                            checked = replayGenres,
                            onCheckedChange = AppSettings::setReplayGenres,
                        )
                    },
                    onClick = { AppSettings.setReplayGenres(!replayGenres) },
                )
            }
            val exportDataTitle = stringResource(R.string.export_data)
            row(exportDataTitle, "backup") {
                SettingsRow(
                    icon = SfIcons.FileUpload,
                    title = exportDataTitle,
                    subtitle = exportStatus ?: stringResource(R.string.export_data_subtitle),
                    onClick = { exportPicker.launch(Backup.suggestedName()) },
                )
            }
            val importDataTitle = stringResource(R.string.import_data)
            row(importDataTitle, "backup", "restore") {
                SettingsRow(
                    icon = SfIcons.FileDownload,
                    title = importDataTitle,
                    subtitle = importStatus ?: stringResource(R.string.import_data_subtitle),
                    onClick = { confirmImport = true },
                )
            }
            val driveBackupTitle = stringResource(R.string.drive_backup_title)
            row(driveBackupTitle, "backup", "restore", "google", "drive", "cloud") {
                DriveBackupSettingsRow(title = driveBackupTitle, onClick = onDriveBackup)
            }
        }

        // No footer: it only restated the stop-on-close row's own subtitle,
        // which sits four rows above it and says the same thing in fewer words.
        if (shows(SettingsCategory.MISCELLANEOUS)) SearchableSettingsGroup(search, header = stringResource(R.string.miscellaneous)) {
            val humourTitle = stringResource(R.string.humour_title)
            row(humourTitle, "humor", "greeting", "jokes", "funny", "dark") {
                HumourSettingRow(humourTitle)
            }
            val changelogTitle = stringResource(R.string.show_changelog)
            row(changelogTitle, "whats new", "release notes", "update", "version") {
                SettingsRow(
                    icon = SfIcons.Upgrade,
                    title = changelogTitle,
                    subtitle = stringResource(
                        R.string.show_changelog_subtitle,
                        com.music.bitchord.BuildConfig.VERSION_NAME,
                        com.music.bitchord.data.whatsnew.WhatsNew.forVersion(com.music.bitchord.BuildConfig.VERSION_NAME).author,
                    ),
                    onClick = AppSettings::showChangelog,
                )
            }
            val playNextOnSwipeTitle = stringResource(R.string.play_next_on_swipe)
            row(playNextOnSwipeTitle, "swipe", "queue") {
                SettingsRow(
                    icon = SfIcons.PlaylistPlay,
                    title = playNextOnSwipeTitle,
                    subtitle = if (swipeToPlayNext) {
                        stringResource(R.string.swipe_plays_next)
                    } else {
                        stringResource(R.string.swipe_adds_to_queue)
                    },
                    trailing = {
                        IosSwitch(
                            checked = swipeToPlayNext,
                            onCheckedChange = AppSettings::setSwipeToPlayNext,
                        )
                    },
                    onClick = { AppSettings.setSwipeToPlayNext(!swipeToPlayNext) },
                )
            }
            val dontRepeatSongsTitle = stringResource(R.string.dont_repeat_songs)
            row(dontRepeatSongsTitle, "radio", "suggestions") {
                SettingsRow(
                    icon = SfIcons.History,
                    title = dontRepeatSongsTitle,
                    subtitle = stringResource(R.string.dont_repeat_songs_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = dontRepeatSuggestions,
                            onCheckedChange = AppSettings::setDontRepeatSuggestions,
                        )
                    },
                    onClick = { AppSettings.setDontRepeatSuggestions(!dontRepeatSuggestions) },
                )
            }
            val blockExplicitTitle = stringResource(R.string.block_explicit)
            row(blockExplicitTitle, "explicit", "radio", "suggestions") {
                SettingsRow(
                    icon = Icons.Rounded.Explicit,
                    title = blockExplicitTitle,
                    subtitle = stringResource(R.string.block_explicit_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = blockExplicit,
                            onCheckedChange = AppSettings::setBlockExplicit,
                        )
                    },
                    onClick = { AppSettings.setBlockExplicit(!blockExplicit) },
                )
            }
            val stopMusicOnCloseTitle = stringResource(R.string.stop_music_on_close)
            row(stopMusicOnCloseTitle, "notification", "background") {
                SettingsRow(
                    icon = SfIcons.MusicOff,
                    title = stopMusicOnCloseTitle,
                    subtitle = stringResource(R.string.stop_music_on_close_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = stopOnTaskRemoved,
                            onCheckedChange = AppSettings::setStopOnTaskRemoved,
                        )
                    },
                    onClick = { AppSettings.setStopOnTaskRemoved(!stopOnTaskRemoved) },
                )
            }
            val hideVolumeBarTitle = stringResource(R.string.hide_volume_bar)
            row(hideVolumeBarTitle, "volume", "player") {
                SettingsRow(
                    icon = SfIcons.VolumeOff,
                    title = hideVolumeBarTitle,
                    subtitle = stringResource(R.string.hide_volume_bar_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideVolumeBar,
                            onCheckedChange = AppSettings::setHideVolumeBar,
                        )
                    },
                    onClick = { AppSettings.setHideVolumeBar(!hideVolumeBar) },
                )
            }
            val showTotalDurationTitle = stringResource(R.string.show_total_duration)
            row(showTotalDurationTitle, "seek bar", "remaining time", "duration", "song length") {
                SettingsRow(
                    icon = SfIcons.Clock,
                    title = showTotalDurationTitle,
                    subtitle = stringResource(R.string.show_total_duration_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = showTotalDuration,
                            onCheckedChange = AppSettings::setShowTotalDuration,
                        )
                    },
                    onClick = { AppSettings.setShowTotalDuration(!showTotalDuration) },
                )
            }
            val listenTogetherButtonTitle = stringResource(R.string.show_listen_together_button)
            row(listenTogetherButtonTitle, "party", "jam", "output", "headphones", "player") {
                SettingsRow(
                    icon = SfIcons.Groups,
                    title = listenTogetherButtonTitle,
                    subtitle = stringResource(R.string.show_listen_together_button_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = listenTogetherButton,
                            onCheckedChange = AppSettings::setShowListenTogetherButton,
                        )
                    },
                    onClick = { AppSettings.setShowListenTogetherButton(!listenTogetherButton) },
                )
            }
            val hideStatusBarAppWideTitle = stringResource(R.string.hide_status_bar_app_wide)
            row(hideStatusBarAppWideTitle, "status bar", "immersive", "fullscreen", "app") {
                SettingsRow(
                    icon = SfIcons.WebAssetOff,
                    title = hideStatusBarAppWideTitle,
                    subtitle = stringResource(R.string.hide_status_bar_app_wide_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideStatusBarAppWide,
                            onCheckedChange = AppSettings::setHideStatusBarAppWide,
                        )
                    },
                    onClick = { AppSettings.setHideStatusBarAppWide(!hideStatusBarAppWide) },
                )
            }
            val keepScreenOnTitle = stringResource(R.string.keep_screen_on)
            row(keepScreenOnTitle, "screen", "awake", "display", "timeout", "player") {
                SettingsRow(
                    icon = SfIcons.Brightness,
                    title = keepScreenOnTitle,
                    subtitle = stringResource(R.string.keep_screen_on_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = keepScreenOn,
                            onCheckedChange = AppSettings::setKeepScreenOn,
                        )
                    },
                    onClick = { AppSettings.setKeepScreenOn(!keepScreenOn) },
                )
            }
            val hideStatusBarTitle = stringResource(R.string.hide_status_bar_in_player)
            row(hideStatusBarTitle, "status bar", "immersive", "fullscreen", "player") {
                SettingsRow(
                    icon = SfIcons.WebAssetOff,
                    title = hideStatusBarTitle,
                    subtitle = stringResource(R.string.hide_status_bar_in_player_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideStatusBarInPlayer,
                            onCheckedChange = AppSettings::setHideStatusBarInPlayer,
                        )
                    },
                    onClick = { AppSettings.setHideStatusBarInPlayer(!hideStatusBarInPlayer) },
                )
            }
            val showQueueHistoryTitle = stringResource(R.string.show_queue_history)
            row(showQueueHistoryTitle, "player", "queue", "history", "previously played") {
                SettingsRow(
                    icon = SfIcons.History,
                    title = showQueueHistoryTitle,
                    subtitle = stringResource(R.string.show_queue_history_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = showQueueHistory,
                            onCheckedChange = AppSettings::setShowQueueHistory,
                        )
                    },
                    onClick = { AppSettings.setShowQueueHistory(!showQueueHistory) },
                )
            }
            val hideSongStatusTitle = stringResource(R.string.hide_song_status)
            row(hideSongStatusTitle, "player", "playing from", "played by") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hideSongStatusTitle,
                    subtitle = stringResource(R.string.hide_song_status_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideSongStatus,
                            onCheckedChange = AppSettings::setHideSongStatus,
                        )
                    },
                    onClick = { AppSettings.setHideSongStatus(!hideSongStatus) },
                )
            }
            val hidePlayerHandleTitle = stringResource(R.string.hide_player_handle)
            row(hidePlayerHandleTitle, "player", "handle", "drag", "bar", "dismiss") {
                SettingsRow(
                    icon = SfIcons.DragHandle,
                    title = hidePlayerHandleTitle,
                    subtitle = stringResource(R.string.hide_player_handle_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hidePlayerHandle,
                            onCheckedChange = AppSettings::setHidePlayerHandle,
                        )
                    },
                    onClick = { AppSettings.setHidePlayerHandle(!hidePlayerHandle) },
                )
            }
            val smartAlignmentTitle = stringResource(R.string.smart_version_alignment)
            row(smartAlignmentTitle, "alignment", "sync", "waveform", "video", "audio", "skit", "intro") {
                SettingsRow(
                    icon = SfIcons.GraphicEq,
                    title = smartAlignmentTitle,
                    subtitle = stringResource(R.string.smart_version_alignment_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = smartVersionAlignment,
                            onCheckedChange = AppSettings::setSmartVersionAlignment,
                        )
                    },
                    onClick = { AppSettings.setSmartVersionAlignment(!smartVersionAlignment) },
                )
            }
            val bestPartTitle = stringResource(R.string.show_best_part)
            row(bestPartTitle, "best part", "chorus", "skip", "replayed", "highlight") {
                SettingsRow(
                    icon = SfIcons.MusicNote,
                    title = bestPartTitle,
                    subtitle = stringResource(R.string.show_best_part_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = bestPart,
                            onCheckedChange = AppSettings::setShowBestPart,
                        )
                    },
                    onClick = { AppSettings.setShowBestPart(!bestPart) },
                )
            }
            val showNerdStatsTitle = stringResource(R.string.show_nerd_stats)
            row(showNerdStatsTitle, "debug", "bitrate", "codec") {
                SettingsRow(
                    icon = SfIcons.BarChart,
                    title = showNerdStatsTitle,
                    subtitle = stringResource(R.string.show_nerd_stats_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = nerdStats,
                            onCheckedChange = AppSettings::setShowNerdStats,
                        )
                    },
                    onClick = { AppSettings.setShowNerdStats(!nerdStats) },
                )
            }
            val externalLinksTitle = stringResource(R.string.external_links)
            row(externalLinksTitle, "link", "url", "spotify", "apple music", "deezer", "soundcloud", "open") {
                SettingsRow(
                    icon = Icons.Rounded.Link,
                    title = externalLinksTitle,
                    subtitle = stringResource(R.string.external_links_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = externalLinks,
                            onCheckedChange = { ExternalLinks.setEnabled(context, it) },
                        )
                    },
                    onClick = { ExternalLinks.setEnabled(context, !externalLinks) },
                )
            }
            row("Open YouTube Music Links in Sonara", "music.youtube.com", "playlist", "default", "link", "collaborative") {
                SettingsRow(
                    icon = Icons.Rounded.Link,
                    title = "Open music.youtube.com Links by Default",
                    subtitle = "Choose Sonara for music.youtube.com & youtube.com playlist and invite links",
                    onClick = { com.music.bitchord.collab.AndroidCollab.openYouTubeMusicDefaultLinkSettings(context) },
                )
            }
            val appIconTitle = stringResource(R.string.app_icon)
            row(appIconTitle, "icon", "launcher", "logo") {
                var selectedIcon by remember { mutableStateOf(AppIcon.current(context)) }
                SettingsRow(icon = SfIcons.Apps, title = appIconTitle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppIcon.entries.forEach { option ->
                        val selected = option == selectedIcon
                        Column(
                            modifier = Modifier
                                .width(84.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    selectedIcon = option
                                    com.music.bitchord.ThemeIcons.chosenByHand()
                                    AppIcon.apply(context, option)
                                }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // A glass foreground holds the finished icon in its own shape on the
                            // central 72 of 108 dp: scaled 1.5× it fills the tile as designed.
                            // Only the default goes through an adaptive mask.
                            val preview = option.previewRes
                            if (preview == null) {
                                AndroidView(
                                    factory = { ctx ->
                                        android.widget.ImageView(ctx).apply { setImageResource(option.iconRes) }
                                    },
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(22.dp)),
                                )
                            } else if (option.isThemeIcon) {
                                // A theme icon's preview is the whole square, shown through the
                                // same mask as the default.
                                Image(
                                    painter = painterResource(preview),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(22.dp)),
                                )
                            } else {
                                Image(
                                    painter = painterResource(preview),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .scale(1.5f),
                                )
                            }
                            Text(
                                text = stringResource(option.labelRes),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
            // The phone's own Google sign-in, ahead of the web one, once Sonara's OAuth client exists.
            val nativeSignInTitle = stringResource(R.string.native_sign_in)
            row(nativeSignInTitle, "google", "sign in", "account", "play services", "one tap") {
                val nativeSignIn by AppSettings.nativeGoogleSignIn.collectAsStateWithLifecycle()
                SettingsRow(
                    icon = SfIcons.AccountPlaceholder,
                    title = nativeSignInTitle,
                    subtitle = stringResource(R.string.native_sign_in_subtitle),
                    trailing = {
                        IosSwitch(checked = nativeSignIn, onCheckedChange = AppSettings::setNativeGoogleSignIn)
                    },
                    onClick = { AppSettings.setNativeGoogleSignIn(!nativeSignIn) },
                )
            }
            // A way back to a fresh start: the welcome screen alone, or everything on this phone.
            val resetTitle = stringResource(R.string.reset_app)
            row(resetTitle, "reset", "default", "restore", "welcome", "onboarding", "start over", "erase", "clear data") {
                SettingsRow(
                    icon = SfIcons.Cached,
                    title = resetTitle,
                    subtitle = stringResource(R.string.reset_app_subtitle),
                    onClick = { confirmResetApp = true },
                )
            }
        }

        if (shows(SettingsCategory.LANGUAGE)) SearchableSettingsGroup(search, header = stringResource(R.string.language)) {
            val appLanguageTitle = stringResource(R.string.app_language)
            row(appLanguageTitle, "locale", "translate") {
                val selectedLanguage = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
                    ?: Locale.getDefault().toLanguageTag()
                SettingsRow(
                    icon = SfIcons.Language,
                    title = appLanguageTitle,
                    subtitle = stringResource(languageDisplayNameRes(selectedLanguage)),
                    onClick = onAppLanguage,
                )
            }
        }

        // Read after every group above has had its turn at the query, which is
        // what makes this an accurate "nothing here" rather than a guess.
        if (searching && !search.anyMatch) {
            MessageState(stringResource(R.string.settings_search_empty, searchQuery))
        }

        // The version line is the page's colophon, not a setting: it belongs to
        // the whole list, so it goes when the list is narrowed to a few rows.
        if (section == null && searchQuery.isBlank()) {
            var easterEggTaps by remember { mutableStateOf(0) }
            val easterEggActive = easterEggTaps > 0
            val primaryColor = MaterialTheme.colorScheme.primary
            val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
            val linkStyles = TextLinkStyles(
                style = SpanStyle(
                    color = primaryColor,
                    textDecoration = TextDecoration.Underline,
                ),
            )
            val subtleLinkStyles = TextLinkStyles(
                style = SpanStyle(
                    color = mutedColor.copy(alpha = 0.78f),
                    textDecoration = TextDecoration.Underline,
                ),
            )
            val versionLinkStyles = TextLinkStyles(
                style = SpanStyle(
                    color = if (easterEggActive) primaryColor else mutedColor,
                    fontWeight = if (easterEggActive) FontWeight.SemiBold else FontWeight.Normal,
                ),
            )
            // The mark over the colophon, in its own red: the foot of the page signs it.
            Icon(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = null,
                tint = com.music.bitchord.ui.theme.LocalThemeTokens.current.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp)
                    .height(22.dp),
            )
            Text(
                text = buildAnnotatedString {
                    withLink(
                        LinkAnnotation.Clickable("version_easter_egg", versionLinkStyles) {
                            easterEggTaps++
                            Toast.makeText(
                                context,
                                "✦ Sonara $version — Meticulously crafted by Pranav x Inventor365 ✦",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    ) {
                        append("Sonara $version")
                    }
                    append("  ")
                    withLink(LinkAnnotation.Url("https://github.com/Inventor365/Sonara", linkStyles)) {
                        append("GitHub")
                    }
                    append("  ")
                    withLink(LinkAnnotation.Url("https://github.com/Inventor365", linkStyles)) {
                        append("Developer")
                    }
                    append("\n")
                    pushStyle(
                        SpanStyle(
                            color = if (easterEggActive) primaryColor else mutedColor,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                    append("Meticulously crafted by Pranav x Inventor365")
                    pop()
                    append("\n")
                    withLink(LinkAnnotation.Url("https://bitchord.kushagrasingh.in/", subtleLinkStyles)) {
                        append("Built on BitChord by Kushagra Singh")
                    }
                    append(" · ~YouTube Music & Listen Together Backend")
                },
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 8.dp),
            )
        }
    }

    // Reset Sonara: the welcome again (keeps everything), or erase everything and start fresh.
    if (confirmResetApp) {
        AlertDialog(
            onDismissRequest = { confirmResetApp = false },
            title = { Text(stringResource(R.string.reset_app_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.reset_app_message))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.reset_settings_note))
                    Spacer(Modifier.height(16.dp))
                    TextButton(
                        onClick = {
                            confirmResetApp = false
                            com.music.bitchord.AppReset.showWelcomeAgain()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.reset_app_welcome)) }
                    TextButton(
                        onClick = {
                            confirmResetApp = false
                            com.music.bitchord.AppReset.resetSettings()
                            Toast.makeText(context, context.getString(R.string.reset_settings_done), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.reset_settings_only)) }
                    TextButton(
                        onClick = {
                            confirmResetApp = false
                            (context as? android.app.Activity)?.let(com.music.bitchord.AppReset::eraseEverything)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.reset_app_erase), color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { confirmResetApp = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    // Everything in the Cached songs folder goes with it, so say so first.
    if (confirmClearSongCache) {
        AlertDialog(
            onDismissRequest = { confirmClearSongCache = false },
            title = { Text(stringResource(R.string.clear_song_cache_title)) },
            text = { Text(stringResource(R.string.clear_song_cache_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearSongCache = false
                    AudioCache.clear {
                        Toast.makeText(context, context.getString(R.string.song_cache_cleared), Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text(stringResource(R.string.clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearSongCache = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // Deleting also turns Automix off: left on, its next analysis pass would
    // simply download the model again.
    if (confirmDeleteAutomixModel) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAutomixModel = false },
            title = { Text(stringResource(R.string.automix_model_delete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.automix_model_delete_warning,
                        (AutomixModels.totalBytes / 1_000_000).toInt(),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAutomixModel = false
                    AppSettings.setSmartFadeEnabled(false)
                    AutomixModels.delete()
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAutomixModel = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // Asked before the picker opens rather than after a file is chosen: the
    // thing being confirmed is that this device's own history is about to be
    // thrown away, and that is true whichever file gets picked.
    if (showCustomDownloaderPackageDialog) {
        var packageInput by remember { mutableStateOf(externalDownloaderPackage) }
        AlertDialog(
            onDismissRequest = { showCustomDownloaderPackageDialog = false },
            title = { Text(stringResource(R.string.external_downloader_custom_package_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = packageInput,
                    onValueChange = { packageInput = it },
                    label = { Text(stringResource(R.string.external_downloader_package)) },
                    placeholder = { Text("e.g. org.schabi.newpipe") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    AppSettings.setExternalDownloaderPackage(packageInput)
                    showCustomDownloaderPackageDialog = false
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDownloaderPackageDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text(stringResource(R.string.import_backup_title)) },
            text = {
                Text(stringResource(R.string.import_backup_warning))
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = false
                    importPicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                }) {
                    Text(stringResource(R.string.choose_file))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmImport = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showPerformanceWarning) {
        AlertDialog(
            onDismissRequest = { showPerformanceWarning = false },
            title = { Text(stringResource(R.string.high_performance_before_enabling)) },
            text = { Text(stringResource(R.string.high_performance_battery_warning)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPerformanceWarning = false
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        val settingsIntent = intent.takeIf {
                            it.resolveActivity(context.packageManager) != null
                        } ?: Intent(Settings.ACTION_SETTINGS)
                        batterySettingsLauncher.launch(settingsIntent)
                    },
                ) {
                    Text(stringResource(R.string.open_battery_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPerformanceWarning = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showPerformanceConfirmation) {
        AlertDialog(
            onDismissRequest = { showPerformanceConfirmation = false },
            title = { Text(stringResource(R.string.enable_high_performance_title)) },
            text = { Text(stringResource(R.string.enable_high_performance_confirmation)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPerformanceConfirmation = false
                        AppSettings.setHighPerformanceMode(true)
                    },
                ) {
                    Text(stringResource(R.string.enable))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPerformanceConfirmation = false }) {
                    Text(stringResource(R.string.not_yet))
                }
            },
        )
    }

    if (showListenBrainzTokenDialog) {
        var tokenInput by remember { mutableStateOf(listenBrainzToken) }
        AlertDialog(
            onDismissRequest = { showListenBrainzTokenDialog = false },
            title = { Text(stringResource(R.string.listenbrainz_token)) },
            text = {
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text(stringResource(R.string.api_token)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    AppSettings.setListenBrainzToken(tokenInput.trim())
                    showListenBrainzTokenDialog = false
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showListenBrainzTokenDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showLastfmLoginDialog) {
        var lastfmToken by remember { mutableStateOf<String?>(null) }
        var lastfmError by remember { mutableStateOf<String?>(null) }
        var lastfmLoading by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!lastfmLoading) showLastfmLoginDialog = false },
            title = { Text(stringResource(R.string.lastfm_login)) },
            text = {
                Column {
                    if (lastfmError != null) {
                        Text(
                            text = lastfmError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Text(
                        text = if (lastfmToken == null) {
                            stringResource(R.string.lastfm_oauth_description)
                        } else {
                            stringResource(R.string.lastfm_oauth_waiting)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                if (lastfmToken == null) {
                    TextButton(
                        onClick = {
                            lastfmLoading = true
                            lastfmError = null
                            scrobbleScope.launch {
                                try {
                                    LastFM.initialize(
                                        apiKey = AppSettings.lastfmApiKey.value,
                                        secret = AppSettings.lastfmSecret.value,
                                    )
                                    val token = LastFM.getToken().getOrThrow().token
                                    lastfmToken = token
                                    val authUrl = LastFM.getAuthUrl(token)
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)))
                                } catch (e: Exception) {
                                    lastfmError = e.message ?: context.getString(R.string.login_failed)
                                } finally {
                                    lastfmLoading = false
                                }
                            }
                        },
                        enabled = !lastfmLoading,
                    ) {
                        Text(stringResource(if (lastfmLoading) R.string.signing_in else R.string.lastfm_authorize_in_browser))
                    }
                } else {
                    TextButton(
                        onClick = {
                            lastfmLoading = true
                            lastfmError = null
                            scrobbleScope.launch {
                                try {
                                    LastFM.initialize(
                                        apiKey = AppSettings.lastfmApiKey.value,
                                        secret = AppSettings.lastfmSecret.value,
                                    )
                                    LastFM.getSession(lastfmToken!!)
                                        .onSuccess { auth ->
                                            AppSettings.setLastfmSessionKey(auth.session.key)
                                            AppSettings.setLastfmUsername(auth.session.name)
                                            AppSettings.setLastfmEnabled(true)
                                            showLastfmLoginDialog = false
                                        }
                                        .onFailure { e ->
                                            lastfmError = if (e is LastFM.LastFmException && (e.code == 14 || e.code == 4)) {
                                                context.getString(R.string.lastfm_oauth_error_pending)
                                            } else {
                                                e.message ?: context.getString(R.string.login_failed)
                                            }
                                        }
                                } catch (e: Exception) {
                                    lastfmError = e.message ?: context.getString(R.string.login_failed)
                                } finally {
                                    lastfmLoading = false
                                }
                            }
                        },
                        enabled = !lastfmLoading,
                    ) {
                        Text(stringResource(if (lastfmLoading) R.string.signing_in else R.string.lastfm_complete_connection))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showLastfmLoginDialog = false }, enabled = !lastfmLoading) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

}

/** "3 months of listening" — the unit a backup is actually measured in. */
internal fun Context.countOfMonths(months: Int): String = if (months == 0) {
    getString(R.string.no_listening_history)
} else {
    resources.getQuantityString(R.plurals.listening_month_count, months, months)
}

@Composable
private fun AudioQuality.localizedLabel(): String = stringResource(
    when (this) {
        AudioQuality.LOW -> R.string.low
        AudioQuality.MEDIUM -> R.string.medium
        AudioQuality.HIGH -> R.string.high
        AudioQuality.LOSSLESS -> R.string.lossless
    },
)

@Composable
private fun DownloadQuality.localizedLabel(): String = stringResource(
    when (this) {
        DownloadQuality.STANDARD -> R.string.standard
        DownloadQuality.HIGH -> R.string.high
        DownloadQuality.LOSSLESS -> R.string.lossless
    },
)

@Composable
private fun ThemeMode.localizedLabel(): String = stringResource(
    when (this) {
        ThemeMode.SYSTEM -> R.string.system
        ThemeMode.LIGHT -> R.string.light
        ThemeMode.DARK -> R.string.dark
    },
)

@Composable
private fun PlayerTheme.localizedLabel(): String = stringResource(
    when (this) {
        PlayerTheme.DEFAULT -> R.string.player_theme_default
        PlayerTheme.LEGACY -> R.string.player_theme_legacy
        PlayerTheme.SIMPLE -> R.string.player_theme_simple
    },
)

@Composable
private fun PlayerTheme.description(): String = stringResource(
    when (this) {
        PlayerTheme.DEFAULT -> R.string.player_theme_default_subtitle
        PlayerTheme.LEGACY -> R.string.player_theme_legacy_subtitle
        PlayerTheme.SIMPLE -> R.string.player_theme_simple_subtitle
    },
)

@Composable
private fun AppFont.localizedLabel(): String = stringResource(
    when (this) {
        AppFont.DEFAULT -> R.string.font_default
        AppFont.LEGACY -> R.string.font_legacy
    },
)

/** The typeface each [AppFont] sets, named under its label. */
@Composable
private fun AppFont.description(): String = stringResource(
    when (this) {
        AppFont.DEFAULT -> R.string.font_default_subtitle
        AppFont.LEGACY -> R.string.font_legacy_subtitle
    },
)

@Composable
private fun AutomixPerformanceMode.localizedLabel(): String = stringResource(
    when (this) {
        AutomixPerformanceMode.EFFICIENT -> R.string.automix_mode_efficient
        AutomixPerformanceMode.BALANCED -> R.string.automix_mode_balanced
        AutomixPerformanceMode.PERFORMANCE -> R.string.automix_mode_performance
    },
)

/**
 * Hands the device's own effect panel this app's audio session.
 *
 * Shared with [EqualizerScreen], which offers the same escape hatch a second
 * time next to the equaliser it might be an alternative to.
 */
internal fun openEqualizer(context: Context, sessionId: Int) {
    val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, context.getString(R.string.no_equalizer), Toast.LENGTH_SHORT).show()
    }
}

/** Above this, the cache limit slider's subtitle warns rather than reassures. */
private const val CACHE_WARNING_MB = 2048

/** Each discrete step on the cache-limit slider: exactly 512 MB. */
private const val CACHE_STEP_MB = 512

/**
 * Where the cache limit slider's "Unlimited" stop sits: one 512MB step past
 * [AppSettings.MAX_CACHE_LIMIT_BYTES], so the fixed sizes keep their positions.
 */
private const val CACHE_UNLIMITED_STOP_MB = 10 * 1024 + 512

/** "512 MB", "2 GB", "2.5 GB" — whichever reads more naturally at that size. */
private fun formatCacheSize(mb: Int): String {
    if (mb < 1024) return "$mb MB"
    val gb = mb / 1024f
    return if (gb == gb.toInt().toFloat()) "${gb.toInt()} GB" else "%.1f GB".format(Locale.ROOT, gb)
}

/** Who you're signed in as, straight from YouTube Music's account menu. */
@Composable
internal fun AccountCard(
    signedIn: Boolean,
    account: Account?,
    onSignIn: () -> Unit,
    onClick: (() -> Unit)? = null,
    /** Sits inside a [SettingsGroup] that already supplies the card, so draws none of its own. */
    grouped: Boolean = false,
    /** A small line under the address naming what the card opens — "Account & integrations". */
    caption: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (grouped) {
                    Modifier
                } else {
                    Modifier
                        .padding(horizontal = GROUP_INSET)
                        .clip(GroupShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .themeEdge(GroupShape)
                },
            )
            .then(
                when {
                    signedIn && onClick != null -> Modifier.clickable(onClick = onClick)
                    !signedIn -> Modifier.clickable(onClick = onSignIn)
                    else -> Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (account?.thumbnailUrl != null) {
            AsyncImage(
                model = account.thumbnailUrl.artworkAt(256),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(CircleShape).thumbnailBorder(CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SfIcons.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = account?.name
                    ?: stringResource(if (signedIn) R.string.signed_in else R.string.not_signed_in),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = account?.email?.takeIf { it.isNotBlank() }
                    ?: stringResource(
                        if (signedIn) R.string.youtube_music_account else R.string.tap_to_sign_in_google,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (!signedIn || caption != null) {
            Spacer(Modifier.width(8.dp))
            Chevron()
        }
    }
}

/**
 * A setting the bit-perfect output bypasses, faded and closed to touch while
 * that output is ready. With the mode on but its DAC unplugged the setting
 * works, and looks it.
 *
 * Only the touches that would change something are taken, so the page still
 * scrolls when a swipe starts on one of these rows: the press and the
 * release (no ripple, no click, no switch flip) and a sideways drag (no
 * slider). A vertical drag is left alone, and the list's scrolling still
 * starts from a press that was taken, so it scrolls as from any other row.
 */
@Composable
private fun BypassedByBitPerfect(bypassed: Boolean, content: @Composable () -> Unit) {
    val alpha by animateFloatAsState(if (bypassed) 0.38f else 1f, label = "bypassed")
    // A Column, not a Box: a row can be several stacked pieces (a title row
    // and its control), and a Box would draw them over one another.
    Column(
        Modifier
            .alpha(alpha)
            .then(
                if (bypassed) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).consume()
                            var sideways: Boolean? = null
                            var travel = Offset.Zero
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { change ->
                                    when {
                                        change.changedToUpIgnoreConsumed() -> change.consume()
                                        change.positionChanged() -> {
                                            travel += change.positionChange()
                                            if (sideways == null && travel.getDistance() > viewConfiguration.touchSlop / 2) {
                                                sideways = abs(travel.x) > abs(travel.y)
                                            }
                                            if (sideways == true) change.consume()
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        content()
    }
}

@Composable
private fun BitPerfectMode.localizedLabel(): String = stringResource(
    when (this) {
        BitPerfectMode.OFF -> R.string.off
        BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android
        BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive
        BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct
    },
)

/** Whether this phone can use [this] at all, independent of what is plugged in. */
private val BitPerfectMode.isSupported: Boolean
    get() = when (this) {
        BitPerfectMode.OFF -> true
        BitPerfectMode.USB_ANDROID -> Build.VERSION.SDK_INT >= 34
        BitPerfectMode.DAP_EXCLUSIVE -> Build.VERSION.SDK_INT >= 27
        BitPerfectMode.USB_DIRECT -> true
    }

@Composable
private fun BitPerfectMode.description(): String = stringResource(
    when {
        this == BitPerfectMode.USB_ANDROID && !isSupported -> R.string.bit_perfect_requires_android_14
        this == BitPerfectMode.DAP_EXCLUSIVE && !isSupported -> R.string.bit_perfect_requires_android_8_1
        this == BitPerfectMode.OFF -> R.string.bit_perfect_mode_off_subtitle
        this == BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android_subtitle
        this == BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct_subtitle
        else -> R.string.bit_perfect_mode_dap_exclusive_subtitle
    },
)

/**
 * What the exclusive output is doing now, rather than what was asked of it:
 * a mode can be on while the playing track still goes through the mixer.
 */
@Composable
private fun bitPerfectSubtitle(mode: BitPerfectMode, status: BitPerfectOutput.Status): String = when {
    mode == BitPerfectMode.OFF || !mode.isSupported -> mode.description()
    status.active && status.dacLimited -> stringResource(
        R.string.bit_perfect_status_dac_limited,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.active && !status.exact -> stringResource(
        R.string.bit_perfect_status_inexact,
        status.deviceName.orEmpty(),
    )
    status.active -> stringResource(
        R.string.bit_perfect_status_active,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.fallbackReason != null -> stringResource(R.string.bit_perfect_status_unavailable, status.fallbackReason)
    else -> stringResource(R.string.bit_perfect_status_waiting)
}

// ---- Building blocks --------------------------------------------------------

/** Settings' group cards and icon tiles: rounded, softer under Vice, cut under Doom. */
internal val GroupShape: androidx.compose.ui.graphics.Shape
    @Composable get() = com.music.bitchord.ui.theme.themedShape(22.dp)
internal val GROUP_INSET = 16.dp
internal val ROW_INSET = 16.dp
internal val ICON_SIZE = 22.dp
internal val ICON_GAP = 14.dp

/** A coloured icon tile: a little larger than a bare glyph, centred on the glyph's spot. */
internal val TILE_SIZE = 30.dp
internal val TILE_GLYPH = 18.dp
internal val TileShape: androidx.compose.ui.graphics.Shape
    @Composable get() = com.music.bitchord.ui.theme.themedShape(8.dp)

/** The icon tiles' palette: saturated enough to read on both themes, white glyph on each. */
internal object TileColors {
    val Red = Color(0xFFFF3B5C)
    val Orange = Color(0xFFFF8A1F)
    val Yellow = Color(0xFFF5B400)
    val Green = Color(0xFF2EBD59)
    val Teal = Color(0xFF1FB5C4)
    val Blue = Color(0xFF2F7CF6)
    val Indigo = Color(0xFF5B5BE0)
    val Purple = Color(0xFFA155E8)
    val Pink = Color(0xFFF2468A)
    val Gray = Color(0xFF8A8A93)
}

/** Where a row's text starts — dividers are inset to match, as on iOS. */
internal val TEXT_INSET = ROW_INSET + ICON_SIZE + ICON_GAP

/**
 * What is typed into the field under the Settings title, and whether anything
 * on the screen has answered to it.
 *
 * A blank query matches everything, so the screen with the field untouched is
 * the screen as it was before there was a field. Rows ask [matches] as they
 * are composed; the empty state at the foot of the list reads [anyMatch] after
 * every group has had its turn, which is why this is made fresh on each pass
 * rather than remembered.
 */
private class SettingsSearch(
    query: String,
    /** Drawing one category's page rather than the main one: its top bar names it. */
    val inPage: Boolean = false,
) {
    // Trimmed, because a trailing space is a typo rather than a search for
    // something ending in one — and on a phone keyboard it is one keystroke
    // away from every word typed.
    private val needle = query.trim()

    var anyMatch = false
        private set

    fun matches(vararg keywords: String?): Boolean {
        val hit = needle.isEmpty() ||
            keywords.any { it?.contains(needle, ignoreCase = true) == true }
        if (hit) anyMatch = true
        return hit
    }
}

/** Collects the rows of one group that survived the search. */
private class SettingsGroupScope(
    private val search: SettingsSearch,
    private val header: String?,
) {
    class Entry(val divided: Boolean, val content: @Composable () -> Unit)

    val entries = mutableListOf<Entry>()

    /**
     * One searchable setting. [keywords] is everything somebody might type
     * looking for it: its title at least, plus whatever its subtitle or the
     * controls under it say that the title doesn't — "Spotify", say, for the
     * canvas link that lives under Animated cover art.
     *
     * [divided] is false for the rows drawn as part of the row above them
     * rather than as settings in their own right, so they keep hugging their
     * parent when both survive the filter.
     */
    fun row(
        vararg keywords: String?,
        divided: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        // The header counts for every row beneath it: searching "playback"
        // should turn up the playback group entire, not nothing at all.
        if (search.matches(header, *keywords)) entries += Entry(divided, content)
    }
}

/**
 * A [SettingsGroup] whose rows are filtered by the search field, and which
 * takes itself off the screen when none of them are left. Dividers fall
 * between the rows that survived rather than around the gaps left by the ones
 * that didn't, so a filtered card is indistinguishable from a hand-written one.
 *
 * Inline so [content] is not a restartable lambda of its own. It only collects
 * rows into [SettingsGroupScope.entries], and drawing them happens here: as its
 * own recompose scope, a setting it reads — Automix hiding the crossfade
 * slider, say — re-ran it alone, filling a list nothing redrew, and the row
 * only came or went whenever something else recomposed the screen.
 */
@Composable
private inline fun SearchableSettingsGroup(
    search: SettingsSearch,
    header: String? = null,
    footer: String? = null,
    topSpacing: Dp = 26.dp,
    /** A second or later group on a category's page: it keeps its header and its gap there. */
    keepHeaderInPage: Boolean = false,
    content: @Composable SettingsGroupScope.() -> Unit,
) {
    val scope = SettingsGroupScope(search, header)
    scope.content()
    if (scope.entries.isEmpty()) return
    // A category's page is titled by its large heading; the header over its
    // first card would only say the same word again. The card takes the
    // header's place, straight under the heading, as on Account's page.
    val inPageHeader = header != null && search.inPage && !keepHeaderInPage
    SettingsGroup(
        header = header.takeUnless { inPageHeader },
        footer = footer,
        topSpacing = if (inPageHeader) 0.dp else topSpacing,
    ) {
        scope.entries.forEachIndexed { index, entry ->
            when {
                index > 0 && entry.divided -> RowDivider()
                // An undivided row is drawn tight to the top because something
                // it belongs to is usually above it. Filtered down to itself it
                // has nothing to sit under, so it is given that room back.
                index == 0 && !entry.divided -> Spacer(Modifier.height(10.dp))
            }
            CompositionLocalProvider(LocalSubRowStandalone provides entry.divided) {
                entry.content()
            }
        }
    }
}

/**
 * The large heading a Settings page leads with, under the bar's own small one —
 * the main page's "Settings", and every page opened from it.
 */
@Composable
internal fun SettingsPageTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge.copy(shadow = com.music.bitchord.ui.theme.heroTextShadow()),
        color = com.music.bitchord.ui.theme.heroTitleColor(MaterialTheme.colorScheme.onBackground),
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
    )
}

/**
 * One inset card of rows, with an uppercase header above and an optional
 * plain-language [footer] below. Rows are separated by [RowDivider].
 */
@Composable
internal fun SettingsGroup(
    header: String? = null,
    footer: String? = null,
    /** Room above the card, where there is no [header] to provide it. */
    topSpacing: Dp = 26.dp,
    content: @Composable () -> Unit,
) {
    // Each card settles in the first time it shows, as Home's shelves do.
    val revealKey = androidx.compose.runtime.currentCompositeKeyHash
    Column(Modifier.reveal(settingsReveal, revealKey)) {
    if (header != null) {
        // A group's heading as Apple Music sets it: the app's face, sentence case, a step smaller.
        Text(
            text = header,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.W600, letterSpacing = 0.1.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 6.dp,
                end = GROUP_INSET,
                top = 26.dp,
                bottom = 8.dp,
            ),
        )
    } else {
        Spacer(Modifier.height(topSpacing))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .themeEdge(GroupShape),
    ) {
        content()
    }
    if (footer != null) {
        Text(
            text = footer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET + 4.dp,
                top = 8.dp,
            ),
        )
    }
    }
}

/** What Settings has already revealed, for the app's run. */
private val settingsReveal = com.music.bitchord.ui.components.RevealMemory.of("settings")

@Composable
internal fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = TEXT_INSET),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline,
    )
}

/**
 * A row's description with what tapping the row does set under it in
 * [actionColor] — for rows whose action is too long to sit on the right.
 */
@Composable
private fun SubtitleWithAction(
    subtitle: String,
    action: String,
    actionColor: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 5,
    )
    Text(
        text = action,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = actionColor,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/**
 * The standard row: glyph, title, optional subtitle, and on the right either
 * [trailing] (a switch, say) or the current [value] followed by a chevron.
 *
 * [iconPainter] is for the handful of rows whose glyph is a drawable rather
 * than a Material icon — the Dolby double-D, which is a mark and not something
 * to approximate with the nearest speaker outline. Exactly one of it and [icon]
 * is expected; the painter wins where both are given.
 *
 * [iconContent] takes the glyph's place outright — the account row's avatar —
 * and wins over both.
 */
@Composable
internal fun SettingsRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    value: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
    iconPainter: Painter? = null,
    iconContent: (@Composable () -> Unit)? = null,
    /**
     * Draws the glyph white on a rounded square of this colour, as a phone's own
     * settings list does: the eye finds a row by its colour before reading it.
     */
    tile: Color? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 52.dp)
            .padding(horizontal = ROW_INSET, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconContent != null) {
            iconContent()
        } else if (tile != null && (icon != null || iconPainter != null)) {
            // Wider than a bare glyph, so it takes the difference out of the gap after
            // it and the title still starts at [TEXT_INSET], under the dividers' edge.
            Box(
                modifier = Modifier
                    .offset(x = -(TILE_SIZE - ICON_SIZE) / 2)
                    .size(TILE_SIZE)
                    .clip(TileShape)
                    .background(tile),
                contentAlignment = Alignment.Center,
            ) {
                if (iconPainter != null) {
                    Icon(iconPainter, contentDescription = null, tint = Color.White, modifier = Modifier.size(TILE_GLYPH))
                } else if (icon != null) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(TILE_GLYPH))
                }
            }
        } else if (iconPainter != null) {
            Icon(
                painter = iconPainter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
        }
        val tiled = iconContent == null && tile != null && (icon != null || iconPainter != null)
        Spacer(Modifier.width(if (tiled) ICON_GAP - (TILE_SIZE - ICON_SIZE) else ICON_GAP))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitleContent != null) {
                subtitleContent()
            } else if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        if (trailing != null) {
            trailing()
        } else if (value != null || onClick != null) {
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
            }
            Chevron()
        }
    }
}

/**
 * Whether the [SettingsSubRow] being drawn is a row of its own, under a
 * divider or at the top of its card, rather than hanging off the row above.
 * Set per row by [SearchableSettingsGroup], which knows which rows are divided.
 */
private val LocalSubRowStandalone = staticCompositionLocalOf { false }

/**
 * A toggle that reads as part of the option above it rather than a setting
 * of its own: no icon, no divider, and pulled up close against its parent
 * instead of getting the same breathing room a full [SettingsRow] gets.
 *
 * Also drawn as a plain toggle row of its own, under a divider. There it gets
 * the same gap above its title as below it, or the title sits on the line.
 */
@Composable
internal fun SettingsSubRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    badge: String? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    indent: Dp = 0.dp,
    titleMaxLines: Int = 1,
    subtitleEndPadding: Dp = 0.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.45f)
            .padding(
                start = ROW_INSET + indent,
                end = ROW_INSET,
                top = if (LocalSubRowStandalone.current) 10.dp else 0.dp,
                bottom = 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(end = subtitleEndPadding),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                )
            }
        }
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

/** Marks the connection whose ceiling is actually in force right now. */
@Composable
internal fun Badge(text: String) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
internal fun Chevron() {
    Icon(
        SfIcons.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.size(20.dp),
    )
}

/** A continuous setting: label and current value on one line, track beneath. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SliderRow(
    icon: ImageVector,
    title: String,
    value: String,
    sliderValue: Float,
    onSliderValue: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    subtitle: String? = null,
) {
    val colors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
        inactiveTrackColor = MaterialTheme.colorScheme.outline,
    )
    Column(Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 12.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
            Spacer(Modifier.width(ICON_GAP))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = onSliderValue,
            valueRange = valueRange,
            steps = steps,
            colors = colors,
            // Use SliderDefaults.Track so the look is identical by construction (16 dp track,
            // 8 dp corner radius). The default thumbTrackGapSize (6 dp) + half-thumb-width
            // creates an endGap of 8 dp; at 512 MB the raw active segment (~14 dp) minus this
            // gap is ~6 dp which is below the 8 dp corner-radius threshold, so M3 skips drawing.
            // We reduce thumbTrackGapSize to 0 dp so the gap is only half-thumb-width (2 dp),
            // making the 512 MB segment ~12 dp > 8 dp and visible. The look at 1 GB+ is
            // virtually unchanged (gap shrinks from 6→0 dp, a barely perceptible difference).
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    colors = colors,
                    drawStopIndicator = null,
                    drawTick = { _, _ -> },
                    thumbTrackGapSize = 0.dp,
                )
            },
            modifier = Modifier.padding(start = ICON_SIZE + ICON_GAP),
        )
    }
}

/** Sign out: centered, accent-coloured, no glyph — the shape of a real one. */
@Composable
internal fun DestructiveRow(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * Sliding pill selector, for the handful of settings with two or three states —
 * and the Search tab's source switcher. See [PillSegmentedControl].
 */
@Composable
internal fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabled: Set<Int> = emptySet(),
) {
    PillSegmentedControl(options, selectedIndex, onSelect, modifier, enabled, disabled)
}

// ---- Pages ------------------------------------------------------------------

/**
 * The groups of Settings that are pages of their own, in the order the main
 * page lists them. Account, Listen Together and Audio quality aren't here:
 * they stay on the main page, where they always were.
 */
enum class SettingsCategory(@param:StringRes val title: Int) {
    DOWNLOADS(R.string.downloads),
    PLAYBACK(R.string.playback),
    AUDIO_DECODERS(R.string.audio_decoders),
    CONTENT_PREFERENCES(R.string.content_preferences),
    APPEARANCE(R.string.appearance),
    PERFORMANCE(R.string.performance),
    LOCAL_MUSIC(R.string.local_music),
    STORAGE(R.string.storage),
    NETWORK(R.string.network),
    YOUR_DATA(R.string.your_data),
    MISCELLANEOUS(R.string.miscellaneous),
    LANGUAGE(R.string.language),
    ;

    val icon: ImageVector
        get() = when (this) {
            DOWNLOADS -> SfIcons.Download
            PLAYBACK -> SfIcons.PlayCircle
            AUDIO_DECODERS -> SfIcons.MusicNote
            CONTENT_PREFERENCES -> SfIcons.Video
            APPEARANCE -> SfIcons.Appearance
            PERFORMANCE -> SfIcons.Performance
            LOCAL_MUSIC -> SfIcons.LibraryMusic
            STORAGE -> SfIcons.Storage
            NETWORK -> SfIcons.Dns
            YOUR_DATA -> SfIcons.YourData
            MISCELLANEOUS -> SfIcons.Miscellaneous
            LANGUAGE -> SfIcons.Language
        }

    /** The colour of the category's tile on the main page. */
    val tile: Color
        get() = when (this) {
            DOWNLOADS -> TileColors.Blue
            PLAYBACK -> TileColors.Red
            AUDIO_DECODERS -> TileColors.Red
            CONTENT_PREFERENCES -> TileColors.Orange
            APPEARANCE -> TileColors.Indigo
            PERFORMANCE -> TileColors.Yellow
            LOCAL_MUSIC -> TileColors.Pink
            STORAGE -> TileColors.Gray
            NETWORK -> TileColors.Green
            YOUR_DATA -> TileColors.Teal
            MISCELLANEOUS -> TileColors.Gray
            LANGUAGE -> TileColors.Blue
        }
}

/** The style's name, as Settings and the player's menu show it. */
internal val com.music.bitchord.data.settings.PlayerStyle.nameRes: Int
    get() = when (this) {
        com.music.bitchord.data.settings.PlayerStyle.CLASSIC -> R.string.player_style_classic
        com.music.bitchord.data.settings.PlayerStyle.FLOW -> R.string.player_style_flow
        com.music.bitchord.data.settings.PlayerStyle.TURNTABLE -> R.string.player_style_turntable
        com.music.bitchord.data.settings.PlayerStyle.POSTER -> R.string.player_style_poster
        com.music.bitchord.data.settings.PlayerStyle.TIMELINE -> R.string.player_style_timeline
        com.music.bitchord.data.settings.PlayerStyle.LYRICS -> R.string.player_style_lyrics
        com.music.bitchord.data.settings.PlayerStyle.BEDSIDE -> R.string.player_style_bedside
        com.music.bitchord.data.settings.PlayerStyle.WHEEL -> R.string.player_style_wheel
    }

private val com.music.bitchord.data.settings.PlayerStyle.subtitleRes: Int
    get() = when (this) {
        com.music.bitchord.data.settings.PlayerStyle.CLASSIC -> R.string.player_style_classic_subtitle
        com.music.bitchord.data.settings.PlayerStyle.FLOW -> R.string.player_style_flow_subtitle
        com.music.bitchord.data.settings.PlayerStyle.TURNTABLE -> R.string.player_style_turntable_subtitle
        com.music.bitchord.data.settings.PlayerStyle.POSTER -> R.string.player_style_poster_subtitle
        com.music.bitchord.data.settings.PlayerStyle.TIMELINE -> R.string.player_style_timeline_subtitle
        com.music.bitchord.data.settings.PlayerStyle.LYRICS -> R.string.player_style_lyrics_subtitle
        com.music.bitchord.data.settings.PlayerStyle.BEDSIDE -> R.string.player_style_bedside_subtitle
        com.music.bitchord.data.settings.PlayerStyle.WHEEL -> R.string.player_style_wheel_subtitle
    }

/**
 * The player styles as Mochy's selector shows them: a row of small cards, each a sketch of
 * its layout with its name under it, the chosen one ringed. Swipe along, tap one to use it.
 */
@Composable
private fun PlayerStylePicker(
    selected: com.music.bitchord.data.settings.PlayerStyle,
    onSelect: (com.music.bitchord.data.settings.PlayerStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState(
        initialFirstVisibleItemIndex = (selected.ordinal - 1).coerceAtLeast(0),
    )
    androidx.compose.foundation.lazy.LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = ROW_INSET),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(com.music.bitchord.data.settings.PlayerStyle.entries.size) { i ->
            val style = com.music.bitchord.data.settings.PlayerStyle.entries[i]
            val chosen = style == selected
            val ink = MaterialTheme.colorScheme.onBackground
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(84.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelect(style) }
                    .padding(vertical = 4.dp),
            ) {
                Box(
                    Modifier
                        .size(width = 76.dp, height = 132.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1A1A1A))
                        .border(
                            width = if (chosen) 2.dp else 1.dp,
                            color = if (chosen) ink else ink.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                        ),
                ) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().padding(8.dp)) { drawStyleSketch(style) }
                }
                Text(
                    text = stringResource(style.nameRes),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                    color = if (chosen) ink else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** A few strokes of each style's layout, in Mochy's greys. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStyleSketch(style: com.music.bitchord.data.settings.PlayerStyle) {
    val w = size.width
    val h = size.height
    val cover = Color(0xFF8A8A8A)
    val line = Color(0xFFB0B0B0)
    val faint = Color(0xFF333333)
    val r = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
    fun bar(x: Float, y: Float, width: Float, height: Float = 3.dp.toPx(), color: Color = line) =
        drawRoundRect(color, Offset(x, y), androidx.compose.ui.geometry.Size(width, height), r)
    fun dots(y: Float, n: Int = 3) {
        for (k in 0 until n) drawCircle(if (k == n / 2) Color.White else line, if (k == n / 2) 5.dp.toPx() else 3.5.dp.toPx(), Offset(w * (k + 1) / (n + 1), y))
    }
    when (style) {
        com.music.bitchord.data.settings.PlayerStyle.CLASSIC -> {
            drawRoundRect(cover, Offset(0f, h * 0.06f), androidx.compose.ui.geometry.Size(w, w), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
            bar(0f, h * 0.62f, w * 0.7f); bar(0f, h * 0.69f, w * 0.45f, color = faint)
            bar(0f, h * 0.78f, w, 2.dp.toPx(), faint)
            dots(h * 0.9f)
        }
        com.music.bitchord.data.settings.PlayerStyle.FLOW -> {
            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(cover, Color(0xFF2C2C2C))), Offset(-8.dp.toPx(), -8.dp.toPx()), androidx.compose.ui.geometry.Size(w + 16.dp.toPx(), h + 16.dp.toPx()))
            bar(0f, h * 0.6f, w * 0.6f, 5.dp.toPx(), Color.White); bar(0f, h * 0.68f, w * 0.5f, 5.dp.toPx(), line)
            for (k in 0 until 3) drawCircle(if (k == 1) Color.White else line, if (k == 1) 5.dp.toPx() else 3.5.dp.toPx(), Offset(w * 0.9f, h * (0.66f + k * 0.1f)))
        }
        com.music.bitchord.data.settings.PlayerStyle.TURNTABLE -> {
            val c = Offset(w * 0.45f, h * 0.34f)
            drawCircle(Color(0xFF0C0C0C), w * 0.44f, c)
            drawCircle(faint, w * 0.44f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            drawCircle(cover, w * 0.17f, c)
            drawLine(Color(0xFFE0E0E0), Offset(w * 0.95f, h * 0.1f), Offset(w * 0.62f, h * 0.44f), 2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
            bar(0f, h * 0.7f, w * 0.65f); bar(0f, h * 0.76f, w * 0.4f, color = faint)
            dots(h * 0.9f, 4)
        }
        com.music.bitchord.data.settings.PlayerStyle.POSTER -> {
            drawCircle(cover, w * 1.1f, Offset(w * 0.1f, -h * 0.1f))
            bar(0f, h * 0.66f, w * 0.68f, 6.dp.toPx(), Color.White); bar(0f, h * 0.74f, w * 0.5f, 6.dp.toPx(), Color.White)
            bar(0f, h * 0.86f, w * 0.4f, color = faint)
            for (k in 0 until 3) drawCircle(line, 3.5.dp.toPx(), Offset(w * 0.92f, h * (0.7f + k * 0.1f)))
        }
        com.music.bitchord.data.settings.PlayerStyle.TIMELINE, com.music.bitchord.data.settings.PlayerStyle.LYRICS -> {
            val split = h * 0.52f
            drawRect(Color(0xFF2C2C2C), Offset(-8.dp.toPx(), -8.dp.toPx()), androidx.compose.ui.geometry.Size(w + 16.dp.toPx(), split + 8.dp.toPx()))
            drawLine(Color.White, Offset(-8.dp.toPx(), split), Offset(w + 8.dp.toPx(), split), 1.5.dp.toPx())
            if (style == com.music.bitchord.data.settings.PlayerStyle.LYRICS) {
                bar(0f, h * 0.06f, w * 0.8f, 6.dp.toPx(), Color.White); bar(0f, h * 0.14f, w * 0.55f, 6.dp.toPx(), line)
            } else {
                drawRoundRect(cover, Offset(0f, h * 0.05f), androidx.compose.ui.geometry.Size(w * 0.24f, w * 0.24f), r)
                bar(w * 0.32f, h * 0.07f, w * 0.5f); bar(w * 0.32f, h * 0.12f, w * 0.34f, color = faint)
            }
            bar(0f, split - 12.dp.toPx(), w * 0.55f, 9.dp.toPx(), Color.White)
            bar(0f, split + 4.dp.toPx(), w * 0.55f, 9.dp.toPx(), line)
            dots(h * 0.92f)
        }
        com.music.bitchord.data.settings.PlayerStyle.BEDSIDE -> {
            drawRect(Color.Black, Offset(-8.dp.toPx(), -8.dp.toPx()), androidx.compose.ui.geometry.Size(w + 16.dp.toPx(), h + 16.dp.toPx()))
            bar(w * 0.1f, h * 0.36f, w * 0.8f, 14.dp.toPx(), Color(0xFF9A9A9A))
            bar(w * 0.25f, h * 0.5f, w * 0.5f, 3.dp.toPx(), Color(0xFF6A6A6A))
            drawRoundRect(Color(0xFF6A6A6A), Offset(0f, h * 0.86f), androidx.compose.ui.geometry.Size(w * 0.2f, w * 0.2f), r)
            bar(w * 0.28f, h * 0.88f, w * 0.4f, color = Color(0xFF6A6A6A))
        }
        com.music.bitchord.data.settings.PlayerStyle.WHEEL -> {
            drawRoundRect(Color(0xFF2C2C2C), Offset(0f, h * 0.04f), androidx.compose.ui.geometry.Size(w, h * 0.4f), androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()))
            drawRoundRect(cover, Offset(w * 0.08f, h * 0.08f), androidx.compose.ui.geometry.Size(w * 0.36f, w * 0.36f), r)
            bar(w * 0.52f, h * 0.1f, w * 0.38f); bar(w * 0.52f, h * 0.16f, w * 0.28f, color = Color(0xFF6A6A6A))
            bar(w * 0.08f, h * 0.36f, w * 0.84f, 2.dp.toPx(), Color(0xFFE0E0E0))
            drawCircle(Color(0xFF2C2C2C), w * 0.42f, Offset(w / 2, h * 0.72f))
            drawCircle(Color(0xFF1A1A1A), w * 0.15f, Offset(w / 2, h * 0.72f))
        }
    }
}

/** The settings whose options are a page of their own — see [SettingsChoicePage]. */
enum class SettingsChoiceKind(@param:StringRes val title: Int) {
    AUDIO_QUALITY_WIFI(R.string.on_wifi),
    AUDIO_QUALITY_CELLULAR(R.string.on_mobile_data),
    DOWNLOAD_QUALITY(R.string.download_quality),
    DOWNLOAD_MODE(R.string.download_mode),
    EXTERNAL_DOWNLOADER_APP(R.string.external_downloader_app),
    AUTOMIX_PERFORMANCE(R.string.automix_performance),
    BIT_PERFECT(R.string.bit_perfect_output),
    FONT(R.string.font),
    AUDIO_FOCUS(R.string.audio_focus),
}

/**
 * The main page's categories as Mochy lists them: each its own rounded row, the glyph in a
 * round tinted disc, the name, a chevron. A beat apart as they first appear.
 */
@Composable
private fun SettingsCategoryGrid(onOpen: (SettingsCategory) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .padding(top = 22.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SettingsCategory.entries.forEach { category ->
            SettingsCategoryTile(
                category = category,
                onClick = { onOpen(category) },
                modifier = Modifier.reveal(settingsReveal, "tile:" + category.name),
            )
        }
    }
}

@Composable
private fun SettingsCategoryTile(
    category: SettingsCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = com.music.bitchord.ui.theme.themedShape(22.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .pressScale(0.98f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .themeEdge(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
    ) {
        TipDisc(category.icon, category.tile)
        Text(
            text = stringResource(category.title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 14.dp),
        )
        Icon(
            imageVector = SfIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
        )
    }
}

/** A glyph in a round disc of its colour, as Mochy's settings draw every row. */
@Composable
private fun TipDisc(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** One suggestion for the "Recommended for you" card. */
private class SettingTip(
    @param:StringRes val title: Int,
    /** The page it lives on, shown as "Settings › page". */
    @param:StringRes val page: Int,
    val icon: ImageVector,
    val tint: Color,
    /** False once there is nothing left to suggest, such as a switch that is already on. */
    val applies: Boolean,
    /** Fits what is happening right now, so it goes ahead of the rest. */
    val timely: Boolean = false,
    val open: () -> Unit,
)

/**
 * Two settings worth a look, timely ones first, never two from the same page. The order of
 * the rest is shuffled once per visit, so the card changes between visits but not while it
 * is being read.
 */
@Composable
private fun RecommendedSettings(tips: List<SettingTip>) {
    val order = remember { tips.indices.shuffled() }
    val picked = order.mapNotNull(tips::getOrNull)
        .filter { it.applies }
        .sortedByDescending { it.timely }
        .distinctBy { it.page }
        .take(2)
    if (picked.isEmpty()) return
    val settingsTitle = stringResource(R.string.settings)
    val shape = com.music.bitchord.ui.theme.themedShape(24.dp)
    Column(
        modifier = Modifier
            .padding(horizontal = GROUP_INSET)
            .padding(top = 14.dp, bottom = 6.dp)
            .fillMaxWidth()
            .reveal(settingsReveal, "recommended")
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .themeEdge(shape)
            .padding(horizontal = 6.dp, vertical = 8.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_recommended),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 2.dp),
        )
        picked.forEachIndexed { index, tip ->
            if (index > 0) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 66.dp, end = 12.dp)
                        .height(0.8.dp)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(com.music.bitchord.ui.theme.themedShape(16.dp))
                    .clickable(onClick = tip.open)
                    .padding(10.dp),
            ) {
                TipDisc(tip.icon, tip.tint)
                Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(tip.title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$settingsTitle › ${stringResource(tip.page)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Wired, Bluetooth or USB listening is plugged in right now. */
private fun headphonesConnected(context: android.content.Context): Boolean {
    val audio = context.getSystemService(android.media.AudioManager::class.java) ?: return false
    return runCatching {
        audio.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).any {
            it.type in setOf(
                android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,
                android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                android.media.AudioDeviceInfo.TYPE_USB_HEADSET,
            )
        }
    }.getOrDefault(false)
}

/**
 * One of [SettingsChoiceKind]'s settings as a page: its options in a card,
 * the one in force ticked, and what the choice is about in the footer. A pick
 * is saved at once and [onChosen] then leaves the page, as the drawer this
 * replaces closed on one.
 */
@Composable
fun SettingsChoicePage(
    choice: SettingsChoiceKind,
    onChosen: () -> Unit,
    /** Asks before a bit-perfect mode is turned on — see [SettingsScreen]. */
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        SettingsPageTitle(stringResource(choice.title))
        when (choice) {
            SettingsChoiceKind.AUDIO_QUALITY_WIFI, SettingsChoiceKind.AUDIO_QUALITY_CELLULAR -> {
                val wifi = choice == SettingsChoiceKind.AUDIO_QUALITY_WIFI
                val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
                val cellularQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
                ChoiceGroup(
                    // Best first — the option most people want shouldn't be last.
                    options = AudioQuality.entries.reversed(),
                    selected = if (wifi) wifiQuality else cellularQuality,
                    label = { it.localizedLabel() },
                    detail = { stringResource(R.string.quality_hourly, it.detail, it.hourly) },
                    footer = stringResource(
                        R.string.audio_quality_connection,
                        stringResource(if (wifi) R.string.wifi else R.string.mobile_data).lowercase(Locale.getDefault()),
                    ),
                ) { quality ->
                    // Writes the one ceiling being edited and nothing else —
                    // which sources a rung consults is read per stream off the
                    // connection in force; see [AudioQuality.permits].
                    if (wifi) AppSettings.setAudioQualityWifi(quality) else AppSettings.setAudioQualityCellular(quality)
                    onChosen()
                }
            }

            SettingsChoiceKind.DOWNLOAD_MODE -> {
                val selected by AppSettings.downloadMode.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = DownloadMode.entries,
                    selected = selected,
                    label = {
                        stringResource(
                            if (it == DownloadMode.IN_APP) R.string.download_mode_in_app
                            else R.string.download_mode_external
                        )
                    },
                    detail = {
                        stringResource(
                            if (it == DownloadMode.IN_APP) R.string.download_mode_in_app_desc
                            else R.string.download_mode_external_desc
                        )
                    },
                    footer = stringResource(R.string.download_mode_footer),
                ) { mode ->
                    AppSettings.setDownloadMode(mode)
                    onChosen()
                }
            }

            SettingsChoiceKind.EXTERNAL_DOWNLOADER_APP -> {
                val context = LocalContext.current
                val selected by AppSettings.externalDownloaderApp.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = ExternalDownloaderApp.entries,
                    selected = selected,
                    label = { it.displayName(context) },
                    detail = {
                        when (it) {
                            ExternalDownloaderApp.YTDLNIS -> "com.deniscerri.ytdl"
                            ExternalDownloaderApp.SEAL -> "com.junkfood.seal"
                            ExternalDownloaderApp.SEAL_PLUS -> "com.junkfood.sealplus"
                            ExternalDownloaderApp.OTHER -> stringResource(R.string.external_downloader_custom_package_subtitle)
                        }
                    },
                    footer = stringResource(R.string.external_downloader_app_footer),
                ) { app ->
                    AppSettings.setExternalDownloaderApp(app)
                    onChosen()
                }
            }

            // Priced per track rather than per hour, unlike the streaming
            // ceilings: a stream is paid for again on every replay, a download
            // once. Same list, different question.
            SettingsChoiceKind.DOWNLOAD_QUALITY -> {
                val selected by AppSettings.downloadQuality.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = DownloadQuality.entries.reversed(),
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { stringResource(R.string.quality_per_track, it.detail, it.perTrack) },
                    footer = stringResource(R.string.download_quality_dialog_subtitle),
                ) { quality ->
                    AppSettings.setDownloadQuality(quality)
                    onChosen()
                }
            }

            SettingsChoiceKind.AUTOMIX_PERFORMANCE -> {
                val selected by AppSettings.automixPerformanceMode.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = AutomixPerformanceMode.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = {
                        stringResource(
                            when (it) {
                                AutomixPerformanceMode.EFFICIENT -> R.string.automix_mode_efficient_subtitle
                                AutomixPerformanceMode.BALANCED -> R.string.automix_mode_balanced_subtitle
                                AutomixPerformanceMode.PERFORMANCE -> R.string.automix_mode_performance_subtitle
                            },
                        )
                    },
                    footer = stringResource(R.string.automix_performance_warning),
                ) { mode ->
                    AppSettings.setAutomixPerformanceMode(mode)
                    onChosen()
                }
            }

            SettingsChoiceKind.BIT_PERFECT -> {
                val selected by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = BitPerfectMode.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { it.description() },
                    footer = stringResource(R.string.bit_perfect_sheet_warning),
                    enabled = { it.isSupported },
                ) { mode ->
                    onChosen()
                    // Leaving the mode needs no warning; entering it hands
                    // volume to the DAC, at full scale.
                    if (mode == BitPerfectMode.OFF) AppSettings.setBitPerfectMode(mode) else onConfirmBitPerfect(mode)
                }
            }

            SettingsChoiceKind.FONT -> {
                val selected by AppSettings.appFont.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = AppFont.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { it.description() },
                    footer = stringResource(R.string.font_footer),
                ) { font ->
                    AppSettings.setAppFont(font)
                    onChosen()
                }
            }

            SettingsChoiceKind.AUDIO_FOCUS -> {
                val selected by AppSettings.audioFocusOption.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = AudioFocusOption.entries,
                    selected = selected,
                    label = {
                        when (it) {
                            AudioFocusOption.AUTO_PAUSE -> stringResource(R.string.audio_focus_auto_pause)
                            AudioFocusOption.KEEP_PLAYING -> stringResource(R.string.audio_focus_keep_playing)
                        }
                    },
                    detail = {
                        when (it) {
                            AudioFocusOption.AUTO_PAUSE -> stringResource(R.string.audio_focus_auto_pause_subtitle)
                            AudioFocusOption.KEEP_PLAYING -> stringResource(R.string.audio_focus_keep_playing_subtitle)
                        }
                    },
                    footer = stringResource(R.string.audio_focus_footer),
                ) { option ->
                    AppSettings.setAudioFocusOption(option)
                    onChosen()
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

/**
 * A card of options, one of them ticked: the body of every choice page. A
 * label and a dimmer line under it per option; [enabled] greys out the ones
 * this device can't take.
 */
@Composable
internal fun <T> ChoiceGroup(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    footer: String?,
    detail: (@Composable (T) -> String)? = null,
    enabled: (T) -> Boolean = { true },
    /** Set where the card is one of several on its page rather than the whole of it. */
    header: String? = null,
    onSelect: (T) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // Every page it is the body of leads with its large heading — see
    // [SettingsPageTitle], whose own bottom padding is all the room it needs.
    SettingsGroup(header = header, footer = footer, topSpacing = 0.dp) {
        options.forEachIndexed { index, option ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = ROW_INSET),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            val available = enabled(option)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = available) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(option)
                    }
                    .alpha(if (available) 1f else 0.45f)
                    .heightIn(min = 52.dp)
                    .padding(horizontal = ROW_INSET, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    detail?.let {
                        Text(
                            text = it(option),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (option == selected) {
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        SfIcons.Check,
                        contentDescription = stringResource(R.string.selected),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** The Sonara mark's red. */

/** "On — on mobile data", "Off": a mode row's status line from what turned it on. */
@Composable
private fun modeStatus(trigger: ModeTrigger?): String = when (trigger) {
    null -> stringResource(R.string.mode_status_off)
    ModeTrigger.MANUAL -> stringResource(R.string.mode_status_on)
    ModeTrigger.METERED -> stringResource(R.string.mode_status_metered)
    ModeTrigger.SYSTEM_DATA_SAVER -> stringResource(R.string.mode_status_system_data_saver)
    ModeTrigger.BATTERY_LOW -> stringResource(R.string.mode_status_battery_low)
    ModeTrigger.SYSTEM_POWER_SAVE -> stringResource(R.string.mode_status_system_power_save)
}

/** Whether Sonara's battery use is Unrestricted, which High performance mode asks for first. */
internal fun batteryUnrestricted(context: android.content.Context): Boolean =
    context.getSystemService(android.os.PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) == true

/**
 * Settings › Miscellaneous › Humour: five steps from Polite to Dark for Home's greeting and the
 * line under it, with one of the chosen level's greetings shown as it is dragged.
 */
@Composable
private fun HumourSettingRow(title: String) {
    val level by AppSettings.humourLevel.collectAsStateWithLifecycle()
    val names = listOf(
        stringResource(R.string.humour_polite),
        stringResource(R.string.humour_playful),
        stringResource(R.string.humour_cheeky),
        stringResource(R.string.humour_unhinged),
        stringResource(R.string.humour_dark),
    )
    val language = androidx.compose.ui.text.intl.Locale.current.language
    val shown = com.music.bitchord.ui.screens.GreetingHumour.effective(level, language)
    val hour = remember { java.time.LocalTime.now().hour }
    // The sample speaks as Home does: in the Christmas look, its Christmas voice.
    val christmas = com.music.bitchord.ui.screens.GreetingHumour.christmas(
        com.music.bitchord.ui.theme.LocalThemeTokens.current.id == com.music.bitchord.ui.theme.ThemeId.CHRISTMAS,
        language,
    )
    val sample = com.music.bitchord.ui.screens.GreetingHumour.trim(
        org.jetbrains.compose.resources.stringArrayResource(com.music.bitchord.ui.screens.GreetingHumour.greetings(hour, shown, christmas)),
        shown,
        quotes = false,
    ).let { lines -> lines.getOrNull(Math.floorMod(level * 7 + hour, lines.size.coerceAtLeast(1))) }
    val subtitle = buildString {
        append(stringResource(R.string.humour_subtitle))
        if (sample != null) append("\n\u201C").append(sample).append("\u201D")
        if (shown != level) append("\n").append(stringResource(R.string.humour_english_only))
    }
    SliderRow(
        icon = SfIcons.AutoAwesome,
        title = title,
        value = names[level - 1],
        sliderValue = level.toFloat(),
        onSliderValue = { AppSettings.setHumourLevel(kotlin.math.round(it).toInt()) },
        valueRange = 1f..5f,
        steps = 3,
        subtitle = subtitle,
    )
}
