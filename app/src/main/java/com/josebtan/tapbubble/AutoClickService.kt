package com.josebtan.tapbubble

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.GestureResultCallback
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.random.Random

class AutoClickService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: AutoClickService? = null
    }

    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())

    private var running = false
    private var done = 0
    private var failed = 0
    private var panel: LinearLayout? = null
    private var toggle: TextView? = null
    private var cross: CrosshairView? = null
    private lateinit var panelLp: WindowManager.LayoutParams
    private lateinit var crossLp: WindowManager.LayoutParams

    private val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onServiceConnected() {
        super.onServiceConnected()
        teardown()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        createCrosshair()
        createPanel()
        setRunning(false)
        Toast.makeText(this, "TapBubble activo ✓", Toast.LENGTH_SHORT).show()
    }

    // ---------- Cruceta ----------
    private fun createCrosshair() {
        val size = dp(72)
        val dm = resources.displayMetrics
        val view = CrosshairView(this)
        crossLp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            baseFlags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("crossX", dm.widthPixels / 2 - size / 2)
            y = prefs.getInt("crossY", dm.heightPixels / 2 - size / 2)
        }
        makeDraggable(view, crossLp, view) {
            prefs.edit().putInt("crossX", crossLp.x).putInt("crossY", crossLp.y).apply()
        }
        wm.addView(view, crossLp)
        cross = view
    }

    // ---------- Burbuja con interruptor ----------
    private fun createPanel() {
        val bg = GradientDrawable().apply {
            cornerRadius = dp(28).toFloat()
            setColor(Color.parseColor("#E6212121"))
        }
        val handle = TextView(this).apply {
            text = "✥"
            textSize = 22f
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(8), dp(10), dp(8))
        }
        val btn = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            minWidth = dp(150)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener { setRunning(!running) }
        }
        val close = TextView(this).apply {
            text = "✕"
            textSize = 18f
            setTextColor(Color.parseColor("#BBBBBB"))
            setPadding(dp(12), dp(8), dp(14), dp(8))
            setOnClickListener { disableSelf() }
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            setPadding(dp(4), dp(4), dp(4), dp(4))
            addView(handle)
            addView(btn)
            addView(close)
        }
        panelLp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            baseFlags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("panelX", dp(16))
            y = prefs.getInt("panelY", dp(120))
        }
        makeDraggable(handle, panelLp, container) {
            prefs.edit().putInt("panelX", panelLp.x).putInt("panelY", panelLp.y).apply()
        }
        wm.addView(container, panelLp)
        panel = container
        toggle = btn
    }

    private fun pill(color: String) = GradientDrawable().apply {
        cornerRadius = dp(24).toFloat()
        setColor(Color.parseColor(color))
    }

    private fun makeDraggable(
        touchTarget: View,
        lp: WindowManager.LayoutParams,
        window: View,
        onDone: () -> Unit
    ) {
        var sx = 0f
        var sy = 0f
        var ix = 0
        var iy = 0
        touchTarget.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX; sy = e.rawY; ix = lp.x; iy = lp.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = ix + (e.rawX - sx).toInt()
                    lp.y = iy + (e.rawY - sy).toInt()
                    wm.updateViewLayout(window, lp)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    onDone()
                    true
                }
                else -> false
            }
        }
    }

    // ---------- Control iniciar / detener ----------
    private fun updateLabel() {
        toggle?.apply {
            text = when {
                !running -> "▶  INICIAR"
                failed > 0 -> "■  DETENER  $done✓ $failed✗"
                else -> "■  DETENER  $done✓"
            }
            background = pill(if (running) "#D32F2F" else "#2E7D32")
        }
    }

    private fun setRunning(value: Boolean) {
        running = value
        done = 0
        failed = 0
        updateLabel()
        cross?.let { c ->
            c.active = value
            // Mientras corre, la cruceta deja pasar los toques para no bloquear el tap.
            crossLp.flags = if (value) baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else baseFlags
            wm.updateViewLayout(c, crossLp)
        }
        handler.removeCallbacks(tick)
        if (value) handler.post(tick)
    }

    // Cada toque espera a que el anterior termine, para que Android no los cancele entre sí.
    private val tick = Runnable { fireOnce() }

    private val gestureCb = object : GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) {
            done++
            afterTap()
        }

        override fun onCancelled(gestureDescription: GestureDescription?) {
            failed++
            afterTap()
        }
    }

    private fun afterTap() {
        if (!running) return
        updateLabel()
        scheduleNext()
    }

    private fun scheduleNext() {
        if (!running) return
        val interval = prefs.getInt("interval", 100).coerceAtLeast(20)
        val next = (interval * Random.nextDouble(0.8, 1.2)).toLong().coerceAtLeast(15)
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, next)
    }

    private fun fireOnce() {
        if (!running) return
        val c = cross
        if (c == null) {
            scheduleNext()
            return
        }
        val jitter = prefs.getInt("jitter", 12).coerceAtLeast(0)
        val loc = IntArray(2)
        c.getLocationOnScreen(loc)
        val cx = loc[0] + c.width / 2
        val cy = loc[1] + c.height / 2
        val x = cx + if (jitter > 0) Random.nextInt(-jitter, jitter + 1) else 0
        val y = cy + if (jitter > 0) Random.nextInt(-jitter, jitter + 1) else 0

        val path = Path().apply { moveTo(x.coerceAtLeast(0).toFloat(), y.coerceAtLeast(0).toFloat()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, Random.nextLong(40, 70)))
            .build()

        val accepted = dispatchGesture(gesture, gestureCb, null)
        if (!accepted) {
            failed++
            afterTap()
        }
    }

    // ---------- Ciclo de vida ----------
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        setRunning(false)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun teardown() {
        running = false
        handler.removeCallbacksAndMessages(null)
        if (::wm.isInitialized) {
            cross?.let { runCatching { wm.removeView(it) } }
            panel?.let { runCatching { wm.removeView(it) } }
        }
        cross = null
        panel = null
        toggle = null
        if (instance === this) instance = null
    }
}

class CrosshairView(context: Context) : View(context) {
    var active = false
        set(value) {
            field = value
            invalidate()
        }

    private val d = resources.displayMetrics.density
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * d
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f - stroke.strokeWidth
        val color = if (active) Color.parseColor("#FF1744") else Color.parseColor("#00E5FF")

        fill.color = (color and 0x00FFFFFF) or 0x33000000
        canvas.drawCircle(cx, cy, r, fill)

        stroke.color = color
        canvas.drawCircle(cx, cy, r, stroke)
        canvas.drawLine(cx, 2f * d, cx, height - 2f * d, stroke)
        canvas.drawLine(2f * d, cy, width - 2f * d, cy, stroke)

        fill.color = color
        canvas.drawCircle(cx, cy, 3f * d, fill)
    }
}
