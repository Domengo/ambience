package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.core.graphics.drawable.toBitmap
import coil.ImageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class HearthWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine {
        return HearthEngine()
    }

    inner class HearthEngine : Engine() {
        private val coroutineScope = CoroutineScope(Dispatchers.IO + Job())
        private var backgroundBitmap: Bitmap? = null
        private val paint = Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            loadBackground()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            draw()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
        }

        private fun loadBackground() {
            val prefs = getSharedPreferences("hearth_prefs", Context.MODE_PRIVATE)
            val activeId = prefs.getString("active_env_id", "fireplace") ?: "fireplace"
            val env = environments.find { it.id == activeId } ?: environments.first()

            coroutineScope.launch {
                val loader = ImageLoader(this@HearthWallpaperService)
                val request = ImageRequest.Builder(this@HearthWallpaperService)
                    .data(env.imageUrl)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request)
                backgroundBitmap = result.drawable?.toBitmap()
                draw()
            }
        }

        private fun draw() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    val width = canvas.width
                    val height = canvas.height

                    canvas.drawColor(Color.BLACK)

                    backgroundBitmap?.let { bmp ->
                        val bmpRatio = bmp.width.toFloat() / bmp.height.toFloat()
                        val canvasRatio = width.toFloat() / height.toFloat()

                        val srcRect = Rect(0, 0, bmp.width, bmp.height)
                        val dstRect = Rect()

                        if (bmpRatio > canvasRatio) {
                            // Bitmap is wider than canvas
                            val targetWidth = (height * bmpRatio).toInt()
                            val left = (width - targetWidth) / 2
                            dstRect.set(left, 0, left + targetWidth, height)
                        } else {
                            // Bitmap is taller than canvas
                            val targetHeight = (width / bmpRatio).toInt()
                            val top = (height - targetHeight) / 2
                            dstRect.set(0, top, width, top + targetHeight)
                        }

                        canvas.drawBitmap(bmp, null, dstRect, paint)
                    }
                }
            } finally {
                if (canvas != null) {
                    holder.unlockCanvasAndPost(canvas)
                }
            }
        }
    }
}
