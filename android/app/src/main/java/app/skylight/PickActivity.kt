package app.skylight

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** Opens the system file picker for a theme or background picture. */
class PickActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val theme = intent.getBooleanExtra("theme", false)
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = if (theme) "*/*" else "image/*"
        }
        startActivityForResult(pick, 1)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        IslandService.instance?.onPicked(resultCode, data) ?: Engine.picture("")
        finish()
    }
}
