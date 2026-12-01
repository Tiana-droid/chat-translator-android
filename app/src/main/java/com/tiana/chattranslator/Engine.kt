package com.tiana.chattranslator

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import org.json.JSONArray
import org.json.JSONObject

/** Detects language → translates on-device → logs → speaks. */
object Engine {
    private var translator: Translator? = null
    private var translatorTarget: String? = null
    private val langId by lazy { LanguageIdentification.getClient() }

    /** Called (on the main thread) whenever a new translation is logged. */
    var onLogChanged: (() -> Unit)? = null

    private fun translator(target: String): Translator {
        val current = translator
        if (current != null && translatorTarget == target) return current
        current?.close()
        val t = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ITALIAN)
                .setTargetLanguage(target)
                .build()
        )
        translator = t
        translatorTarget = target
        return t
    }

    fun downloadModel(c: Context, done: (Boolean, String?) -> Unit) {
        translator(Prefs.target(c)).downloadModelIfNeeded(DownloadConditions.Builder().build())
            .addOnSuccessListener { done(true, null) }
            .addOnFailureListener { done(false, it.message) }
    }

    fun handle(c: Context, chat: String, sender: String, text: String) {
        val ctx = c.applicationContext
        val target = Prefs.target(ctx)
        langId.identifyLanguage(text)
            .addOnSuccessListener { lang ->
                if (lang == target) deliver(ctx, chat, sender, text, text) // already in your language
                else translateAndDeliver(ctx, target, chat, sender, text)
            }
            .addOnFailureListener { translateAndDeliver(ctx, target, chat, sender, text) }
    }

    private fun translateAndDeliver(ctx: Context, target: String, chat: String, sender: String, text: String) {
        val t = translator(target)
        t.downloadModelIfNeeded(DownloadConditions.Builder().build())
            .addOnSuccessListener {
                t.translate(text)
                    .addOnSuccessListener { tr -> deliver(ctx, chat, sender, text, tr) }
                    .addOnFailureListener { deliver(ctx, chat, sender, text, null) }
            }
            .addOnFailureListener { deliver(ctx, chat, sender, text, null) }
    }

    private fun deliver(ctx: Context, chat: String, sender: String, original: String, translated: String?) {
        addLog(ctx, chat, sender, original, translated ?: "(couldn't translate)")
        val body = translated ?: "Message I couldn't translate."
        val line = if (Prefs.sayNames(ctx) && sender.isNotBlank()) "$sender: $body" else body
        Speaker.say(ctx, line)
    }

    private fun addLog(ctx: Context, chat: String, sender: String, original: String, translated: String) {
        val arr = try { JSONArray(Prefs.log(ctx)) } catch (e: Exception) { JSONArray() }
        arr.put(JSONObject().apply {
            put("chat", chat); put("sender", sender); put("orig", original)
            put("tr", translated); put("time", System.currentTimeMillis())
        })
        val trimmed = JSONArray()
        for (i in maxOf(0, arr.length() - 40) until arr.length()) trimmed.put(arr.get(i))
        Prefs.setLog(ctx, trimmed.toString())
        onLogChanged?.invoke()
    }
}
