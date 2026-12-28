package app.skylight

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File

/** The real Skylight settings, drawn by the Rust engine, filling the phone. */
class SettingsActivity : Activity() {
    companion object {
        var showing = false
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var stage: StageView
    private lateinit var field: EditText
    private lateinit var banner: TextView
    private var typing = false
    private var offer: Updates.Offer? = null
    private var quiet = 0
    private var running = false
    private var opened = false

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            val changed = stage.blit()
            drain()
            syncTyping()
            refreshBanner()
            if (!Engine.settingsOpen() && quiet > 8) {
                finish()
                return
            }
            quiet = if (changed) 0 else quiet + 1
            handler.postDelayed(this, if (quiet < 12) 16 else 240)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showing = true
        IslandService.ensureEngine(this)
        stage = StageView(this, true)
        field = EditText(this).apply {
            visibility = View.GONE
            setBackgroundColor(0)
            setTextColor(0)
            isCursorVisible = false
        }
        banner = TextView(this).apply {
            text = "Allow the island over other apps"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xFF1C1C1E.toInt())
            typeface = try { Typeface.createFromAsset(assets, "fonts/ui.ttf") } catch (_: Exception) { Typeface.SANS_SERIF }
            setPadding(24, 28, 24, 28)
            setOnClickListener { askOverlay() }
        }
        val root = FrameLayout(this)
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(banner, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        column.addView(stage, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.addView(field, FrameLayout.LayoutParams(1, 1))
        setContentView(root)
        root.setOnApplyWindowInsetsListener { view, insets ->
            val top = insets.systemWindowInsetTop
            val bottom = insets.systemWindowInsetBottom
            view.setPadding(0, top, 0, bottom)
            Engine.insets(top, bottom)
            if (!opened) {
                opened = true
                Engine.openSettings()
            }
            insets
        }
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
        handler.postDelayed({
            if (!opened) {
                opened = true
                Engine.openSettings()
            }
        }, 250)
        when (intent?.getStringExtra("ask")) {
            "bluetooth" -> askBluetooth()
            "update" -> checkUpdates()
            "calendar" -> askCalendar()
        }
    }

    override fun onResume() {
        super.onResume()
        showing = true
        running = true
        quiet = 0
        publishPhone()
        if (Settings.canDrawOverlays(this) && IslandService.instance == null) {
            IslandService.start(this)
        }
        if (opened) Engine.openSettings()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onPause() {
        running = false
        handler.removeCallbacks(tick)
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        showing = false
        Engine.closeSettings()
        super.onDestroy()
    }

    @Deprecated("Phone back gesture and button")
    override fun onBackPressed() {
        Engine.back()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == ImagePick.REQUEST) {
            val path = if (resultCode == RESULT_OK) ImagePick.save(this, data?.data) else ""
            Thread { Engine.picture(path) }.start()
            return
        }
        IslandService.instance?.onPicked(resultCode, data)
    }

    private fun syncTyping() {
        val now = Engine.typing()
        if (now == typing) return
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

    private fun refreshBanner() {
        val need = !Settings.canDrawOverlays(this)
        banner.visibility = if (need) View.VISIBLE else View.GONE
    }

    private fun publishPhone() {
        Engine.phone(Settings.canDrawOverlays(this), IslandService.instance != null)
        val metrics = resources.displayMetrics
        Engine.screen(metrics.widthPixels, metrics.heightPixels, metrics.density)
    }

    private fun drain() {
        val lines = Engine.phoneActions().lines().filter { it.isNotBlank() }
        for (line in lines) {
            when (line) {
                "android:overlay" -> askOverlay()
                "android:island" -> toggleIsland()
                "android:update-check" -> checkUpdates()
                "android:update-install" -> installUpdate()
                "android:leave" -> finish()
                "settings:open" -> {}
                "settings:close" -> {}
                else -> {}
            }
        }
        if (IslandService.instance == null) {
            for (line in Engine.actions().lines().filter { it.isNotBlank() }) {
                when (line) {
                    "picture:ask" -> pickImage(false)
                    "picture:theme" -> pickImage(true)
                }
            }
        }
    }

    private fun pickImage(theme: Boolean) {
        try {
            startActivityForResult(ImagePick.intent(theme), ImagePick.REQUEST)
        } catch (_: Exception) {
            try {
                startActivityForResult(ImagePick.fallback(), ImagePick.REQUEST)
            } catch (_: Exception) {
                Engine.picture("")
            }
        }
    }

    private fun toggleIsland() {
        if (IslandService.instance != null) {
            IslandService.stop(this)
        } else {
            if (!Settings.canDrawOverlays(this)) {
                askOverlay()
                return
            }
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
            }
            IslandService.start(this)
        }
        handler.postDelayed({ publishPhone(); Engine.openSettings() }, 300)
    }

    private fun askOverlay() {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    private fun askCalendar() {
        if (checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), 4)
        }
    }

    private fun askBluetooth() {
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 3)
        }
    }

    private fun checkUpdates() {
        Engine.updateNote("Looking at GitHub Releases…")
        offer = null
        Thread {
            val result = try {
                Updates.check(this)
            } catch (e: Exception) {
                Updates.Result.Failed(e.message ?: "Could not check for updates")
            }
            runOnUiThread {
                when (result) {
                    is Updates.Result.Current -> {
                        Engine.updateNote("This is the latest version (${result.version}).")
                        Engine.closeSettings()
                        Engine.openSettings()
                    }
                    is Updates.Result.Available -> {
                        offer = result.offer
                        Engine.updateNote("Version ${result.offer.version} is ready. Tap Update to install it.")
                    }
                    is Updates.Result.Failed -> Engine.updateNote(result.reason)
                }
            }
        }.start()
    }

    private fun installUpdate() {
        val next = offer
        if (next == null) {
            Engine.updateNote("Check for updates first.")
            return
        }
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            Engine.updateNote("Allow Skylight to install updates, then tap Update again.")
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        Engine.updateNote("Downloading ${next.version}…")
        Thread {
            try {
                val file = Updates.download(this, next)
                runOnUiThread { openInstaller(file.name) }
            } catch (e: Exception) {
                runOnUiThread { Engine.updateNote(e.message ?: "The download failed") }
            }
        }.start()
    }

    private fun openInstaller(name: String) {
        val uri = ApkProvider.uriFor(name)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Engine.updateNote("Opening the installer. Android asks before it replaces the app.")
        startActivity(intent)
    }
}
