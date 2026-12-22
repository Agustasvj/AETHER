package com.aethertv.launcher

import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.ConnectivityManager
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var weatherTemperature: TextView
    private lateinit var weatherCondition: TextView
    private lateinit var weatherLocation: TextView
    private val navigationItems = mutableMapOf<TextView, String>()
    private val navigationLabels = mutableMapOf<TextView, TextView>()
    private var weatherCity = "Nairobi"
    private val prefs by lazy { getSharedPreferences("aether", MODE_PRIVATE) }
    private val recent = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        weatherCity = prefs.getString("city", "Nairobi") ?: "Nairobi"
        recent.addAll(prefs.getStringSet("recent", emptySet()) ?: emptySet())
        buildHome()
    }

    private fun buildHome() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(20), dp(16), dp(20), dp(16))
            background = wallpaperBackground()
        }
        val sidebar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(12), dp(5), dp(12))
            background = glass(0x5535404d, 24)
            clipChildren = false
            clipToPadding = false
        }
        addNav(sidebar, "⌂", "Home") { showHome() }
        addNav(sidebar, "▦", "Apps") { showApps() }
        addNav(sidebar, "▷", "Media") { showMedia() }
        addNav(sidebar, "▣", "Inputs") { showInputs() }
        addNav(sidebar, "⌁", "Connections") { showConnections() }
        addNav(sidebar, "⚙", "Settings") { showSettings() }

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(4), dp(4))
        }
        root.clipChildren = false
        root.clipToPadding = false
        root.addView(sidebar, LinearLayout.LayoutParams(dp(62), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_VERTICAL
        })
        sidebar.elevation = dp(12).toFloat()
        root.addView(content, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        setContentView(root)
        root.viewTreeObserver.addOnGlobalFocusChangeListener { _, newFocus ->
            navigationItems.forEach { (item, glyph) ->
                setNavExpanded(item, glyph, item === newFocus)
            }
        }
        showHome()
    }

    private fun showHome() {
        content.removeAllViews()
        val dashboard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dashboardParams = LinearLayout.LayoutParams(-1, -1)
        val clockWeather = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val clock = TextClock(this).apply {
            format12Hour = "h:mm"
            format24Hour = "HH:mm"
            textSize = 82f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        clockWeather.addView(clock, LinearLayout.LayoutParams(-1, dp(100)))
        clockWeather.addView(label(
            SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()),
            16,
            0xffe1e6eb.toInt(),
            false
        ).apply { gravity = Gravity.CENTER })
        addSpace(clockWeather, 18)
        clockWeather.addView(weatherSummary(), LinearLayout.LayoutParams(-1, dp(112)))
        dashboard.addView(clockWeather, LinearLayout.LayoutParams(0, -1, 1.2f))

        val rightColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val quickPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = glass(0x5546505b, 18)
        }
        quickPanel.addView(label("QUICK ACCESS", 12, Color.WHITE, true), LinearLayout.LayoutParams(-1, dp(24)))
        val shortcuts = GridLayout(this).apply {
            columnCount = 3
            rowCount = 2
        }
        val quickApps = favouriteApps().take(6)
        quickApps.forEach { (name, pkg) ->
            val tile = appTile(name, pkg, compact = true)
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(76)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(0, 0, 0, 0)
            }
            shortcuts.addView(tile, params)
        }
        quickPanel.addView(shortcuts, LinearLayout.LayoutParams(-1, dp(152)))
        rightColumn.addView(quickPanel)
        addSpace(rightColumn, 10)
        val recentPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = glass(0x5546505b, 18)
        }
        recentPanel.addView(label("RECENT APPS", 12, Color.WHITE, true), LinearLayout.LayoutParams(-1, dp(22)))
        val recentApps = recentApps().take(4)
        if (recentApps.isEmpty()) {
            recentPanel.addView(label("No recent apps", 12, 0xffe1e6eb.toInt(), false), LinearLayout.LayoutParams(-1, dp(44)))
        } else {
            val recentRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            recentApps.forEach { (name, pkg) ->
                recentRow.addView(
                    appTile(name, pkg, compact = true, iconOnly = true),
                    LinearLayout.LayoutParams(0, dp(48), 1f)
                )
            }
            recentPanel.addView(recentRow, LinearLayout.LayoutParams(-1, dp(48)))
        }
        rightColumn.addView(recentPanel)
        dashboard.addView(rightColumn, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(dashboard, dashboardParams)
        root.post { navigationItems.keys.firstOrNull()?.requestFocus() }
        loadWeather()
    }

    private fun showApps() {
        content.removeAllViews()
        val apps = launchableApps()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(label("APPLICATIONS", 25, Color.WHITE, true), LinearLayout.LayoutParams(0, dp(48), 1f))
        header.addView(label("${apps.size} INSTALLED", 12, 0xffe7edf2.toInt(), true))
        content.addView(header)
        val appContent = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val groups = listOf(
            "STREAMING" to apps.filter { app -> appCategory(app) == "STREAMING" },
            "MEDIA" to apps.filter { app -> appCategory(app) == "MEDIA" },
            "OTHER APPS" to apps.filter { app -> appCategory(app) == "OTHER APPS" }
        )
        groups.filter { it.second.isNotEmpty() }.forEach { (title, items) ->
            addSectionTitle(appContent, title)
            appContent.addView(appRows(items, columns = 7, tileHeight = 73))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(appContent, FrameLayout.LayoutParams(-1, -2))
        }
        content.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.post {
            val firstRow = (appContent.getChildAt(1) as? ViewGroup)?.getChildAt(0) as? ViewGroup
            firstRow?.getChildAt(0)?.requestFocus()
        }
    }

    private fun showMedia() {
        content.removeAllViews()
        addPageTitle("MEDIA")
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        addSectionTitle(body, "STREAMING APPS")
        val apps = favouriteApps()
        body.addView(appRows(apps, 5, 73))
        addSectionTitle(body, "RECENTLY OPENED")
        val recents = recentApps()
        if (recents.isEmpty()) {
            body.addView(glassPanel("No recently opened apps yet.", "Launch an app and it will appear here."))
        } else {
            body.addView(appRows(recents.take(7), 5, 73))
        }
        content.addView(scrollView(body), LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun showSettings() {
        content.removeAllViews()
        addPageTitle("SETTINGS")
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(label("DEVICE", 12, 0xfff0f3f6.toInt(), true))
        addSpace(body, 4)
        val options = listOf(
            Triple("⌁", "Network & Internet", Settings.ACTION_WIFI_SETTINGS),
            Triple("◖", "Sound", Settings.ACTION_SOUND_SETTINGS),
            Triple("▤", "Display & picture", Settings.ACTION_SETTINGS),
            Triple("▣", "Inputs & channels", Settings.ACTION_SETTINGS),
            Triple("⌁", "Remotes & accessories", Settings.ACTION_BLUETOOTH_SETTINGS),
            Triple("▧", "Apps", Settings.ACTION_APPLICATION_SETTINGS),
            Triple("⌨", "Keyboard & input", Settings.ACTION_INPUT_METHOD_SETTINGS),
            Triple("♿", "Accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS),
            Triple("◷", "Date & time", Settings.ACTION_DATE_SETTINGS),
            Triple("ⓘ", "About this TV", Settings.ACTION_DEVICE_INFO_SETTINGS),
            Triple("⚙", "All TV settings", Settings.ACTION_SETTINGS)
        )
        options.forEach { (icon, title, action) ->
            body.addView(settingCard(icon, title, "Open $title", dp(64)) {
                openSystemSettings(action, title)
            })
        }
        addSectionTitle(body, "GOOGLE & VOICE")
        body.addView(settingCard("◉", "Google Assistant", "Google voice and assistant options", dp(64)) {
            openSystemSettings("com.google.android.katniss.setting.SPEECH", "Google Assistant")
        })
        body.addView(settingCard("◖", "Google text-to-speech", "Choose voice and speech settings", dp(64)) {
            openGoogleTextToSpeech()
        })
        body.addView(settingCard("♿", "Spoken feedback", "Accessibility and screen reader settings", dp(64)) {
            openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS, "Spoken feedback")
        })
        addSectionTitle(body, "AETHER")
        body.addView(settingCard("☼", "Weather location", weatherCity, dp(76)) { editCity() })
        body.addView(settingCard("↻", "Refresh weather", "Update current conditions", dp(76)) { loadWeather() })
        content.addView(scrollView(body), LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun showInputs() {
        content.removeAllViews()
        addPageTitle("INPUTS")
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val inputs = (getSystemService(Context.TV_INPUT_SERVICE) as TvInputManager).tvInputList
            .distinctBy { it.id }
            .sortedBy { it.loadLabel(this@MainActivity).toString() }

        if (inputs.isEmpty()) {
            body.addView(glassPanel("No inputs found", "The TV did not report any available input sources."))
        } else {
            val columns = 6
            val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            inputs.chunked(columns).forEach { inputRow ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                inputRow.forEach { input ->
                    val inputName = input.loadLabel(this@MainActivity).toString()
                        .ifBlank { input.id.substringAfterLast("/") }
                    row.addView(
                        inputTile(input, inputName),
                        LinearLayout.LayoutParams(0, dp(92), 1f).apply {
                            setMargins(dp(2), dp(2), dp(2), dp(2))
                        }
                    )
                }
                repeat(columns - inputRow.size) {
                    row.addView(View(this), LinearLayout.LayoutParams(0, dp(92), 1f))
                }
                rows.addView(row, LinearLayout.LayoutParams(-1, dp(96)))
            }
            body.addView(rows, LinearLayout.LayoutParams(-1, -2))
        }
        content.addView(scrollView(body), LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun showConnections() {
        content.removeAllViews()
        addPageTitle("CONNECTIONS")
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val connectivity = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = connectivity.activeNetworkInfo
        val networkStatus = if (activeNetwork?.isConnected == true) {
            "${activeNetwork.typeName} connected"
        } else {
            "No active network connection"
        }
        val bluetooth = BluetoothAdapter.getDefaultAdapter()
        val bluetoothStatus = when {
            bluetooth == null -> "Not available on this device"
            bluetooth.isEnabled -> "On"
            else -> "Off"
        }
        body.addView(settingCard("⌁", "Network", networkStatus, dp(84)) {
            openSystemSettings(Settings.ACTION_WIFI_SETTINGS, "Network settings")
        })
        addSpace(body, 8)
        body.addView(settingCard("ᛒ", "Bluetooth", bluetoothStatus, dp(84)) {
            openSystemSettings(Settings.ACTION_SETTINGS, "TV settings")
        })
        addSpace(body, 8)
        body.addView(settingCard("⚙", "Connection settings", "Manage Wi-Fi and other device connections", dp(84)) {
            openSystemSettings(Settings.ACTION_SETTINGS, "TV settings")
        })
        content.addView(scrollView(body), LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun addPageTitle(title: String) {
        content.addView(label(title, 25, Color.WHITE, true))
        addSpace(content, 8)
    }

    private fun addNav(parent: LinearLayout, glyph: String, title: String, action: () -> Unit) {
        val item = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            isFocusable = false
        }
        val v = TextView(this).apply {
            text = glyph
            gravity = Gravity.CENTER
            textSize = 21f
            setTextColor(Color.WHITE)
            isFocusable = true
            isFocusableInTouchMode = true
            contentDescription = title
            background = glass(0x22455260, 14)
            setOnClickListener { action() }
        }
        item.addView(v, FrameLayout.LayoutParams(dp(42), dp(40), Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        val navLabel = label(title, 9, 0xffd6dde4.toInt(), false).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            isSingleLine = true
            visibility = View.GONE
        }
        item.addView(navLabel, FrameLayout.LayoutParams(dp(90), dp(14), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        navigationItems[v] = glyph
        navigationLabels[v] = navLabel
        v.setOnFocusChangeListener { _, hasFocus ->
            setNavExpanded(v, glyph, hasFocus)
        }
        v.setOnClickListener {
            setNavExpanded(v, glyph, true)
            v.postDelayed({ if (!v.hasFocus()) setNavExpanded(v, glyph, false) }, 1800)
            action()
        }
        val p = LinearLayout.LayoutParams(dp(52), dp(54))
        p.setMargins(0, dp(1), 0, dp(1))
        parent.addView(item, p)
        v.post { setNavExpanded(v, glyph, v.hasFocus()) }
    }

    private fun setNavExpanded(view: TextView, glyph: String, expanded: Boolean) {
        view.text = glyph
        view.gravity = Gravity.CENTER
        view.textSize = 21f
        view.background = if (expanded) glass(0xaa33414f.toInt(), 14) else glass(0x22455260, 14)
        navigationLabels[view]?.visibility = if (expanded) View.VISIBLE else View.GONE
        (view.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
            params.width = dp(42)
            params.height = dp(40)
            params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            view.layoutParams = params
        }
    }

    private fun addSectionTitle(parent: LinearLayout, title: String) {
        parent.addView(label(title, 12, 0xfff0f3f6.toInt(), true), LinearLayout.LayoutParams(-1, dp(28)))
    }

    private fun appRows(
        apps: List<Pair<String, String>>,
        columns: Int,
        tileHeight: Int
    ): LinearLayout {
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (apps.isEmpty()) {
            rows.addView(glassPanel("No apps available", "Install a TV app to see it here."))
            return rows
        }
        apps.chunked(columns).forEach { rowApps ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowApps.forEach { (name, pkg) ->
                row.addView(
                    appTile(name, pkg),
                    LinearLayout.LayoutParams(0, dp(tileHeight), 1f).apply {
                        setMargins(dp(1), dp(1), dp(1), dp(1))
                    }
                )
            }
            repeat(columns - rowApps.size) {
                row.addView(View(this), LinearLayout.LayoutParams(0, dp(tileHeight), 1f).apply {
                    setMargins(dp(1), dp(1), dp(1), dp(1))
                })
            }
            rows.addView(row, LinearLayout.LayoutParams(-1, dp(tileHeight + 2)))
        }
        return rows
    }

    private fun settingCard(
        icon: String,
        title: String,
        description: String,
        height: Int,
        action: () -> Unit
    ): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = glass(0x66526070, 16)
            isFocusable = true
            isFocusableInTouchMode = true
            contentDescription = "$title. $description"
            setOnClickListener { action() }
        }
        card.addView(label(icon, 22, Color.WHITE, true), LinearLayout.LayoutParams(dp(46), -1))
        val copy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        copy.addView(label(title, 15, Color.WHITE, true))
        copy.addView(label(description, 11, 0xffe1e6eb.toInt(), false))
        card.addView(copy, LinearLayout.LayoutParams(0, -1, 1f))
        card.addView(label("›", 24, 0xffedf1f4.toInt(), false))
        card.setFocusBackground(0x66526070, 16)
        card.layoutParams = LinearLayout.LayoutParams(-1, height)
        return card
    }

    private fun glassPanel(title: String, description: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
            background = glass(0x66526070, 16)
            addView(label(title, 15, Color.WHITE, true))
            addView(label(description, 12, 0xffe1e6eb.toInt(), false))
        }

    private fun scrollView(body: View): ScrollView =
        ScrollView(this).apply {
            isFillViewport = true
            addView(body, FrameLayout.LayoutParams(-1, -2))
        }

    private fun openSystemSettings(action: String, name: String) {
        val requestedIntent = Intent(action)
        val intent = if (requestedIntent.resolveActivity(packageManager) != null) {
            requestedIntent
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
        if (intent.resolveActivity(packageManager) == null) {
            Toast.makeText(this, "$name is not available on this TV.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "$name could not be opened.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openGoogleTextToSpeech() {
        val intent = Intent(".settings.EngineSettings").setPackage("com.google.android.tts")
        if (intent.resolveActivity(packageManager) == null) {
            openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS, "Text-to-speech settings")
            return
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS, "Text-to-speech settings")
        }
    }

    private fun launchInput(input: TvInputInfo) {
        val intent = if (input.isPassthroughInput) {
            Intent(Intent.ACTION_VIEW).setDataAndType(
                TvContract.buildChannelUriForPassthroughInput(input.id),
                TvContract.Channels.CONTENT_ITEM_TYPE
            )
        } else {
            Intent(Intent.ACTION_VIEW).setDataAndType(
                TvContract.buildChannelsUriForInput(input.id),
                TvContract.Channels.CONTENT_TYPE
            )
        }
        if (intent.resolveActivity(packageManager) == null) {
            Toast.makeText(this, "The TV system cannot switch to this input.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "The TV system could not open this input.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun favouriteApps(): List<Pair<String, String>> {
        val all = launchableApps()
        val wanted = listOf("netflix", "youtube", "prime video", "google play", "plex", "kodi")
        val found = wanted.mapNotNull { key -> all.firstOrNull { it.first.lowercase(Locale.ROOT).contains(key) } }
        return (found + all.filter { it !in found }).distinct().take(6)
    }

    private fun appCategory(app: Pair<String, String>): String {
        val name = app.first.lowercase(Locale.ROOT)
        val packageName = app.second.lowercase(Locale.ROOT)
        return when {
            listOf("netflix", "youtube", "prime video", "disney", "hulu", "max", "peacock", "paramount")
                .any(name::contains) -> "STREAMING"
            listOf("plex", "kodi", "media", "player", "music", "gallery", "video")
                .any(name::contains) || listOf("plex", "kodi", "mediacenter")
                .any(packageName::contains) -> "MEDIA"
            else -> "OTHER APPS"
        }
    }

    private fun recentApps(): List<Pair<String, String>> {
        val all = launchableApps()
        return recent.mapNotNull { pkg -> all.firstOrNull { it.second == pkg } }.take(6)
    }

    private fun launchableApps(): List<Pair<String, String>> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val leanback = packageManager.queryIntentActivities(intent, 0)
        val standard = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        )
        return (leanback + standard).distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName != packageName }
            .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
            .sortedBy { it.first.lowercase(Locale.ROOT) }
    }

    private fun appTile(
        name: String,
        pkg: String,
        compact: Boolean = false,
        iconOnly: Boolean = false
    ): LinearLayout {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(2))
            background = ColorDrawable(Color.TRANSPARENT)
            isFocusable = true
            isFocusableInTouchMode = true
            setOnClickListener { launchApp(pkg) }
        }
        val icon = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            try {
                setImageDrawable(dockIcon(packageManager.getApplicationIcon(pkg)))
            } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
                setImageDrawable(null)
            }
        }
        tile.contentDescription = name
        val iconSize = dp(if (iconOnly) 38 else if (compact) 36 else 40)
        tile.addView(icon, LinearLayout.LayoutParams(iconSize, iconSize))
        if (!iconOnly) {
            val title = label(name, if (compact) 11 else 12, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            tile.addView(title, LinearLayout.LayoutParams(-1, dp(if (compact) 20 else 18)))
        }
        tile.setFocusBackground(0x33526070, 10)
        return tile
    }

    private fun inputTile(input: TvInputInfo, title: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(4), dp(2), dp(4))
            background = ColorDrawable(Color.TRANSPARENT)
            isFocusable = true
            isFocusableInTouchMode = true
            contentDescription = title
            setOnClickListener { launchInput(input) }

            val icon = input.loadIcon(this@MainActivity)
            if (icon != null) {
                addView(ImageView(this@MainActivity).apply {
                    setImageDrawable(icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }, LinearLayout.LayoutParams(dp(42), dp(42)))
            } else {
                val glyph = when {
                    title.contains("HDMI", ignoreCase = true) -> "▤"
                    title.contains("Tuner", ignoreCase = true) -> "◉"
                    title.contains("Composite", ignoreCase = true) -> "◫"
                    title.contains("DVD", ignoreCase = true) -> "▷"
                    else -> "▣"
                }
                addView(label(glyph, 24, Color.WHITE, true).apply {
                    gravity = Gravity.CENTER
                }, LinearLayout.LayoutParams(dp(42), dp(42)))
            }
            addView(label(title, 11, 0xffe1e6eb.toInt(), false).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(-1, dp(20)))
            setFocusBackground(0x33526070, 10)
        }

    private fun weatherSummary(): LinearLayout {
        val summary = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = ColorDrawable(Color.TRANSPARENT)
            isFocusable = true
            isFocusableInTouchMode = true
            setOnClickListener { editCity() }
            contentDescription = "Weather for $weatherCity. Select to change location."
        }
        summary.setFocusBackground(0x5546505b, 14)
        val temperature = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        temperature.addView(label("☼", 28, Color.WHITE, true), LinearLayout.LayoutParams(dp(38), dp(42)))
        weatherTemperature = label("--°", 30, Color.WHITE, true)
        temperature.addView(weatherTemperature)
        summary.addView(temperature, LinearLayout.LayoutParams(-1, dp(42)))
        weatherCondition = label("Loading…", 17, Color.WHITE, true).apply { gravity = Gravity.CENTER }
        weatherLocation = label(weatherCity, 15, 0xffe1e6eb.toInt(), false).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        summary.addView(weatherCondition, LinearLayout.LayoutParams(-1, dp(26)))
        summary.addView(weatherLocation, LinearLayout.LayoutParams(-1, dp(22)))
        return summary
    }

    private fun dockDivider(): View = View(this).apply {
        setBackgroundColor(0x668d9aa6)
    }

    private fun dockIcon(icon: Drawable): Drawable {
        val source = icon
        val size = dp(48)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        source.setBounds(0, 0, size, size)
        source.draw(canvas)
        removeWhiteBackdrop(bitmap)
        return BitmapDrawable(resources, bitmap)
    }

    private fun removeWhiteBackdrop(bitmap: Bitmap) {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val whitePixels = pixels.count { color ->
            Color.alpha(color) > 0 && Color.red(color) > 232 &&
                Color.green(color) > 232 && Color.blue(color) > 232
        }
        val removeWhite = whitePixels > pixels.size / 8
        val visited = BooleanArray(pixels.size)
        val edgePixels = ArrayDeque<Int>()
        for (x in 0 until width) {
            edgePixels.add(x)
            edgePixels.add((height - 1) * width + x)
        }
        for (y in 0 until height) {
            edgePixels.add(y * width)
            edgePixels.add(y * width + width - 1)
        }
        while (edgePixels.isNotEmpty()) {
            val index = edgePixels.removeFirst()
            if (index !in pixels.indices || visited[index]) continue
            visited[index] = true
            val color = pixels[index]
            val red = Color.red(color)
            val green = Color.green(color)
            val blue = Color.blue(color)
            if (!removeWhite || red < 232 || green < 232 || blue < 232 ||
                maxOf(red, green, blue) - minOf(red, green, blue) > 20
            ) continue
            pixels[index] = Color.TRANSPARENT
            val x = index % width
            val y = index / width
            if (x > 0) edgePixels.add(index - 1)
            if (x < width - 1) edgePixels.add(index + 1)
            if (y > 0) edgePixels.add(index - width)
            if (y < height - 1) edgePixels.add(index + width)
        }
        if (removeWhite) {
            pixels.indices.forEach { index ->
                val color = pixels[index]
                if (Color.alpha(color) > 0 && Color.red(color) > 232 &&
                    Color.green(color) > 232 && Color.blue(color) > 232 &&
                    maxOf(Color.red(color), Color.green(color), Color.blue(color)) -
                    minOf(Color.red(color), Color.green(color), Color.blue(color)) <= 20
                ) pixels[index] = Color.TRANSPARENT
            }
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }

    private fun View.setFocusBackground(color: Int, radius: Int) {
        val originalBackground = background
        setOnFocusChangeListener { view, hasFocus ->
            view.background = if (hasFocus) {
                glass(
                    Color.argb(
                        153,
                        (Color.red(color) + 32).coerceAtMost(255),
                        (Color.green(color) + 32).coerceAtMost(255),
                        (Color.blue(color) + 32).coerceAtMost(255)
                    ),
                    radius
                )
            } else {
                originalBackground
            }
        }
    }

    private fun launchApp(pkg: String) {
        val launch = packageManager.getLaunchIntentForPackage(pkg)
            ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg)
        try {
            startActivity(launch)
            recent.remove(pkg)
            recent.add(0, pkg)
            prefs.edit().putStringSet("recent", recent.take(12).toSet()).apply()
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to open $pkg", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadWeather() {
        val city = weatherCity
        thread {
            try {
                val encoded = URLEncoder.encode(city, "UTF-8")
                val geo = JSONObject(URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json").readText())
                val place = geo.optJSONArray("results")?.optJSONObject(0)
                if (place != null) {
                    val lat = place.getDouble("latitude")
                    val lon = place.getDouble("longitude")
                    val location = listOf(place.optString("name", city), place.optString("country"))
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                    val forecast = JSONObject(URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto").readText())
                    val current = forecast.getJSONObject("current")
                    val temp = current.getDouble("temperature_2m").toInt()
                    val code = current.getInt("weather_code")
                    val desc = weatherDescription(code)
                    runOnUiThread {
                        if (::weatherTemperature.isInitialized) {
                            weatherTemperature.text = "$temp°"
                            weatherCondition.text = desc
                            weatherLocation.text = location
                        }
                    }
                } else runOnUiThread {
                    if (::weatherCondition.isInitialized) {
                        weatherCondition.text = "Location not found"
                        weatherLocation.text = city
                    }
                }
            } catch (_: Exception) {
                runOnUiThread {
                    if (::weatherCondition.isInitialized) {
                        weatherCondition.text = "Unavailable"
                        weatherLocation.text = city
                    }
                }
            }
        }
    }

    private fun weatherDescription(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        in 51..67 -> "Drizzle / rain"
        in 71..77 -> "Snow"
        in 80..82 -> "Showers"
        in 95..99 -> "Thunderstorm"
        else -> "Current conditions"
    }

    private fun editCity() {
        val input = EditText(this).apply { setText(weatherCity); hint = "City name" }
        AlertDialog.Builder(this).setTitle("Weather location").setView(input)
            .setPositiveButton("Save") { _, _ ->
                weatherCity = input.text.toString().trim().ifBlank { "Nairobi" }
                prefs.edit().putString("city", weatherCity).apply()
                loadWeather()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
        }

    private fun addSpace(parent: LinearLayout, height: Int) {
        parent.addView(View(this), LinearLayout.LayoutParams(dp(1), dp(height)))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun glass(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun wallpaperBackground(): Drawable = LayerDrawable(
        arrayOf(
            resources.getDrawable(R.drawable.nairobi1, theme),
            ColorDrawable(0x5507131f)
        )
    )
}
