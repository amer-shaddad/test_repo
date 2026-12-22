package app.moonsign.countdown

import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/** Live wallpaper: the two counters, redrawn every minute while visible. */
class CounterWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = CounterEngine()

    private inner class CounterEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val renderer = CounterRenderer(this@CounterWallpaperService)
        private var visible = false

        private val tick = object : Runnable {
            override fun run() {
                drawFrame()
                handler.removeCallbacks(this)
                if (visible) handler.postDelayed(this, 60_000L - System.currentTimeMillis() % 60_000L)
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) tick.run() else handler.removeCallbacks(tick)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(tick)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            handler.removeCallbacks(tick)
            super.onDestroy()
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                // Sit higher than centre so app icons at the bottom don't cover the numbers.
                canvas?.let { renderer.draw(it, it.width, it.height, centerFraction = 0.4f) }
            } catch (_: Exception) {
            } finally {
                if (canvas != null) runCatching { holder.unlockCanvasAndPost(canvas) }
            }
        }
    }
}
