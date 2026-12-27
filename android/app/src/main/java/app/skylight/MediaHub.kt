package app.skylight

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock

class MediaHub(private val context: Context) {
    data class Now(
        val title: String = "",
        val artist: String = "",
        val playing: Boolean = false,
        val position: Double = 0.0,
        val length: Double = 0.0,
        val art: Bitmap? = null,
        val player: String = "",
        val live: Boolean = false,
    )

    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var controller: MediaController? = null

    fun read(listener: Boolean): Now {
        if (!listener) return Now()
        return try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val sessions = manager.getActiveSessions(ComponentName(context, NoticeListener::class.java))
            val next = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: sessions.firstOrNull()
            controller = next
            if (next == null) return Now()
            val meta = next.metadata
            val state = next.playbackState
            val playing = state?.state == PlaybackState.STATE_PLAYING
            val length = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L) / 1000.0
            var position = (state?.position ?: 0L) / 1000.0
            if (playing && state != null) {
                val extra = (SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) / 1000.0
                position += extra * state.playbackSpeed
            }
            val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            val app = try {
                context.packageManager.getApplicationLabel(
                    context.packageManager.getApplicationInfo(next.packageName, 0)
                ).toString()
            } catch (_: Exception) {
                next.packageName
            }
            Now(
                title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
                playing = playing,
                position = position.coerceAtLeast(0.0),
                length = length.coerceAtLeast(0.0),
                art = art,
                player = app,
                live = playing || !meta?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrEmpty(),
            )
        } catch (_: SecurityException) {
            Now()
        }
    }

    fun toggle() {
        val c = controller ?: return
        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        if (playing) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() {
        controller?.transportControls?.skipToNext()
    }

    fun prev() {
        controller?.transportControls?.skipToPrevious()
    }

    fun seek(part: Float, length: Double) {
        if (length <= 0) return
        controller?.transportControls?.seekTo((part * length * 1000).toLong())
    }

    fun volume(): Float {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()
    }

    fun setVolume(part: Float) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (part * max).toInt().coerceIn(0, max), 0)
    }

    fun openPlayer() {
        controller?.sessionActivity?.send()
    }
}
