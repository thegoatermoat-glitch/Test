# Round Cloud

An unofficial Wear OS app that opens CloudMoon's website (web.cloudmoonapp.com) in a layout made for round
watches. It has its own browser engine (Mozilla GeckoView), because Wear OS has no WebView. It contains no
CloudMoon code and is not made or endorsed by CloudMoon.

Needs Wear OS 3 or newer and Wi-Fi.

**Status:** not yet built or run on a watch. The code was type-checked against stand-ins for the Android and
GeckoView APIs, and the layout was checked on round screens from 320 to 520 pixels.

## Build it

### Android Studio
1. Install a current Android Studio, then choose **Open** and pick this folder.
2. Let it sync and accept any SDK downloads it offers.
3. Open the Terminal tab and run `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`).

### GitHub, with nothing to install
1. Push this folder to a new GitHub repository, including the hidden `.github` folder.
2. Wait for "Build watch app" to finish in the **Actions** tab.
3. Open **Releases** on the repository's main page and download `RoundCloud.apk`.

Each GitHub build is signed with a new test key, so uninstall the old copy before installing a newer build.

## Install it
1. On the watch, open Settings > About > Software and tap **Build number** seven times.
2. In Developer options, turn on **ADB debugging** and **Wireless debugging**, then choose **Pair new device**.
3. On the computer:

```
adb pair WATCH_IP:PAIRING_PORT
adb connect WATCH_IP:PORT
adb install RoundCloud.apk
```

The one APK works on 32-bit and 64-bit watches. Android Studio puts it at
`app/build/outputs/apk/debug/app-debug.apk`.

## Use it
- **Corners button:** switches between Browse, Fit and Fill.
- **Crown or bezel:** scrolls the page. In Fill, it pans left and right.
- **Leave the app:** press the watch's home button. Swipes go to the game.

## Change it
- Page address: `HOME_URL` in `MainActivity.java`
- Text size: `BROWSE_CSS_WIDTH` in `Geometry.java` (lower is bigger)
- Button and page sizes: `Geometry.java`
- Browser engine version: `geckoVersion` in `app/build.gradle`

## Known limits
- Website pop-up menus and message boxes (dropdowns, alerts) are not shown.
- The microphone, location and notifications are refused.
