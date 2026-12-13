# now-tuned-app (Android)

An Android app (Kotlin, Jetpack Compose) that shares what you are
listening to on YouTube Music with your own sync server, so widgets and
other devices can show it:

- Sync server: https://github.com/rohitvpatil0810/now-tuned-sync-server
- Chrome extension: https://github.com/rohitvpatil0810/now-tuned-chrome-extension

In a local checkout the three projects sit side by side:

```text
now-tuned/
  now-tuned-sync-server/   Go sync server
  now-tuned/               Chrome extension
  now-tuned-app/           this repo (Android app)
```

## How it works

- A `NotificationListenerService` watches the YouTube Music media
  session (title, artist, album, artwork, playback state) whenever it
  changes. This needs the **Notification access** permission, granted
  once in Android Settings; the app's permission screen links there.
- The tracked state is posted to the sync server only when it changes,
  with `Authorization: Bearer <token>`, and deleted from the server when
  playback stops or the session goes away. Artwork is sent as a remote
  URL when available, otherwise as a downscaled JPEG data URI.
- The main screen mirrors the Chrome extension popup design (charcoal
  background with light-green tint, Lexend Deca type, glowing sync status
  header: `Syncing…`, `Synced`, `Sync failed`, `Set sync token`,
  `Private session`, `Offline`). The gear button swaps the music display
  for settings (server URL, sync token, private session).

Because the listener is bound by the system, the app keeps syncing in
the background with no USB or developer options involved. Two things
can pause it: force-stopping the app (Android then requires reopening
it once), and aggressive battery optimization by the phone maker. On
Samsung devices, set **Battery usage** for Now Tuned to **Unrestricted**
in system Settings if updates seem delayed.

## Private listening session

In app settings, turn on **Private listening session** to stop syncing.
Enabling it first deletes the current state from the sync server, then
nothing is posted while it stays on. Turning it off re-posts the current
song immediately.

## Build locally

Requires JDK 17 and the Android SDK. Easiest is to open the
`now-tuned-app/` folder in Android Studio and press Run. From the
command line:

```bash
./gradlew assembleDebug      # APK at app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest  # unit tests
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Build-time server URL: set `api.base.url.debug` (or
`api.base.url.release`) in `local.properties`, for example
`api.base.url.debug=https://your-sync-server.example.com/`. Omit it to
default to `http://localhost:8080/`. The in-app settings can override
the URL and token at runtime, with no rebuild.

## Setup order

1. Run or deploy the sync server and note its URL and tokens
   (see its README for local and Render deployment).
2. Build and install this app.
3. Grant **Notification access** when the app asks (system Settings).
4. In the app, tap the gear icon, set your sync server URL and the
   Android token, and tap **Save**.
5. Play something on YouTube Music; the server and widgets now follow.
