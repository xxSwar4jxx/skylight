package app.skylight

object NativeCore {
    init {
        System.loadLibrary("skylight_core")
    }

    external fun create(): Long
    external fun destroy(ptr: Long)
    external fun setScreen(ptr: Long, width: Float, height: Float, cutL: Float, cutT: Float, cutR: Float, cutB: Float, tablet: Boolean)
    external fun setCardHeight(ptr: Long, height: Float)
    external fun viewForm(ptr: Long): Int
    external fun viewMain(ptr: Long): Int
    external fun viewBubble(ptr: Long): Int
    external fun frameX(ptr: Long): Float
    external fun frameY(ptr: Long): Float
    external fun frameW(ptr: Long): Float
    external fun frameH(ptr: Long): Float
    external fun applyTheme(ptr: Long, preset: Int)
    external fun themeIndex(ptr: Long): Int
    external fun themeName(preset: Int): String
    external fun themeCount(): Int
    external fun themeFill(ptr: Long): Int
    external fun themeLine(ptr: Long): Int
    external fun themeInk(ptr: Long): Int
    external fun themeRound(ptr: Long): Float
    external fun themeCorner(ptr: Long): Int
    external fun themePen(ptr: Long): Float
    external fun themePaper(ptr: Long): Boolean
    external fun themePicture(ptr: Long): String
    external fun themeSnow(ptr: Long): Boolean
    external fun themeRibbon(ptr: Long): Boolean
    external fun themeAngel(ptr: Long): Boolean
    external fun setMusicLive(ptr: Long, live: Boolean)
    external fun setNoticeLive(ptr: Long, live: Boolean)
    external fun battery(ptr: Long, plugged: Boolean, percent: Int, low: Int): Int
    external fun deviceAlert(ptr: Long)
    external fun alertOver(ptr: Long)
    external fun setScreenOn(ptr: Long, on: Boolean)
    external fun shouldDraw(ptr: Long): Boolean
    external fun pollMs(ptr: Long): Int
    external fun pointerDown(ptr: Long, x: Float, y: Float, now: Long)
    external fun pointerMove(ptr: Long, x: Float, y: Float)
    external fun pointerHold(ptr: Long, now: Long): Int
    external fun pointerUp(ptr: Long, x: Float, y: Float, under: Int): Int
    external fun open(ptr: Long, kind: Int)
    external fun close(ptr: Long)
    external fun focusToggle(ptr: Long, now: Long)
    external fun focusStop(ptr: Long)
    external fun focusSkip(ptr: Long, now: Long)
    external fun focusTick(ptr: Long, now: Long): Int
    external fun focusLeft(ptr: Long, now: Long): Int
    external fun focusLive(ptr: Long): Boolean
    external fun focusResting(ptr: Long): Boolean
    external fun todoAdd(ptr: Long, text: String): Boolean
    external fun todoTick(ptr: Long, at: Int)
    external fun todoCount(ptr: Long): Int
    external fun todoLeft(ptr: Long): Int
    external fun todoText(ptr: Long, at: Int): String
    external fun todoDone(ptr: Long, at: Int): Boolean
    external fun loadTodo(ptr: Long, file: String, today: String)
    external fun saveTodo(ptr: Long): String
    external fun setFocusCard(ptr: Long, on: Boolean)
    external fun setTodoCard(ptr: Long, on: Boolean)
    external fun focusCardOn(ptr: Long): Boolean
    external fun todoCardOn(ptr: Long): Boolean
    external fun needFor(kind: Int): Int

    const val MUSIC = 0
    const val NOTICE = 1
    const val STATUS = 2
    const val FOCUS = 3
    const val TODO = 4
    const val MENU = 5
    const val CALENDAR = 6
    const val CLIPS = 7
    const val LAUNCHER = 8
    const val SHELF = 9
    const val PET = 10
}
