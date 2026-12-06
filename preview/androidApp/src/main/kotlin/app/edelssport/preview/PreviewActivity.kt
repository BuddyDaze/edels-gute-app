package app.edelssport.preview

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import app.edelssport.shared.BuildCheck

class PreviewActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(9, 9, 9))
            val padding = (24 * resources.displayMetrics.density).toInt()
            setPadding(padding, padding, padding, padding)
        }
        screen.addView(TextView(this).apply {
            setText(R.string.app_name)
            gravity = Gravity.CENTER
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        screen.addView(TextView(this).apply {
            text = BuildCheck.status("Android")
            gravity = Gravity.CENTER
            textSize = 20f
            setTextColor(Color.rgb(255, 219, 88))
        })
        setContentView(screen)
    }
}
