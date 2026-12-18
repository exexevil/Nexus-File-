package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.AetherFilesTheme
import com.example.data.preferences.AppSettings
import com.example.navigation.AetherAppShell
import com.example.player.AudioPlaybackService

class MainActivity : FragmentActivity() {

  private var openAudioPlayerTrigger by mutableIntStateOf(0)
  private var isCurrentlyInVideoPlayer by mutableStateOf(false)
  private var pipEnabledSetting by mutableStateOf(true)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val app = application as AetherApplication
    val container = app.container
    container.performanceMonitor.frames.attachToWindow(this)

    if (intent?.getBooleanExtra(AudioPlaybackService.EXTRA_OPEN_AUDIO_PLAYER, false) == true) {
      openAudioPlayerTrigger++
    }

    setContent {
      val settings by container.settingsDataStore.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())

      SideEffect {
        container.performanceMonitor.startup.markFirstFrameDrawn()
        pipEnabledSetting = settings.videoPipEnabled
      }

      LaunchedEffect(settings.performanceMode) {
        container.performanceMonitor.modeController.updateManualMode(settings.performanceMode)
      }

      AetherFilesTheme(
        themeStyle = settings.globalThemeStyle,
        accentPalette = settings.accentPalette,
        cardAppearance = settings.cardAppearance,
        glassIntensity = settings.glassIntensity,
        cornerRadiusDp = settings.cornerRadiusDp,
        animationScale = settings.animationIntensity,
        performanceMode = settings.performanceMode,
      ) {
        AetherAppShell(
          container = container,
          settings = settings,
          openAudioTrigger = openAudioPlayerTrigger,
          onEnterPip = ::tryEnterPictureInPicture,
          onRouteVideoPlayerChanged = { inVideo -> isCurrentlyInVideoPlayer = inVideo },
          onHomeDrawn = {
            container.performanceMonitor.startup.markFullyDrawn()
            runCatching { reportFullyDrawn() }
          },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.getBooleanExtra(AudioPlaybackService.EXTRA_OPEN_AUDIO_PLAYER, false)) {
      openAudioPlayerTrigger++
    }
  }

  override fun onUserLeaveHint() {
    super.onUserLeaveHint()
    if (isCurrentlyInVideoPlayer && pipEnabledSetting) {
      tryEnterPictureInPicture()
    }
  }

  override fun onStop() {
    super.onStop()
    val inPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) isInPictureInPictureMode else false
    if (!isChangingConfigurations && !inPip) {
      (application as AetherApplication).container.videoPlayerController.pauseAndPersist()
    }
  }

  private fun tryEnterPictureInPicture() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val params = PictureInPictureParams.Builder()
        .setAspectRatio(Rational(16, 9))
        .build()
      runCatching { enterPictureInPictureMode(params) }
    }
  }
}
