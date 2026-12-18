package com.example.player

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

data class VisualizerSpectrum(
  val bands: FloatArray = FloatArray(16),
  val rmsLevel: Float = 0f,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is VisualizerSpectrum) return false
    return rmsLevel == other.rmsLevel && bands.contentEquals(other.bands)
  }

  override fun hashCode(): Int {
    var result = bands.contentHashCode()
    result = 31 * result + rmsLevel.hashCode()
    return result
  }
}

/**
 * Inspects decoded PCM audio frames inside ExoPlayer's audio pipeline in read-only pass-through mode
 * so real audio levels and band energies drive the visualizer without requiring RECORD_AUDIO permission.
 */
@UnstableApi
class PcmVisualizerAudioProcessor : BaseAudioProcessor() {

  @Volatile var enabled: Boolean = true
  @Volatile var minUpdateIntervalMs: Long = 42L // ~24 fps default; 125ms in Performance Mode

  private val _spectrum = MutableStateFlow(VisualizerSpectrum())
  val spectrum: StateFlow<VisualizerSpectrum> = _spectrum.asStateFlow()

  private var lastEmitMs = 0L
  private val reusableBands = FloatArray(16)

  override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
    return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
      inputAudioFormat
    } else {
      AudioFormat.NOT_SET
    }
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    val remaining = inputBuffer.remaining()
    if (remaining == 0) return

    val now = SystemClock.elapsedRealtime()
    if (enabled && now - lastEmitMs >= minUpdateIntervalMs) {
      lastEmitMs = now
      analyzePcm16(inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN))
    }

    val out = replaceOutputBuffer(remaining)
    out.put(inputBuffer)
    out.flip()
  }

  override fun onReset() {
    _spectrum.value = VisualizerSpectrum()
  }

  private fun analyzePcm16(buf: ByteBuffer) {
    val sampleCount = buf.remaining() / 2
    if (sampleCount <= 0) return

    val step = maxOf(1, sampleCount / 128)
    var sumSq = 0.0
    var count = 0
    reusableBands.fill(0f)
    val bandCounts = IntArray(16)

    var idx = 0
    while (idx < sampleCount && buf.remaining() >= 2) {
      val pos = buf.position() + idx * 2
      if (pos + 1 >= buf.limit()) break
      val sample = buf.getShort(pos) / 32768f
      val absSample = abs(sample)
      sumSq += (sample * sample).toDouble()
      count++

      val band = min(15, (idx * 16) / maxOf(1, sampleCount))
      reusableBands[band] += absSample
      bandCounts[band]++
      idx += step
    }

    if (count > 0) {
      val rms = sqrt(sumSq / count).toFloat().coerceIn(0f, 1f)
      val normalized = FloatArray(16) { b ->
        val c = bandCounts[b]
        if (c > 0) (reusableBands[b] / c * 2.2f).coerceIn(0.05f, 1f) else 0.05f
      }
      _spectrum.value = VisualizerSpectrum(bands = normalized, rmsLevel = rms)
    }
  }
}
