package app.skylight

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings

/** Opens straight into Skylight settings. Share and permission asks land here first. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        IslandService.ensureEngine(this)
        takeShare(intent)
        val settings = Intent(this, SettingsActivity::class.java)
        intent?.getStringExtra("ask")?.let { settings.putExtra("ask", it) }
        startActivity(settings)
        finish()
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
            else if (Settings.canDrawOverlays(this)) {
                val start = Intent(this, IslandService::class.java).putExtra("shelf", text)
                if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(start) else startService(start)
            }
        }
    }
}
