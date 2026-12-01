# Chat Translator (Android)

Reads new WhatsApp messages aloud, translated from Italian, with no copying or pasting.

How it works: Android lets an app with **notification access** see WhatsApp notifications.
This app picks up each new message from the notification, translates it on the phone itself
(Google ML Kit, free, works offline after a one-time ~30 MB download), and speaks it with the
phone's built-in voice, e.g. "Marco: Are we going for pizza tonight?"

## Get the APK (no Android Studio needed)
1. Create a new **public** repository on github.com (public so your phone can download the APK without signing in).
2. Upload everything in this folder, including the hidden `.github` folder.
   (On the web: *Add file → Upload files*, and drag the whole folder in.)
3. Open the **Actions** tab. The "Build APK" job runs automatically and takes about 5 minutes.
4. When it shows a green tick, open **Releases → Latest build** on your phone and download `ChatTranslator.apk`.

## Install & set up on the phone
1. Open the APK and allow "Install unknown apps" for your browser when asked.
2. Open **Chat Translator** → *Open notification access settings* → turn on Chat Translator.
   - If the switch is **greyed out** (Android 13+ does this for apps not from the Play Store):
     Settings → Apps → Chat Translator → ⋮ (top right) → **Allow restricted settings**, then try again.
3. Tap **Download translator**, wait for ✅.
4. Tap **Test with a sample message** and you should hear it.
5. Optional: type your group's name under "Only these chats" so it only reads that group.

## Things to know
- It reads what WhatsApp shows in notifications. So notifications for the group must be **on (not muted)**,
  and while that chat is **open on screen**, WhatsApp doesn't send notifications, so nothing is read.
- On some phones (Xiaomi, Huawei, Oppo, Samsung) set battery usage for Chat Translator to
  **Unrestricted** so Android doesn't stop it in the background.
- Messages stay on your phone. Translation happens on the device, and nothing is sent to a server.
- Only messages arriving *after* the app starts are read, not old unread backlog.
- Photos/voice notes are read as their label (e.g. "📷 Foto" → "📷 Photo").

## Code map
- `WaListener.kt`: receives WhatsApp notifications, extracts sender + text, removes duplicates
- `Engine.kt`: language detection, Italian → target translation, history log
- `Speaker.kt`: text-to-speech queue, optional "headphones only"
- `MainActivity.kt`: setup and settings screen
