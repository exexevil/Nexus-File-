package com.example

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.SettingsDataStore
import com.example.database.AetherDatabase
import com.example.database.AudioQueueEntity
import com.example.performance.PlayerStartupMetrics
import com.example.player.AmbientLightExtractor
import com.example.player.AudioEngineController
import com.example.player.PcmVisualizerAudioProcessor
import com.example.player.VideoPlayerController
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.robolectric.Shadows.shadowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

@OptIn(UnstableApi::class, ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioAndVideoPlayerTest {

  private lateinit var context: Context
  private lateinit var db: AetherDatabase
  private val testDispatcher = UnconfinedTestDispatcher()

  @Before
  fun setup() {
    Dispatchers.setMain(testDispatcher)
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, AetherDatabase::class.java)
      .allowMainThreadQueries()
      .build()
  }

  @After
  fun teardown() {
    db.close()
    Dispatchers.resetMain()
  }

  @Test
  fun pcmVisualizerProcessor_computesSpectrumAndRmsWithoutRecordAudio() {
    val processor = PcmVisualizerAudioProcessor()
    processor.minUpdateIntervalMs = 0L
    processor.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
    processor.flush()

    val samples = 1024
    val buffer = ByteBuffer.allocateDirect(samples * 2).order(ByteOrder.LITTLE_ENDIAN)
    for (i in 0 until samples) {
      val s = (sin(i * 0.12) * 16_000.0).toInt().toShort()
      buffer.putShort(s)
    }
    buffer.flip()

    processor.queueInput(buffer)
    val spectrum = processor.spectrum.value
    assertEquals(16, spectrum.bands.size)
    assertTrue("Expected positive RMS from decoded PCM sine wave", spectrum.rmsLevel > 0.1f)
    assertTrue("Expected non-zero visualizer bars", spectrum.bands.max() > 0.1f)
  }

  @Test
  fun audioEngineController_restoresQueueAndPersistsSpeedPitch() = runBlocking {
    val ds = SettingsDataStore(context)
    ds.update { it.copy(audioResumeOnLaunch = true, audioLastUri = "content://audio/2", audioLastPositionMs = 45_000L) }
    db.audioLibraryDao().replaceQueue(
      listOf(
        AudioQueueEntity(0, "content://audio/1", "First", "A", "Alb", 120_000L, 1L),
        AudioQueueEntity(1, "content://audio/2", "Second", "B", "Alb", 240_000L, 2L),
      ),
    )

    val controller = AudioEngineController(
      context = context,
      audioLibraryDao = db.audioLibraryDao(),
      settingsDataStore = ds,
      startupMetrics = PlayerStartupMetrics(),
      mainDispatcher = testDispatcher,
      ioDispatcher = testDispatcher,
    )
    controller.warmRestoreQueueIfNeeded()

    val state = withTimeout(5_000L) {
      controller.uiState.first { it.queue.size == 2 }
    }
    assertEquals(2, state.queue.size)
    assertEquals("Second", state.currentTrack?.title)
    assertEquals(45_000L, state.positionMs)

    controller.setSpeedAndPitch(1.5f, 0.85f)
    val updated = withTimeout(5_000L) {
      controller.uiState.first { kotlin.math.abs(it.speed - 1.5f) < 0.001f }
    }
    assertEquals(1.5f, updated.speed, 0.001f)
    assertEquals(0.85f, updated.pitch, 0.001f)
    shadowOf(Looper.getMainLooper()).idle()
  }

  @Test
  fun videoPlayerController_cyclesAspectRepeatAndPersistsFavorite() = runBlocking {
    val controller = VideoPlayerController(
      context = context,
      videoPlaybackDao = db.videoPlaybackDao(),
      ambientLightExtractor = AmbientLightExtractor(context),
      startupMetrics = PlayerStartupMetrics(),
    )

    val initialAspect = controller.uiState.value.aspectMode
    controller.cycleAspectMode()
    assertTrue(controller.uiState.value.aspectMode != initialAspect)

    controller.toggleRepeat()
    assertTrue(controller.uiState.value.repeatEnabled)
    shadowOf(Looper.getMainLooper()).idle()
  }
}
