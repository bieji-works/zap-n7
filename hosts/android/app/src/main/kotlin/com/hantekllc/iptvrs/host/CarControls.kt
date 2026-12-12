package com.hantekllc.iptvrs.host

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.longbridge.nsh.NshView
import dev.nshtv.RemoteKeys
import kotlin.math.roundToInt

/** Reserve a separate row for touch controls while keeping the native video surface mounted. */
internal class CarControls(
    context: Context,
    private val content: NshView,
    initiallyCollapsed: Boolean,
    channel: (PipButton) -> Unit,
    private val fullscreenChanged: () -> Unit,
    about: () -> Unit,
    back: () -> Unit,
) : FrameLayout(context) {
    var collapsed = initiallyCollapsed
        private set

    private val strip = HorizontalScrollView(context)
    private val expand = button(R.string.car_expand) { showControls(true) }

    init {
        setBackgroundColor(Color.rgb(15, 17, 23))
        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        addView(column, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        column.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        fun add(label: Int, action: () -> Unit) {
            row.addView(button(label, action), LinearLayout.LayoutParams(WRAP_CONTENT, dp(52), 1f).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            })
        }
        add(R.string.car_back, back)
        add(R.string.car_guide) { press(KeyEvent.KEYCODE_GUIDE) }
        add(R.string.car_previous) { channel(PipButton.PREVIOUS) }
        add(R.string.car_play_pause) { press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        add(R.string.car_next) { channel(PipButton.NEXT) }
        add(R.string.car_collapse) { showControls(false) }
        add(R.string.car_about, about)
        strip.isFillViewport = true
        strip.isHorizontalScrollBarEnabled = false
        strip.addView(row)
        column.addView(strip, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(expand, LayoutParams(WRAP_CONTENT, dp(48), Gravity.END or Gravity.BOTTOM).apply {
            marginEnd = dp(8)
            bottomMargin = dp(4)
        })
        showControls(!initiallyCollapsed)
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }
    }

    private fun showControls(visible: Boolean) {
        collapsed = !visible
        strip.visibility = if (visible) View.VISIBLE else View.GONE
        expand.visibility = if (visible) View.GONE else View.VISIBLE
        fullscreenChanged()
    }

    private fun button(label: Int, click: () -> Unit) = Button(context).apply {
        setText(label)
        isAllCaps = false
        isSingleLine = true
        textSize = 18f
        minWidth = dp(72)
        setPadding(dp(12), 0, dp(12), 0)
        setTextColor(Color.WHITE)
        val shape = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(if (label == R.string.car_play_pause) Color.rgb(122, 58, 26) else Color.rgb(41, 44, 53))
        }
        background = RippleDrawable(ColorStateList.valueOf(0x55ffffff), shape, null)
        setOnClickListener { click() }
    }

    private fun press(code: Int) {
        val down = SystemClock.uptimeMillis()
        for (action in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            val event = KeyEvent(down, SystemClock.uptimeMillis(), action, code, 0, 0,
                android.view.KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD)
            content.dispatchKeyEvent(RemoteKeys.translate(event))
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
