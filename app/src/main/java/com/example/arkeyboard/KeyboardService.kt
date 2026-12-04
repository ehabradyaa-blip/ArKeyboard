package com.example.arkeyboard

import android.content.ClipboardManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors

class KeyboardService : InputMethodService() {

    companion object {
        val BG = Color.parseColor("#1E1E1E")
        val KEY = Color.parseColor("#3A3A3A")
        val PRESSED = Color.parseColor("#5C5C5C")
        const val MP = ViewGroup.LayoutParams.MATCH_PARENT
        const val WC = ViewGroup.LayoutParams.WRAP_CONTENT
        const val MAX_UNPINNED = 5000   // عدد عناصر الحافظة المحفوظة (غيّره براحتك)
    }

    private val io = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var dao: ClipDao
    private lateinit var cm: ClipboardManager

    private var arabic = true
    private var shift = false
    private var passwordField = false
    private var panelOn = false
    private var searchMode = false
    private val query = StringBuilder()

    private lateinit var keysBox: LinearLayout
    private lateinit var panel: LinearLayout
    private lateinit var list: RecyclerView
    private lateinit var queryView: TextView
    private val clipAdapter = ClipAdapter()

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { saveClip() }

    private val Int.dp get() = (this * resources.displayMetrics.density).toInt()

    // ---------------- دورة حياة الخدمة ----------------

    override fun onCreate() {
        super.onCreate()
        dao = ClipDb.get(this).dao()
        cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        // الكيبورد الافتراضي مسموح له يراقب الحافظة حتى في الخلفية (أندرويد 10+)
        cm.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        cm.removePrimaryClipChangedListener(clipListener)
        super.onDestroy()
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val v = info.inputType and InputType.TYPE_MASK_VARIATION
        passwordField =
            (cls == InputType.TYPE_CLASS_TEXT && (v == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                    v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) ||
            (cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        if (!restarting && ::keysBox.isInitialized) {
            query.clear()
            showPanel(false)
        }
    }

    // ---------------- حفظ الحافظة ----------------

    private fun saveClip() {
        if (passwordField) return   // لا نسجل أي شيء من حقول كلمات السر
        val clip = cm.primaryClip ?: return
        if (clip.itemCount == 0) return
        // أندرويد بيعلّم النص الحساس (زي كلمات السر من مدير كلمات المرور)
        if (clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) return
        val text = clip.getItemAt(0).coerceToText(this)?.toString()?.trim().orEmpty()
        if (text.isEmpty() || text.length > 200_000) return
        io.execute {
            if (dao.touch(text, System.currentTimeMillis()) == 0) dao.insert(Clip(text = text))
            dao.trim(MAX_UNPINNED)
            ui.post { if (panelOn) refreshClips() }
        }
    }

    private fun refreshClips() {
        val q = query.toString()
        io.execute {
            val items = dao.search(q)
            ui.post {
                clipAdapter.items = items
                clipAdapter.notifyDataSetChanged()
                applyMode()
            }
        }
    }

    // ---------------- الواجهة ----------------

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR   // نخلي مكان المفاتيح ثابت
            setBackgroundColor(BG)
            setPadding(4.dp, 4.dp, 4.dp, 4.dp)
        }
        root.addView(toolbar())
        panel = buildPanel()
        root.addView(panel)
        keysBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(keysBox)
        renderKeys()
        applyMode()
        return root
    }

    private fun toolbar() = row(listOf(
        special("قص", 1f) { act(android.R.id.cut) },
        special("نسخ", 1f) { act(android.R.id.copy) },
        special("لصق", 1f) { act(android.R.id.paste) },
        special("تحديد الكل", 1.6f) { act(android.R.id.selectAll) },
        special("📋", 1f) { showPanel(!panelOn) }
    ), 40)

    private fun act(id: Int) {
        if (!searchMode) currentInputConnection?.performContextMenuAction(id)
    }

    private fun buildPanel(): LinearLayout {
        val p = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        queryView = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER_VERTICAL
            setPadding(10.dp, 0, 10.dp, 0)
            layoutParams = LinearLayout.LayoutParams(0, MP, 4f)
        }
        val head = row(listOf(
            special("ABC", 1.2f) { showPanel(false) },
            queryView,
            special("🔍", 1f) { searchMode = !searchMode; applyMode() },
            special("🗑", 1f) {
                io.execute { dao.clearUnpinned(); ui.post { refreshClips() } }
            }
        ), 40)
        list = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(context)
            adapter = clipAdapter
            layoutParams = LinearLayout.LayoutParams(MP, 230.dp)
        }
        p.addView(head)
        p.addView(list)
        return p
    }

    private fun showPanel(on: Boolean) {
        panelOn = on
        if (!on) { searchMode = false; query.clear() } else refreshClips()
        applyMode()
    }

    private fun applyMode() {
        panel.visibility = if (panelOn) View.VISIBLE else View.GONE
        keysBox.visibility = if (!panelOn || searchMode) View.VISIBLE else View.GONE
        list.layoutParams = list.layoutParams.apply { height = (if (searchMode) 110 else 230).dp }
        queryView.text = when {
            query.isNotEmpty() -> query.toString()
            searchMode -> "اكتب للبحث…"
            else -> "السجل (" + clipAdapter.items.size + ")"
        }
    }

    // ---------------- المفاتيح ----------------

    private fun renderKeys() {
        keysBox.removeAllViews()
        keysBox.addView(row(Layouts.NUMBERS.map { key(it) }))
        val rows = if (arabic) Layouts.AR else Layouts.EN
        rows.forEachIndexed { i, letters ->
            val v = mutableListOf<View>()
            if (i == 2 && !arabic) {
                v += special(if (shift) "⬆" else "⇧", 1.5f) { shift = !shift; renderKeys() }
            }
            letters.forEach { v += key(if (shift && !arabic) it.uppercase() else it) }
            if (i == 2) v += backspaceKey()
            keysBox.addView(row(v))
        }
        val bottom = mutableListOf<View>()
        bottom += special(if (arabic) "EN" else "ع", 1.4f) { arabic = !arabic; shift = false; renderKeys() }
        bottom += key(if (arabic) "،" else ",")
        if (arabic) bottom += key("؟")
        bottom += special(if (arabic) "مسافة" else "space", 4f) { type(" ") }
        bottom += key(".")
        bottom += special("↵", 1.5f) { enter() }
        keysBox.addView(row(bottom))
    }

    private fun key(label: String) = special(label, 1f) { type(label) }

    private val repeater = object : Runnable {
        override fun run() { backspace(); ui.postDelayed(this, 50) }
    }

    private fun backspaceKey(): View = special("⌫", 1.5f) {}.apply {
        setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    backspace()
                    ui.postDelayed(repeater, 400)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    ui.removeCallbacks(repeater)
                }
            }
            true
        }
    }

    private fun type(s: String) {
        if (searchMode) { query.append(s); refreshClips(); return }
        currentInputConnection?.commitText(s, 1)
        if (shift) { shift = false; renderKeys() }
    }

    private fun backspace() {
        if (searchMode) {
            if (query.isNotEmpty()) query.deleteCharAt(query.length - 1)
            refreshClips()
            return
        }
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0).isNullOrEmpty()) ic.deleteSurroundingText(1, 0)
        else ic.commitText("", 1)
    }

    private fun enter() {
        if (searchMode) { searchMode = false; applyMode(); return }
        if (!sendDefaultEditorAction(true)) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
    }

    // ---------------- أدوات مساعدة للشكل ----------------

    private fun bg(color: Int): StateListDrawable {
        fun shape(c: Int) = GradientDrawable().apply { setColor(c); cornerRadius = 8.dp.toFloat() }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(PRESSED))
            addState(intArrayOf(), shape(color))
        }
    }

    private fun special(label: String, weight: Float, onClick: () -> Unit) = TextView(this).apply {
        text = label
        setTextColor(Color.WHITE)
        textSize = 18f
        gravity = Gravity.CENTER
        background = bg(KEY)
        isClickable = true
        layoutParams = LinearLayout.LayoutParams(0, MP, weight).apply { setMargins(2.dp, 2.dp, 2.dp, 2.dp) }
        setOnClickListener { onClick() }
    }

    private fun row(views: List<View>, heightDp: Int = 46) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(MP, heightDp.dp)
        views.forEach { addView(it) }
    }

    // ---------------- قائمة سجل الحافظة ----------------

    class VH(val row: LinearLayout, val tv: TextView, val pin: TextView, val del: TextView) :
        RecyclerView.ViewHolder(row)

    inner class ClipAdapter : RecyclerView.Adapter<VH>() {
        var items: List<Clip> = emptyList()

        override fun getItemCount() = items.size

        private fun icon(t: String) = TextView(this@KeyboardService).apply {
            text = t
            textSize = 18f
            setTextColor(Color.WHITE)
            setPadding(12.dp, 4.dp, 12.dp, 4.dp)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val tv = TextView(parent.context).apply {
                setTextColor(Color.WHITE)
                textSize = 15f
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
                textDirection = View.TEXT_DIRECTION_FIRST_STRONG
                layoutParams = LinearLayout.LayoutParams(0, WC, 1f)
            }
            val pin = icon("📌")
            val del = icon("✕")
            val row = LinearLayout(parent.context).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(10.dp, 8.dp, 4.dp, 8.dp)
                background = bg(KEY)
                layoutParams = RecyclerView.LayoutParams(MP, WC).apply { setMargins(2.dp, 2.dp, 2.dp, 2.dp) }
                addView(tv); addView(pin); addView(del)
            }
            return VH(row, tv, pin, del)
        }

        override fun onBindViewHolder(h: VH, position: Int) {
            val c = items[position]
            h.tv.text = c.text
            h.pin.alpha = if (c.pinned) 1f else 0.3f
            h.row.setOnClickListener {
                currentInputConnection?.commitText(c.text, 1)
                showPanel(false)
            }
            h.pin.setOnClickListener {
                io.execute { dao.setPinned(c.id, !c.pinned); ui.post { refreshClips() } }
            }
            h.del.setOnClickListener {
                io.execute { dao.delete(c.id); ui.post { refreshClips() } }
            }
        }
    }
}
