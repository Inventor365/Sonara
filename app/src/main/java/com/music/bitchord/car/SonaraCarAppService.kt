package com.music.bitchord.car

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.media.MediaConstants
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi

/**
 * Sonara's own Android Auto screens: Home with the greeting, Recents, Explore and Library as the
 * car's tab bar, collections, search, Android Auto's full-screen player and the lyrics. Drawn by
 * the car from Google's templates, so they fit every screen. A car too old for these templates
 * (car API below 8) shows the classic media browser instead, which PlaybackService still serves.
 */
@UnstableApi
class SonaraCarAppService : CarAppService() {
    // A debug build talks to any host, such as the desktop head unit; otherwise only to Android
    // Auto and the car makers Google lists.
    override fun createHostValidator(): HostValidator =
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext).addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()
        }

    override fun onCreateSession(sessionInfo: SessionInfo): Session = SonaraCarSession()
}

/** One run of Sonara on the car screen: the media library connected while it lasts. */
@UnstableApi
internal class SonaraCarSession : Session() {
    private var car: SonaraCar? = null

    override fun onCreateScreen(intent: Intent): Screen {
        val app = SonaraCar(carContext, lifecycleScope)
        car = app
        app.connect()
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    app.release()
                    car = null
                }
            },
        )
        if (wantsPlayer(intent)) app.showNowPlaying()
        return CarHomeScreen(app)
    }

    /** Android Auto asks for the player from its own now-playing card and mini bar. */
    override fun onNewIntent(intent: Intent) {
        if (wantsPlayer(intent)) car?.showNowPlaying()
    }

    private fun wantsPlayer(intent: Intent) = intent.action == MediaConstants.ACTION_SHOW_MEDIA_PLAYBACK
}
