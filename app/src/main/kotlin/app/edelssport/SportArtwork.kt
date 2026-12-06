package app.edelssport

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator

internal class SportArtwork(context: Context, private val sport: Sport) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Path()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val tone = when (sport) {
            Sport.FOOTBALL -> 0xff24483c.toInt()
            Sport.RACING -> 0xff713b2b.toInt()
            Sport.DARTS -> 0xff49345c.toInt()
            Sport.HANDBALL -> 0xff514529.toInt()
            Sport.COMBAT -> 0xff604337.toInt()
            Sport.HOCKEY, Sport.WINTER -> 0xff254666.toInt()
            Sport.AMERICAN_FOOTBALL -> 0xff383f61.toInt()
            Sport.OTHER -> 0xff344965.toInt()
        }
        paint.shader = LinearGradient(w * .26f, h.toFloat(), w.toFloat(), 0f, 0x00142133, tone, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        val fill = paint.shader
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.65f
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = 0x37e6f4ff
        canvas.save()
        val scale = height / 132f
        canvas.translate(width - 122f * scale, 0f)
        canvas.scale(scale, scale)
        when (sport) {
            Sport.FOOTBALL, Sport.HANDBALL -> {
                canvas.rotate(-16f, 100f, 72f)
                canvas.drawRoundRect(27f, 30f, 170f, 116f, 4f, 4f, paint)
                canvas.drawLine(99f, 30f, 99f, 116f, paint)
                canvas.drawCircle(99f, 73f, 15f, paint)
                if (sport == Sport.FOOTBALL) {
                    canvas.drawRect(27f, 51f, 54f, 95f, paint)
                    canvas.drawRect(27f, 63f, 37f, 83f, paint)
                } else {
                    canvas.drawArc(1f, 39f, 74f, 107f, -90f, 180f, false, paint)
                }
            }
            Sport.RACING -> drawCircuit(canvas)
            Sport.DARTS -> {
                for (radius in floatArrayOf(11f, 24f, 33f, 47f, 53f)) canvas.drawCircle(89f, 70f, radius, paint)
                for (segment in 0 until 20) {
                    canvas.save()
                    canvas.rotate(segment * 18f, 89f, 70f)
                    canvas.drawLine(89f, 59f, 89f, 17f, paint)
                    canvas.restore()
                }
                canvas.drawLine(89f, 70f, 134f, 16f, paint)
                canvas.drawLine(119f, 34f, 119f, 18f, paint)
            }
            Sport.COMBAT -> {
                line.rewind()
                line.moveTo(46f, 17f)
                line.lineTo(106f, 17f)
                line.lineTo(148f, 54f)
                line.lineTo(148f, 93f)
                line.lineTo(108f, 122f)
                line.lineTo(49f, 122f)
                line.lineTo(10f, 91f)
                line.lineTo(10f, 52f)
                line.close()
                canvas.rotate(-13f, 78f, 69f)
                canvas.drawPath(line, paint)
                canvas.scale(.78f, .78f, 78f, 69f)
                canvas.drawPath(line, paint)
            }
            Sport.HOCKEY, Sport.WINTER -> {
                canvas.rotate(-17f, 77f, 68f)
                canvas.drawRoundRect(21f, 23f, 163f, 115f, 28f, 28f, paint)
                canvas.drawCircle(91f, 69f, 14f, paint)
                canvas.drawLine(91f, 23f, 91f, 115f, paint)
                canvas.drawCircle(49f, 48f, 11f, paint)
                canvas.drawCircle(49f, 88f, 11f, paint)
            }
            Sport.AMERICAN_FOOTBALL -> {
                canvas.rotate(-17f, 90f, 67f)
                canvas.drawRoundRect(19f, 23f, 170f, 113f, 4f, 4f, paint)
                for (x in 32..148 step 17) canvas.drawLine(x.toFloat(), 23f, x.toFloat(), 113f, paint)
            }
            Sport.OTHER -> Unit
        }
        canvas.restore()
        paint.style = Paint.Style.FILL
        paint.shader = fill
        paint.alpha = 255
    }

    private fun drawCircuit(canvas: Canvas) {
        line.rewind()
        line.moveTo(20f, 124f)
        line.cubicTo(49f, 109f, 78f, 106f, 84f, 87f)
        line.cubicTo(88f, 72f, 58f, 68f, 63f, 51f)
        line.cubicTo(68f, 31f, 103f, 51f, 113f, 30f)
        line.cubicTo(118f, 19f, 111f, 13f, 104f, 2f)
        canvas.save()
        for (i in 0..2) {
            canvas.drawPath(line, paint)
            canvas.translate(9f, 3f)
        }
        canvas.restore()
    }
}

internal class ProgrammeLoading(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lines = listOf(Triple(19, 8, 77), Triple(47, 13, 144), Triple(72, 13, 105), Triple(108, 8, 87))
    private var pulse = 0f
    private val animation = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 950
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        interpolator = AccelerateDecelerateInterpolator()
        addUpdateListener {
            pulse = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        isFocusable = false
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible && ValueAnimator.areAnimatorsEnabled()) animation.start() else animation.cancel()
    }

    override fun onDetachedFromWindow() {
        animation.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val cardWidth = context.dp(248).toFloat()
        val gap = context.dp(12).toFloat()
        val radius = context.dp(14).toFloat()
        val inset = context.dp(16).toFloat()
        for (column in 0..(width / (cardWidth + gap)).toInt()) {
            val x = column * (cardWidth + gap)
            paint.color = 0xff1a2535.toInt()
            canvas.drawRoundRect(x, 0f, x + cardWidth, height.toFloat(), radius, radius, paint)
            paint.color = 0xff607796.toInt()
            paint.alpha = (52 + pulse * 38).toInt()
            for ((top, size, lineWidth) in lines) {
                val y = context.dp(top).toFloat()
                canvas.drawRoundRect(x + inset, y, x + inset + context.dp(lineWidth),
                    y + context.dp(size), context.dp(4).toFloat(), context.dp(4).toFloat(), paint)
            }
        }
    }
}
