package com.sorot.studio.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.pedro.encoder.input.gl.render.filters.`object`.ImageObjectFilterRender
import com.pedro.encoder.input.gl.render.filters.`object`.TextObjectFilterRender
import com.pedro.encoder.utils.gl.TranslateTo
import com.pedro.library.rtmp.RtmpCamera2
import com.sorot.studio.core.domain.model.OverlayConfig
import com.sorot.studio.core.domain.model.WatermarkCorner
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GlOverlayManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var activeWatermarkBitmap: Bitmap? = null

    fun applyOverlay(camera: RtmpCamera2, config: OverlayConfig) {
        runCatching {
            val glInterface = camera.glInterface
            glInterface.clearFilters()
            recycleWatermark()

            if (config.titleEnabled && config.titleText.isNotBlank()) {
                val textFilter = TextObjectFilterRender().apply {
                    setText(config.titleText.take(64), 26f, Color.WHITE)
                    setDefaultScale(camera.streamWidth, camera.streamHeight)
                    setPosition(5f, (config.titlePositionY.coerceIn(0.05f, 0.85f)) * 100f)
                }
                glInterface.addFilter(textFilter)
            }

            if (!config.watermarkUri.isNullOrBlank()) {
                val bitmap = loadScaledWatermark(Uri.parse(config.watermarkUri))
                if (bitmap != null) {
                    activeWatermarkBitmap = bitmap
                    val imageFilter = ImageObjectFilterRender().apply {
                        setImage(bitmap)
                        setDefaultScale(camera.streamWidth, camera.streamHeight)
                        setScale(18f, 10f)
                        setPosition(mapCorner(config.watermarkCorner))
                    }
                    glInterface.addFilter(imageFilter)
                }
            }
        }
    }

    fun release() {
        recycleWatermark()
    }

    private fun mapCorner(corner: WatermarkCorner): TranslateTo = when (corner) {
        WatermarkCorner.TOP_LEFT -> TranslateTo.TOP_LEFT
        WatermarkCorner.TOP_RIGHT -> TranslateTo.TOP_RIGHT
        WatermarkCorner.BOTTOM_LEFT -> TranslateTo.BOTTOM_LEFT
        WatermarkCorner.BOTTOM_RIGHT -> TranslateTo.BOTTOM_RIGHT
    }

    private fun loadScaledWatermark(uri: Uri): Bitmap? = runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (maxSide / sampleSize > MAX_WATERMARK_PX) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }.getOrNull()

    private fun recycleWatermark() {
        activeWatermarkBitmap?.let {
            if (!it.isRecycled) it.recycle()
        }
        activeWatermarkBitmap = null
    }

    companion object {
        private const val MAX_WATERMARK_PX = 512
    }
}
