# Kerala TV

A simple, elderly-first live TV app for **Google TV / Android TV**, with Android phone and tablet
support from the same codebase. Built with Kotlin + Jetpack Compose.

## What it does

- Shows only the channels listed in `data/channel_list.json` (15 channels today).
- Two very simple ways to browse:
  - **By Genre** — News, Entertainment, Movies, etc. (order from `channel_list.json`)
  - **A–E** — alphabetical buckets A–E, F–J, K–O, P–T, U–Z, 0–9
- IPTV/HLS streams play **inside the app** with automatic fallback to the next available source.
- If a channel has a YouTube link, a simple chooser asks **Watch live TV** or **Watch on SmartTube/YouTube**
  before opening it. YouTube links use the best installed video app: **SmartTube** → YouTube TV →
  YouTube → browser. You can pick a specific app in Settings.
- Large text, high contrast, thick focus ring, no animations, no sign-in, no recommendations.

## Source data

The four files in `data/` are the source of truth and are never edited by the app:

| File | Used for |
| --- | --- |
| `channel_list.json` | Which channels appear, their genre, display name and YouTube link |
| `data.json` | Channel metadata (display names) |
| `logos.json` | Logo candidates — the best one is downloaded at build time into the APK |
| `streams.json` | IPTV stream candidates — the best few are bundled into the APK |

Regenerate the app catalog after editing any source file:

```bash
python3 tools/build_catalog.py
```

This writes `app/src/main/assets/catalog.json`, local logo PNGs and the TV launcher banner/icon.
Keeping logos inside the APK means the channel grid does not depend on third-party image CDNs.

## Build and install

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Requires Android SDK 35 and JDK 17. `minSdk` is 24.

## Remote controls

- **D-pad**: move between channels and buttons
- **OK**: open the selected channel
- While watching, four large on-screen buttons are always available: **Previous**, **Play/Pause**, **Next**, **Back to channels**. Focus starts on *Back to channels* so exiting is always one press away.
- **Back**: also returns to the channel list

## Design notes

- Menus use a subtle deep-red → deep-blue gradient; cards and text stay dark/high-contrast so the yellow focus ring remains obvious.
- 14–32sp text, 180dp channel cards, 64dp buttons, 8dp focus borders.
- Focus is a **white pill with a thick yellow ring** (yellow pill with a white ring when the item is also the selected mode). No ripples, scaling or fading.
- Player controls sit in a small floating dock at the bottom: Previous, Play/Pause, Next, Channels.
- Any channel with a YouTube link in `channel_list.json` first opens a plain chooser: **Watch live TV** or **Watch on SmartTube/YouTube**.
- A single "Bigger" text setting scales the whole UI by 15%.
- Playback errors silently try the next stream; only after all sources fail is a large,
  plain-language error shown with *Try again* and *Watch on YouTube* buttons.
