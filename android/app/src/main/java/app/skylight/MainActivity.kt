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
        status = label("", 14f, 0xFFD0D4DC.toInt())
        column.addView(status)
        column.addView(button("Allow the island over other apps") { askOverlay() })
        column.addView(button("Start the island") { startIsland() })
        column.addView(button("Stop the island") { IslandService.stop(this); refresh() })
        column.addView(label("Music and notifications are asked for only when you open those cards, or from quick settings. Saying no leaves the rest of the island working.", 13f, 0xFF8A8F9A.toInt()))
        val scroll = ScrollView(this)
        scroll.addView(column)
        setContentView(scroll)
        if (intent?.getStringExtra("ask") == "bluetooth") askBluetooth()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun button(text: String, click: () -> Unit) = Button(this).apply {
        this.text = text
        gravity = Gravity.CENTER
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

    private fun askBluetooth() {
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 3)
        }
    }
}
