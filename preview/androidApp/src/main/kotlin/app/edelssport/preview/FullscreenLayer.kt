package app.edelssport.preview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout

/**
 * The whole screen while a broadcast plays in fullscreen. It holds the player (and over it the station page's own
 * fullscreen view, if the page asks for one). A touch shows the "Vollbild beenden" button in the top corner for three
 * seconds; it lies over the player's own controls only that long. Back works as well.
 */
@SuppressLint("ViewConstructor")
internal class FullscreenLayer(context: Context, onExit: () -> Unit) : FrameLayout(context) {
    private val exit = ExitFullscreenButton(context).apply {
        contentDescription = "Vollbild beenden"
        setOnClickListener { onExit() }
    }
    private val hide = Runnable { exit.animate().alpha(0f).setDuration(200).withEndAction { exit.visibility = GONE } }

    init {
        setBackgroundColor(Color.BLACK)
        val size = dp(48)
        addView(exit, LayoutParams(size, size, Gravity.TOP or Gravity.END).apply { setMargins(0, dp(16), dp(16), 0) })
        reveal()
    }

    /** New content goes under the button. */
    override fun addView(child: View, index: Int, params: android.view.ViewGroup.LayoutParams) {
        super.addView(child, if (child === exit || index >= 0) index else childCount - 1, params)
        if (child !== exit) exit.bringToFront()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) reveal()
        return super.dispatchTouchEvent(event)
    }

    private fun reveal() {
        removeCallbacks(hide)
        exit.animate().cancel()
        exit.visibility = VISIBLE
        exit.alpha = 1f
        postDelayed(hide, 3_000)
    }

    /** Gives the player back: everything but the button leaves the layer. */
    fun release() {
        removeCallbacks(hide)
        for (index in childCount - 1 downTo 0) {
            val child = getChildAt(index)
            if (child !== exit) removeViewAt(index)
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density + .5f).toInt()
}

/** A 48 dp round button on a dark wash with the four corners pointing inwards, the sign for leaving fullscreen. */
private class ExitFullscreenButton(context: Context) : View(context) {
    private val wash = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt() }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onDraw(canvas: Canvas) {
        val radius = minOf(width, height) / 2f
        canvas.drawCircle(width / 2f, height / 2f, radius, wash)
        // A 24-unit symbol, 20 dp wide, in the middle.
        val unit = 20 * resources.displayMetrics.density / 24f
        val left = width / 2f - 12 * unit
        val top = height / 2f - 12 * unit
        line.strokeWidth = 2 * unit
        val corners = arrayOf(
            floatArrayOf(3f, 9f, 9f, 9f, 9f, 3f),
            floatArrayOf(15f, 3f, 15f, 9f, 21f, 9f),
            floatArrayOf(21f, 15f, 15f, 15f, 15f, 21f),
            floatArrayOf(9f, 21f, 9f, 15f, 3f, 15f),
        )
        for (c in corners) {
            canvas.drawLine(left + c[0] * unit, top + c[1] * unit, left + c[2] * unit, top + c[3] * unit, line)
            canvas.drawLine(left + c[2] * unit, top + c[3] * unit, left + c[4] * unit, top + c[5] * unit, line)
        }
    }
}
