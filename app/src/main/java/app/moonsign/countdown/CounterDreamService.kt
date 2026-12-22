package app.moonsign.countdown

import android.content.Context
import android.graphics.Canvas
import android.service.dreams.DreamService
import android.view.View

/** Screen saver (Android "Daydream"): the same counters, full screen. */
class CounterDreamService : DreamService() {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        setContentView(CounterView(this))
    }
}

/** A plain view that draws the counters and refreshes every minute. */
class CounterView(context: Context) : View(context) {
    private val renderer = CounterRenderer(context)
    private val refresh = object : Runnable {
        override fun run() {
            invalidate()
            postDelayed(this, 60_000L - System.currentTimeMillis() % 60_000L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(refresh)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(refresh)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        // Drift the numbers slightly each minute so they don't burn into the screen.
        val minute = (System.currentTimeMillis() / 60_000L % 7).toInt()
        val shift = (minute - 3) * height * 0.015f
        renderer.draw(canvas, width, height, shiftY = shift)
    }
}
