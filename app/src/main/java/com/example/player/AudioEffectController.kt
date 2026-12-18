package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqualizerBandInfo(
  val bandIndex: Int,
  val centerFreqHz: Int,
  val levelMb: Int,
)

data class AudioEffectsState(
  val audioSessionId: Int = 0,
  val equalizerSupported: Boolean = false,
  val equalizerEnabled: Boolean = false,
  val minBandLevelMb: Int = -1500,
  val maxBandLevelMb: Int = 1500,
  val bands: List<EqualizerBandInfo> = emptyList(),
  val presets: List<String> = emptyList(),
  val selectedPresetIndex: Int = 0,
  val bassBoostSupported: Boolean = false,
  val bassBoostStrength: Int = 0, // 0..1000
  val virtualizerSupported: Boolean = false,
  val virtualizerStrength: Int = 0, // 0..1000
  val limitationMessage: String? = null,
)

/**
 * Manages real Android AudioEffect instances (Equalizer, BassBoost, Virtualizer) bound strictly
 * to the active Media3 audioSessionId and releases them cleanly on session end.
 */
class AudioEffectController {
  private val _state = MutableStateFlow(AudioEffectsState())
  val state: StateFlow<AudioEffectsState> = _state.asStateFlow()

  private var equalizer: Equalizer? = null
  private var bassBoost: BassBoost? = null
  private var virtualizer: Virtualizer? = null
  private var attachedSessionId: Int = 0

  @Synchronized
  fun attachToSession(
    sessionId: Int,
    eqEnabled: Boolean,
    presetIndex: Int,
    bassStrength: Int,
    virtualizerStrength: Int,
  ) {
    if (sessionId <= 0) return
    if (sessionId == attachedSessionId && equalizer != null) return
    release()
    attachedSessionId = sessionId

    var eqSupported = false
    var bassSupported = false
    var virtSupported = false
    val notes = mutableListOf<String>()

    runCatching {
      val eq = Equalizer(0, sessionId)
      equalizer = eq
      eq.enabled = eqEnabled
      eqSupported = true
    }.onFailure {
      notes.add("Hardware Equalizer unavailable on this device/output.")
    }

    runCatching {
      val bb = BassBoost(0, sessionId)
      if (bb.strengthSupported) {
        bb.enabled = bassStrength > 0
        bb.setStrength(bassStrength.coerceIn(0, 1000).toShort())
        bassBoost = bb
        bassSupported = true
      } else {
        bb.release()
        notes.add("Bass Boost strength control is unsupported on this device.")
      }
    }.onFailure {
      notes.add("Bass Boost effect unavailable.")
    }

    runCatching {
      val virt = Virtualizer(0, sessionId)
      if (virt.strengthSupported) {
        virt.enabled = virtualizerStrength > 0
        virt.setStrength(virtualizerStrength.coerceIn(0, 1000).toShort())
        virtualizer = virt
        virtSupported = true
      } else {
        virt.release()
        notes.add("Virtualizer strength control is unsupported on this device.")
      }
    }.onFailure {
      notes.add("Virtualizer effect unavailable.")
    }

    if (eqSupported && presetIndex >= 0) {
      val presetCount = equalizer?.numberOfPresets?.toInt() ?: 0
      if (presetIndex < presetCount) {
        runCatching { equalizer?.usePreset(presetIndex.toShort()) }
      }
    }

    publishState(
      sessionId = sessionId,
      eqSupported = eqSupported,
      bassSupported = bassSupported,
      virtSupported = virtSupported,
      limitation = notes.takeIf { it.isNotEmpty() }?.joinToString(" "),
    )
  }

  @Synchronized
  fun setEqualizerEnabled(enabled: Boolean) {
    runCatching { equalizer?.enabled = enabled }
    _state.value = _state.value.copy(equalizerEnabled = equalizer?.enabled ?: false)
  }

  @Synchronized
  fun selectPreset(presetIndex: Int) {
    val eq = equalizer ?: return
    if (presetIndex in 0 until eq.numberOfPresets.toInt()) {
      runCatching { eq.usePreset(presetIndex.toShort()) }
      publishState(
        sessionId = attachedSessionId,
        eqSupported = true,
        bassSupported = bassBoost != null,
        virtSupported = virtualizer != null,
        limitation = _state.value.limitationMessage,
        selectedPreset = presetIndex,
      )
    }
  }

  @Synchronized
  fun setBandLevel(bandIndex: Int, levelMb: Int) {
    val eq = equalizer ?: return
    val range = eq.bandLevelRange
    val clamped = levelMb.coerceIn(range[0].toInt(), range[1].toInt())
    runCatching { eq.setBandLevel(bandIndex.toShort(), clamped.toShort()) }
    publishState(
      sessionId = attachedSessionId,
      eqSupported = true,
      bassSupported = bassBoost != null,
      virtSupported = virtualizer != null,
      limitation = _state.value.limitationMessage,
      selectedPreset = -1,
    )
  }

  @Synchronized
  fun setBassBoost(strength: Int) {
    val clamped = strength.coerceIn(0, 1000)
    runCatching {
      bassBoost?.enabled = clamped > 0
      bassBoost?.setStrength(clamped.toShort())
    }
    _state.value = _state.value.copy(bassBoostStrength = if (bassBoost != null) clamped else 0)
  }

  @Synchronized
  fun setVirtualizer(strength: Int) {
    val clamped = strength.coerceIn(0, 1000)
    runCatching {
      virtualizer?.enabled = clamped > 0
      virtualizer?.setStrength(clamped.toShort())
    }
    _state.value = _state.value.copy(virtualizerStrength = if (virtualizer != null) clamped else 0)
  }

  @Synchronized
  fun resetAll() {
    equalizer?.let { eq ->
      val numBands = eq.numberOfBands.toInt()
      for (i in 0 until numBands) {
        runCatching { eq.setBandLevel(i.toShort(), 0) }
      }
      runCatching { eq.enabled = false }
    }
    runCatching {
      bassBoost?.setStrength(0)
      bassBoost?.enabled = false
    }
    runCatching {
      virtualizer?.setStrength(0)
      virtualizer?.enabled = false
    }
    publishState(
      sessionId = attachedSessionId,
      eqSupported = equalizer != null,
      bassSupported = bassBoost != null,
      virtSupported = virtualizer != null,
      limitation = _state.value.limitationMessage,
      selectedPreset = 0,
    )
  }

  @Synchronized
  fun release() {
    runCatching { equalizer?.release() }
    runCatching { bassBoost?.release() }
    runCatching { virtualizer?.release() }
    equalizer = null
    bassBoost = null
    virtualizer = null
    attachedSessionId = 0
    _state.value = AudioEffectsState()
  }

  private fun publishState(
    sessionId: Int,
    eqSupported: Boolean,
    bassSupported: Boolean,
    virtSupported: Boolean,
    limitation: String?,
    selectedPreset: Int? = null,
  ) {
    val eq = equalizer
    val range = runCatching { eq?.bandLevelRange }.getOrNull()
    val minMb = range?.getOrNull(0)?.toInt() ?: -1500
    val maxMb = range?.getOrNull(1)?.toInt() ?: 1500
    val numBands = eq?.numberOfBands?.toInt() ?: 0
    val bands = (0 until numBands).map { idx ->
      val center = runCatching { eq?.getCenterFreq(idx.toShort())?.div(1000) ?: 0 }.getOrDefault(0)
      val level = runCatching { eq?.getBandLevel(idx.toShort())?.toInt() ?: 0 }.getOrDefault(0)
      EqualizerBandInfo(bandIndex = idx, centerFreqHz = center, levelMb = level)
    }
    val presetCount = eq?.numberOfPresets?.toInt() ?: 0
    val presets = (0 until presetCount).map { idx ->
      runCatching { eq?.getPresetName(idx.toShort()) ?: "Preset ${idx + 1}" }.getOrDefault("Preset ${idx + 1}")
    }
    val currentPreset = selectedPreset ?: runCatching { eq?.currentPreset?.toInt() ?: 0 }.getOrDefault(0)

    _state.value = AudioEffectsState(
      audioSessionId = sessionId,
      equalizerSupported = eqSupported,
      equalizerEnabled = eq?.enabled ?: false,
      minBandLevelMb = minMb,
      maxBandLevelMb = maxMb,
      bands = bands,
      presets = presets,
      selectedPresetIndex = currentPreset,
      bassBoostSupported = bassSupported,
      bassBoostStrength = runCatching { bassBoost?.roundedStrength?.toInt() ?: 0 }.getOrDefault(0),
      virtualizerSupported = virtSupported,
      virtualizerStrength = runCatching { virtualizer?.roundedStrength?.toInt() ?: 0 }.getOrDefault(0),
      limitationMessage = limitation,
    )
  }
}
