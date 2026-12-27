package app.skylight

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.provider.CalendarContract
import java.util.Calendar

class PhoneHub(private val context: Context) {
    data class App(val id: String, val name: String, val icon: Bitmap?, val pinned: Boolean)
    data class Clip(val text: String)
    data class ShelfItem(val text: String)
    data class DayMark(val year: Int, val month: Int, val day: Int)

    fun apps(pins: Set<String>): List<App> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val found = context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return found.mapNotNull { info ->
            val id = info.activityInfo.packageName
            if (id == context.packageName) return@mapNotNull null
            val name = info.loadLabel(context.packageManager).toString()
            val icon = drawable(info.loadIcon(context.packageManager))
            App(id, name, icon, pins.contains(id))
        }.distinctBy { it.id }.sortedWith(compareByDescending<App> { it.pinned }.thenBy { it.name.lowercase() })
    }

    fun start(id: String) {
        val launch = context.packageManager.getLaunchIntentForPackage(id) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
    }

    fun clipboard(): List<Clip> {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return emptyList()
        if (clip.description?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) != true &&
            clip.description?.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML) != true
        ) {
            val text = clip.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
            return if (text.isBlank()) emptyList() else listOf(Clip(text))
        }
        val text = clip.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        return if (text.isBlank()) emptyList() else listOf(Clip(text))
    }

    fun copy(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("Skylight", text))
    }

    fun nextEvent(allowed: Boolean): String {
        if (!allowed) return ""
        val start = Calendar.getInstance()
        val end = start.clone() as Calendar
        end.add(Calendar.DAY_OF_YEAR, 14)
        return try {
            context.contentResolver.query(
                CalendarContract.Instances.CONTENT_URI.buildUpon()
                    .appendPath(start.timeInMillis.toString())
                    .appendPath(end.timeInMillis.toString())
                    .build(),
                arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN),
                null, null, CalendarContract.Instances.BEGIN + " ASC",
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use ""
                val title = cursor.getString(0).orEmpty()
                val at = Calendar.getInstance().apply { timeInMillis = cursor.getLong(1) }
                val whenText = java.text.SimpleDateFormat("EEE d  HH:mm", java.util.Locale.getDefault()).format(at.time)
                if (title.isBlank()) whenText else "$whenText  $title"
            }.orEmpty()
        } catch (_: SecurityException) {
            ""
        }
    }

    fun monthMarks(year: Int, month: Int, allowed: Boolean): Set<Int> {
        if (!allowed) return emptySet()
        val start = Calendar.getInstance().apply {
            set(year, month, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = start.clone() as Calendar
        end.add(Calendar.MONTH, 1)
        val days = mutableSetOf<Int>()
        return try {
            context.contentResolver.query(
                CalendarContract.Instances.CONTENT_URI.buildUpon()
                    .appendPath(start.timeInMillis.toString())
                    .appendPath(end.timeInMillis.toString())
                    .build(),
                arrayOf(CalendarContract.Instances.BEGIN),
                null, null, null,
            )?.use { cursor ->
                val col = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                while (cursor.moveToNext()) {
                    val at = Calendar.getInstance().apply { timeInMillis = cursor.getLong(col) }
                    if (at.get(Calendar.YEAR) == year && at.get(Calendar.MONTH) == month) {
                        days += at.get(Calendar.DAY_OF_MONTH)
                    }
                }
                days
            } ?: emptySet()
        } catch (_: SecurityException) {
            emptySet()
        }
    }

    private fun drawable(icon: android.graphics.drawable.Drawable?): Bitmap? {
        if (icon == null) return null
        if (icon is BitmapDrawable && icon.bitmap != null) return icon.bitmap
        val w = icon.intrinsicWidth.coerceAtLeast(1)
        val h = icon.intrinsicHeight.coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        icon.setBounds(0, 0, w, h)
        icon.draw(canvas)
        return bmp
    }
}
