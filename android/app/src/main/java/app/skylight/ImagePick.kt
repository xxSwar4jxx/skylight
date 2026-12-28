package app.skylight

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File

/** Gallery / photo picker for a theme picture. No storage permission. */
object ImagePick {
    const val REQUEST = 71

    fun intent(themeFile: Boolean): Intent {
        if (themeFile) {
            return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
        }
        if (Build.VERSION.SDK_INT >= 33) {
            return Intent(MediaStore.ACTION_PICK_IMAGES).apply { type = "image/*" }
        }
        val gallery = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply {
            type = "image/*"
        }
        return gallery
    }

    fun fallback(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = "image/*"
    }

    fun save(activity: Activity, uri: Uri?): String {
        if (uri == null) return ""
        return try {
            val dir = File(activity.filesDir, "themes").apply { mkdirs() }
            val mime = activity.contentResolver.getType(uri).orEmpty()
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                mime.contains("gif") -> "gif"
                else -> "jpg"
            }
            val dest = File(dir, "imported_${System.currentTimeMillis()}.$ext")
            activity.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { input.copyTo(it) }
            } ?: return ""
            dest.absolutePath
        } catch (_: Exception) {
            ""
        }
    }
}
