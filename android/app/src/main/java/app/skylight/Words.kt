package app.skylight

/** Island words in the same languages as the desktop app. Missing ones stay English. */
object Words {
    val NAMES = listOf(
        "English", "日本語", "中文", "हिन्दी", "Türkçe", "Ελληνικά",
        "ગુજરાતી", "ខ្មែរ", "ಕನ್ನಡ", "मराठी", "தமிழ்", "తెలుగు",
    )

    fun t(lang: Int, key: String): String = table(lang)[key] ?: key

    private fun table(lang: Int): Map<String, String> = when (lang) {
        1 -> JA
        2 -> ZH
        3 -> HI
        4 -> TR
        5 -> EL
        else -> EN
    }

    private val EN = mapOf(
        "Quick settings" to "Quick settings",
        "Look" to "Look",
        "To-do" to "To-do",
        "Clipboard" to "Clipboard",
        "Apps" to "Apps",
        "Shelf" to "Shelf",
        "Nothing playing" to "Nothing playing",
        "Nothing for today" to "Nothing for today",
        "Nothing copied yet" to "Nothing copied yet",
        "Add a task" to "Add a task",
        "Find an app" to "Find an app",
        "Find a clip" to "Find a clip",
        "All done" to "All done",
        "left" to "left",
        "Focus" to "Focus",
        "Break" to "Break",
        "Charging" to "Charging",
        "Charged" to "Charged",
        "On battery" to "On battery",
        "Low battery" to "Low battery",
        "Check for updates" to "Check for updates",
        "Hide island" to "Hide island",
        "Quit" to "Quit",
        "All settings" to "All settings",
        "Choose a pet" to "Choose a pet",
        "Tap to choose another" to "Tap to choose another",
        "Share a file or link to Skylight" to "Share a file or link to Skylight",
        "Music" to "Music",
        "Settings" to "Settings",
    )

    private val JA = EN + mapOf(
        "Quick settings" to "クイック設定",
        "Look" to "見た目",
        "To-do" to "ToDo",
        "Clipboard" to "クリップボード",
        "Apps" to "アプリ",
        "Shelf" to "シェルフ",
        "Nothing playing" to "再生中の曲はありません",
        "Nothing for today" to "今日の予定はありません",
        "Add a task" to "タスクを追加",
        "Check for updates" to "更新を確認",
        "Focus" to "集中",
        "Break" to "休憩",
        "Settings" to "設定",
    )

    private val ZH = EN + mapOf(
        "Quick settings" to "快捷设置",
        "Look" to "外观",
        "To-do" to "待办事项",
        "Clipboard" to "剪贴板",
        "Apps" to "应用",
        "Shelf" to "搁架",
        "Nothing for today" to "今天暂无待办事项",
        "Add a task" to "添加待办事项",
        "Check for updates" to "检查更新",
        "Settings" to "设置",
    )

    private val HI = EN + mapOf(
        "Quick settings" to "त्वरित सेटिंग्स",
        "Look" to "दिखावट",
        "To-do" to "कार्य सूची",
        "Clipboard" to "क्लिपबोर्ड",
        "Apps" to "ऐप्स",
        "Add a task" to "कार्य जोड़ें",
        "Check for updates" to "अपडेट जाँचें",
        "Settings" to "सेटिंग्स",
    )

    private val TR = EN + mapOf(
        "Quick settings" to "Hızlı ayarlar",
        "Look" to "Görünüm",
        "To-do" to "Yapılacaklar",
        "Clipboard" to "Pano",
        "Apps" to "Uygulamalar",
        "Add a task" to "Görev ekle",
        "Check for updates" to "Güncellemeleri denetle",
        "Settings" to "Ayarlar",
    )

    private val EL = EN + mapOf(
        "Quick settings" to "Γρήγορες ρυθμίσεις",
        "Look" to "Εμφάνιση",
        "To-do" to "Εκκρεμότητες",
        "Clipboard" to "Πρόχειρο",
        "Apps" to "Εφαρμογές",
        "Add a task" to "Προσθήκη εργασίας",
        "Check for updates" to "Έλεγχος ενημερώσεων",
        "Settings" to "Ρυθμίσεις",
    )
}
