package app.skylight

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** Opens the gallery, or the document picker, for a theme or background picture. */
class PickActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val theme = intent.getBooleanExtra("theme", false)
        try {
            startActivityForResult(ImagePick.intent(theme), 1)
        } catch (_: Exception) {
            startActivityForResult(if (theme) ImagePick.intent(true) else ImagePick.fallback(), 1)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val path = if (resultCode == RESULT_OK) ImagePick.save(this, data?.data) else ""
        Engine.picture(path)
        IslandService.instance?.onPicked(resultCode, data)
        finish()
    }
}
