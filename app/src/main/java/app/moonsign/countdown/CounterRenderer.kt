package app.moonsign.countdown

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Draws the two bare counters (days and hours only) onto any Canvas.
 * Shared by the live wallpaper and the screen saver so they look the same
 * as the app's main screen. Reads the saved settings on every draw, so
 * changes made in the app show up on the next update.
 */
class CounterRenderer(context: Context) {
    private val store = BirthStore(context.applicationContext)
    private var cachedSign: Sign? = null
    private var cachedStatus: MoonCalc.Status? = null
    private var cachedCycles: Int? = null
    private var cyclesKey: Pair<MoonCalc.Status, Instant>? = null

    private val gold = 0xFFF4E3B0.toInt()
    private val muted = 0xFF8A90B8.toInt()

    private val bigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted }
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = muted
        textAlign = Paint.Align.CENTER
    }
    private val bgPaint = Paint()

    private fun status(now: Instant, sign: Sign): MoonCalc.Status {
        val s = cachedStatus
        if (s != null && cachedSign == sign && now.isBefore(s.countdownTo)) return s
        return MoonCalc.status(sign, now).also {
            cachedStatus = it
            cachedSign = sign
        }
    }

    fun draw(
        canvas: Canvas,
        width: Int,
        height: Int,
        shiftY: Float = 0f,
        now: Instant = Instant.now(),
        /** Where the block of counters is centred, as a fraction of the height. */
        centerFraction: Float = 0.5f,
    ) {
        bgPaint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            0xFF0B1026.toInt(), 0xFF1B1745.toInt(), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val birth = store.load()
        val sign = MoonCalc.sunSignAtBirth(LocalDateTime.of(birth.date, birth.time), birth.zone).sign
        val st = status(now, sign)

        val big = minOf(width, height) * 0.17f
        bigPaint.textSize = big
        unitPaint.textSize = big * 0.3f
        markPaint.textSize = big * 0.22f

        val down = Duration.between(now, st.countdownTo).seconds
        val marker = if (st is MoonCalc.Status.InSign) "●" else "○"
        val start = birth.countUpFrom?.atZone(ZoneId.systemDefault())?.toInstant()
        val up = start?.let { Duration.between(it, now).seconds }
        val cycles = start?.let { cycles(sign, st, it, now) }

        val cy = height * centerFraction + shiftY
        if (up == null || cycles == null) {
            drawCounter(canvas, width, cy, marker, down)
        } else {
            // Three rows: countdown, count-up, completed cycles.
            val gap = big * 1.75f
            drawCounter(canvas, width, cy - gap + big * 0.35f, marker, down)
            drawCounter(canvas, width, cy + big * 0.35f, "↑", up)
            val y = cy + gap + big * 0.35f
            canvas.drawText("↻", width / 2f, y - big * 0.95f, markPaint)
            bigPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(cycles.toString(), width / 2f, y, bigPaint)
            bigPaint.textAlign = Paint.Align.LEFT
        }
    }

    /** Completed passes since [start]; only recounted when the countdown switches. */
    private fun cycles(sign: Sign, st: MoonCalc.Status, start: Instant, now: Instant): Int {
        val key = st to start
        cachedCycles?.let { if (cyclesKey == key) return it }
        return MoonCalc.countExits(sign, start, now).also {
            cachedCycles = it
            cyclesKey = key
        }
    }

    private fun drawCounter(canvas: Canvas, width: Int, baseline: Float, marker: String, seconds: Long) {
        val total = seconds.coerceAtLeast(0)
        val days = (total / 86400).toString()
        val hours = ((total % 86400) / 3600).toString()
        val unitGap = bigPaint.textSize * 0.05f
        val groupGap = bigPaint.textSize * 0.35f
        val w = bigPaint.measureText(days) + unitGap + unitPaint.measureText("d") + groupGap +
            bigPaint.measureText(hours) + unitGap + unitPaint.measureText("h")
        var x = (width - w) / 2f
        canvas.drawText(marker, width / 2f, baseline - bigPaint.textSize * 0.95f, markPaint)
        canvas.drawText(days, x, baseline, bigPaint); x += bigPaint.measureText(days) + unitGap
        canvas.drawText("d", x, baseline, unitPaint); x += unitPaint.measureText("d") + groupGap
        canvas.drawText(hours, x, baseline, bigPaint); x += bigPaint.measureText(hours) + unitGap
        canvas.drawText("h", x, baseline, unitPaint)
    }
}
