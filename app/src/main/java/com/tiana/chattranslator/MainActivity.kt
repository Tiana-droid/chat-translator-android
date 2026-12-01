package com.tiana.chattranslator

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.text.InputType
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import androidx.core.app.NotificationManagerCompat
import androidx.core.widget.doAfterTextChanged
import com.google.mlkit.nl.translate.TranslateLanguage
import org.json.JSONArray
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private lateinit var root: LinearLayout
    private lateinit var accessStatus: TextView
    private lateinit var modelStatus: TextView
    private lateinit var logView: TextView

    private val langNames = listOf("English", "French", "Spanish", "Portuguese", "German")
    private val langCodes = listOf(
        TranslateLanguage.ENGLISH, TranslateLanguage.FRENCH, TranslateLanguage.SPANISH,
        TranslateLanguage.PORTUGUESE, TranslateLanguage.GERMAN
    )

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    private fun label(s: String, size: Float = 15f, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = s; textSize = size
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(10), 0, dp(4))
        }.also { root.addView(it) }

    private fun button(s: String, onClick: () -> Unit): Button =
        Button(this).apply { text = s; setOnClickListener { onClick() } }.also { root.addView(it) }

    private fun toggle(s: String, checked: Boolean, onChange: (Boolean) -> Unit): Switch =
        Switch(this).apply {
            text = s; textSize = 15f; isChecked = checked
            setPadding(0, dp(10), 0, dp(10))
            setOnCheckedChangeListener { _, v -> onChange(v) }
        }.also { root.addView(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(32))
        }

        label("Reads new WhatsApp messages aloud, translated from Italian.", 16f)

        // Step 1: notification access
        label("1. Let the app see WhatsApp notifications", 17f, true)
        accessStatus = label("")
        button("Open notification access settings") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        label("If the switch is greyed out: Settings → Apps → Chat Translator → ⋮ (top right) → " +
              "Allow restricted settings, then try again.", 13f)

        // Step 2: language model
        label("2. Download the translator (one time, ~30 MB, then works offline)", 17f, true)
        Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                langNames.map { "Italian → $it" })
            setSelection(langCodes.indexOf(Prefs.target(this@MainActivity)).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    if (langCodes[pos] != Prefs.target(this@MainActivity)) {
                        Prefs.setTarget(this@MainActivity, langCodes[pos])
                        modelStatus.text = "Language changed — tap Download."
                    }
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }.also { root.addView(it) }
        modelStatus = label("")
        button("Download translator") {
            modelStatus.text = "Downloading…"
            Engine.downloadModel(this) { ok, err ->
                modelStatus.text = if (ok) "✅ Translator ready" else "❌ Download failed: $err"
            }
        }

        // Step 3: options
        label("3. Options", 17f, true)
        toggle("Read messages aloud", Prefs.enabled(this)) { Prefs.setEnabled(this, it) }
        toggle("Say who sent each message", Prefs.sayNames(this)) { Prefs.setSayNames(this, it) }
        toggle("Only speak when headphones are connected", Prefs.headphonesOnly(this)) {
            Prefs.setHeadphonesOnly(this, it)
        }

        label("Only these chats (comma-separated, leave empty for all):", 14f)
        EditText(this).apply {
            setText(Prefs.chatFilter(this@MainActivity))
            hint = "e.g. Amici Lecce, Marco"
            inputType = InputType.TYPE_CLASS_TEXT
            doAfterTextChanged { Prefs.setChatFilter(this@MainActivity, it?.toString().orEmpty()) }
        }.also { root.addView(it) }

        val speedLabel = label("")
        fun showSpeed(r: Float) { speedLabel.text = "Speaking speed: %.1f×".format(r) }
        showSpeed(Prefs.rate(this))
        SeekBar(this).apply {
            max = 10
            progress = ((Prefs.rate(this@MainActivity) - 0.6f) * 10).roundToInt().coerceIn(0, 10)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val r = 0.6f + p / 10f
                    Prefs.setRate(this@MainActivity, r); showSpeed(r)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }.also { root.addView(it) }

        button("🔊 Test with a sample message") {
            Engine.handle(this, "Test", "Marco", "Ciao Tiana! Stasera andiamo a mangiare la pizza?")
        }
        button("⏹ Stop speaking") { Speaker.stop() }

        label("Recent messages", 17f, true)
        logView = label("Nothing yet.", 14f)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        val granted = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        accessStatus.text = if (granted) "✅ Access granted" else "❌ Not granted yet — tap the button below"
        if (granted) {
            NotificationListenerService.requestRebind(ComponentName(this, WaListener::class.java))
        }
        refreshLog()
        Engine.onLogChanged = { runOnUiThread { refreshLog() } }
    }

    override fun onPause() {
        super.onPause()
        Engine.onLogChanged = null
    }

    private fun refreshLog() {
        val arr = try { JSONArray(Prefs.log(this)) } catch (e: Exception) { JSONArray() }
        if (arr.length() == 0) { logView.text = "Nothing yet."; return }
        val sb = StringBuilder()
        for (i in arr.length() - 1 downTo 0) {
            val o = arr.getJSONObject(i)
            val who = o.optString("sender")
            val chat = o.optString("chat")
            sb.append(if (chat.isNotEmpty() && chat != who) "$who · $chat" else who).append('\n')
            sb.append("🇮🇹 ").append(o.optString("orig")).append('\n')
            sb.append("→ ").append(o.optString("tr")).append("\n\n")
        }
        logView.text = sb.toString()
    }
}
