# Vueuv Guard TV — overlay test

A throwaway Fire TV app to answer one question: **does a draw-over-other-apps overlay actually show
on this Fire Stick, including over Netflix / live TV?** No Guard data yet — it just pops a sample card
on the right edge every ~12 seconds.

## Get the APK
GitHub builds it automatically. Go to the **Actions** tab → latest "Build Guard TV test APK" run →
**Artifacts** → download `guard-tv-test-apk` → unzip to get `app-debug.apk`.

## Install on the Fire Stick
1. Fire TV: Settings → My Fire TV → Developer options → **Install unknown apps** / **ADB debugging** on.
2. Install the **Downloader** app from the Fire TV store. Host `app-debug.apk` somewhere reachable
   (or use **Send files to TV** / ADB `adb install app-debug.apk`).
3. Open **Guard TV (test)** from your apps, allow **display over other apps**, press **Start**.
4. Press Home, open Netflix / live TV, watch the right edge for the red test card.

If the card shows over your video → the real, alert-wired version will work. If not → we pivot.
