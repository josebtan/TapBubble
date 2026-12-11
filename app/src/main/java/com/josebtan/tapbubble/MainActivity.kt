package com.josebtan.tapbubble

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var etInterval: EditText
    private lateinit var etJitter: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        val pad = (20 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        fun label(t: String, size: Float = 15f) = TextView(this).apply {
            text = t
            textSize = size
            setPadding(0, pad / 3, 0, pad / 3)
        }

        fun button(t: String, onClick: () -> Unit) = Button(this).apply {
            text = t
            setOnClickListener { onClick() }
        }

        fun field(h: String, value: Int) = EditText(this).apply {
            setHint(h)
            setText(value.toString())
            inputType = InputType.TYPE_CLASS_NUMBER
        }

        status = label("", 17f)
        etInterval = field("Intervalo (ms)", prefs.getInt("interval", 100))
        etJitter = field("Variación (px)", prefs.getInt("jitter", 12))

        root.addView(label("TapBubble", 26f))
        root.addView(status)
        root.addView(label("1) Si Android bloquea el servicio: abre la info de la app, menú ⋮ → \"Permitir ajustes restringidos\"."))
        root.addView(button("Info de la app") {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        })
        root.addView(label("2) Activa TapBubble en Accesibilidad. Aparecerá la burbuja flotante."))
        root.addView(button("Abrir ajustes de accesibilidad") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(label("Intervalo entre toques (ms, mínimo 20):"))
        root.addView(etInterval)
        root.addView(label("Variación de posición alrededor de la cruceta (± píxeles):"))
        root.addView(etJitter)
        root.addView(
            label(
                "Uso: arrastra la cruceta (círculo) al punto deseado, entra al live y pulsa INICIAR. " +
                    "Mueve la burbuja con ✥. La ✕ apaga el servicio y quita la burbuja. " +
                    "Los cambios de intervalo y variación se aplican al salir de esta pantalla."
            )
        )

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        status.text = if (AutoClickService.instance != null) "Estado: servicio ACTIVO ✓" else "Estado: servicio apagado"
    }

    override fun onPause() {
        super.onPause()
        val interval = etInterval.text.toString().toIntOrNull()?.coerceIn(20, 10000) ?: 100
        val jitter = etJitter.text.toString().toIntOrNull()?.coerceIn(0, 200) ?: 12
        getSharedPreferences("cfg", MODE_PRIVATE).edit()
            .putInt("interval", interval)
            .putInt("jitter", jitter)
            .apply()
    }
}
