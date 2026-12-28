package app.skylight

object Engine {
    init {
        System.loadLibrary("skylight_android")
    }

    external fun start(files: String, locale: String, width: Int, height: Int, density: Float)
    external fun screen(width: Int, height: Int, density: Float)
    external fun pointer(settings: Boolean, kind: Int, x: Float, y: Float)
    external fun wheel(settings: Boolean, delta: Float, sideways: Boolean)
    external fun text(settings: Boolean, unit: Int)
    external fun key(settings: Boolean, key: Int)
    external fun openSettings()
    external fun closeSettings()
    external fun frame(settings: Boolean): ByteArray?
    external fun frameSize(settings: Boolean): IntArray
    external fun frameGen(settings: Boolean): Long
    external fun blit(settings: Boolean, bitmap: android.graphics.Bitmap): Long
    external fun settingsView(width: Int, height: Int)
    external fun back()
    external fun hit(): IntArray
    external fun typing(): Boolean
    external fun settingsOpen(): Boolean
    external fun shown(): Boolean
    external fun actions(): String
    external fun phoneActions(): String
    external fun setMedia(
        title: String,
        artist: String,
        app: String,
        playing: Boolean,
        position: Float,
        length: Float,
        art: ByteArray?,
        width: Int,
        height: Int,
        live: Boolean,
    )
    external fun setApps(ids: String, names: String)
    external fun setAppIcon(id: String, png: ByteArray)
    external fun setBattery(plugged: Boolean, percent: Int, saver: Boolean)
    external fun setVolume(level: Float)
    external fun setClipboard(text: String)
    external fun setCalendar(marks: IntArray)
    external fun notice(id: String, title: String, body: String, icon: ByteArray?, width: Int, height: Int)
    external fun device(name: String, on: Boolean, percent: Int)
    external fun shelf(text: String)
    external fun picture(path: String)
    external fun pause(on: Boolean)
    external fun insets(top: Int, bottom: Int)
    external fun phone(overlay: Boolean, island: Boolean)
    external fun updateNote(note: String)
}
