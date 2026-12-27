package app.skylight

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Looks up a newer signed APK on GitHub Releases. Nothing is installed here. */
object Updates {
    data class Offer(val version: String, val apkUrl: String, val notes: String)

    fun repo(context: Context): String {
        val saved = context.getSharedPreferences("skylight", Context.MODE_PRIVATE).getString("update_repo", null)
        return saved?.takeIf { it.contains('/') } ?: BuildConfig.UPDATE_REPO
    }

    fun check(context: Context): Result {
        val current = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
        val url = URL("https://api.github.com/repos/${repo(context)}/releases/latest")
        val body = get(url) ?: return Result.Failed("Could not reach GitHub Releases")
        val json = JSONObject(body)
        val tag = json.optString("tag_name").ifEmpty { json.optString("name") }
        val version = tag.trim().removePrefix("v").removePrefix("V")
        if (version.isEmpty()) return Result.Failed("The latest release has no version")
        if (!newer(version, current)) return Result.Current(current)
        val assets = json.optJSONArray("assets") ?: return Result.Failed("The latest release has no files")
        var apk: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val name = asset.optString("name")
            if (name.endsWith(".apk", ignoreCase = true) && !name.contains("debug", ignoreCase = true)) {
                apk = asset.optString("browser_download_url")
                break
            }
        }
        if (apk.isNullOrEmpty()) return Result.Failed("The latest release has no APK")
        return Result.Available(Offer(version, apk, json.optString("body")))
    }

    fun download(context: Context, offer: Offer): File {
        val folder = File(context.cacheDir, "updates").apply { mkdirs() }
        folder.listFiles()?.forEach { it.delete() }
        val file = File(folder, "skylight-${offer.version}.apk")
        val connection = open(URL(offer.apkUrl))
        connection.inputStream.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        connection.disconnect()
        if (file.length() < 1024) {
            file.delete()
            throw IllegalStateException("The download was empty")
        }
        return file
    }

    fun newer(remote: String, local: String): Boolean {
        val a = parts(remote)
        val b = parts(local)
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return left > right
        }
        return false
    }

    private fun parts(version: String): List<Int> =
        version.split('.', '-', '+').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }

    private fun get(url: URL): String? {
        val connection = open(url)
        return try {
            if (connection.responseCode !in 200..299) null
            else connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: URL): HttpURLConnection {
        val connection = url.openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = true
        connection.connectTimeout = 15000
        connection.readTimeout = 30000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "Skylight-Android")
        return connection
    }

    sealed class Result {
        data class Current(val version: String) : Result()
        data class Available(val offer: Offer) : Result()
        data class Failed(val reason: String) : Result()
    }
}
