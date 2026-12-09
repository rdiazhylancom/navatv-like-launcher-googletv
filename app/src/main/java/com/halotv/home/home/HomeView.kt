package com.halotv.home.home

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.recyclerview.widget.RecyclerView
import com.halotv.home.data.Channel
import com.halotv.home.data.TvApp
import com.halotv.home.ui.ChannelGradients
import com.halotv.home.ui.DarkHalo
import com.halotv.home.ui.HaloColors
import com.halotv.home.ui.HaloUi
import com.halotv.home.ui.LightHalo
import com.halotv.home.ui.renderWallpaper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The home screen, built on classic Android views (like other TV launchers) so focus moves and
 * row glides run on the cheap, hardware-accelerated property-animation path.
 */
@SuppressLint("ViewConstructor")
class HomeView(
    context: Context,
    private val ui: HaloUi,
    private val callbacks: Callbacks,
) : FrameLayout(context) {

    interface Callbacks {
        fun openSearch()
        fun openSettings()
        fun openPlayStore()
        fun openEditHome()
        fun launch(app: TvApp)
        fun toggleFavorite(app: TvApp)
        fun isFavorite(app: TvApp): Boolean
        fun openChannel(index: Int)
        fun addPlaylist()
        fun region(): String
        fun clock24(): Boolean
        fun saveOrder(pkgs: List<String>)
        fun openProfiles()
        fun profileName(): String
        fun saveChannelOrder(urls: List<String>, quiet: Boolean)
        fun hideChannel(ch: Channel)
        fun restoreChannels()
        fun openWeather()
    }

    private var c: HaloColors = LightHalo
    private val main = Handler(Looper.getMainLooper())
    private val ease = DecelerateInterpolator(1.6f)

    private val wallpaper = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_XY }
    private val page = object : LinearLayout(context) {
        // Measure at natural height (may be taller than the screen); the page slides up to reveal the bottom row.
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
    }.apply { orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false }

    // Top bar
    private val logo = TextView(context)
    private val logoTv = TextView(context)
    private val navPills = LinearLayout(context)
    private val pills = ArrayList<TextView>()
    private val avatar = TextView(context)
    private val dateText = TextView(context)
    private val timeText = TextView(context)

    // Hero
    private val eyebrow = TextView(context)
    private val title = TextView(context)
    private val meta = TextView(context)
    private val desc = TextView(context)
    private val openBtn = TextView(context)
    private val favBtn = TextView(context)
    private val heroIcon = ImageView(context)
    private val heroCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val heroButtons = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; clipChildren = false }
    private val weatherBox = LinearLayout(context)
    private val wxIcon = ImageView(context)
    private val wxTemp = TextView(context)
    private val wxCond = TextView(context)
    private val wxCity = TextView(context)
    private val wxHl = TextView(context)
    private var wxOn = false
    private val spacer = View(context)
    private var heroApp: TvApp? = null

    // Rows
    private val appsLabel = TextView(context)
    private val appsMeta = TextView(context)
    val appsRow = PivotRow(context)
    private val liveLabel = TextView(context)
    private val liveMeta = TextView(context)
    private val liveRow = PivotRow(context)
    private val appsAdapter = AppsAdapter()
    private val liveAdapter = LiveAdapter()

    private var apps: List<TvApp> = emptyList()
    private var channels: List<Channel> = emptyList()
    private var lastFocus: View? = null

    private val heroUpdate = Runnable { showHero(pendingHero) }
    private var pendingHero: TvApp? = null

    init {
        clipChildren = false
        addView(wallpaper, LayoutParams(MATCH, MATCH))
        page.setPadding(dp(48), dp(14), dp(48), dp(16))
        addView(page, LayoutParams(MATCH, WRAP))

        buildTopBar()
        buildHero()

        page.addView(spacer, LinearLayout.LayoutParams(MATCH, 0))
        page.addView(sectionLabel(appsLabel, appsMeta, "Apps"), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) })
        appsRow.setPadding(0, dp(12), dp(4), dp(12))
        appsRow.adapter = appsAdapter
        page.addView(appsRow, LinearLayout.LayoutParams(MATCH, WRAP).apply { marginStart = -dp(5) })

        page.addView(sectionLabel(liveLabel, liveMeta, "Live TV"), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) })
        liveRow.setPadding(0, dp(12), dp(4), dp(12))
        liveRow.adapter = liveAdapter
        page.addView(liveRow, LinearLayout.LayoutParams(MATCH, WRAP))

        // Slide the page up a little when focus reaches the Live TV row.
        viewTreeObserver.addOnGlobalFocusChangeListener { _, new ->
            if (new == null || !isAncestorOf(new)) return@addOnGlobalFocusChangeListener
            lastFocus = new
            val inLive = isInside(new, liveRow)
            val target = if (inLive) {
                val overflow = (page.top + liveRow.bottom + page.paddingBottom) - height
                -overflow.coerceAtLeast(0).toFloat()
            } else 0f
            if (page.translationY != target) page.animate().translationY(target).setDuration(320).setInterpolator(ease).start()
        }
        applyTheme(false)
        tickClock()
    }

    // ---------- public API ----------

    fun applyTheme(dark: Boolean) {
        c = if (dark) DarkHalo else LightHalo
        wallpaper.setImageDrawable(BitmapDrawable(resources, com.halotv.home.data.Wallpaper.bitmap(context, ui.background, dark)).apply { isFilterBitmap = true })
        logo.setTextColor(c.text.toArgb()); logoTv.setTextColor(c.accent.toArgb())
        navPills.background = round(c.glass.toArgb(), dp(50).toFloat(), c.glassBorder.toArgb())
        styleWeather(weatherBox.isFocused)
        pills.forEach { stylePill(it, it.isFocused, compact = true) }
        dateText.setTextColor(c.subText.toArgb()); timeText.setTextColor(c.text.toArgb())
        eyebrow.setTextColor(c.accent.toArgb()); title.setTextColor(c.text.toArgb())
        meta.setTextColor(c.subText.toArgb()); desc.setTextColor(c.subText.toArgb())
        stylePill(openBtn, openBtn.isFocused, primary = true); stylePill(favBtn, favBtn.isFocused)
        listOf(appsLabel, liveLabel).forEach { it.setTextColor(c.text.toArgb()) }
        listOf(appsMeta, liveMeta).forEach { it.setTextColor(c.faintText.toArgb()) }
        appsAdapter.notifyDataSetChanged(); liveAdapter.notifyDataSetChanged()
    }

    fun setApps(list: List<TvApp>) {
        val firstLoad = apps.isEmpty() && list.isNotEmpty()
        if (moving != null && list.map { it.pkg } == apps.map { it.pkg }) return
        if (moving != null) { moving = null; appsMeta.setTextColor(c.faintText.toArgb()) }
        val hadFocus = appsRow.hasFocus()
        val keepPkg = pendingFocusPkg ?: (appsRow.focusedChild?.tag as? TvApp)?.pkg
        pendingFocusPkg = null
        apps = list
        appsMeta.text = callbacks.region()
        appsAdapter.notifyDataSetChanged()
        if (keepPkg != null) { val i = list.indexOfFirst { it.pkg == keepPkg }.coerceAtLeast(0); appsRow.post { if (hadFocus && !ui.overlayActive) appsRow.focusPosition(i) } }
        if (heroApp == null || list.none { it.pkg == heroApp?.pkg }) showHero(list.firstOrNull())
        else updateFav()
        if (firstLoad && !ui.overlayActive) post { focusFirst() }
    }

    fun setChannels(list: List<Channel>, demo: Boolean) {
        if (movingCh != null && list.map { it.url } == channels.map { it.url }) return
        movingCh = null
        val hadFocus = liveRow.hasFocus()
        val keepPos = pendingFocusUrl?.let { u -> list.indexOfFirst { it.url == u } }?.takeIf { it >= 0 }
            ?: liveRow.focusedChild?.let { liveRow.getChildAdapterPosition(it) } ?: -1
        pendingFocusUrl = null
        channels = list.take(60)
        liveMeta.text = if (demo) "${list.size} channels" else "${list.size} · IPTV"
        liveAdapter.notifyDataSetChanged()
        if (keepPos >= 0) { val i = keepPos.coerceAtMost(channels.size); liveRow.post { if (hadFocus && !ui.overlayActive) liveRow.focusPosition(i) } }
    }

    fun focusFirst() {
        page.animate().translationY(0f).setDuration(200).start()
        appsRow.scrollToPosition(0)
        appsRow.post { appsRow.focusPosition(0) }
    }

    fun restoreFocus() {
        val v = lastFocus
        if (v != null && v.isAttachedToWindow && v.isShown) v.requestFocus() else focusFirst()
    }

    fun refreshTexts() { styleAvatar(avatar.isFocused); appsMeta.text = callbacks.region(); updateFav(); tickClockOnce() }

    private fun styleAvatar(focused: Boolean) {
        val name = callbacks.profileName()
        avatar.text = name.firstOrNull()?.takeIf { it.isLetterOrDigit() }?.uppercase() ?: ""
        avatar.setTextColor(0xFFFFFFFF.toInt())
        avatar.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF8E8BFF.toInt(), 0xFF4A3FD6.toInt())).apply {
            shape = GradientDrawable.OVAL
            if (focused) setStroke(dp(3), 0xFFFFFFFF.toInt()) else setStroke(dp(1), c.glassBorder.toArgb())
        }
        // The real profile picture (copied from Google TV's picker) when we have it; otherwise the initial or a person glyph.
        val photo = photoFor(callbacks.profileName())
        if (photo != null) {
            avatar.text = ""
            avatar.foreground = android.graphics.drawable.InsetDrawable(androidx.core.graphics.drawable.RoundedBitmapDrawableFactory.create(resources, photo).apply { isCircular = true }, dp(3))
        } else avatar.foreground = if (avatar.text.isEmpty()) PersonGlyph() else null
    }

    private var photoCache: Triple<String, Long, android.graphics.Bitmap>? = null
    private fun photoFor(name: String): android.graphics.Bitmap? {
        if (name.isBlank()) return null
        val f = com.halotv.home.data.Profile.photoFile(context, name)
        if (!f.exists()) return null
        photoCache?.let { if (it.first == name && it.second == f.lastModified()) return it.third }
        val b = android.graphics.BitmapFactory.decodeFile(f.path) ?: return null
        photoCache = Triple(name, f.lastModified(), b)
        return b
    }

    // ---------- building ----------

    private fun buildTopBar() {
        val bar = FrameLayout(context).apply { clipChildren = false }
        val logoRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        logo.text = "halo"; logo.textSize = 15f; logo.typeface = Typeface.DEFAULT_BOLD; logo.letterSpacing = 0.02f
        logoTv.text = " tv"; logoTv.textSize = 8f; logoTv.typeface = MEDIUM
        // Round profile badge next to the logo, like Google TV's own home: OK opens the profile picker.
        avatar.gravity = Gravity.CENTER; avatar.textSize = 17f; avatar.typeface = Typeface.DEFAULT_BOLD
        avatar.isFocusable = true; avatar.isClickable = true
        styleAvatar(false)
        makeFocusable(avatar, 1.15f) { focused -> styleAvatar(focused) }
        avatar.setOnClickListener { callbacks.openProfiles() }
        logoRow.addView(avatar, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) })
        logoRow.addView(logo); logoRow.addView(logoTv, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(5) })
        bar.addView(logoRow, LayoutParams(WRAP, WRAP, Gravity.START or Gravity.CENTER_VERTICAL))

        navPills.orientation = LinearLayout.HORIZONTAL
        navPills.setPadding(dp(4), dp(4), dp(4), dp(4))
        navPills.clipChildren = false
        listOf("Home" to { focusFirst() }, "Store" to { callbacks.openPlayStore() },
            "Search" to { callbacks.openSearch() }, "Settings" to { callbacks.openSettings() }).forEach { (label, action) ->
            val p = pill(label, compact = true, selected = label == "Home") { action() }
            pills += p
            navPills.addView(p, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(2); marginEnd = dp(2) })
        }
        bar.addView(navPills, LayoutParams(WRAP, WRAP, Gravity.CENTER))

        val right = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        dateText.textSize = 11f
        timeText.textSize = 16f; timeText.typeface = MEDIUM
        right.addView(dateText)
        right.addView(timeText, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(12) })
        bar.addView(right, LayoutParams(WRAP, WRAP, Gravity.END or Gravity.CENTER_VERTICAL))
        page.addView(bar, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun buildHero() {
        val hero = FrameLayout(context).apply { clipChildren = false }
        val col = heroCol
        eyebrow.textSize = 10f; eyebrow.typeface = Typeface.DEFAULT_BOLD; eyebrow.letterSpacing = 0.14f; eyebrow.isAllCaps = true
        title.textSize = 32f; title.typeface = Typeface.DEFAULT_BOLD; title.maxLines = 1; title.ellipsize = TextUtils.TruncateAt.END; title.letterSpacing = -0.01f
        meta.textSize = 11f
        desc.textSize = 12f; desc.maxLines = 2; desc.ellipsize = TextUtils.TruncateAt.END
        col.addView(eyebrow)
        col.addView(title, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(4) })
        col.addView(meta, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(2) })
        col.addView(desc, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(7) })
        hero.addView(col, LayoutParams((resources.displayMetrics.widthPixels * 0.52f).toInt(), WRAP, Gravity.TOP or Gravity.START))

        val buttons = heroButtons
        openBtn.text = "▶  Open"
        stylePill(openBtn, false, primary = true)
        makeFocusable(openBtn, 1.06f) { focused -> stylePill(openBtn, focused, primary = true) }
        openBtn.setOnClickListener { heroApp?.let(callbacks::launch) }
        favBtn.text = "☆  Add to favorites"
        stylePill(favBtn, false)
        makeFocusable(favBtn, 1.06f) { focused -> stylePill(favBtn, focused) }
        favBtn.setOnClickListener { heroApp?.let { callbacks.toggleFavorite(it); post { updateFav() } } }
        buttons.addView(openBtn)
        buttons.addView(favBtn, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(10) })
        hero.addView(buttons, LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.START))

        heroIcon.scaleType = ImageView.ScaleType.CENTER_CROP
        heroIcon.forceHasOverlappingRendering(false)
        hero.addView(heroIcon, LayoutParams(dp(112), dp(112), Gravity.END or Gravity.CENTER_VERTICAL))
        buildWeather()
        hero.addView(weatherBox, LayoutParams(WRAP, WRAP, Gravity.END or Gravity.CENTER_VERTICAL))

        page.addView(hero, LinearLayout.LayoutParams(MATCH, dp(144)).apply { topMargin = dp(8) })
    }

    private fun sectionLabel(t: TextView, m: TextView, text: String): View {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM }
        t.text = text; t.textSize = 15f; t.typeface = MEDIUM
        m.textSize = 10f
        row.addView(t); row.addView(m, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(7); bottomMargin = dp(2) })
        return row
    }

    // ---------- hero ----------

    private fun requestHero(app: TvApp) {
        pendingHero = app
        main.removeCallbacks(heroUpdate)
        main.postDelayed(heroUpdate, 70)
    }

    private fun buildWeather() {
        weatherBox.orientation = LinearLayout.HORIZONTAL; weatherBox.gravity = Gravity.CENTER_VERTICAL
        weatherBox.setPadding(dp(18), dp(12), dp(22), dp(12)); weatherBox.visibility = GONE
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        wxTemp.textSize = 30f; wxTemp.typeface = Typeface.DEFAULT_BOLD
        wxCond.textSize = 12f; wxCity.textSize = 11f; wxHl.textSize = 11f
        wxCity.maxLines = 1; wxCity.ellipsize = TextUtils.TruncateAt.END; wxCity.maxWidth = dp(150)
        col.addView(wxTemp); col.addView(wxCond); col.addView(wxCity); col.addView(wxHl)
        weatherBox.addView(wxIcon, LinearLayout.LayoutParams(dp(64), dp(64)).apply { marginEnd = dp(12) })
        weatherBox.addView(col)
        makeFocusable(weatherBox, 1.04f) { f -> styleWeather(f) }
        weatherBox.setOnClickListener { callbacks.openWeather() }
        styleWeather(false)
    }

    private fun styleWeather(focused: Boolean) {
        weatherBox.background = round(c.glass.toArgb(), dp(26).toFloat(), if (focused) c.text.toArgb() else c.glassBorder.toArgb()).also { if (focused) (it as GradientDrawable).setStroke(dp(2), c.text.toArgb()) }
        wxTemp.setTextColor(c.text.toArgb()); wxCond.setTextColor(c.text.toArgb()); wxCity.setTextColor(c.subText.toArgb()); wxHl.setTextColor(c.subText.toArgb())
    }

    fun setWeather(on: Boolean, city: String, w: com.halotv.home.data.WeatherNow?) {
        weatherBox.visibility = if (on) VISIBLE else GONE
        if (on != wxOn) { wxOn = on; layoutHero() }
        if (!on) return
        styleWeather(weatherBox.isFocused)
        if (city.isBlank()) {
            wxIcon.setImageDrawable(WeatherIcon(2, false)); wxTemp.text = "Weather"; wxTemp.textSize = 20f
            wxCond.text = "Press OK to add your city"; wxCity.text = ""; wxHl.text = ""
        } else if (w == null) {
            wxIcon.setImageDrawable(WeatherIcon(3, false)); wxTemp.text = "—"; wxTemp.textSize = 30f
            wxCond.text = "Loading…"; wxCity.text = city.substringBefore(','); wxHl.text = ""
        } else {
            wxIcon.setImageDrawable(WeatherIcon(w.code, w.night)); wxTemp.textSize = 30f
            wxTemp.text = "${w.temp}°${if (w.fahrenheit) "F" else "C"}"
            wxCond.text = com.halotv.home.data.Weather.describe(w.code); wxCity.text = city.substringBefore(',')
            wxHl.text = "H ${w.high}°  L ${w.low}°"
        }
    }

    /** Weather widget on: app icon moves to the left of the text. Off: icon sits at the right, under the date and time. */
    private fun layoutHero() {
        val left = wxOn
        val ip = heroIcon.layoutParams as FrameLayout.LayoutParams
        ip.gravity = (if (left) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
        ip.marginStart = 0; ip.marginEnd = 0
        heroIcon.layoutParams = ip
        val off = if (left) dp(112 + 22) else 0
        (heroCol.layoutParams as FrameLayout.LayoutParams).marginStart = off
        (heroButtons.layoutParams as FrameLayout.LayoutParams).marginStart = off
        heroCol.requestLayout(); heroButtons.requestLayout()
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (height == 0 || page.height == 0) return
        val lp = spacer.layoutParams
        val content = page.height - lp.height
        // Push the Live TV row down so it sits near the bottom edge with only a little dead space.
        val want = (height - content + dp(8)).coerceIn(0, dp(150))
        if (kotlin.math.abs(want - lp.height) > dp(2)) post { lp.height = want; spacer.layoutParams = lp }
    }

    private fun showHero(app: TvApp?) {
        if (app?.pkg == heroApp?.pkg && heroApp != null) return
        heroApp = app
        eyebrow.text = if (app != null) "Featured · ${app.category}" else "Welcome"
        title.text = app?.label ?: "Halo TV"
        meta.text = if (app != null) "${callbacks.region()}  •  TV app" else "Your TV, calm and simple"
        desc.text = app?.description ?: "Add apps to build your row."
        updateFav()
        if (app != null) {
            heroIcon.animate().cancel()
            heroIcon.alpha = 0f; heroIcon.scaleX = 0.96f; heroIcon.scaleY = 0.96f
            heroIcon.setImageBitmap(circleIcon(app))
            heroIcon.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(340).setInterpolator(ease).start()
        } else heroIcon.setImageDrawable(null)
    }

    private fun updateFav() {
        val fav = heroApp?.let(callbacks::isFavorite) == true
        favBtn.text = if (fav) "★  In favorites" else "☆  Add to favorites"
        for (i in 0 until appsRow.childCount) {
            val v = appsRow.getChildAt(i); val a = v.tag as? TvApp ?: continue
            (v as? ViewGroup)?.getChildAt(0)?.let { f -> (f as? ViewGroup)?.findViewWithTag<View>("star")?.visibility = if (callbacks.isFavorite(a)) VISIBLE else GONE }
        }
    }

    // ---------- clock ----------

    private fun tickClockOnce() {
        val now = Date()
        dateText.text = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now)
        timeText.text = SimpleDateFormat(if (callbacks.clock24()) "HH:mm" else "h:mm a", Locale.getDefault()).format(now)
    }

    private fun tickClock() {
        tickClockOnce()
        main.postDelayed({ tickClock() }, 15_000)
    }

    // ---------- adapters ----------

    private inner class AppsAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = apps.size + 1
        override fun getItemViewType(position: Int) = if (position < apps.size) 0 else 1
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
            object : RecyclerView.ViewHolder(tileView(viewType == 1)) {}

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val root = holder.itemView as LinearLayout
            val frame = root.getChildAt(0) as FrameLayout
            val icon = frame.getChildAt(0) as ImageView
            val label = root.getChildAt(1) as TextView
            label.setTextColor(if (position < apps.size) c.text.toArgb() else c.subText.toArgb())
            if (position < apps.size) {
                val app = apps[position]
                icon.setImageBitmap(circleIcon(app))
                icon.background = null
                label.text = app.label
                root.setOnClickListener { if (moving == null) callbacks.launch(app) }
                root.setOnLongClickListener { startMove(root); true }
                frame.findViewWithTag<View>("star")?.visibility = if (callbacks.isFavorite(app)) VISIBLE else GONE
                root.tag = app
            } else {
                icon.setImageDrawable(null)
                icon.background = round(c.glass.toArgb(), dp(35).toFloat(), c.glassBorder.toArgb())
                label.text = "Add apps"
                root.setOnClickListener { callbacks.openEditHome() }
                root.setOnLongClickListener(null)
                frame.findViewWithTag<View>("star")?.visibility = GONE
                root.tag = null
            }
            setTileFocused(root, root.isFocused, animate = false)
            root.alpha = 1f
        }
    }

    private fun tileView(isAdd: Boolean): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            isFocusable = true
            isClickable = true
            layoutParams = RecyclerView.LayoutParams(WRAP, WRAP).apply { marginEnd = dp(12) }
        }
        val frame = FrameLayout(context).apply { setPadding(dp(5), dp(5), dp(5), dp(5)); outlineProvider = roundOutline(dp(40).toFloat()) }
        val icon = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        frame.addView(icon, LayoutParams(dp(70), dp(70)))
        if (isAdd) {
            val plus = TextView(context).apply { text = "+"; textSize = 26f; gravity = Gravity.CENTER; setTextColor(c.subText.toArgb()) }
            frame.addView(plus, LayoutParams(dp(70), dp(70)).apply { leftMargin = 0 })
        }
        val star = TextView(context).apply {
            text = "★"; textSize = 11f; gravity = Gravity.CENTER; tag = "star"; visibility = GONE
            setTextColor(0xFFFFFFFF.toInt()); background = round(0xFFFFB020.toInt(), dp(10).toFloat())
        }
        frame.addView(star, LayoutParams(dp(20), dp(20), Gravity.TOP or Gravity.END).apply { topMargin = dp(3); marginEnd = dp(3) })
        root.addView(frame, LinearLayout.LayoutParams(dp(80), dp(80)))
        val label = TextView(context).apply {
            textSize = 11f; typeface = MEDIUM; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER
        }
        root.addView(label, LinearLayout.LayoutParams(dp(86), WRAP).apply { topMargin = dp(7) })
        root.setOnFocusChangeListener { v, has ->
            setTileFocused(v as LinearLayout, has, animate = true)
            if (has) (v.tag as? TvApp)?.let(::requestHero)
        }
        return root
    }

    private fun setTileFocused(root: LinearLayout, focused: Boolean, animate: Boolean) {
        val frame = root.getChildAt(0) as FrameLayout
        frame.foreground = if (focused && moving != null && root.tag == moving) moveRing(dp(40).toFloat()) else if (focused) ring(dp(40).toFloat()) else null
        val s = if (focused) 1.12f else 1f
        if (animate) frame.animate().scaleX(s).scaleY(s).setDuration(260).setInterpolator(ease).start()
        else { frame.scaleX = s; frame.scaleY = s }
    }

    private inner class LiveAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = channels.size + 1
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
            object : RecyclerView.ViewHolder(cardView()) {}

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val card = holder.itemView as FrameLayout
            val logo = card.getChildAt(0) as ImageView
            val num = card.getChildAt(1) as TextView
            val name = card.getChildAt(2) as TextView
            val ch = channels.getOrNull(position)
            val (a, b) = ChannelGradients[position % ChannelGradients.size]
            if (ch != null) {
                val hasLogo = ch.logo.isNotBlank()
                card.background = if (hasLogo) round(if (c.dark) 0xFFE4E4E8.toInt() else 0xFFFFFFFF.toInt(), dp(22).toFloat(), c.glassBorder.toArgb())
                    else GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(a.toArgb(), b.toArgb())).apply { cornerRadius = dp(22).toFloat() }
                LogoLoader.load(context, if (ch.logo.isBlank()) "initial:" + initials(ch.name) else ch.logo, logo, dp(110))
                num.text = "${ch.number}"
                num.setTextColor(if (hasLogo) 0xFF8C8EA0.toInt() else 0xFFFFFFFF.toInt())
                name.text = ch.name
                name.setTextColor(if (hasLogo) 0xFF14151E.toInt() else 0xFFFFFFFF.toInt())
                card.setOnClickListener {
                    if (removeArmed == ch.url) { removeArmed = null; callbacks.hideChannel(ch) } else callbacks.openChannel(position)
                }
                card.setOnLongClickListener { startChMove(card, ch); true }
                if (removeArmed == ch.url) { name.text = "OK: remove · Back: keep"; name.setTextColor(0xFFE5484D.toInt()) }
            } else {
                LogoLoader.load(context, "", logo, 0)
                card.background = round(c.glassStrong.toArgb(), dp(22).toFloat(), c.glassBorder.toArgb())
                num.text = ""
                name.text = "+  Add channels"; name.setTextColor(c.text.toArgb())
                card.setOnClickListener { callbacks.addPlaylist() }
                card.setOnLongClickListener { callbacks.restoreChannels(); true }
            }
            card.foreground = when {
                ch != null && removeArmed == ch.url -> moveRing(dp(22).toFloat(), 0xFFE5484D.toInt())
                ch != null && movingCh?.url == ch.url -> moveRing(dp(22).toFloat())
                card.isFocused -> ring(dp(22).toFloat())
                else -> null
            }
        }
    }

    private fun initials(n: String) = n.split(' ', '-').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "TV" }

    private fun cardView(): View {
        val card = FrameLayout(context).apply {
            isFocusable = true; isClickable = true
            setPadding(dp(14), dp(8), dp(14), dp(8))
            layoutParams = RecyclerView.LayoutParams(dp(150), dp(84)).apply { marginEnd = dp(14) }
        }
        val logo = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER; adjustViewBounds = false }
        val num = TextView(context).apply { textSize = 10f; typeface = Typeface.DEFAULT_BOLD }
        val name = TextView(context).apply { textSize = 11f; typeface = MEDIUM; maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        card.addView(logo, LayoutParams(MATCH, dp(46), Gravity.TOP).apply { topMargin = dp(4) })
        card.addView(num, LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.START))
        card.addView(name, LayoutParams(MATCH, WRAP, Gravity.BOTTOM or Gravity.START))
        card.setOnFocusChangeListener { v, has ->
            if (!has && removeArmed != null) { removeArmed = null; liveAdapter.notifyItemChanged(liveRow.getChildAdapterPosition(v)) }
            (v as FrameLayout).foreground = if (has && movingCh != null) moveRing(dp(22).toFloat()) else if (has) ring(dp(22).toFloat()) else null
            val s = if (has) 1.08f else 1f
            v.animate().scaleX(s).scaleY(s).setDuration(240).setInterpolator(ease).start()
        }
        return card
    }

    // ---------- small helpers ----------

    private fun pill(text: String, compact: Boolean = false, selected: Boolean = false, onClick: () -> Unit): TextView {
        val t = TextView(context)
        t.text = text
        t.tag = selected
        if (compact) { t.setCompoundDrawablesRelative(NavIcon(text).apply { setBounds(0, 0, dp(15), dp(15)) }, null, null, null); t.compoundDrawablePadding = dp(6) }
        stylePill(t, false, compact = compact)
        makeFocusable(t, 1.06f) { focused -> stylePill(t, focused, compact = compact) }
        t.setOnClickListener { onClick() }
        return t
    }

    private fun stylePill(t: TextView, focused: Boolean, primary: Boolean = false, compact: Boolean = false) {
        val selected = t.tag == true
        val bg = when {
            focused -> c.accent.toArgb()
            primary -> c.primaryBtn.toArgb()
            selected -> c.chip.toArgb()
            compact -> 0
            else -> c.glass.toArgb()
        }
        val border = if (!primary && !compact && !focused) c.glassBorder.toArgb() else 0
        t.background = round(bg, dp(50).toFloat(), border)
        t.setTextColor(when { focused -> 0xFFFFFFFF.toInt(); primary -> c.primaryBtnText.toArgb(); else -> c.text.toArgb() })
        (t.compoundDrawablesRelative[0] as? NavIcon)?.let { it.color = t.currentTextColor; it.invalidateSelf() }
        t.textSize = if (compact) 11f else 12f
        t.typeface = MEDIUM
        if (compact) t.setPadding(dp(12), dp(6), dp(12), dp(6)) else t.setPadding(dp(16), dp(9), dp(16), dp(9))
    }

    private fun makeFocusable(v: View, scale: Float, onFocus: (Boolean) -> Unit) {
        v.isFocusable = true
        v.isClickable = true
        v.setOnFocusChangeListener { view, has ->
            onFocus(has)
            val s = if (has) scale else 1f
            view.animate().scaleX(s).scaleY(s).setDuration(180).setInterpolator(ease).start()
        }
    }

    private fun moveRing(radius: Float, color: Int = 0xFFFFB020.toInt()) = GradientDrawable().apply {
        cornerRadius = radius; setStroke(dp(3), color)
    }

    // ---------- reorder apps (hold OK on a tile, then ◀ ▶, OK/Back to finish) ----------
    private var moving: TvApp? = null
    private var pendingFocusPkg: String? = null
    private var movingCh: Channel? = null
    private var pendingFocusUrl: String? = null

    // ---------- reorder channels (hold OK, ◀ ▶, OK to finish, ▼ to remove) ----------
    private fun startChMove(card: View, ch: Channel) {
        movingCh = ch
        card.isPressed = false
        liveMeta.text = "Moving “${ch.name}” · ◀ ▶ move · OK done · ▼ remove"
        liveMeta.setTextColor(0xFFFFB020.toInt())
        (card as FrameLayout).foreground = moveRing(dp(12).toFloat())
    }

    private fun finishChMove(save: Boolean = true, quiet: Boolean = false) {
        val ch = movingCh ?: return
        movingCh = null
        liveMeta.setTextColor(c.faintText.toArgb())
        liveMeta.text = "${channels.size} channels"
        pendingFocusUrl = ch.url
        val pos = channels.indexOfFirst { it.url == ch.url }
        liveAdapter.notifyItemChanged(pos)
        if (save) callbacks.saveChannelOrder(channels.map { it.url }, quiet)
    }

    private fun chMoveKey(event: android.view.KeyEvent): Boolean {
        val ch = movingCh ?: return false
        if (event.action != android.view.KeyEvent.ACTION_DOWN) return true
        if (event.repeatCount > 0 && event.keyCode in setOf(android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER)) return true
        val from = channels.indexOfFirst { it.url == ch.url }
        val to = when (event.keyCode) {
            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> from - 1
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> from + 1
            android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                finishChMove(quiet = true); removeArmed = ch.url; liveAdapter.notifyItemChanged(from); return true
            }
            android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_BACK,
            android.view.KeyEvent.KEYCODE_DPAD_UP -> { finishChMove(); return true }
            else -> return true
        }
        if (from < 0 || to < 0 || to >= channels.size) return true
        channels = channels.toMutableList().apply { add(to, removeAt(from)) }
        liveAdapter.notifyItemMoved(from, to)
        liveRow.post {
            val v = liveRow.layoutManager?.findViewByPosition(to) ?: return@post
            v.requestFocus()
            liveRow.layoutManager?.requestChildRectangleOnScreen(liveRow, v, android.graphics.Rect(0, 0, v.width, v.height), false)
        }
        return true
    }
    private var removeArmed: String? = null

    private fun startMove(tile: LinearLayout) {
        val app = tile.tag as? TvApp ?: return
        moving = app
        tile.isPressed = false
        appsMeta.text = "Moving “${app.label}” · ◀ ▶ to move · OK to finish"
        appsMeta.setTextColor(0xFFFFB020.toInt())
        setTileFocused(tile, true, animate = false)
    }

    private fun finishMove() {
        val app = moving ?: return
        moving = null
        pendingFocusPkg = app.pkg
        appsMeta.text = callbacks.region(); appsMeta.setTextColor(c.faintText.toArgb())
        callbacks.saveOrder(apps.map { it.pkg })
        val pos = apps.indexOfFirst { it.pkg == app.pkg }
        appsAdapter.notifyItemChanged(pos)
    }

    /** Handles keys while moving an app; returns true if consumed. */
    private fun moveKey(event: android.view.KeyEvent): Boolean {
        val app = moving ?: return false
        if (event.action != android.view.KeyEvent.ACTION_DOWN) return true
        if (event.repeatCount > 0 && event.keyCode in setOf(android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER)) return true
        val from = apps.indexOfFirst { it.pkg == app.pkg }
        val to = when (event.keyCode) {
            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> from - 1
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> from + 1
            android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_BACK,
            android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_DPAD_DOWN -> { finishMove(); return true }
            else -> return true
        }
        if (from < 0 || to < 0 || to >= apps.size) return true
        apps = apps.toMutableList().apply { add(to, removeAt(from)) }
        appsAdapter.notifyItemMoved(from, to)
        appsRow.post {
            val v = appsRow.layoutManager?.findViewByPosition(to) ?: return@post
            v.requestFocus()
            appsRow.layoutManager?.requestChildRectangleOnScreen(appsRow, v, android.graphics.Rect(0, 0, v.width, v.height), false)
        }
        return true
    }

    private var swallowUp = -1

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.action == android.view.KeyEvent.ACTION_UP && event.keyCode == swallowUp) { swallowUp = -1; return true }
        if (moving != null && moveKey(event)) { if (moving == null) swallowUp = event.keyCode; return true }
        if (movingCh != null && chMoveKey(event)) { if (movingCh == null) swallowUp = event.keyCode; return true }
        if (removeArmed != null && event.keyCode == android.view.KeyEvent.KEYCODE_BACK) {
            if (event.action == android.view.KeyEvent.ACTION_UP) {
                val pos = channels.indexOfFirst { it.url == removeArmed }
                removeArmed = null; liveAdapter.notifyItemChanged(pos)
                liveRow.post { liveRow.layoutManager?.findViewByPosition(pos)?.requestFocus() }
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun ring(radius: Float) = GradientDrawable().apply {
        cornerRadius = radius
        setStroke(dp(3), c.accent.toArgb())
        setColor(0)
    }

    private fun round(color: Int, radius: Float, stroke: Int = 0) = GradientDrawable().apply {
        cornerRadius = radius
        setColor(color)
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    /** Round app icons are cropped once into a circular bitmap, so no per-frame clipping is needed while scrolling. */
    private val circleCache = HashMap<String, android.graphics.Bitmap>()
    private fun circleIcon(app: TvApp): android.graphics.Bitmap = circleCache.getOrPut(app.pkg) {
        val src = app.icon.asAndroidBitmap()
        val size = minOf(src.width, src.height).coerceAtMost(256)
        val out = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        val sq = minOf(src.width, src.height)
        val m = android.graphics.Matrix().apply {
            val k = size.toFloat() / sq
            setScale(k, k); postTranslate(-(src.width - sq) / 2f * k, -(src.height - sq) / 2f * k)
        }
        paint.shader = android.graphics.BitmapShader(src, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP).apply { setLocalMatrix(m) }
        android.graphics.Canvas(out).drawCircle(size / 2f, size / 2f, size / 2f, paint)
        out
    }

    private fun roundOutline(radius: Float) = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius)
    }

    private fun isAncestorOf(v: View): Boolean {
        var p = v.parent
        while (p != null) { if (p === this) return true; p = p.parent }
        return false
    }

    private fun isInside(v: View, group: ViewGroup): Boolean {
        var p: Any? = v
        while (p is View) { if (p === group) return true; p = p.parent }
        return false
    }

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun onDetachedFromWindow() { main.removeCallbacksAndMessages(null); super.onDetachedFromWindow() }

    companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
}

/** Simple head-and-shoulders glyph for profiles whose name can't be read. */
private class PersonGlyph : android.graphics.drawable.Drawable() {
    private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    override fun draw(c: android.graphics.Canvas) {
        val w = bounds.width().toFloat(); val h = bounds.height().toFloat(); val cx = bounds.exactCenterX()
        c.drawCircle(cx, bounds.top + h * 0.38f, w * 0.16f, p)
        c.save(); c.clipRect(bounds.left.toFloat(), bounds.top + h * 0.58f, bounds.right.toFloat(), bounds.top + h * 0.82f)
        c.drawOval(cx - w * 0.27f, bounds.top + h * 0.58f, cx + w * 0.27f, bounds.top + h * 1.15f, p); c.restore()
    }
    override fun setAlpha(a: Int) { p.alpha = a }
    override fun setColorFilter(f: android.graphics.ColorFilter?) { p.colorFilter = f }
    @Suppress("DEPRECATION") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}
