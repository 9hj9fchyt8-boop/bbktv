package ru.bbk.appletv

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

private fun c(s: String): Int = Color.parseColor(s)

/** Сервис (приложение или сайт). pkgs — возможные имена пакетов установленной программы. */
data class Svc(
    val id: String,
    val name: String,
    val tag: String,
    val pkgs: List<String>,
    val url: String,
    val c1: String,
    val c2: String
)

/** Раздел главного экрана. */
data class Sec(
    val id: String,
    val title: String,
    val subtitle: String,
    val c1: String,
    val c2: String,
    val ids: List<String>
)

val SERVICES = listOf(
    Svc("kinopoisk", "Кинопоиск", "Фильмы и сериалы", listOf("ru.kinopoisk.tv", "com.yandex.tv.kinopoisk", "ru.kinopoisk"), "https://www.kinopoisk.ru", "#FF5500", "#B8002E"),
    Svc("ivi", "Иви", "Кино, сериалы, мультфильмы", listOf("ru.ivi.client.tv", "ru.ivi.client"), "https://www.ivi.ru", "#EA003D", "#6A0020"),
    Svc("wink", "Wink", "ТВ, фильмы, сериалы", listOf("ru.rt.video.app.tv", "ru.rt.video.app.mobile"), "https://wink.ru", "#FF4B33", "#8A1F7A"),
    Svc("kion", "KION", "Фильмы, сериалы, ТВ", listOf("ru.mts.mtstv", "ru.mts.mtstv.tv"), "https://kion.ru", "#00B7A4", "#005B8C"),
    Svc("okko", "ОККО", "Кино и сериалы", listOf("ru.more.play", "ru.more.play.tv"), "https://okko.tv", "#7A2BFF", "#2B0F7A"),
    Svc("start", "START", "Сериалы и оригиналы", listOf("ru.start.androidmobile", "ru.start.androidtv"), "https://start.ru", "#1E1E1E", "#4D4D4D"),
    Svc("premier", "PREMIER", "Сериалы и шоу", listOf("ru.premier.androidtv", "tv.premier.android"), "https://premier.one", "#2DA8E0", "#0B3D91"),
    Svc("lime", "Лайм HD TV", "Онлайн-телевидение", listOf("com.limehd.tv", "com.limehd.tvtv"), "https://limehd.tv", "#7ED321", "#1E7A34"),
    Svc("peers", "Peers.TV", "Онлайн-телевидение", listOf("com.peerstv.android.tv", "net.peers.tv", "com.peerstv"), "https://peers.tv", "#2979FF", "#0D2B80"),
    Svc("rutube", "RUTUBE", "Видео и трансляции", listOf("ru.rutube.app.tv", "ru.rutube.app"), "https://rutube.ru", "#1F2A44", "#5C6BC0"),
    Svc("vkvideo", "VK Видео", "Видео и сериалы", listOf("com.vk.vkvideo.tv", "com.vk.vkvideo"), "https://vkvideo.ru", "#0077FF", "#003F99"),
    Svc("youtube", "YouTube", "Видео со всего мира", listOf("com.google.android.youtube.tv", "com.google.android.youtube"), "https://www.youtube.com/tv", "#E53935", "#7A0F12")
)

val SECTIONS = listOf(
    Sec("tv", "Онлайн-ТВ", "Телеканалы в прямом эфире", "#0A84FF", "#003F99", listOf("wink", "kion", "lime", "peers", "okko")),
    Sec("movies", "Фильмы", "Кино на любой вкус", "#FF375F", "#7A0F2E", listOf("kinopoisk", "ivi", "wink", "kion", "okko", "start", "premier", "vkvideo", "rutube")),
    Sec("series", "Сериалы", "Сезоны и новинки", "#BF5AF2", "#4A1A7A", listOf("kinopoisk", "ivi", "wink", "kion", "okko", "start", "premier")),
    Sec("cartoons", "Мультфильмы", "Для детей и всей семьи", "#FF9F0A", "#8A4B00", listOf("ivi", "kinopoisk", "wink", "kion", "okko", "rutube")),
    Sec("youtube", "YouTube", "Видеоплатформы", "#FF453A", "#7A1510", listOf("youtube", "rutube", "vkvideo")),
    Sec("fav", "Избранное", "Ваши любимые приложения", "#FFD60A", "#8A6F00", emptyList()),
    Sec("settings", "Настройки", "VPN и параметры", "#636366", "#2C2C2E", emptyList())
)

private val VPN_CLIENTS = listOf(
    "com.wireguard.android", "de.blinkt.openvpn", "net.openvpn.openvpn",
    "com.v2ray.ang", "app.hiddify.com", "org.amnezia.vpn"
)

private const val WG_PKG = "com.wireguard.android"
private const val WG_PERMISSION = "com.wireguard.android.permission.CONTROL_TUNNELS"
private const val WG_UP = "com.wireguard.android.action.SET_TUNNEL_UP"
private const val WG_DOWN = "com.wireguard.android.action.SET_TUNNEL_DOWN"

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    private var current = "home"

    private var homeVpnText: TextView? = null
    private var homeVpnDot: View? = null
    private var vpnText: TextView? = null
    private var vpnDot: View? = null
    private var vpnToggle: TextView? = null

    private val poll = object : Runnable {
        override fun run() {
            updateVpn()
            handler.postDelayed(this, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("bbk", Context.MODE_PRIVATE)
        root = FrameLayout(this)
        root.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(c("#16161F"), c("#050507"))
        )
        setContentView(root)
        showHome()
    }

    override fun onResume() {
        super.onResume()
        handler.post(poll)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(poll)
    }

    override fun onBackPressed() {
        if (current != "home") showHome() else super.onBackPressed()
    }

    // ---------------------------------------------------------------- helpers

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    private fun label(t: String, size: Int, color: String, bold: Boolean): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = size.toFloat()
        v.setTextColor(c(color))
        if (bold) v.typeface = Typeface.DEFAULT_BOLD
        return v
    }

    private fun vbox(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.clipChildren = false
        l.clipToPadding = false
        return l
    }

    private fun sectionLabel(t: String): TextView {
        val v = label(t, 24, "#FFFFFF", true)
        v.setPadding(dp(16), dp(28), 0, 0)
        return v
    }

    private fun row(views: List<View>): HorizontalScrollView {
        val hs = HorizontalScrollView(this)
        hs.isHorizontalScrollBarEnabled = false
        hs.clipChildren = false
        hs.clipToPadding = false
        val inner = LinearLayout(this)
        inner.orientation = LinearLayout.HORIZONTAL
        inner.clipChildren = false
        inner.clipToPadding = false
        views.forEach { inner.addView(it) }
        hs.addView(inner)
        return hs
    }

    private fun resetRefs() {
        homeVpnText = null
        homeVpnDot = null
        vpnText = null
        vpnDot = null
        vpnToggle = null
    }

    private fun setPage(key: String, page: View, focus: View?) {
        current = key
        root.removeAllViews()
        root.addView(page, FrameLayout.LayoutParams(MATCH, MATCH))
        page.alpha = 0f
        page.translationY = dp(20).toFloat()
        page.animate().alpha(1f).translationY(0f).setDuration(320).start()
        if (focus != null) focus.post { focus.requestFocus() }
    }

    /** Подсветка и плавное увеличение при наведении пультом. */
    private fun applyFocus(v: View, gd: GradientDrawable, scale: Float) {
        v.isFocusable = true
        v.isClickable = true
        v.setOnFocusChangeListener { view, has ->
            gd.setStroke(if (has) dp(4) else 0, Color.WHITE)
            val s = if (has) scale else 1f
            view.animate().scaleX(s).scaleY(s)
                .translationZ(if (has) dp(16).toFloat() else 0f)
                .setDuration(180).start()
        }
    }

    private fun bigButton(text: String, primary: Boolean, onClick: () -> Unit): TextView {
        val gd = GradientDrawable()
        gd.cornerRadius = dp(16).toFloat()
        gd.setColor(if (primary) c("#0A84FF") else c("#2A2A35"))
        val t = label(text, 22, "#FFFFFF", true)
        t.gravity = Gravity.CENTER
        t.background = gd
        t.layoutParams = LinearLayout.LayoutParams(dp(560), dp(76)).apply {
            topMargin = dp(16)
            leftMargin = dp(16)
        }
        applyFocus(t, gd, 1.04f)
        t.setOnClickListener { onClick() }
        return t
    }

    // ------------------------------------------------------------- favorites

    private fun favs(): Set<String> = prefs.getStringSet("fav", emptySet()) ?: emptySet()

    private fun toggleFav(id: String): Boolean {
        val s = HashSet(favs())
        val now = if (s.contains(id)) {
            s.remove(id)
            false
        } else {
            s.add(id)
            true
        }
        prefs.edit().putStringSet("fav", s).apply()
        return now
    }

    // ------------------------------------------------------------------ cards

    private fun svcCard(s: Svc, poster: Boolean): View {
        val gd = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(c(s.c1), c(s.c2)))
        gd.cornerRadius = dp(20).toFloat()
        val w = if (poster) 220 else 300
        val h = if (poster) 330 else 170
        val f = FrameLayout(this)
        f.background = gd
        f.layoutParams = LinearLayout.LayoutParams(dp(w), dp(h)).apply {
            setMargins(dp(14), dp(18), dp(14), dp(30))
        }

        val big = label(s.name.take(1), if (poster) 120 else 90, "#FFFFFF", true)
        big.alpha = 0.22f
        big.gravity = Gravity.TOP or Gravity.END
        big.setPadding(0, dp(6), dp(18), 0)
        f.addView(big, FrameLayout.LayoutParams(MATCH, MATCH))

        val scrim = View(this)
        val sg = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x00000000, 0xAA000000.toInt()))
        sg.cornerRadius = dp(20).toFloat()
        scrim.background = sg
        f.addView(scrim, FrameLayout.LayoutParams(MATCH, dp(h / 2), Gravity.BOTTOM))

        val info = vbox()
        info.gravity = Gravity.BOTTOM
        info.setPadding(dp(18), dp(18), dp(18), dp(16))
        info.addView(label(s.name, if (poster) 26 else 24, "#FFFFFF", true))
        info.addView(label(s.tag, 14, "#E6FFFFFF", false))
        f.addView(info, FrameLayout.LayoutParams(MATCH, MATCH))

        val star = label("★", 26, "#FFD60A", true)
        star.setPadding(dp(16), dp(10), 0, 0)
        star.visibility = if (favs().contains(s.id)) View.VISIBLE else View.GONE
        f.addView(star, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.START))

        applyFocus(f, gd, 1.1f)
        f.setOnClickListener { launch(s) }
        f.setOnLongClickListener {
            val now = toggleFav(s.id)
            star.visibility = if (now) View.VISIBLE else View.GONE
            toast(if (now) "«${s.name}» добавлено в избранное" else "«${s.name}» убрано из избранного")
            if (current == "sec:fav") showSection(SECTIONS.first { it.id == "fav" })
            true
        }
        return f
    }

    private fun sectionTile(s: Sec): View {
        val gd = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(c(s.c1), c(s.c2)))
        gd.cornerRadius = dp(20).toFloat()
        val f = FrameLayout(this)
        f.background = gd
        f.layoutParams = LinearLayout.LayoutParams(dp(230), dp(130)).apply {
            setMargins(dp(14), dp(18), dp(14), dp(30))
        }
        val t = label(s.title, 24, "#FFFFFF", true)
        t.gravity = Gravity.BOTTOM or Gravity.START
        t.setPadding(dp(20), dp(20), dp(20), dp(18))
        f.addView(t, FrameLayout.LayoutParams(MATCH, MATCH))
        applyFocus(f, gd, 1.08f)
        f.setOnClickListener { if (s.id == "settings") showSettings() else showSection(s) }
        return f
    }

    // ------------------------------------------------------------------ pages

    private fun showHome() {
        resetRefs()
        val sv = ScrollView(this)
        sv.isVerticalScrollBarEnabled = false
        sv.clipChildren = false
        val col = vbox()
        col.setPadding(dp(56), dp(36), dp(56), dp(36))
        sv.addView(col, FrameLayout.LayoutParams(MATCH, WRAP))

        col.addView(label("BBK TV", 40, "#FFFFFF", true))
        col.addView(label("Добро пожаловать. Что будем смотреть сегодня?", 18, "#9A9AA5", false))
        col.addView(vpnHero())
        col.addView(sectionLabel("Разделы"))
        val tiles = SECTIONS.map { sectionTile(it) }
        col.addView(row(tiles))
        col.addView(sectionLabel("Приложения"))
        col.addView(row(SERVICES.map { svcCard(it, false) }))
        val hint = label("Удерживайте кнопку OK на карточке, чтобы добавить её в избранное", 16, "#6E6E78", false)
        hint.setPadding(dp(16), dp(8), 0, 0)
        col.addView(hint)

        setPage("home", sv, tiles[0])
        updateVpn()
    }

    private fun vpnHero(): View {
        val gd = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(c("#2C2C38"), c("#1C1C24")))
        gd.cornerRadius = dp(20).toFloat()
        val box = LinearLayout(this)
        box.orientation = LinearLayout.HORIZONTAL
        box.gravity = Gravity.CENTER_VERTICAL
        box.background = gd
        box.setPadding(dp(32), 0, dp(32), 0)
        box.layoutParams = LinearLayout.LayoutParams(dp(760), dp(110)).apply {
            topMargin = dp(28)
            bottomMargin = dp(8)
            leftMargin = dp(16)
        }

        val dot = View(this)
        dot.layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { rightMargin = dp(24) }
        box.addView(dot)

        val tcol = vbox()
        tcol.layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        tcol.addView(label("VPN", 30, "#FFFFFF", true))
        val st = label("", 18, "#9A9AA5", false)
        tcol.addView(st)
        box.addView(tcol)
        box.addView(label("Управление  ›", 20, "#0A84FF", true))

        applyFocus(box, gd, 1.04f)
        box.setOnClickListener { showVpn() }
        homeVpnDot = dot
        homeVpnText = st
        return box
    }

    private fun showSection(s: Sec) {
        resetRefs()
        val items: List<Svc> = if (s.id == "fav") {
            SERVICES.filter { favs().contains(it.id) }
        } else {
            s.ids.mapNotNull { id -> SERVICES.firstOrNull { it.id == id } }
        }
        val sv = ScrollView(this)
        sv.isVerticalScrollBarEnabled = false
        val col = vbox()
        col.setPadding(dp(56), dp(36), dp(56), dp(36))
        sv.addView(col, FrameLayout.LayoutParams(MATCH, WRAP))
        col.addView(label(s.title, 40, "#FFFFFF", true))
        col.addView(label(s.subtitle + "  ·  Назад — вернуться на главный экран", 18, "#9A9AA5", false))

        var focus: View? = null
        if (items.isEmpty()) {
            val e = label("Здесь пока пусто.\nНа главном экране удерживайте кнопку OK на карточке приложения — оно появится здесь.", 22, "#9A9AA5", false)
            e.setPadding(dp(16), dp(48), 0, 0)
            col.addView(e)
        } else {
            val cards = items.map { svcCard(it, true) }
            focus = cards[0]
            col.addView(row(cards))
            val hint = label("Нажмите OK — открыть. Удерживайте OK — в избранное.", 16, "#6E6E78", false)
            hint.setPadding(dp(16), dp(8), 0, 0)
            col.addView(hint)
        }
        setPage("sec:" + s.id, sv, focus)
    }

    private fun showVpn() {
        resetRefs()
        val sv = ScrollView(this)
        sv.isVerticalScrollBarEnabled = false
        val col = vbox()
        col.setPadding(dp(56), dp(36), dp(56), dp(36))
        sv.addView(col, FrameLayout.LayoutParams(MATCH, WRAP))

        col.addView(label("VPN", 44, "#FFFFFF", true))

        val statusRow = LinearLayout(this)
        statusRow.orientation = LinearLayout.HORIZONTAL
        statusRow.gravity = Gravity.CENTER_VERTICAL
        statusRow.setPadding(dp(16), dp(20), 0, dp(8))
        val dot = View(this)
        dot.layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { rightMargin = dp(20) }
        val st = label("", 32, "#FFFFFF", true)
        statusRow.addView(dot)
        statusRow.addView(st)
        col.addView(statusRow)

        val note = label(
            "Приложение само не содержит VPN-сервера и ничего не подключает «понарошку». " +
                "Статус показывает, активно ли в системе настоящее VPN-соединение. " +
                "Для включения нужен VPN-клиент (рекомендуется WireGuard) с вашей собственной конфигурацией.",
            17, "#9A9AA5", false
        )
        note.setPadding(dp(16), 0, dp(16), dp(8))
        note.layoutParams = LinearLayout.LayoutParams(dp(760), WRAP)
        col.addView(note)

        val toggle = bigButton("Включить VPN", true) { toggleVpn() }
        col.addView(toggle)
        col.addView(bigButton("Открыть VPN-клиент", false) { openVpnClient() })
        col.addView(bigButton("Системные настройки VPN", false) { openSystemVpn() })

        vpnDot = dot
        vpnText = st
        vpnToggle = toggle
        setPage("vpn", sv, toggle)
        updateVpn()
    }

    private fun showSettings() {
        resetRefs()
        val sv = ScrollView(this)
        sv.isVerticalScrollBarEnabled = false
        val col = vbox()
        col.setPadding(dp(56), dp(36), dp(56), dp(36))
        sv.addView(col, FrameLayout.LayoutParams(MATCH, WRAP))

        col.addView(label("Настройки", 40, "#FFFFFF", true))
        val l = label("Имя туннеля WireGuard (для кнопки «Включить VPN»)", 18, "#9A9AA5", false)
        l.setPadding(dp(16), dp(24), 0, dp(8))
        col.addView(l)

        val gd = GradientDrawable()
        gd.cornerRadius = dp(14).toFloat()
        gd.setColor(c("#23232E"))
        val et = EditText(this)
        et.setText(prefs.getString("wg_tunnel", ""))
        et.hint = "например: home"
        et.setTextColor(Color.WHITE)
        et.setHintTextColor(c("#6E6E78"))
        et.textSize = 22f
        et.setSingleLine(true)
        et.inputType = InputType.TYPE_CLASS_TEXT
        et.background = gd
        et.setPadding(dp(24), dp(16), dp(24), dp(16))
        et.layoutParams = LinearLayout.LayoutParams(dp(560), WRAP).apply { leftMargin = dp(16) }
        et.setOnFocusChangeListener { _, has -> gd.setStroke(if (has) dp(3) else 0, Color.WHITE) }
        col.addView(et)

        col.addView(bigButton("Сохранить", true) {
            prefs.edit().putString("wg_tunnel", et.text.toString().trim()).apply()
            toast("Сохранено")
        })
        col.addView(bigButton("Настройки Android ТВ", false) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
                toast("Не удалось открыть системные настройки")
            }
        })
        col.addView(bigButton("Очистить избранное", false) {
            prefs.edit().remove("fav").apply()
            toast("Избранное очищено")
        })
        val about = label("BBK TV, версия 1.0\nИнтерфейс в стиле Apple TV. Это независимое приложение, не связанное с Apple.", 16, "#6E6E78", false)
        about.setPadding(dp(16), dp(32), 0, 0)
        col.addView(about)

        setPage("settings", sv, null)
    }

    // -------------------------------------------------------- launching apps

    private fun launchPackages(pkgs: List<String>): Boolean {
        for (p in pkgs) {
            val i = packageManager.getLeanbackLaunchIntentForPackage(p)
                ?: packageManager.getLaunchIntentForPackage(p)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    startActivity(i)
                    return true
                } catch (e: Exception) {
                    // пробуем следующий пакет
                }
            }
        }
        return false
    }

    private fun launch(s: Svc) {
        if (launchPackages(s.pkgs)) return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            toast("«${s.name}» не установлено — открываю сайт")
        } catch (e: ActivityNotFoundException) {
            toast("«${s.name}» не установлено, а браузера на ТВ нет. Установите приложение из магазина RuStore.")
        }
    }

    // -------------------------------------------------------------------- VPN

    private fun isVpnActive(): Boolean {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            @Suppress("DEPRECATION")
            cm.allNetworks.any { n ->
                cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun isInstalled(pkg: String): Boolean {
        return try {
            packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun circle(color: Int): GradientDrawable {
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(color)
        return g
    }

    private fun updateVpn() {
        val on = isVpnActive()
        val color = if (on) c("#30D158") else c("#6E6E78")
        homeVpnDot?.background = circle(color)
        vpnDot?.background = circle(color)
        homeVpnText?.text = if (on) "Подключено" else "Не подключено"
        vpnText?.text = if (on) "Подключено" else "Не подключено"
        vpnToggle?.text = if (on) "Отключить VPN" else "Включить VPN"
    }

    private fun toggleVpn() {
        val on = isVpnActive()
        val tunnel = prefs.getString("wg_tunnel", "")?.trim() ?: ""
        val wg = isInstalled(WG_PKG)

        if (!wg || tunnel.isEmpty()) {
            // Автоматически управлять можно только WireGuard с указанным туннелем.
            if (on || wg) {
                if (wg && tunnel.isEmpty()) {
                    toast("Чтобы включать VPN одной кнопкой, укажите имя туннеля WireGuard в Настройках. Сейчас открою VPN-клиент.")
                }
                openVpnClient()
            } else {
                toast("VPN-клиент не найден. Установите WireGuard (см. инструкцию) и добавьте свою конфигурацию.")
            }
            return
        }

        if (checkSelfPermission(WG_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(WG_PERMISSION), 1)
            toast("Разрешите управление WireGuard и нажмите кнопку ещё раз")
            return
        }

        val action = if (on) WG_DOWN else WG_UP
        sendBroadcast(Intent(action).setPackage(WG_PKG).putExtra("tunnel", tunnel))
        toast(if (on) "Команда отключения отправлена в WireGuard" else "Команда включения отправлена в WireGuard")
        handler.postDelayed({ updateVpn() }, 2500)
    }

    private fun openVpnClient() {
        if (!launchPackages(VPN_CLIENTS)) {
            toast("VPN-клиент не найден. Установите WireGuard или другой клиент и добавьте свою конфигурацию.")
        }
    }

    private fun openSystemVpn() {
        try {
            startActivity(Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e2: Exception) {
                toast("В прошивке этого ТВ нет экрана настроек VPN. Используйте кнопку «Открыть VPN-клиент».")
            }
        }
    }
}
