package app.skylight

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.CalendarContract
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Calendar
import java.util.Locale

class IslandService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var windows: WindowManager
    private lateinit var media: MediaHub
    private lateinit var phone: PhoneHub
    private var visual: StageView? = null
    private var touch: StageView? = null
    private var field: EditText? = null
    private var visualParams: WindowManager.LayoutParams? = null
    private var touchParams: WindowManager.LayoutParams? = null
    private var fieldParams: WindowManager.LayoutParams? = null
    private var lastApps = 0L
    private var lastCalendar = 0L
    private var typing = false
    private var picking = false
    private var screenOn = true
    private var quiet = 0
    private var lastPulse = 0L
    private var lastDevices = 0L
    private var lastMediaKey = ""

    private val tick = object : Runnable {
        override fun run() {
            if (!screenOn) return
            val now = System.currentTimeMillis()
            if (now - lastPulse > 1000) {
                lastPulse = now
                pulse()
            }
            val changed = blit()
            drain()
            quiet = if (changed) 0 else quiet + 1
            handler.postDelayed(this, if (quiet < 8) 16 else 250)
        }
    }

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn = false
                    handler.removeCallbacks(tick)
                    Engine.pause(true)
                    visual?.visibility = View.GONE
                    touch?.visibility = View.GONE
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    screenOn = true
                    Engine.pause(false)
                    quiet = 0
                    handler.removeCallbacks(tick)
                    handler.post(tick)
                }
            }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> readBattery(intent)
                BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val device = if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val name = try { device?.name } catch (_: SecurityException) { null } ?: "Bluetooth"
                    val on = intent.action == BluetoothDevice.ACTION_ACL_CONNECTED
                    val level = batteryOf(device)
                    Engine.device(name, on, level)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        windows = getSystemService(WINDOW_SERVICE) as WindowManager
        media = MediaHub(this)
        phone = PhoneHub(this)
        startForeground(7, notice())
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        ensureEngine(this)
        visual = StageView(this, false)
        touch = StageView(this, false).apply {
            onLongPress = { Engine.openSettings() }
        }
        field = EditText(this).apply {
            visibility = View.GONE
            setBackgroundColor(0)
            setTextColor(0)
            isCursorVisible = false
        }
        visualParams = overlayParams(false)
        touchParams = overlayParams(true)
        fieldParams = overlayParams(true).apply {
            width = 1
            height = 1
        }
        windows.addView(visual, visualParams)
        windows.addView(touch, touchParams)
        windows.addView(field, fieldParams)
        field?.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DEL -> Engine.text(false, 8)
                    KeyEvent.KEYCODE_ENTER -> Engine.text(false, 13)
                    KeyEvent.KEYCODE_ESCAPE -> Engine.key(false, 27)
                }
            }
            false
        }
        field?.addTextChangedListener(object : android.text.TextWatcher {
            private var before = ""
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                before = s?.toString().orEmpty()
            }
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                val now = s?.toString().orEmpty()
                if (now.length > before.length) {
                    now.substring(before.length).forEach { Engine.text(false, it.code) }
                }
                if (now != before) {
                    field?.removeTextChangedListener(this)
                    field?.setText("")
                    field?.addTextChangedListener(this)
                }
            }
        })
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        registerReceiver(receiver, filter)
        registerReceiver(screen, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        })
        handler.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        intent?.getStringExtra("shelf")?.let { Engine.shelf(it) }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        try { unregisterReceiver(screen) } catch (_: Exception) {}
        Engine.pause(false)
        listOf(visual, touch, field).forEach { view ->
            view?.let { try { windows.removeView(it) } catch (_: Exception) {} }
        }
        instance = null
        super.onDestroy()
    }

    fun onListener(on: Boolean) {
        handler.post { pulse() }
        if (!on) return
    }

    fun onNotice(app: String, title: String, body: String, pkg: String) {
        handler.post {
            val icon = try {
                val drawable = packageManager.getApplicationIcon(pkg)
                val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                drawable.setBounds(0, 0, 64, 64)
                drawable.draw(canvas)
                rgba(bmp)
            } catch (_: Exception) {
                null
            }
            Engine.notice(pkg, title.ifEmpty { app }, body, icon, if (icon == null) 0 else 64, if (icon == null) 0 else 64)
        }
    }

    fun onPicked(resultCode: Int, data: Intent?) {
        picking = false
        val uri = data?.data
        if (resultCode != android.app.Activity.RESULT_OK || uri == null) {
            Engine.picture("")
            return
        }
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {}
        val dest = File(filesDir, "picked-${System.currentTimeMillis()}")
        contentResolver.openInputStream(uri)?.use { input -> dest.outputStream().use { input.copyTo(it) } }
        Engine.picture(dest.absolutePath)
    }

    private var lastScreen = 0

    private fun pulse() {
        val metrics = resources.displayMetrics
        val screenKey = metrics.widthPixels * 31 + metrics.heightPixels
        if (screenKey != lastScreen) {
            lastScreen = screenKey
            Engine.screen(metrics.widthPixels, metrics.heightPixels, metrics.density)
        }
        val now = media.read(listener != null)
        val key = "${now.title}|${now.artist}|${now.player}|${now.playing}|${now.live}|${now.art?.width}|${now.art?.height}"
        val art = if (key != lastMediaKey) now.art else null
        if (key != lastMediaKey) lastMediaKey = key
        val pixels = art?.let { rgba(it) }
        Engine.setMedia(
            now.title, now.artist, now.player, now.playing, now.position.toFloat(), now.length.toFloat(),
            pixels, art?.width ?: 0, art?.height ?: 0, now.live,
        )
        Engine.setVolume(media.volume())
        val clip = try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            val primary = cm.primaryClip
            if (primary != null && primary.itemCount > 0) primary.getItemAt(0).coerceToText(this).toString() else ""
        } catch (_: Exception) {
            ""
        }
        Engine.setClipboard(clip)
        val clock = System.currentTimeMillis()
        if (clock - lastApps > 15_000) {
            lastApps = clock
            sendApps()
        }
        if (clock - lastCalendar > 30_000) {
            lastCalendar = clock
            sendCalendar()
        }
        if (clock - lastDevices > 5_000) {
            lastDevices = clock
            connectedDevices()
        }
    }

    private fun blit(): Boolean {
        val view = visual ?: return false
        val changed = view.blit()
        val size = Engine.frameSize(false)
        val canvasW = size.getOrElse(0) { 0 }
        val hit = Engine.hit()
        val touchView = touch ?: return changed
        val params = touchParams ?: return changed
        val visualBox = visualParams ?: return changed
        val shown = Engine.shown() && hit.getOrElse(2) { 0 } > 0 && hit.getOrElse(3) { 0 } > 0
        touchView.visibility = if (shown) View.VISIBLE else View.GONE
        view.visibility = if (Engine.shown()) View.VISIBLE else View.GONE
        if (shown && canvasW > 0) {
            val metrics = resources.displayMetrics
            val left = ((metrics.widthPixels - canvasW) / 2) + hit[0]
            val width = hit[2].coerceAtLeast(1)
            val height = hit[3].coerceAtLeast(1)
            if (visualBox.x != left || visualBox.y != hit[1] || visualBox.width != width || visualBox.height != height) {
                visualBox.gravity = Gravity.TOP or Gravity.START
                visualBox.x = left
                visualBox.y = hit[1]
                visualBox.width = width
                visualBox.height = height
                view.crop = true
                view.originX = hit[0]
                view.originY = hit[1]
                try { windows.updateViewLayout(view, visualBox) } catch (_: Exception) {}
            }
            if (params.x != left || params.y != hit[1] || params.width != width || params.height != height) {
                params.gravity = Gravity.TOP or Gravity.START
                params.x = left
                params.y = hit[1]
                params.width = width
                params.height = height
                touchView.crop = true
                touchView.originX = hit[0]
                touchView.originY = hit[1]
                try { windows.updateViewLayout(touchView, params) } catch (_: Exception) {}
            }
        }
        val nowTyping = Engine.typing() && !Engine.settingsOpen()
        if (nowTyping != typing) {
            typing = nowTyping
            val edit = field ?: return changed
            edit.visibility = if (nowTyping) View.VISIBLE else View.GONE
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            if (nowTyping) {
                edit.requestFocus()
                imm.showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT)
            } else {
                imm.hideSoftInputFromWindow(edit.windowToken, 0)
            }
        }
        if (Engine.settingsOpen() && SettingsActivity.showing.not()) {
            val intent = Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }
        return changed
    }

    private fun drain() {
        val lines = Engine.actions().lines().filter { it.isNotBlank() }
        for (line in lines) {
            when {
                line == "media:toggle" -> media.toggle()
                line == "media:next" -> media.next()
                line == "media:prev" -> media.prev()
                line.startsWith("media:seek:") -> {
                    val seconds = line.removePrefix("media:seek:").toDoubleOrNull() ?: continue
                    val length = media.read(listener != null).length
                    if (length > 0) media.seek((seconds / length).toFloat(), length)
                }
                line.startsWith("volume:") -> media.setVolume(line.removePrefix("volume:").toFloatOrNull() ?: continue)
                line.startsWith("copy:") -> phone.copy(line.removePrefix("copy:"))
                line.startsWith("launch:") -> phone.start(line.removePrefix("launch:"))
                line.startsWith("web:") -> {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(line.removePrefix("web:"))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try { startActivity(intent) } catch (_: Exception) {}
                }
                line == "settings:open" -> {
                    if (!SettingsActivity.showing) {
                        startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
                line == "notices:watch" -> askListener()
                line == "picture:ask" || line == "picture:theme" -> pick(line == "picture:theme")
                line.startsWith("settings-page:") -> openSystem(line.removePrefix("settings-page:"))
                line.startsWith("install:") -> {
                    val file = File(line.removePrefix("install:"))
                    if (file.exists()) {
                        val uri = ApkProvider.uriFor(file.name)
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        try { startActivity(intent) } catch (_: Exception) {}
                    }
                }
            }
        }
    }

    private fun sendApps() {
        val apps = phone.apps(emptySet())
        Engine.setApps(apps.joinToString("\n") { it.id }, apps.joinToString("\n") { it.name })
        for (app in apps) {
            val icon = app.icon ?: continue
            val png = ByteArrayOutputStream()
            icon.compress(Bitmap.CompressFormat.PNG, 100, png)
            Engine.setAppIcon(app.id, png.toByteArray())
        }
    }

    private fun sendCalendar() {
        if (checkSelfPermission(android.Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return
        val start = Calendar.getInstance()
        val end = start.clone() as Calendar
        end.add(Calendar.MONTH, 2)
        val marks = mutableListOf<Int>()
        try {
            contentResolver.query(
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
                    marks += at.get(Calendar.YEAR)
                    marks += at.get(Calendar.MONTH) + 1
                    marks += at.get(Calendar.DAY_OF_MONTH)
                }
            }
        } catch (_: SecurityException) {
        }
        Engine.setCalendar(marks.toIntArray())
    }

    private fun connectedDevices() {
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        try {
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return
            adapter.bondedDevices?.forEach { device ->
                val connected = try {
                    device.javaClass.getMethod("isConnected").invoke(device) as? Boolean ?: false
                } catch (_: Exception) {
                    false
                }
                if (connected) {
                    val name = try { device.name } catch (_: SecurityException) { null } ?: return@forEach
                    Engine.device(name, true, batteryOf(device))
                }
            }
        } catch (_: SecurityException) {
        }
    }

    private fun batteryOf(device: BluetoothDevice?): Int {
        if (device == null) return -1
        return try {
            device.javaClass.getMethod("getBatteryLevel").invoke(device) as? Int ?: -1
        } catch (_: Exception) {
            -1
        }
    }

    private fun readBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val saver = (getSystemService(POWER_SERVICE) as PowerManager).isPowerSaveMode
        if (level >= 0) Engine.setBattery(plugged, (level * 100) / scale, saver)
    }

    private fun askListener() {
        if (listener != null) return
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { startActivity(intent) } catch (_: Exception) {}
    }

    private fun pick(theme: Boolean) {
        if (picking) return
        picking = true
        val intent = Intent(this, PickActivity::class.java).apply {
            putExtra("theme", theme)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            picking = false
            Engine.picture("")
        }
    }

    private fun openSystem(page: String) {
        val action = when (page) {
            "power" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        try { startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }

    private fun overlayParams(touchable: Boolean): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
    }

    private fun notice(): Notification {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Skylight", NotificationManager.IMPORTANCE_MIN))
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        return builder.setContentTitle("Skylight").setContentText("The island is on").setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(open).setOngoing(true).build()
    }

    private fun rgba(bitmap: Bitmap): ByteArray {
        val copy = if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap else bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val out = ByteArray(copy.width * copy.height * 4)
        val buffer = ByteBufferWrap(out)
        copy.copyPixelsToBuffer(buffer)
        // Android ARGB_8888 memory is BGRA; the engine wants RGBA.
        var i = 0
        while (i < out.size) {
            val b = out[i]
            out[i] = out[i + 2]
            out[i + 2] = b
            i += 4
        }
        return out
    }

    companion object {
        const val STOP = "app.skylight.STOP"
        private const val CHANNEL = "island"
        var instance: IslandService? = null
        var listener: NoticeListener? = null

        fun start(context: Context) {
            val intent = Intent(context, IslandService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, IslandService::class.java))
        }

        fun ensureEngine(context: Context) {
            val metrics = context.resources.displayMetrics
            Engine.start(
                context.filesDir.absolutePath,
                Locale.getDefault().toLanguageTag(),
                metrics.widthPixels,
                metrics.heightPixels,
                metrics.density,
            )
        }
    }
}

private fun ByteBufferWrap(bytes: ByteArray) = java.nio.ByteBuffer.wrap(bytes)
