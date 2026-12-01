package com.tiana.chattranslator

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.UUID

/** Wraps Android's built-in text-to-speech and queues lines until the engine is ready. */
object Speaker : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = mutableListOf<String>()
    private var app: Context? = null

    fun say(c: Context, text: String) {
        val ctx = c.applicationContext
        app = ctx
        if (Prefs.headphonesOnly(ctx) && !headphonesConnected(ctx)) return
        if (tts == null) tts = TextToSpeech(ctx, this)
        if (!ready) { pending.add(text); return }
        speakNow(ctx, text)
    }

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        val ctx = app
        if (ready && ctx != null) pending.forEach { speakNow(ctx, it) }
        pending.clear()
    }

    private fun speakNow(ctx: Context, text: String) {
        val t = tts ?: return
        t.setLanguage(Locale.forLanguageTag(Prefs.target(ctx)))
        t.setSpeechRate(Prefs.rate(ctx))
        t.speak(text, TextToSpeech.QUEUE_ADD, null, UUID.randomUUID().toString())
    }

    fun stop() { tts?.stop() }

    private fun headphonesConnected(c: Context): Boolean {
        val am = c.getSystemService(AudioManager::class.java) ?: return false
        val headphoneTypes = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            26 /* TYPE_BLE_HEADSET (Android 12+) */
        )
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in headphoneTypes }
    }
}
