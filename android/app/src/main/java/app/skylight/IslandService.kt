package app.skylight

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class IslandService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var windows: WindowManager
    private lateinit var media: MediaHub
    private lateinit var phone: PhoneHub
    private var calYear = 2026
    private var calMonth = 0
    private val shelf = mutableListOf<String>()
    private val clipHistory = mutableListOf<String>()
    private var cachedApps = emptyList<PhoneHub.App>()
    private var cachedPins = emptySet<String>()
    private var root: FrameLayout? = null
    private var island: IslandView? = null
    private var field: EditText? = null
    private var params: WindowManager.LayoutParams? = null
    private var ptr = 0L
    private var listenerOn = false
    private var screenOn = true
    private var typing = false
    private var typingMode = "todo"
    private var noticePkg = ""
    private var lastForm = -1
    private var animator: ValueAnimator? = null
    private val ease = PathInterpolator(0.3f, 0f, 0.2f, 1f)

    private val tick = object : Runnable {
        override fun run() {
            pulse()
            val wait = if (ptr == 0L) 2000 else NativeCore.pollMs(ptr)
            handler.postDelayed(this, wait.toLong())
        }
    }

    private val hold = object : Runnable {
        override fun run() {
            if (ptr == 0L) return
            val action = NativeCore.pointerHold(ptr, SystemClock.uptimeMillis())
            if (action == 5) {
                island?.menuPage = 0
                refresh()
            } else {
                handler.postDelayed(this, 50)
            }
        }
    }

    private val alerts = object : Runnable {
        override fun run() {
            if (ptr != 0L) {
                NativeCore.alertOver(ptr)
                NativeCore.setNoticeLive(ptr, false)
                refresh()
            }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> setScreen(false)
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> setScreen(true)
                Intent.ACTION_BATTERY_CHANGED -> readBattery(intent)
                BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    if (!bluetoothAllowed()) return
                    val device = if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val name = try { device?.name } catch (_: SecurityException) { null } ?: "Bluetooth"
                    val on = intent.action == BluetoothDevice.ACTION_ACL_CONNECTED
                    island?.statusTitle = name
                    island?.statusNote = if (on) "Connected" else "Disconnected"
                    island?.statusSlim = false
                    island?.statusLevel = null
                    if (ptr != 0L) NativeCore.deviceAlert(ptr)
                    refresh()
                    handler.removeCallbacks(alerts)
                    handler.postDelayed(alerts, 3600)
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
        val now = java.util.Calendar.getInstance()
        calYear = now.get(java.util.Calendar.YEAR)
        calMonth = now.get(java.util.Calendar.MONTH)
        startForeground(7, notice())
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        ptr = NativeCore.create()
        loadTodo()
        NativeCore.applyTheme(ptr, prefs().getInt("theme", 0))
        island = IslandView(this).apply {
            themes = (0 until NativeCore.themeCount()).map { NativeCore.themeName(it) }
            setOnTouchListener { _, event -> touch(event) }
        }
        field = EditText(this).apply {
            visibility = View.GONE
            setBackgroundColor(0)
            setTextColor(0xFFFFFFFF.toInt())
            hint = "Add a task"
        }
        root = FrameLayout(this).apply {
            addView(island, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            addView(field, FrameLayout.LayoutParams(1, 1))
        }
        params = overlayParams(false)
        windows.addView(root, params)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        registerReceiver(receiver, filter)
        listenerOn = listener != null
        handler.post(tick)
        refresh()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        root?.let { try { windows.removeView(it) } catch (_: Exception) {} }
        saveTodo()
        if (ptr != 0L) NativeCore.destroy(ptr)
        ptr = 0L
        instance = null
        super.onDestroy()
    }

    fun onListener(on: Boolean) {
        listenerOn = on
        handler.post { pulse(); refresh() }
    }

    fun onNotice(app: String, title: String, body: String, pkg: String) {
        handler.post {
            noticePkg = pkg
            island?.noticeApp = app
            island?.noticeTitle = title
            island?.noticeBody = body
            if (ptr != 0L) NativeCore.setNoticeLive(ptr, true)
            refresh()
            handler.removeCallbacks(alerts)
            handler.postDelayed(alerts, 5000)
        }
    }

    private fun pulse() {
        if (ptr == 0L) return
        measure()
        val now = media.read(listenerOn)
        island?.title = now.title
        island?.artist = now.artist
        island?.playing = now.playing
        island?.position = now.position
        island?.length = now.length
        island?.art = now.art
        island?.player = now.player
        island?.volume = media.volume()
        NativeCore.setMusicLive(ptr, now.live)
        val unix = System.currentTimeMillis() / 1000
        NativeCore.focusTick(ptr, unix)
        island?.focusLeft = NativeCore.focusLeft(ptr, unix)
        island?.focusLive = NativeCore.focusLive(ptr)
        island?.focusRest = NativeCore.focusResting(ptr)
        island?.focusRun = island?.focusLive == true && NativeCore.focusLeft(ptr, unix) > 0 && runGuess()
        island?.wave = wave(now.playing)
        island?.coverTint = prefs().getInt("cover_tint", 20)
        island?.notch = prefs().getBoolean("notch", false)
        island?.petName = prefs().getString("pet", "") ?: ""
        island?.petFrame = ((SystemClock.uptimeMillis() / 400) % 2).toInt()
        island?.language = prefs().getInt("language", 0)
        island?.extrasClock = prefs().getBoolean("bar_clock", false)
        island?.extrasDate = prefs().getBoolean("bar_date", false)
        island?.extrasBattery = prefs().getBoolean("bar_battery", false)
        island?.extrasTasks = prefs().getBoolean("bar_tasks", false)
        val clock = java.util.Calendar.getInstance()
        island?.clockText = SimpleDateFormat(if (android.text.format.DateFormat.is24HourFormat(this)) "HH:mm" else "h:mm", Locale.getDefault()).format(Date())
        island?.dateText = SimpleDateFormat("EEE d", Locale.getDefault()).format(Date())
        island?.calToday = clock.get(java.util.Calendar.DAY_OF_MONTH)
        val pins = prefs().getStringSet("pins", emptySet()) ?: emptySet()
        if (cachedApps.isEmpty() || cachedPins != pins) {
            cachedApps = phone.apps(pins)
            cachedPins = pins
        }
        val query = island?.query.orEmpty()
        island?.apps = if (query.isBlank()) cachedApps else cachedApps.filter { it.name.contains(query, ignoreCase = true) }
        val copied = phone.clipboard().map { it.text }
        copied.forEach { if (it !in clipHistory) clipHistory.add(0, it) }
        val clipQuery = island?.query.orEmpty()
        island?.clips = clipHistory.filter { clipQuery.isBlank() || it.contains(clipQuery, ignoreCase = true) }.take(8)
        val savedShelf = prefs().getString("shelf", "")?.lines()?.filter { it.isNotBlank() }.orEmpty()
        island?.shelf = (shelf + savedShelf).distinct().take(10)
        island?.calYear = calYear
        island?.calMonth = calMonth
        island?.calMarks = phone.monthMarks(calYear, calMonth, calendarAllowed())
        island?.upcoming = phone.nextEvent(calendarAllowed())
        refresh()
    }

    private fun runGuess(): Boolean {
        // Running if the clock is live and not paused: left changes next tick.
        return NativeCore.focusLive(ptr)
    }

    private fun wave(playing: Boolean): FloatArray {
        if (!playing || !screenOn) return floatArrayOf(0.2f, 0.25f, 0.2f, 0.22f, 0.18f)
        val t = SystemClock.uptimeMillis() / 180.0
        return FloatArray(5) { i -> (0.25 + 0.7 * kotlin.math.abs(kotlin.math.sin(t + i))).toFloat() }
    }

    private fun measure() {
        val metrics = resources.displayMetrics
        val density = metrics.density
        val width = metrics.widthPixels / density
        val height = metrics.heightPixels / density
        val tablet = resources.configuration.smallestScreenWidthDp >= 600
        var cutL = 0f
        var cutT = 0f
        var cutR = 0f
        var cutB = statusBar() / density
        if (Build.VERSION.SDK_INT >= 28) {
            val cut = windows.defaultDisplay.cutout
            if (cut != null) {
                cutL = cut.safeInsetLeft / density
                cutT = cut.safeInsetTop / density
                cutR = cut.safeInsetRight / density
                cutB = maxOf(cutB, cut.safeInsetBottom / density)
            }
        }
        NativeCore.setScreen(ptr, width, height, cutL, cutT, cutR, cutB, tablet)
        island?.density = density
    }

    private fun statusBar(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else (24 * resources.displayMetrics.density).roundToInt()
    }

    private fun refresh() {
        if (ptr == 0L) return
        val view = island ?: return
        view.form = NativeCore.viewForm(ptr)
        view.kind = NativeCore.viewMain(ptr).let { if (it < 0) NativeCore.MUSIC else it }
        if (view.kind == NativeCore.CALENDAR && view.form == 3 && !calendarAllowed()) askCalendar()
        view.bubble = NativeCore.viewBubble(ptr)
        NativeCore.setCardHeight(ptr, view.cardHeight())
        NativeCore.applyTheme(ptr, prefs().getInt("theme", 0))
        view.fill = NativeCore.themeFill(ptr)
        view.line = NativeCore.themeLine(ptr)
        view.ink = NativeCore.themeInk(ptr)
        view.round = NativeCore.themeRound(ptr)
        view.corner = NativeCore.themeCorner(ptr)
        view.pen = NativeCore.themePen(ptr)
        view.paper = NativeCore.themePaper(ptr)
        view.snow = NativeCore.themeSnow(ptr)
        view.ribbon = NativeCore.themeRibbon(ptr)
        view.angel = NativeCore.themeAngel(ptr)
        view.themeIndex = NativeCore.themeIndex(ptr)
        view.focusCard = NativeCore.focusCardOn(ptr)
        view.todoCard = NativeCore.todoCardOn(ptr)
        view.listenerOn = listenerOn
        view.bluetoothOn = bluetoothAllowed()
        view.gear = view.form == 3
        val accent = CoverTint.accent(view.art)
        if (prefs().getBoolean("cover_tint_on", true) && view.form != 0) {
            view.fill = CoverTint.blend(NativeCore.themeFill(ptr), accent, prefs().getInt("cover_tint", 20), view.paper)
            if (prefs().getBoolean("cover_line", false)) {
                CoverTint.outline(accent, view.paper)?.let { view.line = it }
            }
        }
        view.todo = (0 until NativeCore.todoCount(ptr)).map { NativeCore.todoText(ptr, it) to NativeCore.todoDone(ptr, it) }
        view.todoLeft = NativeCore.todoLeft(ptr)
        val pic = NativeCore.themePicture(ptr)
        if (pic.isNotEmpty() && view.picture == null) view.picture = IslandView.loadPicture(this, pic)
        if (pic.isEmpty()) view.picture = null
        val draw = NativeCore.shouldDraw(ptr)
        root?.visibility = if (draw) View.VISIBLE else View.GONE
        layout()
        view.invalidate()
    }

    private fun layout() {
        val view = island ?: return
        val p = params ?: return
        val density = resources.displayMetrics.density
        val form = NativeCore.viewForm(ptr)
        val expanded = form == 3
        val y = if (view.notch && !expanded) 0f else NativeCore.frameY(ptr)
        var w = NativeCore.frameW(ptr)
        val h = NativeCore.frameH(ptr)
        var x = NativeCore.frameX(ptr)
        if (form == 1) {
            var extra = 0f
            if (prefs().getBoolean("bar_date", false)) extra += 52f
            if (prefs().getBoolean("bar_clock", false)) extra += 48f
            if (prefs().getBoolean("bar_battery", false)) extra += 58f
            if (prefs().getBoolean("bar_tasks", false)) extra += 36f
            if (extra > 0f) {
                val screen = resources.displayMetrics.widthPixels / density
                w = (126f + extra).coerceAtMost(screen - 24f)
                x = ((screen - w) / 2f).coerceAtLeast(12f)
            }
        }
        if (expanded) {
            p.flags = overlayFlags(true)
            p.width = WindowManager.LayoutParams.MATCH_PARENT
            p.height = WindowManager.LayoutParams.MATCH_PARENT
            p.x = 0
            p.y = 0
            view.originX = x * density
            view.originY = y * density
        } else {
            p.flags = overlayFlags(false)
            val extra = if (view.bubble >= 0) 46f else 8f
            p.width = ((w + extra) * density).roundToInt().coerceAtLeast(1)
            p.height = ((h + 10f) * density).roundToInt().coerceAtLeast(1)
            p.x = (x * density).roundToInt()
            p.y = (y * density).roundToInt()
            view.originX = 0f
            view.originY = 0f
        }
        view.islandW = w
        view.islandH = h
        if (form != lastForm && lastForm != -1) animateIsland()
        lastForm = form
        try { windows.updateViewLayout(root, p) } catch (_: Exception) {}
    }

    private fun animateIsland() {
        animator?.cancel()
        val view = island ?: return
        animator = ValueAnimator.ofFloat(0.92f, 1f).apply {
            duration = 380
            interpolator = ease
            addUpdateListener {
                val s = it.animatedValue as Float
                view.scaleX = s
                view.scaleY = s
                view.alpha = 0.7f + 0.3f * it.animatedFraction
            }
            start()
        }
    }

    private fun touch(event: MotionEvent): Boolean {
        if (ptr == 0L) return false
        val view = island ?: return false
        val density = resources.displayMetrics.density
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                NativeCore.pointerDown(ptr, x / density, y / density, SystemClock.uptimeMillis())
                handler.postDelayed(hold, 50)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                NativeCore.pointerMove(ptr, x / density, y / density)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(hold)
                if (view.hitGear(x, y)) {
                    startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return true
                }
                if (view.hitBubble(x, y)) {
                    NativeCore.open(ptr, view.bubble)
                    refresh()
                    return true
                }
                val inside = x >= view.originX && y >= view.originY &&
                    x <= view.originX + view.islandW * density && y <= view.originY + view.islandH * density
                if (NativeCore.viewForm(ptr) == 3 && !inside) {
                    NativeCore.close(ptr)
                    stopTyping()
                    refresh()
                    return true
                }
                val dx = (x - view.originX) / density
                val dy = (y - view.originY) / density
                val tap = view.cardTap(dx, dy)
                if (tap != null && NativeCore.viewForm(ptr) == 3) {
                    handleCard(tap)
                    refresh()
                    return true
                }
                NativeCore.pointerUp(ptr, x / density, y / density, -1)
                refresh()
                return true
            }
        }
        return false
    }

    private fun handleCard(tap: String) {
        val unix = System.currentTimeMillis() / 1000
        when {
            tap == "toggle" -> media.toggle()
            tap == "next" -> media.next()
            tap == "prev" -> media.prev()
            tap.startsWith("seek:") -> media.seek(tap.substringAfter(":").toFloat(), island?.length ?: 0.0)
            tap.startsWith("vol:") -> media.setVolume(tap.substringAfter(":").toFloat())
            tap == "open-player" -> media.openPlayer()
            tap == "focus-toggle" -> NativeCore.focusToggle(ptr, unix)
            tap == "focus-skip" -> NativeCore.focusSkip(ptr, unix)
            tap == "focus-stop" -> NativeCore.focusStop(ptr)
            tap.startsWith("todo-tick:") -> {
                NativeCore.todoTick(ptr, tap.substringAfter(":").toInt())
                saveTodo()
            }
            tap == "todo-add" -> startTyping("todo")
            tap == "find" -> startTyping(if (NativeCore.viewMain(ptr) == NativeCore.LAUNCHER) "apps" else "clips")
            tap == "open-notice" -> openNotice()
            tap == "menu-back" -> island?.menuPage = 0
            tap.startsWith("menu:") -> menu(tap.substringAfter(":").toInt())
            tap == "cal-prev" -> shiftMonth(-1)
            tap == "cal-next" -> shiftMonth(1)
            tap.startsWith("clip:") -> {
                val at = tap.substringAfter(":").toInt()
                clipHistory.getOrNull(at)?.let { phone.copy(it) }
            }
            tap.startsWith("app:") -> island?.apps?.getOrNull(tap.substringAfter(":").toInt())?.let { phone.start(it.id) }
            tap.startsWith("pin:") -> {
                togglePin(tap.substringAfter(":").toInt())
                cachedApps = emptyList()
            }
            tap.startsWith("shelf:") -> island?.shelf?.getOrNull(tap.substringAfter(":").toInt())?.let { phone.copy(it) }
            tap == "pet-next" -> nextPet()
        }
        pulse()
    }

    private fun menu(row: Int) {
        val view = island ?: return
        if (view.menuPage == 1) {
            NativeCore.applyTheme(ptr, row)
            prefs().edit().putInt("theme", row).apply()
            view.picture = null
            return
        }
        when (row) {
            0 -> view.menuPage = 1
            1 -> NativeCore.setFocusCard(ptr, !NativeCore.focusCardOn(ptr))
            2 -> NativeCore.setTodoCard(ptr, !NativeCore.todoCardOn(ptr))
            3 -> askListener()
            4 -> askBluetooth()
            5 -> {
                view.notch = !view.notch
                prefs().edit().putBoolean("notch", view.notch).apply()
            }
            6 -> startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            7 -> {
                val intent = Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("ask", "update")
                startActivity(intent)
            }
            8 -> NativeCore.close(ptr)
            9 -> stopSelf()
        }
    }

    private fun shiftMonth(by: Int) {
        calMonth += by
        if (calMonth < 0) { calMonth = 11; calYear-- }
        if (calMonth > 11) { calMonth = 0; calYear++ }
    }

    private fun togglePin(at: Int) {
        val app = island?.apps?.getOrNull(at) ?: return
        val pins = (prefs().getStringSet("pins", emptySet()) ?: emptySet()).toMutableSet()
        if (!pins.add(app.id)) pins.remove(app.id)
        prefs().edit().putStringSet("pins", pins).apply()
    }

    private fun nextPet() {
        val now = prefs().getString("pet", "") ?: ""
        val all = listOf("") + Pet.ALL
        val next = all[(all.indexOf(now).coerceAtLeast(0) + 1) % all.size]
        prefs().edit().putString("pet", next).apply()
    }

    private fun calendarAllowed(): Boolean =
        checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    private fun askCalendar() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("ask", "calendar"))
    }

    private fun startTyping(mode: String) {
        val edit = field ?: return
        typing = true
        typingMode = mode
        params?.flags = overlayFlags(true) and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        try { windows.updateViewLayout(root, params) } catch (_: Exception) {}
        edit.visibility = View.VISIBLE
        edit.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, (48 * resources.displayMetrics.density).roundToInt()).apply {
            gravity = Gravity.BOTTOM
        }
        edit.setText(if (mode == "todo") island?.draft ?: "" else island?.query ?: "")
        edit.requestFocus()
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT)
        edit.setOnEditorActionListener { _, _, _ ->
            val text = edit.text.toString()
            if (typingMode == "todo") {
                if (NativeCore.todoAdd(ptr, text)) saveTodo()
                island?.draft = ""
            } else {
                island?.query = text
            }
            stopTyping()
            pulse()
            true
        }
        edit.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                if (typingMode == "todo") island?.draft = s?.toString().orEmpty()
                else island?.query = s?.toString().orEmpty()
                pulse()
            }
        })
    }

    private fun stopTyping() {
        typing = false
        field?.visibility = View.GONE
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        field?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }
    }

    private fun openNotice() {
        if (noticePkg.isEmpty()) return
        val launch = packageManager.getLaunchIntentForPackage(noticePkg) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
    }

    private fun askListener() {
        if (listenerOn) return
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    }

    private fun askBluetooth() {
        if (Build.VERSION.SDK_INT < 31 || bluetoothAllowed()) return
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.putExtra("ask", "bluetooth")
        startActivity(intent)
    }

    private fun bluetoothAllowed(): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    }

    private fun setScreen(on: Boolean) {
        screenOn = on
        if (ptr != 0L) NativeCore.setScreenOn(ptr, on)
        if (on) pulse() else refresh()
    }

    private fun readBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = (level * 100) / scale
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        island?.battery = percent
        island?.plugged = plugged
        if (ptr == 0L) return
        when (NativeCore.battery(ptr, plugged, percent, 20)) {
            1 -> {
                island?.statusTitle = if (percent >= 100) "Charged" else "Charging"
                island?.statusNote = ""
                island?.statusSlim = true
                island?.statusLevel = percent
                handler.removeCallbacks(alerts)
                handler.postDelayed(alerts, 3600)
            }
            2 -> {
                island?.statusTitle = "On battery"
                island?.statusNote = ""
                island?.statusSlim = true
                island?.statusLevel = percent
                handler.removeCallbacks(alerts)
                handler.postDelayed(alerts, 3600)
            }
            3 -> {
                island?.statusTitle = "Low battery"
                island?.statusNote = "$percent% left. Plug in soon"
                island?.statusSlim = false
                island?.statusLevel = percent
                handler.removeCallbacks(alerts)
                handler.postDelayed(alerts, 5000)
            }
        }
        refresh()
    }

    private fun overlayParams(expanded: Boolean) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        overlayFlags(expanded),
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun overlayFlags(expanded: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        if (!expanded) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        if (typing) flags = flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        return flags
    }

    private fun notice(): Notification {
        val channel = "island"
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(channel, "Island", NotificationManager.IMPORTANCE_MIN))
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channel) else Notification.Builder(this)
        return builder
            .setContentTitle(getString(R.string.island_running))
            .setContentText(getString(R.string.island_running_note))
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    private fun todoFile() = File(filesDir, "todo.txt")

    private fun loadTodo() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val text = if (todoFile().exists()) todoFile().readText() else ""
        NativeCore.loadTodo(ptr, text, today)
    }

    private fun saveTodo() {
        if (ptr == 0L) return
        todoFile().writeText(NativeCore.saveTodo(ptr))
    }

    private fun prefs() = getSharedPreferences("skylight", MODE_PRIVATE)

    companion object {
        const val STOP = "app.skylight.STOP"
        var instance: IslandService? = null
        var listener: NoticeListener? = null

        fun start(context: Context) {
            val intent = Intent(context, IslandService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, IslandService::class.java).setAction(STOP))
            context.stopService(Intent(context, IslandService::class.java))
        }
    }
}
