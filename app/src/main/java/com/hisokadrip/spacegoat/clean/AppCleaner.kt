package com.hisokadrip.spacegoat.clean

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Android doesn't let one app wipe another app's cache or data.
 * So the helper does what you would do by hand: it opens each app's page in Settings
 * and presses "Clear cache" or "Clear storage" for you.
 */
object AppCleaner {
    enum class Mode { Cache, Data }

    data class Status(
        val mode: Mode,
        val done: Int,
        val total: Int,
        val current: String,
        val ok: Int,
        val failed: List<String>,
        val finished: Boolean,
        val stopped: Boolean,
    )

    var status by mutableStateOf<Status?>(null)

    /** Free space when the clean started, to show how much it freed. */
    var freeBefore = 0L
    var service by mutableStateOf<CleanerService?>(null)
        internal set

    val ready: Boolean get() = service != null

    /** Starts clearing. Returns false if the helper is off. */
    fun start(apps: List<Pair<String, String>>, mode: Mode): Boolean {
        val s = service ?: return false
        if (apps.isEmpty()) return true
        s.run(apps, mode)
        return true
    }

    fun stop() = service?.stop()
    fun dismiss() { status = null }

    /** Packages the helper must never wipe. */
    fun neverClearData(pkg: String, self: String) =
        pkg == self || pkg == "com.android.settings" || pkg == "android"
}

/** Step-by-step logging, for checking the helper on a test phone. */
internal object BuildLog { val on = false }

class CleanerService : AccessibilityService() {
    private enum class Step { Idle, OpenStorage, Press, Confirm, Settle }

    private val h = Handler(Looper.getMainLooper())
    private var queue = listOf<Pair<String, String>>()
    private var idx = 0
    private var mode = AppCleaner.Mode.Cache
    private var step = Step.Idle
    private var stepStarted = 0L
    private var stopFlag = false
    private var ok = 0
    private val failed = mutableListOf<String>()
    private var lastScroll = 0L
    private var scrollDown = true
    private var overlay: View? = null
    private var overlayText: TextView? = null

    private val cacheTexts = listOf("Clear cache")
    private val dataTexts = listOf("Clear storage", "Clear data", "Clear all data", "Delete data")
    private val storageTexts = listOf("Storage & cache", "Storage and cache", "Storage usage", "Storage")
    private val confirmTexts = listOf("Delete", "OK", "Clear", "Yes")

    override fun onServiceConnected() { AppCleaner.service = this }
    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        AppCleaner.service = null
        return super.onUnbind(intent)
    }
    override fun onDestroy() {
        cleanup()
        AppCleaner.service = null
        super.onDestroy()
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun run(list: List<Pair<String, String>>, m: AppCleaner.Mode) {
        if (step != Step.Idle) return
        queue = list
        idx = 0
        mode = m
        ok = 0
        failed.clear()
        stopFlag = false
        showOverlay()
        next()
    }

    fun stop() {
        stopFlag = true
        overlayText?.text = "Stopping…"
    }

    private fun publish(finished: Boolean = false) {
        val cur = queue.getOrNull(idx)?.second ?: ""
        AppCleaner.status = AppCleaner.Status(mode, idx, queue.size, if (finished) "" else cur, ok, failed.toList(), finished, stopFlag)
        val what = if (mode == AppCleaner.Mode.Cache) "Clearing cache" else "Clearing data"
        if (!stopFlag) overlayText?.text = "SpaceGoat: $what, ${idx + 1} of ${queue.size}\n$cur"
    }

    private fun next() {
        if (stopFlag || idx >= queue.size) { finish(); return }
        publish()
        val pkg = queue[idx].first
        val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or
                Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
        )
        try {
            startActivity(i)
        } catch (e: Exception) {
            failed += queue[idx].second
            idx++
            h.post { next() }
            return
        }
        go(Step.OpenStorage)
    }

    private fun go(s: Step) {
        if (s == Step.OpenStorage) scrollDown = true
        step = s
        stepStarted = System.currentTimeMillis()
        h.removeCallbacks(tick)
        h.postDelayed(tick, if (s == Step.Settle) 900 else 600)
    }

    private val tick = Runnable { poll() }

    private fun poll() {
        if (step == Step.Idle) return
        // Look in every window on screen except our own "working… Stop" bar.
        val roots = screens()
        if (BuildLog.on) android.util.Log.d("SpaceGoatHelper", "step=$step " + roots.joinToString(" | ") { r -> "${r.packageName}: " + all(r).map { label(it) }.filter { it.isNotEmpty() }.take(25).joinToString(";") })
        if (roots.isNotEmpty()) {
            val root = Roots(roots)
            when (step) {
                Step.OpenStorage -> {
                    // Some phones open straight on the storage page.
                    if (findButton(root, cacheTexts + dataTexts) != null) { go(Step.Press); return }
                    val n = findText(root, storageTexts)
                    if (n != null && clickUp(n)) { go(Step.Press); return }
                    // Give the page time to load, then scroll slowly looking for it (down, then back up).
                    val now = System.currentTimeMillis()
                    if (now - stepStarted > 2500 && now - lastScroll > 1200) {
                        lastScroll = now
                        if (!scroll(root, scrollDown)) scrollDown = !scrollDown
                    }
                }
                Step.Press -> {
                    val b = if (mode == AppCleaner.Mode.Cache) {
                        findButton(root, cacheTexts) ?: byId(root, "com.android.settings:id/button2")
                    } else {
                        findButton(root, dataTexts) ?: byId(root, "com.android.settings:id/button1")
                    }
                    if (b != null) {
                        if (!b.isEnabled) { ok++; done(); return } // nothing to clear
                        if (clickUp(b)) {
                            if (mode == AppCleaner.Mode.Cache) { ok++; go(Step.Settle) } else go(Step.Confirm)
                            return
                        }
                    }
                }
                Step.Confirm -> {
                    val b = byId(root, "android:id/button1") ?: findButton(root, confirmTexts)
                    if (b != null && clickUp(b)) { ok++; go(Step.Settle); return }
                }
                Step.Settle -> { done(); return }
                Step.Idle -> return
            }
        }
        val limit = if (step == Step.OpenStorage) 16000 else 8000
        if (System.currentTimeMillis() - stepStarted > limit) {
            failed += queue[idx].second
            done()
            return
        }
        h.postDelayed(tick, 400)
    }

    private fun done() {
        idx++
        next()
    }

    private fun finish() {
        step = Step.Idle
        h.removeCallbacks(tick)
        publish(finished = true)
        hideOverlay()
        // Back to SpaceGoat, the same screen it was on.
        val back = Intent(this, com.hisokadrip.spacegoat.MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
        )
        try { startActivity(back) } catch (e: Exception) { }
    }

    private fun cleanup() {
        h.removeCallbacks(tick)
        if (step != Step.Idle) {
            step = Step.Idle
            stopFlag = true
            publish(finished = true)
        }
        hideOverlay()
    }

    // ------------------------------------------------------------ finding things on screen

    /** All the windows we search, treated as one screen. */
    private class Roots(val list: List<AccessibilityNodeInfo>)

    private fun screens(): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>()
        try {
            windows?.forEach { w -> w.root?.let { r -> if (r.packageName?.toString() != packageName) out += r } }
        } catch (e: Exception) { }
        if (out.isEmpty()) rootInActiveWindow?.let { if (it.packageName?.toString() != packageName) out += it }
        return out
    }

    private fun label(n: AccessibilityNodeInfo): String =
        (n.text ?: n.contentDescription ?: "").toString().trim()

    /** A node whose text is exactly one of [texts] (first text wins). */
    /** Every node under [r] (capped, to stay quick). */
    private fun all(r: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>()
        val q = ArrayDeque<AccessibilityNodeInfo>().apply { add(r) }
        while (q.isNotEmpty() && out.size < 3000) {
            val n = q.removeFirst()
            out += n
            for (i in 0 until n.childCount) n.getChild(i)?.let { q.add(it) }
        }
        return out
    }

    private fun norm(s: String) = s.lowercase().replace("&", "and").replace(Regex("\\s+"), " ").trim()

    /** A node whose text is one of [texts] (first text wins). Walks the whole tree itself. */
    private fun findText(root: Roots, texts: List<String>): AccessibilityNodeInfo? {
        val nodes = root.list.flatMap { all(it) }
        for (t in texts) {
            val want = norm(t)
            nodes.firstOrNull { norm(label(it)) == want }?.let { return it }
        }
        return null
    }

    private fun findButton(root: Roots, texts: List<String>) = findText(root, texts)

    private fun byId(root: Roots, id: String): AccessibilityNodeInfo? =
        root.list.firstNotNullOfOrNull { r -> r.findAccessibilityNodeInfosByViewId(id).firstOrNull { it.isVisibleToUser } }

    private fun clickUp(n: AccessibilityNodeInfo): Boolean {
        var c: AccessibilityNodeInfo? = n
        while (c != null) {
            if (c.isClickable) {
                val done = c.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (BuildLog.on) android.util.Log.d("SpaceGoatHelper", "click '${label(n)}' -> $done")
                return done
            }
            c = c.parent
        }
        return false
    }

    /** Scrolls the page's list; false when it can't go further that way. */
    private fun scroll(root: Roots, down: Boolean): Boolean {
        val q = ArrayDeque<AccessibilityNodeInfo>().apply { addAll(root.list) }
        while (q.isNotEmpty()) {
            val n = q.removeFirst()
            if (n.isScrollable) {
                return n.performAction(if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let { q.add(it) }
        }
        return false
    }

    // ------------------------------------------------------------ the small "working… Stop" bar

    private fun showOverlay() {
        if (overlay != null) return
        val wm = getSystemService(WindowManager::class.java) ?: return
        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#EE14161F"))
            setPadding((16 * d).toInt(), (12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt())
        }
        val text = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
        }
        val stop = Button(this).apply {
            this.text = "Stop"
            setOnClickListener { stop() }
        }
        box.addView(text, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        box.addView(stop)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP
            y = (48 * d).toInt()
        }
        try {
            wm.addView(box, lp)
            overlay = box
            overlayText = text
        } catch (e: Exception) { }
    }

    private fun hideOverlay() {
        val v = overlay ?: return
        try { getSystemService(WindowManager::class.java)?.removeView(v) } catch (e: Exception) { }
        overlay = null
        overlayText = null
    }
}
