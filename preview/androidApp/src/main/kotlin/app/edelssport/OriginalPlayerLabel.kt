package app.edelssport

import android.content.Context
import android.graphics.Color
import android.widget.TextView

// Used by the original player, whose sources are shared with the Android baseline.
internal fun Context.label(value: String, size: Int) = TextView(this).apply {
    text = value
    textSize = size.toFloat()
    setTextColor(Color.WHITE)
    gravity = android.view.Gravity.CENTER
}
