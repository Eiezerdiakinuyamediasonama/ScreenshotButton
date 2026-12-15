# ScreenshotButton

An Android app that puts a **floating button** on your screen. **One tap takes a screenshot**, from any app, with no permission pop-up every time.

## What it looks like

<p>
  <img src="docs/floating-button.jpg" width="380" alt="The round floating button over another app">
  &nbsp;
  <img src="docs/setup-screen.jpg" width="220" alt="The app's setup screen: permissions, button size and opacity, hide button, keep web links">
</p>

*Left: the floating button stays on top of any app; one tap takes the screenshot. Right: the app's screen, with the one-time setup (display over other apps, accessibility service) and the settings (size, opacity, hide the button, keep the link of web pages).*

## Why I built it

I wanted screenshots to be **faster**. I take a lot of them, often several in a row, and every way I had was too slow.

### The other ways to take a screenshot, and why they were too slow

| Method | What you have to do | The problem |
| --- | --- | --- |
| **Built-in screenshot from the quick panel** (Android) | Pull the screen down, find the screenshot button, tap it | 2–3 moves for every single capture. Taking many screenshots quickly is almost impossible, because you have to pull the panel down again each time. |
| **Button combination** (Android: power + volume down; iPhone: side button + volume up) | Press two physical buttons at the exact same time | Fast, but awkward with one hand, easy to miss (you lock the phone or change the volume instead), and tiring for many captures in a row. |
| **SCAR**, another floating-button app I used before | Tap its floating button, then answer its questions | After an update it asked for **permission to confirm every screenshot**, and tapping the button first opened a menu asking if I wanted a **video, a picture or something else**. One tap became three. |
| **ScreenshotButton** (this app) | **Tap the button. That's it.** | None: no menu, no confirmation, no pop-up. |

### Example: taking 5 screenshots in a row

- **Quick panel:** pull down, tap, wait, pull down again, tap... about 10–15 moves, and you lose what was on screen while doing it.
- **SCAR:** tap the button, choose "picture", confirm... about 15 taps.
- **ScreenshotButton:** **5 taps.** The button is always on the screen, right where I put it, so I just tap it each time I want a capture.

Being on the screen is what makes the difference: I don't search for anything or press physical buttons. I can drag the button anywhere so it never covers what I'm working on. That's why I put the words **"jùSt Ð@ ìt"** on it: one tap and it's done.

### How I built it

I couldn't find an app that worked this way, so I built my own with the help of Claude (AI) in Android Studio, learning Android and Kotlin as I went. The key was Android's Accessibility screenshot feature: you give permission **once** in the settings, and after that the app can capture the screen without ever asking again. It's part of a bigger idea I follow in all my projects: cut down the time that small, repeated tasks take.

## What it does

- **Floating button, always on screen.** Drag it anywhere. One tap = one screenshot, saved to `Pictures/Screenshots`.
- **No repeated prompts.** It uses Android's Accessibility screenshot API (`AccessibilityService.takeScreenshot()`), so you give permission once, not on every capture.
- **Customizable button.** Change its size and transparency, or hide it.
- **Keeps the link of web pages.** When you capture a website, the app adds the page's address under the screenshot and sends a notification so you can reopen the site later.
- **Recent links list.** The app's main screen lists the websites you captured recently, with a "Reopen" button.
- **Native mode (optional).** The button can trigger Android's own screenshot instead, to keep Android's clickable link preview.

The button hides itself for a split second during the capture, so it never appears in your screenshots.

## The settings, and what each one does

All settings are on the app's single setup screen (see the picture above):

| Setting | What it does | Why it's useful |
| --- | --- | --- |
| **1. Allow display over other apps** | Lets the app draw the floating button on top of every other app | Without it the button can't appear. Asked only once. |
| **2. Turn on the accessibility service** | Lets the app take the screenshot itself | This is what removes the confirmation pop-up. Asked only once. |
| **Size** (slider) | Makes the button smaller or bigger | Small so it doesn't hide anything, or big so it's easy to hit. |
| **Opacity** (slider) | Makes the button more see-through or fully solid | A see-through button stays out of the way while you read. |
| **Hide the button** | Hides the floating button without uninstalling anything | For moments when you don't need it, like watching a video. |
| **Keep the link of web pages** | When you capture a website, adds its address under the screenshot and sends a notification to reopen it | You can always find the page a screenshot came from. |
| **Android's native capture** | The button triggers Android's own screenshot instead of the app's | Keeps Android's clickable link preview, but the custom options above no longer apply. |
| **Recent links** | A list of the websites you captured, each with a "Reopen" button | One tap to go back to a page you saved. |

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
