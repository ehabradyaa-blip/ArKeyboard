package com.ehab.arkeyboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.text.TextUtils
import android.util.LruCache
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import java.io.File
import java.util.concurrent.Executors

class KeyboardService : InputMethodService() {

    companion object {
        /** Maximum number of clipboard entries kept in the history. */
        const val MAX_UNPINNED = 5000

        private const val PAGE = 60
        private const val BODY_DP = 236
        private const val STRIP_DP = 44
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

        private val BG = Color.parseColor("#1F2328")
        private val KEY = Color.parseColor("#3A3F47")
        private val KEY_SPECIAL = Color.parseColor("#2A2E34")
        private val KEY_PRESSED = Color.parseColor("#5A616B")
        private val ACCENT = Color.parseColor("#3D7BF0")
        private val DIM = Color.parseColor("#9AA3AD")
    }

    private lateinit var store: ClipStore
    private lateinit var clipboard: ClipboardManager
    private lateinit var prefs: SharedPreferences

    private val ui = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val thumbs = LruCache<String, Bitmap>(80)
    private val glyphPaint = Paint()

    private lateinit var body: FrameLayout
    private lateinit var stripScroll: HorizontalScrollView
    private lateinit var stripRow: LinearLayout

    private var lang = "ar"
    private var shift = 0
    private var lastShiftTap = 0L
    private var sensitiveField = false
    private var lastCaptured: String? = null
    private var stripLoaded = 0
    private var stripHasMore = true
    private var symTab = 0
    private var emojiTab = 1

    private val letterKeys = ArrayList<Pair<TextView, String>>()
    private var shiftKey: TextView? = null
    private val emojiCache = HashMap<Int, List<String>>()

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (captureClip(true) && ::stripRow.isInitialized) {
            ui.post { refreshStrip() }
        }
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    override fun onCreate() {
        super.onCreate()
        store = ClipStore(this)
        clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        prefs = getSharedPreferences("kb", Context.MODE_PRIVATE)
        lang = prefs.getString("lang", "ar") ?: "ar"
        clipboard.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        try {
            clipboard.removePrimaryClipChangedListener(clipListener)
        } catch (e: Exception) {
        }
        io.shutdown()
        store.close()
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.layoutDirection = View.LAYOUT_DIRECTION_LTR
        root.setBackgroundColor(BG)

        val sc = HorizontalScrollView(this)
        sc.isHorizontalScrollBarEnabled = false
        sc.isFillViewport = true
        sc.layoutDirection = View.LAYOUT_DIRECTION_LTR
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        sc.addView(row, FrameLayout.LayoutParams(WRAP, MATCH))
        sc.setOnScrollChangeListener { v, scrollX, _, _, _ ->
            if (stripHasMore && scrollX + v.width >= stripRow.width - dp(120)) {
                ui.post { loadMore() }
            }
        }
        stripScroll = sc
        stripRow = row
        root.addView(sc, LinearLayout.LayoutParams(MATCH, dp(STRIP_DP)))

        val b = FrameLayout(this)
        body = b
        root.addView(b, LinearLayout.LayoutParams(MATCH, dp(BODY_DP)))

        showLetters()
        refreshStrip()
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (!::body.isInitialized) return
        sensitiveField = isPasswordField(info)
        stripScroll.visibility = if (sensitiveField) View.GONE else View.VISIBLE
        if (!restarting) {
            shift = 0
            val caps = if (info != null) (currentInputConnection?.getCursorCapsMode(info.inputType) ?: 0) else 0
            if (lang == "en" && caps != 0) shift = 1
            showLetters()
        }
        if (!sensitiveField && captureClip(false)) refreshStrip()
    }

    // ------------------------------------------------------------------
    // Small UI helpers
    // ------------------------------------------------------------------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun rect(color: Int, radiusDp: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.setCornerRadius(dp(radiusDp).toFloat())
        return g
    }

    private fun keyBg(special: Boolean): StateListDrawable {
        val sl = StateListDrawable()
        sl.addState(intArrayOf(android.R.attr.state_pressed), rect(KEY_PRESSED, 6))
        sl.addState(intArrayOf(), rect(if (special) KEY_SPECIAL else KEY, 6))
        return sl
    }

    private fun key(label: String, weight: Float, special: Boolean, sp: Float, onClick: () -> Unit): TextView {
        val tv = TextView(this)
        tv.text = label
        tv.textSize = sp
        tv.gravity = Gravity.CENTER
        tv.setTextColor(Color.WHITE)
        tv.background = keyBg(special)
        val lp = LinearLayout.LayoutParams(0, MATCH, weight)
        lp.setMargins(dp(2), dp(3), dp(2), dp(3))
        tv.layoutParams = lp
        tv.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        }
        return tv
    }

    private fun spacer(weight: Float): View {
        val v = View(this)
        v.layoutParams = LinearLayout.LayoutParams(0, MATCH, weight)
        return v
    }

    private fun row(keys: List<View>): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.layoutParams = LinearLayout.LayoutParams(MATCH, 0, 1f)
        for (k in keys) r.addView(k)
        return r
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun commit(s: String) {
        currentInputConnection?.commitText(s, 1)
    }

    private fun deleteBack() {
        val ic = currentInputConnection ?: return
        val sel = ic.getSelectedText(0)
        if (!sel.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }
    }

    private fun attachRepeat(v: View, action: () -> Unit) {
        var runnable: Runnable? = null
        v.setOnTouchListener { view, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.isPressed = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    action()
                    val r = object : Runnable {
                        override fun run() {
                            action()
                            ui.postDelayed(this, 45)
                        }
                    }
                    runnable = r
                    ui.postDelayed(r, 400)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.isPressed = false
                    runnable?.let { ui.removeCallbacks(it) }
                    runnable = null
                }
            }
            true
        }
    }

    private fun backspaceKey(weight: Float): TextView {
        val k = key("⌫", weight, true, 20f) { }
        attachRepeat(k) { deleteBack() }
        return k
    }

    private fun onEnter() {
        val ic = currentInputConnection ?: return
        val ei = currentInputEditorInfo
        if (ei != null) {
            val action = ei.imeOptions and EditorInfo.IME_MASK_ACTION
            val noEnter = (ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
            if (!noEnter && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
                ic.performEditorAction(action)
                return
            }
        }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
    }

    private fun isPasswordField(ei: EditorInfo?): Boolean {
        if (ei == null) return false
        val cls = ei.inputType and InputType.TYPE_MASK_CLASS
        val variation = ei.inputType and InputType.TYPE_MASK_VARIATION
        return when (cls) {
            InputType.TYPE_CLASS_TEXT ->
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    // ------------------------------------------------------------------
    // Letters layout
    // ------------------------------------------------------------------

    private fun charKey(s: String, weight: Float): TextView =
        key(s, weight, false, 20f) { commit(s) }

    private fun letterKey(base: String, weight: Float): TextView {
        val k = key(base, weight, false, 20f) { typeLetter(base) }
        letterKeys.add(Pair(k, base))
        return k
    }

    private fun typeLetter(base: String) {
        val s = if (lang == "en" && shift != 0) base.uppercase() else base
        commit(s)
        if (lang == "en" && shift == 1) {
            shift = 0
            applyShift()
        }
    }

    private fun onShift() {
        val now = SystemClock.uptimeMillis()
        shift = when {
            shift == 2 -> 0
            now - lastShiftTap < 350 -> 2
            shift == 1 -> 0
            else -> 1
        }
        lastShiftTap = now
        applyShift()
    }

    private fun applyShift() {
        for ((k, base) in letterKeys) {
            k.text = if (shift != 0) base.uppercase() else base
        }
        val sk = shiftKey ?: return
        sk.text = when (shift) {
            2 -> "⇪"
            1 -> "⬆"
            else -> "⇧"
        }
        sk.background = if (shift != 0) rect(ACCENT, 6) else keyBg(true)
    }

    private fun toggleLang() {
        lang = if (lang == "ar") "en" else "ar"
        prefs.edit().putString("lang", lang).apply()
        shift = 0
        showLetters()
    }

    private fun showLetters() {
        body.removeAllViews()
        letterKeys.clear()
        shiftKey = null

        val v = LinearLayout(this)
        v.orientation = LinearLayout.VERTICAL

        v.addView(row(KbData.digits.map { charKey(it, 1.2f) }))

        if (lang == "ar") {
            v.addView(row(KbData.arRows[0].map { charKey(it, 1f) }))
            v.addView(row(KbData.arRows[1].map { charKey(it, 1f) }))
            val r3 = ArrayList<View>()
            for (s in KbData.arRows[2]) r3.add(charKey(s, 1f))
            r3.add(backspaceKey(2f))
            v.addView(row(r3))
        } else {
            v.addView(row(KbData.enRows[0].map { letterKey(it, 1.2f) }))
            val r2 = ArrayList<View>()
            r2.add(spacer(0.6f))
            for (s in KbData.enRows[1]) r2.add(letterKey(s, 1.2f))
            r2.add(spacer(0.6f))
            v.addView(row(r2))
            val r3 = ArrayList<View>()
            val sk = key("⇧", 1.8f, true, 20f) { onShift() }
            shiftKey = sk
            r3.add(sk)
            for (s in KbData.enRows[2]) r3.add(letterKey(s, 1.2f))
            r3.add(backspaceKey(1.8f))
            v.addView(row(r3))
            applyShift()
        }

        v.addView(bottomRow())
        body.addView(v, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    private fun bottomRow(): LinearLayout {
        val keys = ArrayList<View>()
        keys.add(key("رموز", 1.6f, true, 14f) { showSymbols() })
        keys.add(key("😀", 1.2f, true, 20f) { showEmoji() })
        keys.add(charKey(if (lang == "ar") "،" else ",", 1f))

        val space = key(if (lang == "ar") "العربية" else "English", 4.4f, false, 13f) { commit(" ") }
        space.setTextColor(DIM)
        keys.add(space)

        keys.add(charKey(".", 1f))

        val langKey = key(if (lang == "ar") "EN" else "ع", 1.2f, true, 16f) { toggleLang() }
        langKey.setOnLongClickListener {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
            true
        }
        keys.add(langKey)

        keys.add(key("↵", 1.6f, true, 20f) { onEnter() })
        return row(keys)
    }

    // ------------------------------------------------------------------
    // Symbols and emoji panels
    // ------------------------------------------------------------------

    private fun showSymbols() {
        showPicker(
            tabs = KbData.symbolTabs.map { it.first },
            tabSp = 15f,
            selected = symTab,
            onSelect = { symTab = it },
            itemsFor = { i -> KbData.symbolTabs[i].second },
            cols = 8,
            itemSp = 22f,
            display = { s ->
                if (s.isNotEmpty() && s[0].category == CharCategory.NON_SPACING_MARK) "\u25CC" + s else s
            },
            onItem = { s -> commit(s) }
        )
    }

    private fun showEmoji() {
        val tabs = listOf("🕘") + KbData.emojiCats.map { it.tab }
        showPicker(
            tabs = tabs,
            tabSp = 20f,
            selected = emojiTab,
            onSelect = { emojiTab = it },
            itemsFor = { i -> if (i == 0) recentEmoji() else emojiFor(i - 1) },
            cols = 8,
            itemSp = 26f,
            display = { it },
            onItem = { s ->
                commit(s)
                addRecent(s)
            }
        )
    }

    private fun emojiFor(idx: Int): List<String> {
        val cached = emojiCache[idx]
        if (cached != null) return cached
        val list = KbData.emojiItems(KbData.emojiCats[idx]) { s -> glyphPaint.hasGlyph(s) }
        emojiCache[idx] = list
        return list
    }

    private fun recentEmoji(): List<String> =
        (prefs.getString("recent_emoji", "") ?: "").split("|").filter { it.isNotEmpty() }

    private fun addRecent(e: String) {
        val list = recentEmoji().toMutableList()
        list.remove(e)
        list.add(0, e)
        prefs.edit().putString("recent_emoji", list.take(40).joinToString("|")).apply()
    }

    private fun showPicker(
        tabs: List<String>,
        tabSp: Float,
        selected: Int,
        onSelect: (Int) -> Unit,
        itemsFor: (Int) -> List<String>,
        cols: Int,
        itemSp: Float,
        display: (String) -> String,
        onItem: (String) -> Unit
    ) {
        body.removeAllViews()
        val panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL

        val holder = FrameLayout(this)
        val tabViews = ArrayList<TextView>()
        var current = selected.coerceIn(0, tabs.size - 1)

        fun paintTabs() {
            for ((i, t) in tabViews.withIndex()) {
                t.background = if (i == current) rect(KEY_PRESSED, 17) else null
            }
        }

        fun fill() {
            holder.removeAllViews()
            holder.addView(buildGrid(itemsFor(current), cols, itemSp, display, onItem))
        }

        val tabScroll = HorizontalScrollView(this)
        tabScroll.isHorizontalScrollBarEnabled = false
        val tabRow = LinearLayout(this)
        tabRow.orientation = LinearLayout.HORIZONTAL
        for ((i, name) in tabs.withIndex()) {
            val t = TextView(this)
            t.text = name
            t.textSize = tabSp
            t.setTextColor(Color.WHITE)
            t.gravity = Gravity.CENTER
            t.setPadding(dp(14), 0, dp(14), 0)
            t.setOnClickListener {
                current = i
                onSelect(i)
                paintTabs()
                fill()
            }
            tabViews.add(t)
            val lp = LinearLayout.LayoutParams(WRAP, MATCH)
            lp.setMargins(dp(2), dp(3), dp(2), dp(3))
            tabRow.addView(t, lp)
        }
        tabScroll.addView(tabRow)
        panel.addView(tabScroll, LinearLayout.LayoutParams(MATCH, dp(42)))
        panel.addView(holder, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val back = key(if (lang == "ar") "أب" else "ABC", 2f, true, 15f) { showLetters() }
        val space = key("", 6f, false, 13f) { commit(" ") }
        val del = backspaceKey(2f)
        panel.addView(row(listOf(back, space, del)), LinearLayout.LayoutParams(MATCH, dp(46)))

        body.addView(panel, FrameLayout.LayoutParams(MATCH, MATCH))
        paintTabs()
        fill()
        // Bring the selected tab into view.
        tabScroll.post {
            if (current < tabViews.size) tabScroll.scrollTo(maxOf(0, tabViews[current].left - dp(60)), 0)
        }
    }

    private fun buildGrid(
        items: List<String>,
        cols: Int,
        sp: Float,
        display: (String) -> String,
        onItem: (String) -> Unit
    ): View {
        if (items.isEmpty()) {
            val tv = TextView(this)
            tv.text = "لا توجد عناصر هنا بعد"
            tv.setTextColor(DIM)
            tv.gravity = Gravity.CENTER
            return tv
        }
        val sv = ScrollView(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        var i = 0
        while (i < items.size) {
            val r = LinearLayout(this)
            r.orientation = LinearLayout.HORIZONTAL
            for (j in 0 until cols) {
                val idx = i + j
                val tv = TextView(this)
                tv.gravity = Gravity.CENTER
                tv.textSize = sp
                tv.setTextColor(Color.WHITE)
                if (idx < items.size) {
                    val item = items[idx]
                    tv.text = display(item)
                    tv.setOnClickListener { v ->
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onItem(item)
                    }
                    val sl = StateListDrawable()
                    sl.addState(intArrayOf(android.R.attr.state_pressed), rect(KEY_PRESSED, 8))
                    tv.background = sl
                }
                r.addView(tv, LinearLayout.LayoutParams(0, dp(46), 1f))
            }
            col.addView(r)
            i += cols
        }
        sv.addView(col)
        return sv
    }

    // ------------------------------------------------------------------
    // Clipboard history strip (shows the first word of each text + "…")
    // ------------------------------------------------------------------

    private fun refreshStrip() {
        if (!::stripRow.isInitialized) return
        stripRow.removeAllViews()
        stripLoaded = 0
        stripHasMore = true
        loadMore()
        stripScroll.scrollTo(0, 0)
    }

    private fun loadMore() {
        if (!stripHasMore) return
        val items = store.latest(PAGE, stripLoaded)
        stripLoaded += items.size
        if (items.size < PAGE) stripHasMore = false
        for (item in items) stripRow.addView(chip(item))
        if (stripRow.childCount == 0) {
            val hint = TextView(this)
            hint.text = "الحافظة فارغة — انسخ أي نص أو صورة وسيظهر هنا"
            hint.setTextColor(DIM)
            hint.textSize = 13f
            hint.gravity = Gravity.CENTER_VERTICAL
            hint.setPadding(dp(12), 0, dp(12), 0)
            stripRow.addView(hint, LinearLayout.LayoutParams(WRAP, MATCH))
        }
    }

    private fun label(text: String): String {
        val t = text.trim()
        if (t.isEmpty()) return "…"
        val ws = t.indexOfFirst { it.isWhitespace() }
        var first = if (ws < 0) t else t.substring(0, ws)
        val more = ws >= 0
        val cpCount = first.codePointCount(0, first.length)
        if (cpCount > 14) {
            first = first.substring(0, first.offsetByCodePoints(0, 14))
            return "$first…"
        }
        return if (more) "$first …" else first
    }

    private fun chip(item: ClipItem): View {
        val lp = LinearLayout.LayoutParams(WRAP, dp(34))
        lp.setMargins(dp(3), dp(5), dp(3), dp(5))
        val v: View
        if (item.isImage) {
            val iv = ImageView(this)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.outlineProvider = ViewOutlineProvider.BACKGROUND
            iv.clipToOutline = true
            lp.width = dp(46)
            loadThumb(item.path, iv)
            v = iv
        } else {
            val tv = TextView(this)
            tv.text = label(item.text ?: "")
            tv.setTextColor(Color.WHITE)
            tv.textSize = 14f
            tv.gravity = Gravity.CENTER
            tv.maxLines = 1
            tv.ellipsize = TextUtils.TruncateAt.END
            tv.maxWidth = dp(150)
            tv.setPadding(dp(12), 0, dp(12), 0)
            v = tv
        }
        v.layoutParams = lp
        v.background = rect(KEY, 17)
        v.setOnClickListener { view ->
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            insertClip(item)
        }
        v.setOnLongClickListener {
            store.delete(item)
            stripRow.removeView(v)
            toast("تم الحذف من الحافظة")
            true
        }
        return v
    }

    private fun loadThumb(path: String?, iv: ImageView) {
        if (path == null) return
        val cached = thumbs.get(path)
        if (cached != null) {
            iv.setImageBitmap(cached)
            return
        }
        io.execute {
            try {
                val bounds = BitmapFactory.Options()
                bounds.inJustDecodeBounds = true
                BitmapFactory.decodeFile(path, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 96 && bounds.outHeight / (sample * 2) >= 96) sample *= 2
                val opts = BitmapFactory.Options()
                opts.inSampleSize = sample
                val bmp = BitmapFactory.decodeFile(path, opts)
                if (bmp != null) {
                    thumbs.put(path, bmp)
                    ui.post { iv.setImageBitmap(bmp) }
                }
            } catch (e: Exception) {
            }
        }
    }

    private fun insertClip(item: ClipItem) {
        if (item.isImage) {
            insertImage(item)
            return
        }
        val full = store.fullText(item.id) ?: item.text ?: return
        commit(full)
    }

    private fun insertImage(item: ClipItem) {
        val ic = currentInputConnection
        val ei = currentInputEditorInfo
        val path = item.path
        if (ic == null || ei == null || path == null) return
        val mime = item.text ?: "image/png"
        val supported = EditorInfoCompat.getContentMimeTypes(ei)
        val ok = supported.any { ClipDescription.compareMimeTypes(mime, it) }
        if (!ok) {
            toast("هذا الحقل لا يقبل إدراج الصور")
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", File(path))
            val info = InputContentInfoCompat(uri, ClipDescription("image", arrayOf(mime)), null)
            InputConnectionCompat.commitContent(
                ic, ei, info, InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null
            )
        } catch (e: Exception) {
            toast("تعذّر إدراج الصورة")
        }
    }

    // ------------------------------------------------------------------
    // Capturing the system clipboard into the history
    // ------------------------------------------------------------------

    /** Returns true when something new was stored. */
    private fun captureClip(force: Boolean): Boolean {
        if (sensitiveField) return false
        var clipOrNull: android.content.ClipData? = null
        try {
            clipOrNull = clipboard.primaryClip
        } catch (e: Exception) {
        }
        val clip = clipOrNull ?: return false
        if (clip.itemCount == 0) return false
        val desc = clip.description
        val extras = desc.extras
        if (extras != null && extras.getBoolean("android.content.extra.IS_SENSITIVE", false)) return false

        val item = clip.getItemAt(0)
        val uri = item.uri
        var imageMime: String? = null
        for (i in 0 until desc.mimeTypeCount) {
            val m = desc.getMimeType(i)
            if (m.startsWith("image/")) {
                imageMime = m
                break
            }
        }

        if (uri != null && imageMime != null) {
            val key = "u:$uri"
            if (!force && key == lastCaptured) return false
            lastCaptured = key
            val saved = saveImage(uri, imageMime)
            if (saved) store.trim(MAX_UNPINNED)
            return saved
        }

        var text = try {
            item.coerceToText(this)?.toString()
        } catch (e: Exception) {
            null
        }
        if (text.isNullOrBlank()) return false
        if (text.length > 400_000) text = text.substring(0, 400_000)
        val key = "t:" + text.length + ":" + text.hashCode()
        if (!force && key == lastCaptured) return false
        lastCaptured = key
        store.addText(text)
        store.trim(MAX_UNPINNED)
        return true
    }

    private fun saveImage(uri: Uri, mime: String): Boolean {
        return try {
            val dir = File(filesDir, "clips")
            dir.mkdirs()
            val ext = when {
                mime.endsWith("png") -> "png"
                mime.endsWith("gif") -> "gif"
                mime.endsWith("webp") -> "webp"
                else -> "jpg"
            }
            val f = File(dir, "img_" + System.currentTimeMillis() + "." + ext)
            val input = contentResolver.openInputStream(uri) ?: return false
            input.use { ins -> f.outputStream().use { out -> ins.copyTo(out) } }
            if (f.length() == 0L) {
                f.delete()
                false
            } else {
                store.addImage(mime, f.absolutePath)
                true
            }
        } catch (e: Exception) {
            false
        }
    }
}
