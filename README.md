# ScreenshotButton

An Android app that puts a **floating button** on your screen. **One tap takes a screenshot**, from any app, with no permission pop-up every time.

I built it because taking screenshots on my phone (Samsung Galaxy S23 Ultra) took too many steps. I designed and built it with the help of Claude (AI), learning Android and Kotlin as I went.

*Version française : [README.fr.md](README.fr.md)*

| The floating button on my home screen | The one-time setup screen |
| --- | --- |
| <img src="docs/floating-button.jpg" width="320" alt="Purple floating screenshot button on the home screen"> | <img src="docs/setup-screen.jpg" width="260" alt="Setup screen with permissions, button size, opacity and options"> |

## What it does

- **Floating button, always on screen.** Drag it anywhere. One tap = one screenshot, saved to `Pictures/Screenshots`.
- **No repeated prompts.** It uses Android's Accessibility screenshot API (`AccessibilityService.takeScreenshot()`), so you give permission once, not on every capture.
- **Customizable button.** Change its size and transparency, or hide it.
- **Keeps the link of web pages.** When you capture a website, the app adds the page's address under the screenshot and sends a notification so you can reopen the site later.
- **Recent links list.** The app's main screen lists the websites you captured recently, with a "Reopen" button.
- **Native mode (optional).** The button can trigger Android's own screenshot instead, to keep Android's clickable link preview.

The button hides itself for a split second during the capture, so it never appears in your screenshots.

## How it works

| Part | Role |
| --- | --- |
| `ScreenshotService` | Accessibility service: draws the floating button (`WindowManager` overlay) and takes the screenshot |
| `UrlReaderService` | Reads the address of the web page currently open, to add it to the capture |
| `MainActivity` | One-time setup screen: permissions, button size, opacity, options, recent links |
| `LinkHistory`, `CurrentPage`, `Prefs` | Store recent links, the current page and your settings |

## Permissions

| Permission | Why | When |
| --- | --- | --- |
| Display over other apps (`SYSTEM_ALERT_WINDOW`) | To show the floating button | Once, from the setup screen |
| Accessibility service | To take the screenshot (and read the web page address) | Once, in Android settings |
| Notifications | To send the "reopen this site" notification | Once |

No storage permission is needed on Android 11 and newer.

## Build and install

Requirements: Android 11 (API 30) or newer, Android Studio or the Android SDK, JDK 17.

1. Clone this repository and open it in **Android Studio** (it creates `local.properties` for you).
2. Plug in your phone with USB debugging turned on, and check it with `adb devices`.
3. Click **Run**, or from the command line:
   ```
   gradlew.bat installDebug
   ```
4. Open the app, allow "display over other apps", then turn on the accessibility service. The floating button appears.

## Limits

- Android limits accessibility screenshots to about one per second.
- Requires Android 11 or newer.

## What I learned

Android services and permissions, drawing over other apps, the accessibility API, saving images with `MediaStore`, notifications, and how to build and install an app with Gradle and `adb`.
