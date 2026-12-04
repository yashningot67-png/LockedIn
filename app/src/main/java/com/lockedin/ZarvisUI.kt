package com.lockedin

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.*
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object ZC {
    val BG = 0xFF050912.toInt()
    val PANEL = 0xFF0B1424.toInt()
    val EDGE = 0xFF16365E.toInt()
    val BLUE = 0xFF2EA8FF.toInt()
    val BLUE2 = 0xFF9BDCFF.toInt()
    val RED = 0xFFFF3B47.toInt()
    val TX = 0xFFEAF4FF.toInt()
    val MUT = 0xFF7F93AD.toInt()
    val OK = 0xFF34C77B.toInt()
    val AMB = 0xFFE8A33D.toInt()
}

enum class ZState { IDLE, LISTENING, THINKING, RESPONDING, ALERT }

private fun al(col: Int, a: Int) = Color.argb(a.coerceIn(0, 255), Color.red(col), Color.green(col), Color.blue(col))
private fun mix(a: Int, b: Int, f: Float): Int {
    val t = f.coerceIn(0f, 1f)
    return Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt())
}

// The ZARVIS "Intelligence Core": metallic segmented ring + glowing energy rings, five states.
class ZarvisCoreView(c: Context) : View(c) {
    var state = ZState.IDLE
    private var ap = 0f
    private var ang = 0f
    private var last = 0L
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val ro = RectF()
    private val ri = RectF()
    private val rr = RectF()
    private var glow: BlurMaskFilter? = null
    private var glowR = 0f
    private var halo: Shader? = null
    private var haloKey = 0
    private var coreSh: Shader? = null
    private var coreKey = 0

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }

    private fun reset() { p.shader = null; p.maskFilter = null; p.style = Paint.Style.FILL; p.strokeWidth = 0f; p.strokeCap = Paint.Cap.BUTT; p.alpha = 255 }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w < 2f || h < 2f) return
        val cx = w / 2f; val cy = h / 2f; val R = minOf(w, h) / 2f * 0.97f
        val now = System.nanoTime()
        val dt = if (last == 0L) 0.033f else ((now - last) / 1e9f).coerceAtMost(0.1f)
        last = now
        val t = if (REDUCE) 0f else (now / 1e9f)
        val alert = state == ZState.ALERT
        val acc = if (alert) 0xFFFF3B47.toInt() else 0xFF2EA8FF.toInt()
        val acc2 = if (alert) 0xFFFFB0B6.toInt() else 0xFF9BDCFF.toInt()
        val tAp = when (state) { ZState.LISTENING -> 1f; ZState.THINKING -> 0.3f; ZState.RESPONDING -> 0.45f; else -> 0f }
        ap += (tAp - ap) * 0.12f
        val spd = when (state) { ZState.IDLE -> 7f; ZState.LISTENING -> 3f; ZState.THINKING -> 75f; ZState.RESPONDING -> 22f; ZState.ALERT -> 14f }
        if (!REDUCE) ang = (ang + spd * dt) % 360f
        val bf = when (state) { ZState.ALERT -> 5f; ZState.RESPONDING -> 4f; else -> 1.6f }
        val breath = if (REDUCE) 0.6f else 0.5f + 0.5f * sin(t * bf)
        val sw = maxOf(1f, R * 0.012f)
        if (glow == null || abs(glowR - R) > 1f) { glow = BlurMaskFilter(maxOf(2f, R * 0.05f), BlurMaskFilter.Blur.NORMAL); glowR = R }

        // halo
        val hk = R.toInt() * 2 + (if (alert) 1 else 0)
        if (halo == null || hk != haloKey) { halo = RadialGradient(cx, cy, R, intArrayOf(al(acc, 0), al(acc, 80), al(acc, 0)), floatArrayOf(0.5f, 0.82f, 1f), Shader.TileMode.CLAMP); haloKey = hk }
        reset(); p.shader = halo; p.alpha = (110 + 120 * breath).toInt(); cv.drawCircle(cx, cy, R, p)

        // outer ring + ticks
        reset(); p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.8f; p.color = al(acc, 90); cv.drawCircle(cx, cy, R * 0.985f, p)
        for (i in 0 until 72) {
            val a = Math.toRadians((i * 5f - ang * 0.4f).toDouble())
            val r1 = R * 0.90f; val r2 = R * (if (i % 6 == 0) 0.955f else 0.93f)
            cv.drawLine(cx + cos(a).toFloat() * r1, cy + sin(a).toFloat() * r1, cx + cos(a).toFloat() * r2, cy + sin(a).toFloat() * r2, p)
        }
        p.color = al(acc, 45)
        cv.drawLine(cx - R, cy, cx + R, cy, p); cv.drawLine(cx, cy - R, cx, cy + R, p)

        // metallic segments
        val n = 10; val step = 360f / n; val gap = 8f + 10f * ap; val span = step - gap
        val rO = R * (0.80f + 0.06f * ap); val rI = R * (0.60f + 0.05f * ap)
        ro.set(cx - rO, cy - rO, cx + rO, cy + rO); ri.set(cx - rI, cy - rI, cx + rI, cy + rI)
        for (i in 0 until n) {
            val a0 = i * step + ang + gap / 2f
            path.reset(); path.arcTo(ro, a0, span); path.arcTo(ri, a0 + span, -span); path.close()
            val mid = a0 + span / 2f
            val shade = 0.5f + 0.5f * cos(Math.toRadians((mid - 225f).toDouble())).toFloat()
            reset(); p.color = mix(0xFF141A24.toInt(), 0xFFBFC9D6.toInt(), shade * 0.9f); cv.drawPath(path, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.7f; p.color = al(0xFFDDE8F5.toInt(), 90); cv.drawPath(path, p)
            if (alert || i == 1 || i == 5 || i == 8) {
                rr.set(ro); rr.inset(sw * 2.2f, sw * 2.2f)
                p.style = Paint.Style.STROKE; p.strokeWidth = sw * 1.6f; p.strokeCap = Paint.Cap.ROUND; p.color = al(ZC.RED, 220)
                cv.drawArc(rr, a0 + span * 0.12f, span * 0.32f, false, p)
            }
        }

        // glowing main ring
        val r1 = R * (0.50f + 0.05f * ap) * (1f + 0.02f * breath)
        reset(); p.style = Paint.Style.STROKE; p.strokeWidth = sw * 4.5f; p.color = al(acc, (120 + 100 * breath).toInt()); p.maskFilter = glow; cv.drawCircle(cx, cy, r1, p)
        reset(); p.style = Paint.Style.STROKE; p.strokeWidth = sw * 2.2f; p.color = acc2; cv.drawCircle(cx, cy, r1, p)

        // dashed inner ring (counter rotating)
        val r2 = R * 0.40f
        rr.set(cx - r2, cy - r2, cx + r2, cy + r2)
        reset(); p.style = Paint.Style.STROKE; p.strokeWidth = sw * 1.8f; p.color = al(acc, 230)
        for (i in 0 until 24) cv.drawArc(rr, i * 15f - ang * 1.6f, 8f, false, p)
        val r3 = R * 0.30f
        reset(); p.style = Paint.Style.STROKE; p.strokeWidth = sw * 1.2f; p.color = al(acc2, 200); cv.drawCircle(cx, cy, r3, p)

        // dark centre
        val ck = R.toInt() * 2 + (if (alert) 1 else 0)
        if (coreSh == null || ck != coreKey) { coreSh = RadialGradient(cx, cy, R * 0.29f, intArrayOf(0xFF010306.toInt(), 0xFF040C18.toInt(), al(acc, 70)), floatArrayOf(0f, 0.78f, 1f), Shader.TileMode.CLAMP); coreKey = ck }
        reset(); p.shader = coreSh; cv.drawCircle(cx, cy, R * 0.29f, p)

        // crosshair ticks
        reset(); p.style = Paint.Style.STROKE; p.strokeWidth = sw * 1.5f; p.color = al(acc2, 220)
        for (k in 0 until 4) {
            val a = Math.toRadians((k * 90).toDouble())
            cv.drawLine(cx + cos(a).toFloat() * R * 0.30f, cy + sin(a).toFloat() * R * 0.30f, cx + cos(a).toFloat() * R * 0.50f, cy + sin(a).toFloat() * R * 0.50f, p)
        }

        when (state) {
            ZState.THINKING -> {
                val r = R * 0.93f; rr.set(cx - r, cy - r, cx + r, cy + r)
                reset(); p.style = Paint.Style.STROKE; p.strokeWidth = sw * 2.4f; p.strokeCap = Paint.Cap.ROUND; p.color = al(acc2, 220)
                for (k in 0 until 3) cv.drawArc(rr, ang * 4f + k * 120f, 50f, false, p)
            }
            ZState.RESPONDING -> {
                for (k in 0 until 2) {
                    val ph = (t * 0.9f + k * 0.5f) % 1f
                    reset(); p.style = Paint.Style.STROKE; p.strokeWidth = sw * 1.5f; p.color = al(acc, ((1f - ph) * 170).toInt()); cv.drawCircle(cx, cy, R * (0.30f + 0.62f * ph), p)
                }
                reset(); p.color = al(acc2, 235); p.maskFilter = glow; cv.drawCircle(cx, cy, R * (0.05f + 0.04f * breath), p)
            }
            ZState.ALERT -> {
                reset(); p.style = Paint.Style.STROKE; p.strokeWidth = sw * 3f; p.color = al(acc, (80 + 150 * breath).toInt()); p.maskFilter = glow; cv.drawCircle(cx, cy, R * 0.96f, p)
                reset(); p.color = al(acc2, (140 + 100 * breath).toInt()); p.maskFilter = glow; cv.drawCircle(cx, cy, R * 0.07f, p)
            }
            else -> {}
        }
        if (!REDUCE && isShown) postInvalidateDelayed(if (width < resources.displayMetrics.density * 120f) 50L else 36L)
    }
}

class ZSendView(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val cx = w / 2f; val cy = h / 2f; val r = minOf(w, h) / 2f - 2f
        p.style = Paint.Style.FILL; p.color = 0xFF0C2A4D.toInt(); cv.drawCircle(cx, cy, r, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = ZC.BLUE; cv.drawCircle(cx, cy, r, p)
        p.style = Paint.Style.FILL; p.color = Color.WHITE
        path.reset(); path.moveTo(cx - r * 0.38f, cy - r * 0.42f); path.lineTo(cx + r * 0.46f, cy); path.lineTo(cx - r * 0.38f, cy + r * 0.42f); path.lineTo(cx - r * 0.18f, cy); path.close()
        cv.drawPath(path, p)
    }
}

class ZarvisUI(private val a: Activity, private val content: FrameLayout) {
    private val H = Handler(Looper.getMainLooper())
    private val M = ViewGroup.LayoutParams.MATCH_PARENT
    private val W = ViewGroup.LayoutParams.WRAP_CONTENT
    private var bubble: ZarvisCoreView? = null
    private var chatRoot: View? = null
    private var setRoot: View? = null
    private var menuRoot: View? = null
    private var compactRoot: View? = null
    private var dismissed = false
    private var busy = false
    private var msgs: MutableList<ZMsg> = ArrayList()
    private var list: LinearLayout? = null
    private var scroll: ScrollView? = null
    private var input: EditText? = null
    private var hdrCore: ZarvisCoreView? = null
    private var bigCore: ZarvisCoreView? = null
    private var statusTv: TextView? = null
    private var modelTv: TextView? = null
    private val rel = Runnable { if (!busy) ZarvisLocalAI.release() }
    private var aMode = false
    private var aItems: List<Zarvis.AuditItem> = emptyList()
    private var aIdx = 0
    private var aTotal = 0
    private var aFinal = ""
    private var aCb: ((List<Zarvis.AuditItem>, String) -> Unit)? = null
    private var chipScroll: HorizontalScrollView? = null
    private var chipRow: LinearLayout? = null

    private fun d(v: Float) = a.dp(v).toInt()
    private fun s(en: String, hg: String, hi: String) = when (L.lang(a)) { 0 -> en; 2 -> hi; else -> hg }
    private fun tv(t: String, sz: Float, col: Int = ZC.TX, bold: Boolean = false) = TextView(a).apply {
        text = t; textSize = sz; setTextColor(col); if (bold) typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
    private fun bg(col: Int, r: Float, stroke: Int = 0, sw: Float = 1.2f) = GradientDrawable().apply {
        setColor(col); cornerRadius = a.dp(r); if (stroke != 0) setStroke(d(sw), stroke)
    }
    private fun lab(t: String) = tv(t, 12f, ZC.MUT, true).apply { letterSpacing = .16f; setPadding(0, d(16f), 0, d(8f)) }
    private fun toast(t: String) = Toast.makeText(a, t, Toast.LENGTH_LONG).show()

    // ---------- lifecycle hooks ----------
    fun paused() { H.removeCallbacks(rel); H.postDelayed(rel, 120000L) }
    fun resumed() { H.removeCallbacks(rel) }
    fun back(): Boolean {
        if (compactRoot != null) { closeCompact(); return true }
        if (menuRoot != null) { closeMenu(); return true }
        if (setRoot != null) { closeSettings(); return true }
        if (chatRoot != null) { closeChat(); return true }
        return false
    }
    fun onResult(rq: Int, rs: Int, d: Intent?): Boolean {
        if (rq != 77) return false
        val u = d?.data
        if (rs != Activity.RESULT_OK || u == null) return true
        copyModel(u)
        return true
    }

    // ---------- floating bubble ----------
    private var lastAllowed = false
    fun syncBubble(allowed: Boolean) { lastAllowed = allowed; applyBubble() }
    private fun applyBubble() {
        val show = lastAllowed && Zarvis.on(a, "bub", true) && !dismissed && chatRoot == null && setRoot == null
        if (bubble == null && show) createBubble()
        bubble?.visibility = if (show) View.VISIBLE else View.GONE
    }
    private fun createBubble() {
        val b = ZarvisCoreView(a); bubble = b
        content.addView(b, FrameLayout.LayoutParams(d(58f), d(58f), Gravity.BOTTOM or Gravity.END).apply { marginEnd = d(12f); bottomMargin = d(78f) })
        var dx = 0f; var dy = 0f; var sx = 0f; var sy = 0f; var moved = false
        b.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; sx = v.translationX; sy = v.translationY; moved = false; true }
                MotionEvent.ACTION_MOVE -> {
                    val mx = e.rawX - dx; val my = e.rawY - dy
                    if (abs(mx) > d(6f) || abs(my) > d(6f)) moved = true
                    if (moved) { v.translationX = sx + mx; v.translationY = sy + my }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) showMenu() else {
                        v.translationX = v.translationX.coerceIn(-v.left.toFloat(), (content.width - v.right).toFloat())
                        v.translationY = v.translationY.coerceIn(-v.top.toFloat(), (content.height - v.bottom).toFloat())
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun item(icon: String, label: String, f: () -> Unit) = LinearLayout(a).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(d(6f), d(12f), d(6f), d(12f))
        addView(tv(icon, 16f), LinearLayout.LayoutParams(d(30f), W))
        addView(tv(label, 15f), LinearLayout.LayoutParams(0, W, 1f))
        addView(tv("›", 18f, ZC.MUT))
        setOnClickListener { f() }
    }
    private fun statusDot(): LinearLayout = LinearLayout(a).apply {
        gravity = Gravity.CENTER_VERTICAL
        val ai = ZarvisLocalAI.supported() && ZarvisLocalAI.hasModel(a)
        addView(View(a).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (ai) ZC.OK else ZC.AMB) } }, LinearLayout.LayoutParams(d(8f), d(8f)).apply { marginEnd = d(6f) })
        addView(tv(if (ai) "Online" else s("Basic mode", "Basic mode", "बेसिक मोड"), 12f, ZC.MUT))
    }

    private fun showMenu() {
        if (menuRoot != null) { closeMenu(); return }
        val scrim = FrameLayout(a).apply { setBackgroundColor(0x66000000); setOnClickListener { closeMenu() } }
        val card = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; background = bg(0xF20B1424.toInt(), 18f, ZC.EDGE, 1.5f); setPadding(d(14f), d(12f), d(14f), d(8f)); isClickable = true
            addView(LinearLayout(a).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(ZarvisCoreView(a), LinearLayout.LayoutParams(d(36f), d(36f)))
                addView(LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(d(10f), 0, 0, 0); addView(tv(Zarvis.NAME, 15f, ZC.TX, true)); addView(statusDot()) })
            })
            addView(View(a).apply { setBackgroundColor(ZC.EDGE) }, LinearLayout.LayoutParams(M, d(1f)).apply { topMargin = d(10f) })
            addView(item("💬", s("Open Chat", "Chat kholiye", "चैट खोलें")) { closeMenu(); openChat() })
            addView(item("⚡", s("Quick Command", "Quick Command", "क्विक कमांड")) { closeMenu(); showCompact() })
            addView(item("⚙", s("Settings", "Settings", "सेटिंग्स")) { closeMenu(); openSettings() })
            addView(View(a).apply { setBackgroundColor(ZC.EDGE) }, LinearLayout.LayoutParams(M, d(1f)))
            addView(item("✕", s("Dismiss", "Hatayiye", "हटाएँ")) { closeMenu(); dismissed = true; bubble?.visibility = View.GONE })
        }
        scrim.addView(card, FrameLayout.LayoutParams(d(250f), W, Gravity.BOTTOM or Gravity.END).apply { marginEnd = d(12f); bottomMargin = d(146f) })
        content.addView(scrim, FrameLayout.LayoutParams(M, M)); menuRoot = scrim
    }
    private fun closeMenu() { menuRoot?.let { content.removeView(it) }; menuRoot = null }

    private fun showCompact() {
        if (compactRoot != null) return
        val scrim = FrameLayout(a).apply { setBackgroundColor(0x88000000.toInt()); setOnClickListener { closeCompact() } }
        val big = ZarvisCoreView(a)
        val card = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; background = bg(0xFA070E1C.toInt(), 20f, ZC.BLUE, 1.5f); setPadding(d(16f), d(12f), d(16f), d(18f)); isClickable = true
            addView(LinearLayout(a).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(ZarvisCoreView(a), LinearLayout.LayoutParams(d(30f), d(30f)))
                addView(tv(Zarvis.NAME, 15f, ZC.TX, true).apply { setPadding(d(10f), 0, 0, 0) }, LinearLayout.LayoutParams(0, W, 1f))
                addView(tv("✕", 18f, ZC.MUT).apply { setPadding(d(10f), 0, d(4f), 0); setOnClickListener { closeCompact() } })
            })
            addView(big, LinearLayout.LayoutParams(d(170f), d(170f)))
            addView(tv(s("I'm here. What do you need?", "Main yahin hoon. Aapko kya chahiye?", "मैं यहीं हूँ। आपको क्या चाहिए?"), 15f).apply { gravity = Gravity.CENTER; setPadding(0, d(6f), 0, d(14f)) })
            addView(LinearLayout(a).apply {
                gravity = Gravity.CENTER
                fun rb(ic: String, f: () -> Unit) = tv(ic, 20f).apply { gravity = Gravity.CENTER; background = bg(0xFF0C1B33.toInt(), 28f, ZC.EDGE, 1.5f); setOnClickListener { f() } }
                addView(rb("💬") { closeCompact(); openChat() }, LinearLayout.LayoutParams(d(54f), d(54f)).apply { marginEnd = d(10f) })
                addView(rb("📊") { closeCompact(); openChat(null, s("Show my stats", "Meri stats dikhao", "मेरे स्टैट्स दिखाओ")) }, LinearLayout.LayoutParams(d(54f), d(54f)).apply { marginEnd = d(10f) })
                addView(rb("🏋") { toast(s("Workout module is coming soon.", "Workout module jaldi aayega.", "वर्कआउट मॉड्यूल जल्द आएगा।")) }, LinearLayout.LayoutParams(d(54f), d(54f)).apply { marginEnd = d(10f) })
                addView(rb("⚙") { closeCompact(); openSettings() }, LinearLayout.LayoutParams(d(54f), d(54f)))
            })
        }
        scrim.addView(card, FrameLayout.LayoutParams(d(290f), W, Gravity.CENTER))
        content.addView(scrim, FrameLayout.LayoutParams(M, M)); compactRoot = scrim
    }
    private fun closeCompact() { compactRoot?.let { content.removeView(it) }; compactRoot = null }

    // ---------- chat ----------
    fun openChat(intro: String? = null, ask: String? = null) {
        closeMenu(); closeCompact()
        if (chatRoot != null) { if (ask != null) send(ask); return }
        msgs = if (Zarvis.on(a, "mem", true)) Zarvis.load(a) else ArrayList()
        if (intro != null) { msgs.add(ZMsg(false, intro)); Zarvis.save(a, msgs) }
        buildChat(); applyBubble()
        if (ask != null) H.postDelayed({ send(ask) }, 300L)
    }

    private fun setCore(st: ZState) { hdrCore?.state = st; bigCore?.state = st }

    private fun buildChat() {
        val root = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(ZC.BG); isClickable = true }
        val hdr = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(d(10f), d(40f), d(10f), d(8f)) }
        hdr.addView(tv("‹", 30f).apply { setPadding(d(10f), 0, d(14f), d(4f)); setOnClickListener { closeChat() } })
        val hc = ZarvisCoreView(a); hdrCore = hc
        hdr.addView(hc, LinearLayout.LayoutParams(d(40f), d(40f)))
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(d(10f), 0, 0, 0); addView(tv(Zarvis.NAME, 17f, ZC.TX, true)); addView(statusDot()) }
        hdr.addView(col, LinearLayout.LayoutParams(0, W, 1f))
        hdr.addView(tv("⋮", 24f, ZC.MUT).apply { setPadding(d(14f), 0, d(14f), 0); setOnClickListener { chatMenu() } })
        root.addView(hdr, LinearLayout.LayoutParams(M, W))
        root.addView(View(a).apply { setBackgroundColor(ZC.EDGE) }, LinearLayout.LayoutParams(M, d(1f)))

        val sc = ScrollView(a); scroll = sc
        val ls = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(d(14f), d(10f), d(14f), d(10f)) }; list = ls
        sc.addView(ls)
        root.addView(sc, LinearLayout.LayoutParams(M, 0, 1f))
        val cs = HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; visibility = View.GONE; setPadding(d(12f), d(6f), d(12f), d(2f)) }
        val cr = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        cs.addView(cr); chipScroll = cs; chipRow = cr
        root.addView(cs, LinearLayout.LayoutParams(M, W))

        val bar = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(d(12f), d(8f), d(12f), d(12f)) }
        val et = EditText(a).apply {
            hint = s("Ask ${Zarvis.NAME}...", "${Zarvis.NAME} se poochiye...", "${Zarvis.NAME} से पूछिए..."); setHintTextColor(ZC.MUT); setTextColor(ZC.TX); textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES; maxLines = 4
            background = bg(ZC.PANEL, 26f, ZC.EDGE, 1.5f); setPadding(d(18f), d(12f), d(18f), d(12f))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(x: CharSequence?, st: Int, c: Int, af: Int) {}
                override fun onTextChanged(x: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(e: Editable?) { if (!busy) setCore(if ((e?.length ?: 0) > 0) ZState.LISTENING else ZState.IDLE) }
            })
        }
        input = et
        bar.addView(et, LinearLayout.LayoutParams(0, W, 1f))
        val sb = ZSendView(a).apply { setOnClickListener { send(et.text.toString()) } }
        bar.addView(sb, LinearLayout.LayoutParams(d(46f), d(46f)).apply { marginStart = d(10f) })
        root.addView(bar, LinearLayout.LayoutParams(M, W))
        content.addView(root, FrameLayout.LayoutParams(M, M)); chatRoot = root
        renderList()
    }

    private fun chatMenu() {
        val items = arrayOf(s("Clear chat", "Chat saaf kijiye", "चैट साफ़ करें"), s("ZARVIS settings", "ZARVIS settings", "ZARVIS सेटिंग्स"))
        AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert).setItems(items) { _, i ->
            if (i == 0) { ZarvisLocalAI.cancel(); busy = false; msgs.clear(); Zarvis.clear(a); renderList(); setCore(ZState.IDLE) } else { closeChat(); openSettings() }
        }.show()
    }

    private fun closeChat() {
        aMode = false; chipScroll = null; chipRow = null
        ZarvisLocalAI.cancel(); busy = false
        (a.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(input?.windowToken, 0)
        chatRoot?.let { content.removeView(it) }; chatRoot = null; list = null; scroll = null; input = null; hdrCore = null; bigCore = null
        applyBubble()
    }

    private fun chip(t: String) = tv(t, 13f).apply {
        setPadding(d(14f), d(10f), d(14f), d(10f)); gravity = Gravity.CENTER; background = bg(0xFF0A1730.toInt(), 22f, ZC.EDGE, 1.5f)
        setOnClickListener { send(t.substring(t.indexOf(' ') + 1)) }
    }

    private fun renderList() {
        val ls = list ?: return
        ls.removeAllViews(); bigCore = null
        if (msgs.isEmpty()) {
            val bc = ZarvisCoreView(a); bigCore = bc
            ls.addView(bc, LinearLayout.LayoutParams(d(250f), d(250f)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = d(10f) })
            ls.addView(tv(s("HOW CAN I HELP YOU TODAY?", "MAIN AAPKI KAISE MADAD KAROON?", "मैं आपकी कैसे मदद करूँ?"), 12f, ZC.MUT, true).apply { letterSpacing = .2f; gravity = Gravity.CENTER; setPadding(0, d(8f), 0, d(16f)) }, LinearLayout.LayoutParams(M, W))
            val chips = listOf(
                s("📅 Plan my day", "📅 Mera din plan karo", "📅 मेरा दिन प्लान करो"), s("📈 Track my progress", "📈 Meri progress dikhao", "📈 मेरी प्रगति दिखाओ"),
                s("⚡ Motivate me", "⚡ Mujhe motivate karo", "⚡ मुझे मोटिवेट करो"), s("📊 Show my stats", "📊 Meri stats dikhao", "📊 मेरे स्टैट्स दिखाओ"))
            for (r in 0 until 2) ls.addView(LinearLayout(a).apply {
                gravity = Gravity.CENTER
                addView(chip(chips[r * 2]), LinearLayout.LayoutParams(0, W, 1f).apply { marginEnd = d(6f) })
                addView(chip(chips[r * 2 + 1]), LinearLayout.LayoutParams(0, W, 1f).apply { marginStart = d(6f) })
            }, LinearLayout.LayoutParams(M, W).apply { bottomMargin = d(10f) })
        } else {
            msgs.forEach { addBubble(it) }
        }
        scrollDown()
    }

    private fun addBubble(m: ZMsg): TextView {
        val t = tv(m.text, 14.5f).apply {
            setLineSpacing(0f, 1.15f); setPadding(d(14f), d(10f), d(14f), d(10f)); maxWidth = (a.resources.displayMetrics.widthPixels * 0.78f).toInt()
            background = if (m.me) bg(0xFF0F3463.toInt(), 16f, ZC.BLUE, 1.2f) else bg(ZC.PANEL, 16f, ZC.EDGE, 1.2f)
        }
        val row = LinearLayout(a).apply { gravity = if (m.me) Gravity.END else Gravity.START; addView(t) }
        list?.addView(row, LinearLayout.LayoutParams(M, W).apply { topMargin = d(6f); bottomMargin = d(6f) })
        return t
    }
    private fun scrollDown() { scroll?.post { scroll?.fullScroll(View.FOCUS_DOWN) } }

    private fun send(text: String) {
        val t = text.trim()
        if (t.isEmpty() || busy || chatRoot == null) return
        if (aMode && aIdx < aItems.size) { input?.setText(""); auditAnswer(Zarvis.classifyReason(t), t); return }
        input?.setText("")
        if (msgs.isEmpty()) { list?.removeAllViews(); bigCore = null }
        val hist = ArrayList(msgs)
        val um = ZMsg(true, t); msgs.add(um); addBubble(um)
        busy = true; setCore(ZState.THINKING)
        val tvz = addBubble(ZMsg(false, "…")); scrollDown()
        val acc = StringBuilder()
        Zarvis.reply(a, hist, t, { ch ->
            if (acc.isEmpty()) { tvz.text = ""; setCore(ZState.RESPONDING) }
            acc.append(ch); tvz.text = acc.toString(); scrollDown()
        }, {
            busy = false; setCore(ZState.IDLE)
            val fin = acc.toString().trim().ifBlank { Zarvis.templateReply(a, t) }
            tvz.text = fin
            msgs.add(ZMsg(false, fin)); if (!aMode) Zarvis.save(a, msgs)
        })
    }

    // ---------- audit as a conversation with ZARVIS ----------
    private fun setChips(labels: List<String>, onTap: (Int) -> Unit) {
        val cr = chipRow ?: return; val cs = chipScroll ?: return
        cr.removeAllViews()
        if (labels.isEmpty()) { cs.visibility = View.GONE; return }
        labels.forEachIndexed { i, l ->
            cr.addView(tv(l, 13f).apply { setPadding(d(14f), d(9f), d(14f), d(9f)); background = bg(0xFF0A1730.toInt(), 20f, ZC.BLUE, 1.2f); setOnClickListener { onTap(i) } },
                LinearLayout.LayoutParams(W, W).apply { marginEnd = d(8f) })
        }
        cs.visibility = View.VISIBLE
    }

    fun startAudit(items: List<Zarvis.AuditItem>, total: Int, onDone: (List<Zarvis.AuditItem>, String) -> Unit) {
        closeMenu(); closeCompact()
        if (chatRoot != null) closeChat()
        msgs = ArrayList(); aItems = items; aIdx = 0; aTotal = total; aCb = onDone; aFinal = ""
        buildChat(); aMode = true; applyBubble()
        list?.removeAllViews(); bigCore = null
        auditStep(null)
    }

    private fun auditAnswer(reason: Int, text: String) {
        if (busy || !aMode) return
        val it = aItems.getOrNull(aIdx) ?: return
        it.r = reason; it.av = Zarvis.inferAvoid(reason); it.note = text
        val shown = if (text.isNotBlank()) text else L.t(a, "r$reason")
        val um = ZMsg(true, shown); msgs.add(um); addBubble(um); setChips(emptyList()) {}
        aIdx++
        auditStep(it)
    }

    private fun auditStep(answered: Zarvis.AuditItem?) {
        val next = aItems.getOrNull(aIdx)
        busy = true; setCore(ZState.THINKING)
        val tvz = addBubble(ZMsg(false, "…")); scrollDown()
        val acc = StringBuilder()
        val note = Zarvis.auditNote(a, aItems, aTotal, answered, next)
        Zarvis.auditSay(a, ArrayList(msgs), note, { ch ->
            if (acc.isEmpty()) { tvz.text = ""; setCore(ZState.RESPONDING) }
            acc.append(ch); tvz.text = acc.toString(); scrollDown()
        }, {
            busy = false; setCore(ZState.IDLE)
            val fin = acc.toString().trim().ifBlank { Zarvis.auditFallback(a, aItems, aTotal, answered, next) }
            tvz.text = fin; msgs.add(ZMsg(false, fin)); scrollDown()
            if (next != null) setChips((0..7).map { L.t(a, "r$it") }) { i -> auditAnswer(i, "") }
            else { aFinal = fin; setChips(listOf(s("View result ›", "Result dekhein ›", "रिज़ल्ट देखें ›"))) { auditFinish() } }
        }, { Zarvis.auditFallback(a, aItems, aTotal, answered, next) })
    }

    private fun auditFinish() {
        val cb = aCb; val items = aItems; val fin = aFinal
        closeChat()
        cb?.invoke(items, fin)
    }

    // ---------- settings ----------
    fun openSettings() {
        if (setRoot != null) return
        closeMenu(); closeCompact()
        val root = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(ZC.BG); isClickable = true }
        val hdr = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(d(10f), d(40f), d(10f), d(8f)) }
        hdr.addView(tv("‹", 30f).apply { setPadding(d(10f), 0, d(14f), d(4f)); setOnClickListener { closeSettings() } })
        hdr.addView(tv(Zarvis.NAME + " " + s("SETTINGS", "SETTINGS", "सेटिंग्स"), 17f, ZC.TX, true), LinearLayout.LayoutParams(0, W, 1f))
        hdr.addView(ZarvisCoreView(a), LinearLayout.LayoutParams(d(40f), d(40f)))
        root.addView(hdr, LinearLayout.LayoutParams(M, W))
        root.addView(View(a).apply { setBackgroundColor(ZC.EDGE) }, LinearLayout.LayoutParams(M, d(1f)))
        val sc = ScrollView(a); val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(d(16f), d(4f), d(16f), d(40f)) }
        sc.addView(col); root.addView(sc, LinearLayout.LayoutParams(M, 0, 1f))

        fun card(body: LinearLayout.() -> Unit) { col.addView(LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = bg(ZC.PANEL, 16f, ZC.EDGE, 1.5f); setPadding(d(14f), d(10f), d(14f), d(10f)); body() }, LinearLayout.LayoutParams(M, W)) }
        fun sw(on: Boolean, f: (Boolean) -> Unit) = Switch(a).apply {
            isChecked = on; val st = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            thumbTintList = ColorStateList(st, intArrayOf(ZC.BLUE, 0xFF8896A8.toInt())); trackTintList = ColorStateList(st, intArrayOf(0xFF174A7A.toInt(), 0xFF26303D.toInt()))
            setOnCheckedChangeListener { _, v -> f(v) }
        }
        fun trow(title: String, desc: String, right: View) = LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(0, d(8f), 0, d(8f))
            addView(LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; addView(tv(title, 15f)); if (desc.isNotEmpty()) addView(tv(desc, 12f, ZC.MUT)) }, LinearLayout.LayoutParams(0, W, 1f))
            addView(right)
        }
        fun btn(t: String, primary: Boolean = true, f: () -> Unit) = tv(t, 14f, if (primary) Color.WHITE else ZC.TX, true).apply {
            gravity = Gravity.CENTER; setPadding(d(14f), d(12f), d(14f), d(12f)); background = if (primary) bg(0xFF1664B8.toInt(), 12f) else bg(0xFF0C1B33.toInt(), 12f, ZC.EDGE, 1.5f); setOnClickListener { f() }
        }
        fun hh(h: Int) = "%02d:00".format(h)

        col.addView(lab(s("AI MODEL (ON YOUR PHONE)", "AI MODEL (AAPKE PHONE PAR)", "AI मॉडल (आपके फोन पर)")))
        card {
            val ai = ZarvisLocalAI.supported()
            val st = tv("", 13f, ZC.MUT); modelTv = st
            st.text = if (!ai) s("AI engine is not included in this build. ZARVIS runs in basic mode.", "Is build mein AI engine shamil nahi hai. ZARVIS basic mode mein chalta hai.", "इस बिल्ड में AI इंजन शामिल नहीं है। ZARVIS बेसिक मोड में चलता है।")
            else if (ZarvisLocalAI.hasModel(a)) s("Model ready: ", "Model ready: ", "मॉडल तैयार: ") + (Store.p(a).getString("zv_mname", "model") ?: "model")
            else s("No model loaded. ZARVIS runs in basic mode.", "Koi model load nahi hai. ZARVIS basic mode mein chalta hai.", "कोई मॉडल लोड नहीं है। ZARVIS बेसिक मोड में चलता है।")
            addView(st)
            if (ai) {
                addView(tv(s("Download a .litertlm model (for example Gemma3-1B) from the HuggingFace LiteRT Community, then pick the file here. It stays on your phone.",
                    "HuggingFace LiteRT Community se .litertlm model (jaise Gemma3-1B) download kijiye, phir yahan file chuniye. Ye aapke phone par hi rehta hai.",
                    "HuggingFace LiteRT Community से .litertlm मॉडल (जैसे Gemma3-1B) डाउनलोड कीजिए, फिर यहाँ फ़ाइल चुनिए। यह आपके फोन पर ही रहता है।"), 12f, ZC.MUT).apply { setPadding(0, d(8f), 0, d(10f)) })
                addView(btn(s("Choose model file", "Model file chuniye", "मॉडल फ़ाइल चुनें")) {
                    try { a.startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 77) } catch (e: Exception) { toast("File picker unavailable") }
                })
                if (ZarvisLocalAI.hasModel(a)) addView(btn(s("Remove model", "Model hataiye", "मॉडल हटाएँ"), false) {
                    ZarvisLocalAI.release(); ZarvisLocalAI.modelFile(a).delete(); Store.p(a).edit().remove("zv_mname").apply(); closeSettings(); openSettings()
                }, LinearLayout.LayoutParams(M, W).apply { topMargin = d(8f) })
            }
        }

        col.addView(lab(s("NOTIFICATIONS", "NOTIFICATIONS", "नोटिफिकेशन")))
        card {
            addView(trow(s("Task reminders", "Task reminders", "टास्क रिमाइंडर"), s("Before task, task start, time left", "Task se pehle, task start, bacha hua time", "टास्क से पहले, टास्क शुरू, बचा समय"), sw(Zarvis.on(a, "tr", true)) { Zarvis.setOn(a, "tr", it) }))
            addView(trow(s("Missed-task follow-ups", "Missed-task follow-ups", "छूटे टास्क फॉलो-अप"), "", sw(Zarvis.on(a, "miss", true)) { Zarvis.setOn(a, "miss", it) }))
            addView(trow(s("Motivational messages", "Motivational messages", "मोटिवेशनल मैसेज"), s("Goal-based, a few a day", "Goal ke hisaab se, din mein kuch", "लक्ष्य के हिसाब से, दिन में कुछ"), sw(Zarvis.on(a, "cas", true)) { Zarvis.setOn(a, "cas", it) }))
            val mx = tv(Zarvis.num(a, "max", 3).toString(), 16f, ZC.TX, true).apply { gravity = Gravity.CENTER }
            val minus = tv("−", 22f, ZC.BLUE, true).apply { setPadding(d(14f), 0, d(14f), 0); setOnClickListener { val v = (Zarvis.num(a, "max", 3) - 1).coerceIn(1, 6); Zarvis.setNum(a, "max", v); mx.text = v.toString() } }
            val plus = tv("+", 22f, ZC.BLUE, true).apply { setPadding(d(14f), 0, d(14f), 0); setOnClickListener { val v = (Zarvis.num(a, "max", 3) + 1).coerceIn(1, 6); Zarvis.setNum(a, "max", v); mx.text = v.toString() } }
            addView(trow(s("Max casual messages per day", "Din mein max casual messages", "दिन में अधिकतम कैज़ुअल मैसेज"), "", LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL; addView(minus); addView(mx); addView(plus) }))
            addView(trow(s("Quiet hours", "Quiet hours", "क्वाइट आवर्स"), s("No casual or follow-up messages", "Casual aur follow-up messages nahi aayenge", "कैज़ुअल और फॉलो-अप मैसेज नहीं आएंगे"), sw(Zarvis.on(a, "quiet", true)) { Zarvis.setOn(a, "quiet", it) }))
            val qs = btn(hh(Zarvis.num(a, "qs", 23)), false) {}
            val qe = btn(hh(Zarvis.num(a, "qe", 6)), false) {}
            qs.setOnClickListener { TimePickerDialog(a, android.R.style.Theme_DeviceDefault_Dialog, { _, h, _ -> Zarvis.setNum(a, "qs", h); qs.text = hh(h) }, Zarvis.num(a, "qs", 23), 0, true).show() }
            qe.setOnClickListener { TimePickerDialog(a, android.R.style.Theme_DeviceDefault_Dialog, { _, h, _ -> Zarvis.setNum(a, "qe", h); qe.text = hh(h) }, Zarvis.num(a, "qe", 6), 0, true).show() }
            addView(LinearLayout(a).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(0, d(6f), 0, d(6f))
                addView(tv(s("From", "Se", "से"), 13f, ZC.MUT).apply { setPadding(0, 0, d(8f), 0) }); addView(qs)
                addView(tv(s("To", "Tak", "तक"), 13f, ZC.MUT).apply { setPadding(d(14f), 0, d(8f), 0) }); addView(qe)
            })
        }

        col.addView(lab(s("MEMORY", "MEMORY", "मेमोरी")))
        card {
            addView(trow(s("Remember our chats", "Chats yaad rakhiye", "चैट याद रखें"), s("Stored only on this phone", "Sirf is phone par save hota hai", "सिर्फ इस फोन पर सेव होता है"), sw(Zarvis.on(a, "mem", true)) { Zarvis.setOn(a, "mem", it); if (!it) Zarvis.clear(a) }))
            addView(btn(s("Clear chat history", "Chat history saaf kijiye", "चैट हिस्ट्री साफ़ करें"), false) { Zarvis.clear(a); toast(s("Cleared", "Saaf ho gaya", "साफ़ हो गया")) }, LinearLayout.LayoutParams(M, W).apply { topMargin = d(6f) })
        }

        col.addView(lab(s("APPEARANCE", "APPEARANCE", "दिखावट")))
        card {
            addView(trow(s("Floating ${Zarvis.NAME} bubble", "Floating ${Zarvis.NAME} bubble", "फ्लोटिंग ${Zarvis.NAME} बबल"), s("Shown inside the app", "App ke andar dikhta hai", "ऐप के अंदर दिखता है"), sw(Zarvis.on(a, "bub", true)) { Zarvis.setOn(a, "bub", it); if (it) dismissed = false }))
        }
        content.addView(root, FrameLayout.LayoutParams(M, M)); setRoot = root; applyBubble()
    }

    private fun closeSettings() {
        setRoot?.let { content.removeView(it) }; setRoot = null; modelTv = null
        applyBubble()
    }

    // ---------- model file import ----------
    private fun copyModel(u: Uri) {
        var name = "model.litertlm"; var size = 0L
        try { a.contentResolver.query(u, null, null, null, null)?.use { c -> if (c.moveToFirst()) { val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); val j = c.getColumnIndex(OpenableColumns.SIZE); if (i >= 0) name = c.getString(i) ?: name; if (j >= 0) size = c.getLong(j) } } } catch (e: Exception) {}
        if (!name.lowercase().endsWith(".litertlm")) { toast(s("Please pick a .litertlm model file.", "Kripya .litertlm model file chuniye.", "कृपया .litertlm मॉडल फ़ाइल चुनिए।")); return }
        if (size > 0 && a.filesDir.usableSpace < size + 200_000_000L) { toast(s("Not enough free storage.", "Storage kam hai.", "स्टोरेज कम है।")); return }
        modelTv?.text = s("Copying model... 0%", "Model copy ho raha hai... 0%", "मॉडल कॉपी हो रहा है... 0%")
        Thread {
            val out = ZarvisLocalAI.modelFile(a); val tmp = File(out.path + ".tmp")
            try {
                ZarvisLocalAI.release()
                a.contentResolver.openInputStream(u)!!.use { inp -> tmp.outputStream().use { o ->
                    val buf = ByteArray(1 shl 20); var done = 0L; var lastP = -1
                    while (true) { val n = inp.read(buf); if (n <= 0) break; o.write(buf, 0, n); done += n
                        if (size > 0) { val pc = (done * 100 / size).toInt(); if (pc != lastP && pc % 2 == 0) { lastP = pc; H.post { modelTv?.text = s("Copying model... $pc%", "Model copy ho raha hai... $pc%", "मॉडल कॉपी हो रहा है... $pc%") } } } }
                } }
                if (out.exists()) out.delete()
                if (!tmp.renameTo(out)) throw RuntimeException("rename failed")
                Store.p(a).edit().putString("zv_mname", name).apply()
                H.post { toast(s("Model ready.", "Model ready hai.", "मॉडल तैयार है।")); if (setRoot != null) { closeSettings(); openSettings() } }
            } catch (e: Exception) {
                try { tmp.delete() } catch (x: Exception) {}
                H.post { modelTv?.text = s("Copy failed: ", "Copy fail hua: ", "कॉपी विफल: ") + (e.message ?: "error") }
            }
        }.start()
    }

    // ---------- cards used by the main screens ----------
    fun homeCard(): View = LinearLayout(a).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = bg(0xFF0A1324.toInt(), 16f, ZC.EDGE, 1.5f); setPadding(d(14f), d(12f), d(14f), d(12f))
        layoutParams = LinearLayout.LayoutParams(M, W).apply { bottomMargin = d(12f) }
        addView(ZarvisCoreView(a), LinearLayout.LayoutParams(d(64f), d(64f)))
        addView(LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; setPadding(d(12f), 0, 0, 0)
            addView(tv(Zarvis.NAME, 12f, ZC.BLUE, true).apply { letterSpacing = .2f })
            addView(tv(Zarvis.homeLine(a), 14f, ZC.TX).apply { setPadding(0, d(3f), 0, d(3f)) })
            addView(tv(s("Talk to ${Zarvis.NAME} ›", "${Zarvis.NAME} se baat kijiye ›", "${Zarvis.NAME} से बात करें ›"), 12f, ZC.BLUE2, true))
        }, LinearLayout.LayoutParams(0, W, 1f))
        setOnClickListener { openChat() }
    }

    fun introCard(): View = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; background = bg(0xFF0A1324.toInt(), 16f, ZC.EDGE, 1.5f); setPadding(d(16f), d(14f), d(16f), d(16f))
        layoutParams = LinearLayout.LayoutParams(M, W).apply { bottomMargin = d(12f); topMargin = d(6f) }
        addView(tv(s("MEET ${Zarvis.NAME}", "MILIYE ${Zarvis.NAME} SE", "मिलिए ${Zarvis.NAME} से"), 12f, ZC.BLUE, true).apply { letterSpacing = .22f })
        addView(ZarvisCoreView(a), LinearLayout.LayoutParams(d(150f), d(150f)).apply { topMargin = d(6f) })
        addView(tv(Zarvis.introLine(a), 15f, ZC.TX, true).apply { gravity = Gravity.CENTER; setPadding(0, d(4f), 0, d(6f)) })
        addView(tv("\"" + Zarvis.introQuote(a) + "\"", 12.5f, ZC.MUT).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.15f) })
        addView(tv(s("${Zarvis.NAME} settings ›", "${Zarvis.NAME} settings ›", "${Zarvis.NAME} सेटिंग्स ›"), 13f, ZC.BLUE2, true).apply { setPadding(0, d(12f), 0, 0); setOnClickListener { openSettings() } })
    }

    fun auditCard(text: String, btnText: String? = null, onBtn: (() -> Unit)? = null): View = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL; background = bg(0xFF0A1324.toInt(), 16f, ZC.BLUE, 1.5f); setPadding(d(16f), d(12f), d(16f), d(12f))
        layoutParams = LinearLayout.LayoutParams(M, W).apply { bottomMargin = d(12f) }
        addView(LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL
            addView(ZarvisCoreView(a), LinearLayout.LayoutParams(d(30f), d(30f)))
            addView(tv(Zarvis.NAME, 12f, ZC.BLUE, true).apply { letterSpacing = .2f; setPadding(d(8f), 0, 0, 0) }) })
        addView(tv(text, 14f, ZC.TX).apply { setPadding(0, d(8f), 0, 0); setLineSpacing(0f, 1.15f) })
        if (btnText != null && onBtn != null) addView(tv(btnText, 13f, ZC.BLUE2, true).apply { setPadding(0, d(10f), 0, 0); setOnClickListener { onBtn() } })
    }
}
