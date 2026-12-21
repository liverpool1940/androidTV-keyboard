package com.example.tvkeyboard

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Setup screen: turn the keyboard on, make it the current keyboard, and try it in a text box.
 * Plain Android views (not Compose) so D-pad focus behaves exactly like the rest of Android TV.
 */
class MainActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(64), dp(36), dp(64), dp(36))
            setBackgroundColor(Color.BLACK)
        }
        root.addView(label("TV Keyboard", 34f, Color.WHITE, bold = true))
        root.addView(label("An Apple TV-style keyboard for Android TV. Turn it on, switch to it, and it replaces the stock keyboard in every app.", 16f, GREY, top = 6))
        root.addView(button("1    Turn the keyboard on") { openKeyboardSettings() })
        root.addView(button("2    Switch to TV Keyboard") { showPicker() })
        root.addView(testField())
        status = label("", 16f, Color.WHITE, top = 20)
        root.addView(status)
        root.addView(
            label(
                "No keyboard settings on your TV? From a computer or phone on the same network:\n" +
                    "adb shell ime enable com.example.tvkeyboard/.TvImeService\n" +
                    "adb shell ime set com.example.tvkeyboard/.TvImeService",
                13f, GREY, top = 14,
            ),
        )
        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        val selected = current.startsWith("$packageName/")
        status.text = "Keyboard turned on: ${if (enabled) "yes" else "NO"}\nKeyboard in use: ${if (selected) "yes" else "NO"}"
    }

    private fun openKeyboardSettings() {
        try {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        } catch (e: Exception) {
            Toast.makeText(this, "Open Settings > Device Preferences > Keyboard", Toast.LENGTH_LONG).show()
        }
    }

    private fun showPicker() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
    }

    // ───────────── Small view helpers (focus must be obvious from across the room) ─────────────

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun pill(fill: Int, stroke: Int? = null) = GradientDrawable().apply {
        setCornerRadius(dp(14).toFloat())
        setColor(fill)
        if (stroke != null) setStroke(dp(2), stroke)
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false, top: Int = 0) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(top) }
    }

    private fun button(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        textSize = 20f
        stateListAnimator = null
        isFocusable = true
        setPadding(dp(24), dp(14), dp(24), dp(14))
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), pill(Color.WHITE))
            addState(intArrayOf(), pill(Color.argb(0x33, 255, 255, 255)))
        }
        setTextColor(
            ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
                intArrayOf(Color.parseColor("#1C1C1E"), Color.WHITE),
            ),
        )
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(16) }
    }

    private fun testField() = EditText(this).apply {
        hint = "3    Select this box, press OK, and type to test"
        setHintTextColor(Color.argb(0x99, 255, 255, 255))
        setTextColor(Color.WHITE)
        textSize = 22f
        setSingleLine(true)
        imeOptions = EditorInfo.IME_ACTION_SEARCH
        setPadding(dp(20), dp(14), dp(20), dp(14))
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), pill(Color.argb(0x22, 255, 255, 255), Color.WHITE))
            addState(intArrayOf(), pill(Color.argb(0x14, 255, 255, 255), Color.argb(0x55, 255, 255, 255)))
        }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(16) }
    }

    private companion object {
        val GREY = Color.argb(0xB3, 255, 255, 255)
    }
}
