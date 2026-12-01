package com.tiana.chattranslator

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

/** Watches WhatsApp notifications and hands each new incoming message to the Engine. */
class WaListener : NotificationListenerService() {

    private data class Msg(val chat: String, val sender: String, val text: String, val time: Long)

    private val packages = setOf("com.whatsapp", "com.whatsapp.w4b")
    private val seen = LinkedHashSet<String>()
    private var startedAt = System.currentTimeMillis()

    override fun onListenerConnected() {
        startedAt = System.currentTimeMillis()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in packages) return
        if (!Prefs.enabled(this)) return

        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)

        val messages: List<Msg> = if (style != null) {
            val me = style.user.name?.toString()
            val chatTitle = style.conversationTitle?.toString()?.let { cleanTitle(it) }
            style.messages.mapNotNull { m ->
                val sender = m.person?.name?.toString().orEmpty()
                if (me != null && sender == me) return@mapNotNull null // your own replies
                Msg(chatTitle ?: sender.ifEmpty { title }, sender, m.text?.toString().orEmpty(), m.timestamp)
            }
        } else {
            // "Checking for new messages" and similar system notifications
            if (title.equals("WhatsApp", ignoreCase = true)) return
            val text = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            listOf(Msg(cleanTitle(title), title, text, sbn.postTime))
        }

        for (m in messages) {
            if (m.text.isBlank()) continue
            if (m.time < startedAt - 30_000) continue          // don't read old unread backlog
            val key = "${m.chat}|${m.sender}|${m.text}|${m.time}"
            if (!seen.add(key)) continue                         // WhatsApp re-posts old lines with each new one
            if (seen.size > 500) seen.remove(seen.first())
            if (!Prefs.chatAllowed(this, m.chat)) continue
            Engine.handle(this, m.chat, m.sender, m.text)
        }
    }

    /** "Amici (3 messaggi)" -> "Amici" */
    private fun cleanTitle(t: String) = t.replace(Regex("""\s*\(\d+[^)]*\)\s*$"""), "").trim()
}
