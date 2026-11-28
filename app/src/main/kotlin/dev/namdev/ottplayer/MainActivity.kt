package dev.namdev.ottplayer

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.session.MediaSession
import dev.namdev.ottplayer.catalog.CatalogRepository
import dev.namdev.ottplayer.catalog.PosterLoader
import dev.namdev.ottplayer.core.Catalog
import dev.namdev.ottplayer.core.FormFactor
import dev.namdev.ottplayer.core.ResumePolicy
import dev.namdev.ottplayer.core.Stream
import dev.namdev.ottplayer.core.formatTime
import dev.namdev.ottplayer.device.DeviceInfo
import dev.namdev.ottplayer.playback.PlayerController
import dev.namdev.ottplayer.playback.PlayerFactory
import dev.namdev.ottplayer.playback.PrefsResumeStore
import dev.namdev.ottplayer.ui.CatalogScreen
import dev.namdev.ottplayer.ui.OttTheme
import dev.namdev.ottplayer.ui.PlayerScreen
import dev.namdev.ottplayer.ui.VideoSurface

/**
 * One activity for phone and TV. The player exists only while the player screen is visible (started), so a
 * backgrounded app holds no decoders or network connections; the position is saved and restored around that.
 */
class MainActivity : ComponentActivity() {

    private lateinit var catalog: Catalog
    private lateinit var device: DeviceInfo
    private lateinit var resume: ResumePolicy
    private lateinit var resumeStore: PrefsResumeStore

    private var playingId by mutableStateOf<String?>(null)
    private var controller by mutableStateOf<PlayerController?>(null)
    private var inPip by mutableStateOf(false)
    private var session: MediaSession? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        catalog = CatalogRepository.load(this)
        device = DeviceInfo.detect(this)
        resumeStore = PrefsResumeStore(this)
        resume = ResumePolicy(resumeStore)
        playingId = savedInstanceState?.getString(KEY_PLAYING)
        val posters = PosterLoader(assets)
        setContent {
            OttTheme(device.formFactor, posters) { App() }
        }
    }

    @Composable
    private fun App() {
        val stream = playingId?.let(catalog::stream)
        val current = controller
        if (stream == null || current == null) {
            CatalogScreen(
                catalog = catalog,
                deviceSummary = device.summary,
                onPlay = ::play,
                continueLabel = ::continueLabel,
            )
        } else {
            val state by current.state.collectAsStateWithLifecycle()
            PlayerScreen(
                state = state,
                onAction = current::dispatch,
                onBack = ::closePlayer,
                deviceSummary = device.summary,
                inPictureInPicture = inPip,
                onEnterPictureInPicture = ::enterPip.takeIf { pipSupported() },
            ) { VideoSurface(current.player) }
        }
    }

    private fun continueLabel(stream: Stream): String? =
        if (resume.hasProgress(stream)) "Continue from ${formatTime(resume.startPosition(stream))}" else null

    private fun play(stream: Stream) {
        playingId = stream.id
        startPlayer()
    }

    private fun closePlayer() {
        releasePlayer()
        playingId = null
        showSystemBars(true)
    }

    override fun onStart() {
        super.onStart()
        if (playingId != null) startPlayer()
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PLAYING, playingId)
    }

    private fun startPlayer() {
        val stream = playingId?.let(catalog::stream) ?: return
        if (controller != null) return
        val player = PlayerFactory.create(this, device.policy)
        // The session lets the system, the notification shade, a Bluetooth headset or the TV remote's
        // Assistant control playback.
        session = MediaSession.Builder(this, player).setId("ott-${stream.id}").build()
        controller = PlayerController(player, lifecycleScope, resume).also { it.open(stream) }
        showSystemBars(false)
    }

    private fun releasePlayer() {
        session?.release()
        session = null
        controller?.release()
        controller = null
    }

    // Picture in picture: phones only; a TV has nothing else on screen to share it with.
    private fun pipSupported() =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && device.formFactor == FormFactor.Phone

    private fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ratio = Rational(VIDEO_WIDTH, VIDEO_HEIGHT)
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(ratio).build())
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (pipSupported() && controller?.player?.isPlaying == true) enterPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    private fun showSystemBars(show: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, show)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (show) show(WindowInsetsCompat.Type.systemBars()) else hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private companion object {
        const val KEY_PLAYING = "playing"
        const val VIDEO_WIDTH = 16
        const val VIDEO_HEIGHT = 9
    }
}
