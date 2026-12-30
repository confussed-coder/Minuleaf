# Minuleaf — App Blocker & Screen Time

**[Русский](README.ru.md)** · [Download for Android](https://github.com/confussed-coder/Minuleaf/releases/latest/download/Minuleaf.apk) · [All releases](https://github.com/confussed-coder/Minuleaf/releases)

Set an hourly limit, a daily limit, or both. For example, give TikTok 40 minutes each hour and two hours a day. Once you use those two hours, TikTok stays blocked until midnight, even when the hour changes.

[![Download Minuleaf.apk for Android](docs/download.svg)](https://github.com/confussed-coder/Minuleaf/releases/latest/download/Minuleaf.apk)

**Android 8.0 or newer** · English and Russian · Light, dark and system themes

| Home | Statistics | Settings |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home-en.png" width="240" alt="Home with usage progress for each limit"> | <img src="docs/screenshots/stats.png" width="240" alt="Estimated time saved compared with usual use"> | <img src="docs/screenshots/settings.png" width="240" alt="Theme and language choices in dark mode"> |

*Android emulator screenshots. The statistics preview uses sample data.*

## Getting started

1. Download **Minuleaf.apk** from [GitHub Releases](https://github.com/confussed-coder/Minuleaf/releases/latest). Open it and review Android’s installation prompts. The ZIP and tar.gz files contain source code for developers.
2. Open Minuleaf and tap **Get started**. Read the explanation of screen access. Only enable the accessibility service if you trust this build and understand the access it requests. **Later** lets you explore the app with protection off.
3. Tap **Open settings** and enable **Minuleaf** under **Accessibility**. If Android restricts this setting, read [Android’s guidance on restricted settings](https://support.google.com/android/answer/12623953?hl=en) before deciding whether to proceed.
4. Return to Minuleaf. Choose **Add limit**, select an app, turn on the limits you want and tap **Save**. To try it out, set a one-minute limit and play a video in that app. The blocking screen should appear without another tap.

## How limits work

| Limit | Allowance | Access returns |
| --- | --- | --- |
| Hourly | 1–60 minutes | On the next clock hour |
| Daily | 1 minute–24 hours | At local midnight |

Minuleaf counts time while the selected app or site is in the foreground and the screen is unlocked. When both limits are on, each has its own progress bar. The first limit reached blocks access. If both run out together, the daily limit takes priority. The blocking screen shows the reason and a live countdown.

- **Pause** lifts all restrictions. Observed use still appears in statistics without spending either allowance. Normal hour and day boundaries still apply. Tap **End pause** to resume early.
- **Changing the duration** keeps time already used. Counters survive app restarts and phone reboots.
- **Settings** lets you choose English or Russian and a light or dark theme. Language and appearance can follow the system independently.

### Websites and YouTube Shorts are experimental

- **Websites** include subdomains. Detection depends on a readable address bar in Chrome or Brave. A hidden address bar, editing a URL or switching tabs can interrupt detection.
- **YouTube** offers three choices. Limit the entire app, set a separate time budget for Shorts, or block Shorts while leaving regular videos available. A Shorts limit counts time with the Shorts player open, even when playback is paused. Switching YouTube modes resets that rule’s counters. Minuleaf looks for specific player layouts in the official YouTube app (20.x and 21.x only).

Browser and YouTube updates can change what Android exposes to the service. If detection fails, the site or Shorts rule cannot block access. A separate limit on the browser itself still applies. Background playback and picture-in-picture are outside the foreground timer.

## Frequently asked questions

### Is Minuleaf a free alternative to AppBlock on Android?

Yes, if you want to limit time in distracting apps and pause those limits when needed. Minuleaf is open source and all features are free. Website blocking is experimental and needs a visible address bar in Chrome or Brave.

### How do I limit TikTok to 10 minutes per hour?

With protection on, tap **Add limit** → **App** → **TikTok**. Set **Hourly limit** to 10 minutes and tap **Save**. You can split those minutes across several visits. If you run out at 2:25 PM, you can open TikTok again at 3:00 PM, provided you still have time left for the day.

### Can I block YouTube Shorts and still watch regular videos?

Choose **Add limit** → **App** → **YouTube** → **Block Shorts entirely** → **Save**. To give Shorts a time limit instead, choose **Shorts only**. Switching modes resets the counters for that YouTube rule. Detection is experimental and may miss some Shorts players, even in supported versions of the official YouTube app (20.x and 21.x).

### How do I combine hourly and daily limits?

Turn on **Hourly limit** and **Daily limit** for the same app, then tap **Save**. For example, set 40 minutes per hour and two hours per day. If you’ve already used 1 hour 50 minutes when a new hour starts, you have just 10 minutes left. Once you reach two hours, access returns at local midnight.

### How can I track screen time without a subscription?

Enable the accessibility service, add limits for the apps or sites you want to track, then open **Statistics**. Choose **Day**, **Week** or **Month** to see recorded usage. Time during a pause still appears here. The time-saved estimate needs at least three complete, comparable days.

## What “time saved” means

Minuleaf looks at the previous seven days and averages your use across days with complete data for the same apps and sites. It needs **at least three such days** to make a comparison. Today’s comparison uses the same part of each previous day, through the last full minute. For example, 75 minutes today against a usual 120 minutes gives an estimated 45 minutes saved.

Weeks and months add up the daily differences, including days when use was higher than usual. Missing observations do not count as zero. Overlapping limits, such as a browser and a site inside it, count once in statistics. The estimate describes a change in use. It cannot tell how much of that change Minuleaf caused.

## Privacy and control

**Screen access.** The accessibility service can read the contents of other apps’ windows, including sensitive text. Minuleaf checks the active app, reads the browser address bar for site rules and looks for the Shorts player in YouTube. When a rule applies, it can show a blocking screen and use Android’s Back or Home action.

**On this device.** Minuleaf stores your selected apps and domains, settings, counters, reset and pause times, and aggregate usage and observation coverage. It does not record screen contents, full URLs or a browsing history. The app requests no Internet permission and includes no advertising or analytics SDK. Android backup is disabled, and preferences are excluded from cloud backup and device transfer.

**Your choices.** Turn off Minuleaf in Android’s **Settings → Accessibility** to stop monitoring and blocking. Deleting a rule removes its counters. Previous aggregate statistics remain. To erase all Minuleaf data, clear its storage under **Settings → Apps → Minuleaf** or uninstall it.

## Updating

Leave your installed public version in place. Download and open the latest **Minuleaf.apk**, then choose **Update** to keep your rules and statistics. You can compare the APK’s SHA-256 checksum with **SHA256SUMS** from the same release.

Minuleaf 0.2.0 keeps the Android application ID `app.hourleaf` and the original release certificate (`CN=Hourleaf`) for update compatibility.

> **Using a debug build?** The public APK uses a separate release key. [Android requires a matching signing identity for updates](https://developer.android.com/studio/publish/app-signing). If the signatures conflict, stop before uninstalling. Uninstalling erases your limits, counters and statistics.

## Build from source

[Release v0.2.0](https://github.com/confussed-coder/Minuleaf/releases/tag/v0.2.0) · [Matching source code (ZIP)](https://github.com/confussed-coder/Minuleaf/archive/refs/tags/v0.2.0.zip) · [SHA256SUMS](https://github.com/confussed-coder/Minuleaf/releases/download/v0.2.0/SHA256SUMS)

Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK directory or specify `sdk.dir` in a local `local.properties` file. The included Gradle wrapper downloads dependencies on the first run. Run these commands from the project root. On Windows, replace `./gradlew` with `.\gradlew.bat`.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleRelease
```

- **Debug** uses a local debug key automatically. Install `app/build/outputs/apk/debug/app-debug.apk` on an emulator for testing.
- **Release** produces `app/build/outputs/apk/release/app-release-unsigned.apk`. Use your own key with [Android’s signing tools](https://developer.android.com/build/building-cmdline#sign_cmdline) to install a local release build. The private signing key is never included in the repository.

On Windows, if the checkout path contains non-ASCII characters, the build outputs move to a local directory. Run `.\gradlew.bat :app:properties` and look for `buildDir` to find it.

## License

Minuleaf’s original code is licensed under the [GNU General Public License, version 3 only](LICENSE) (`GPL-3.0-only`). See [third-party notices](THIRD_PARTY_NOTICES.md) for bundled components. Each release links to the source used to build its APK.
