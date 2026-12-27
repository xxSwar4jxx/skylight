package app.skylight

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout

/** The real desktop settings window, drawn by the Rust engine. */
class SettingsActivity : Activity() {
    companion object {
        var showing = false
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var stage: StageView
    private lateinit var field: EditText
    private var typing = false

    private val tick = object : Runnable {
        override fun run() {
            stage.blit()
            val now = Engine.typing()
            if (now != typing) {
                typing = now
                field.visibility = if (now) View.VISIBLE else View.GONE
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                if (now) {
                    field.requestFocus()
                    imm.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
                } else {
                    imm.hideSoftInputFromWindow(field.windowToken, 0)
                }
            }
            if (!Engine.settingsOpen()) {
                finish()
                return
            }
            handler.postDelayed(this, 16)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showing = true
        IslandService.ensureEngine(this)
        Engine.openSettings()
        stage = StageView(this, true)
        field = EditText(this).apply {
            visibility = View.GONE
            setBackgroundColor(0)
            setTextColor(0)
            isCursorVisible = false
        }
        val root = FrameLayout(this)
        root.addView(stage, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.addView(field, FrameLayout.LayoutParams(1, 1))
        setContentView(root)
        field.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DEL -> Engine.text(true, 8)
                    KeyEvent.KEYCODE_ENTER -> Engine.text(true, 13)
                    KeyEvent.KEYCODE_ESCAPE -> Engine.key(true, 27)
                }
            }
            false
        }
        field.addTextChangedListener(object : android.text.TextWatcher {
            private var before = ""
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                before = s?.toString().orEmpty()
            }
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                val now = s?.toString().orEmpty()
                if (now.length > before.length) {
                    now.substring(before.length).forEach { Engine.text(true, it.code) }
                }
                if (now != before) {
                    field.removeTextChangedListener(this)
                    field.setText("")
                    field.addTextChangedListener(this)
                }
            }
        })
        handler.post(tick)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        showing = false
        Engine.closeSettings()
        super.onDestroy()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        IslandService.instance?.onPicked(resultCode, data)
    }
}
