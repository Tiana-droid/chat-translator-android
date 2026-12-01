package com.tiana.chattranslator

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private fun p(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("chat_translator", Context.MODE_PRIVATE)

    fun enabled(c: Context) = p(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("enabled", v).apply()

    /** ML Kit language code, e.g. "en" */
    fun target(c: Context): String = p(c).getString("target", "en") ?: "en"
    fun setTarget(c: Context, v: String) = p(c).edit().putString("target", v).apply()

    fun rate(c: Context) = p(c).getFloat("rate", 1.0f)
    fun setRate(c: Context, v: Float) = p(c).edit().putFloat("rate", v).apply()

    fun sayNames(c: Context) = p(c).getBoolean("say_names", true)
    fun setSayNames(c: Context, v: Boolean) = p(c).edit().putBoolean("say_names", v).apply()

    fun headphonesOnly(c: Context) = p(c).getBoolean("headphones_only", false)
    fun setHeadphonesOnly(c: Context, v: Boolean) = p(c).edit().putBoolean("headphones_only", v).apply()

    /** Comma-separated chat names. Empty = read every chat. */
    fun chatFilter(c: Context): String = p(c).getString("chat_filter", "") ?: ""
    fun setChatFilter(c: Context, v: String) = p(c).edit().putString("chat_filter", v).apply()

    fun chatAllowed(c: Context, chat: String): Boolean {
        val names = chatFilter(c).split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return names.isEmpty() || names.any { chat.contains(it, ignoreCase = true) }
    }

    fun log(c: Context): String = p(c).getString("log", "[]") ?: "[]"
    fun setLog(c: Context, v: String) = p(c).edit().putString("log", v).apply()
}
