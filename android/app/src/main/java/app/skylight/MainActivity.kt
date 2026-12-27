package app.skylight

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var updateStatus: TextView
    private var offer: Updates.Offer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val inter = try { Typeface.createFromAsset(assets, "fonts/ui.ttf") } catch (_: Exception) { Typeface.SANS_SERIF }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 72, 48, 48)
            setBackgroundColor(0xFF0B0C10.toInt())
        }
        fun label(text: String, size: Float, color: Int) = TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            typeface = inter
            setPadding(0, 12, 0, 12)
        }
        column.addView(label("Skylight", 28f, 0xFFFFFFFF.toInt()))
        column.addView(label("The island for the top of your phone.", 15f, 0xFFB0B4BE.toInt()))
        column.addView(button("Settings") {
            if (!Settings.canDrawOverlays(this)) {
                askOverlay()
                return@button
            }
            IslandService.start(this)
            startActivity(Intent(this, SettingsActivity::class.java))
        })
        status = label("", 14f, 0xFFD0D4DC.toInt())
        column.addView(status)
        column.addView(button("Allow the island over other apps") { askOverlay() })
        column.addView(button("Start the island") { startIsland() })
        column.addView(button("Stop the island") { IslandService.stop(this); refresh() })
        column.addView(button("Check for updates") { checkUpdates() })
        updateStatus = label("Updates are checked only when you ask. Nothing is installed until you tap Update.", 13f, 0xFF8A8F9A.toInt())
        column.addView(updateStatus)
        column.addView(button("Update") { installUpdate() })
        column.addView(label("Music and notifications are asked for only when you open those cards, or from quick settings. Saying no leaves the rest of the island working.", 13f, 0xFF8A8F9A.toInt()))
        val scroll = ScrollView(this)
        scroll.addView(column)
        setContentView(scroll)
        takeShare(intent)
        when (intent?.getStringExtra("ask")) {
            "bluetooth" -> askBluetooth()
            "update" -> checkUpdates()
            "calendar" -> askCalendar()
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun button(text: String, click: () -> Unit) = Button(this).apply {
        this.text = text
        gravity = Gravity.CENTER
        setTextColor(0xFFFFFFFF.toInt())
        setBackgroundColor(0xFF1C1C1E.toInt())
        typeface = try { Typeface.createFromAsset(assets, "fonts/ui.ttf") } catch (_: Exception) { Typeface.SANS_SERIF }
        setOnClickListener { click() }
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        params.topMargin = 16
        layoutParams = params
    }

    private fun refresh() {
        val overlay = Settings.canDrawOverlays(this)
        val running = IslandService.instance != null
        status.text = buildString {
            append(if (overlay) "The island may sit over other apps.\n" else "Allow the island to sit over other apps.\n")
            append(if (running) "The island is on." else "The island is off.")
        }
    }

    private fun askOverlay() {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        startActivity(intent)
    }

    private fun startIsland() {
        if (!Settings.canDrawOverlays(this)) {
            askOverlay()
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        }
        IslandService.start(this)
        refresh()
    }

    private fun takeShare(intent: Intent?) {
        val texts = mutableListOf<String>()
        intent?.getStringExtra(Intent.EXTRA_TEXT)?.let { texts += it }
        intent?.getStringArrayListExtra(Intent.EXTRA_TEXT)?.let { texts += it }
        intent?.dataString?.let { texts += it }
        if (texts.isEmpty()) return
        if (Settings.canDrawOverlays(this)) IslandService.start(this)
        texts.forEach { text ->
            if (IslandService.instance != null) Engine.shelf(text)
            else {
                val start = Intent(this, IslandService::class.java).putExtra("shelf", text)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(start) else startService(start)
            }
        }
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
        updateStatus.text = "Looking at GitHub Releases…"
        offer = null
        Thread {
            val result = try {
                Updates.check(this)
            } catch (e: Exception) {
                Updates.Result.Failed(e.message ?: "Could not check for updates")
            }
            runOnUiThread {
                when (result) {
                    is Updates.Result.Current -> updateStatus.text = "This is the latest version (${result.version})."
                    is Updates.Result.Available -> {
                        offer = result.offer
                        updateStatus.text = "Version ${result.offer.version} is ready. Tap Update to download it and open the installer."
                    }
                    is Updates.Result.Failed -> updateStatus.text = result.reason
                }
            }
        }.start()
    }

    private fun installUpdate() {
        val next = offer
        if (next == null) {
            updateStatus.text = "Check for updates first."
            return
        }
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            updateStatus.text = "Allow Skylight to install updates, then tap Update again."
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        updateStatus.text = "Downloading ${next.version}…"
        Thread {
            try {
                val file = Updates.download(this, next)
                runOnUiThread { openInstaller(file.name) }
            } catch (e: Exception) {
                runOnUiThread { updateStatus.text = e.message ?: "The download failed" }
            }
        }.start()
    }

    private fun openInstaller(name: String) {
        val uri = ApkProvider.uriFor(name)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        updateStatus.text = "Opening the installer. Android asks before it replaces the app."
        startActivity(intent)
    }
}
