package com.josebtan.tapbubble

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var setupBox: LinearLayout
    private lateinit var readyBox: LinearLayout
    private var testCount = 0

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: String, radius: Int = 14) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(Color.parseColor(color))
    }

    private fun EditText.onChange(block: (String) -> Unit) {
        addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = block(s.toString())
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(30))
        }
        val full = { top: Int ->
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(top) }
        }

        fun label(t: String, size: Float = 15f) = TextView(this).apply {
            text = t
            textSize = size
            setTextColor(Color.parseColor("#222222"))
        }

        fun bigButton(t: String, color: String, onClick: () -> Unit) = Button(this).apply {
            text = t
            textSize = 18f
            setTextColor(Color.WHITE)
            isAllCaps = false
            background = rounded(color)
            setPadding(0, dp(16), 0, dp(16))
            setOnClickListener { onClick() }
        }

        fun field(h: String, key: String, def: Int, min: Int, max: Int) = EditText(this).apply {
            setHint(h)
            setText(prefs.getInt(key, def).toString())
            inputType = InputType.TYPE_CLASS_NUMBER
            onChange { s ->
                s.toIntOrNull()?.let { prefs.edit().putInt(key, it.coerceIn(min, max)).apply() }
            }
        }

        root.addView(label("TapBubble", 28f))
        status = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.WHITE)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        root.addView(status, full(12))

        // --- Solo si falta activar el servicio ---
        setupBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setupBox.addView(label("1. Pulsa el botón azul.\n2. En la lista toca TapBubble y actívalo."), full(16))
        setupBox.addView(bigButton("ACTIVAR TAPBUBBLE", "#1565C0") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, full(12))
        setupBox.addView(label("¿Sale en gris o no te deja activarlo?"), full(20))
        setupBox.addView(bigButton("Permitir ajustes restringidos", "#546E7A") {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        }, full(8))
        setupBox.addView(label("Ahí toca ⋮ (arriba a la derecha) → \"Permitir ajustes restringidos\" y vuelve a pulsar el botón azul.", 13f), full(6))
        root.addView(setupBox)

        // --- Solo cuando el servicio ya está activo ---
        readyBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        readyBox.addView(
            label("Cómo usar:\n1. Abre el live de TikTok.\n2. Arrastra el círculo encima del botón ❤️.\n3. Pulsa ▶ INICIAR en la burbuja."),
            full(16)
        )
        readyBox.addView(label("Intervalo entre toques (ms):"), full(20))
        readyBox.addView(field("Intervalo (ms)", "interval", 100, 20, 10000))
        readyBox.addView(label("Variación de posición (± píxeles):"), full(8))
        readyBox.addView(field("Variación (px)", "jitter", 12, 0, 200))

        val test = TextView(this).apply {
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = rounded("#455A64")
            text = "ZONA DE PRUEBA\nToques recibidos: 0"
            setOnClickListener {
                testCount++
                text = "ZONA DE PRUEBA\nToques recibidos: $testCount"
            }
        }
        readyBox.addView(test, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(120)).apply { topMargin = dp(20) })
        readyBox.addView(
            label("Para probar: pon el círculo sobre la zona gris y pulsa INICIAR. Si el contador sube, los toques funcionan.", 13f),
            full(6)
        )
        root.addView(readyBox)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        val active = AutoClickService.instance != null
        status.text = if (active) "✓ Listo. Abre TikTok y usa la burbuja." else "Falta activar el servicio"
        status.background = rounded(if (active) "#2E7D32" else "#C62828")
        setupBox.visibility = if (active) View.GONE else View.VISIBLE
        readyBox.visibility = if (active) View.VISIBLE else View.GONE
    }
}
