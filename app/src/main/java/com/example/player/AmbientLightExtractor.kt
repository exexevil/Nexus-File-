package com.example.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AmbientColors(
  val primary: Color = Color(0xFF3A66CC),
  val secondary: Color = Color(0xFF1F386B),
)

/**
 * Extracts complementary ambient lighting colors from a single sampled video thumbnail on Dispatchers.Default,
 * caches results in an LruCache keyed by URI, and avoids per-frame bitmap decoding or blocking playback.
 */
class AmbientLightExtractor(private val context: Context) {
  private val cache = LruCache<String, AmbientColors>(40)

  suspend fun extractForVideo(uriString: String, performanceMode: Boolean): AmbientColors {
    if (performanceMode) return AmbientColors(Color(0xFF1A2233), Color(0xFF0E131E))
    cache.get(uriString)?.let { return it }

    return withContext(Dispatchers.Default) {
      val computed = runCatching {
        val retriever = MediaMetadataRetriever()
        val frame: Bitmap? = try {
          val uri = Uri.parse(uriString)
          if (uri.scheme == "file") retriever.setDataSource(uri.path)
          else retriever.setDataSource(context, uri)
          retriever.getFrameAtTime(2_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } finally {
          retriever.release()
        }
        if (frame == null) return@runCatching AmbientColors()
        val scaled = Bitmap.createScaledBitmap(frame, 32, 32, true)
        if (scaled !== frame) frame.recycle()
        val colors = sampleDominantColors(scaled)
        scaled.recycle()
        colors
      }.getOrDefault(AmbientColors())

      cache.put(uriString, computed)
      computed
    }
  }

  private fun sampleDominantColors(bitmap: Bitmap): AmbientColors {
    var r1 = 0L
    var g1 = 0L
    var b1 = 0L
    var c1 = 0L

    var r2 = 0L
    var g2 = 0L
    var b2 = 0L
    var c2 = 0L

    val w = bitmap.width
    val h = bitmap.height
    for (y in 0 until h) {
      for (x in 0 until w) {
        val px = bitmap.getPixel(x, y)
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        val luma = (r * 299 + g * 587 + b * 114) / 1000
        if (luma < 24 || luma > 235) continue // Ignore pure black bars / clipped whites
        if (y < h / 2) {
          r1 += r; g1 += g; b1 += b; c1++
        } else {
          r2 += r; g2 += g; b2 += b; c2++
        }
      }
    }

    val top = if (c1 > 0) Color((r1 / c1).toInt(), (g1 / c1).toInt(), (b1 / c1).toInt()) else Color(0xFF3A66CC)
    val bottom = if (c2 > 0) Color((r2 / c2).toInt(), (g2 / c2).toInt(), (b2 / c2).toInt()) else Color(0xFF1F386B)
    return AmbientColors(primary = top, secondary = bottom)
  }
}
