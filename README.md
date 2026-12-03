# Kerala TV

A simple, elderly-first live TV app for **Google TV / Android TV**, with Android phone and tablet
support from the same codebase. Built with Kotlin + Jetpack Compose.

## What it does

- Shows only the channels listed in `data/channel_list.json` (15 channels today).
- Channels are grouped **by Genre** — News, Entertainment, Movies, etc. (order from `channel_list.json`).
- IPTV/HLS streams play **inside the app** with automatic fallback to the next available source.
- If a channel has a YouTube link, a simple chooser offers **Live TV** or **YouTube**. Selecting
  **YouTube** extracts the stream with NewPipeExtractor and plays it in the same ExoPlayer used for
  IPTV (HLS, progressive or generated DASH video+audio merged). **Holding OK** on the YouTube card
  opens the video in the preferred external app instead.
- Sharing a YouTube link to Kerala TV opens the app and plays it directly.
- If extraction fails, **Open in video app** falls back to the best installed player:
  **SmartTube** → other installed alternatives → YouTube → browser. You can pick a specific app in Settings.
- Large text, high contrast, thick focus ring, subtle card slide-in, no sign-in, no recommendations.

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

This writes `app/src/main/assets/catalog.json` and the local channel logo PNGs. Keeping logos
inside the APK means the channel grid does not depend on third-party image CDNs.

### Automatic catalog refresh

`.github/workflows/refresh-catalog.yml` runs every 6 hours (and can be started manually). It
downloads the current `streams.json`, `logos.json` and `channels.json` from the
[iptv-org API](https://github.com/iptv-org/api), rebuilds the catalog with
`python3 tools/build_catalog.py --no-image-refresh`, and commits the result when anything changed.
The `--no-image-refresh` mode reuses the logos already bundled in the APK, so CI only refreshes
stream data and does not depend on third-party logo CDNs.

At startup the app loads the last valid catalog from its local cache (or the APK copy on first
run), then fetches the GitHub-hosted `catalog.json` in the background. The remote catalog supplies
the channel list, genres, names, YouTube links and streams. Logo drawables cannot be added at
runtime, so they are matched from the APK by channel id; a newly added channel shows its name until
the next APK build bundles its logo. If the network or remote file is unavailable, the app keeps
using the cached/bundled catalog.

## Branding

`app/src/main/assets/logo.png` is the single source for every branded image: the launcher icon
(legacy mipmaps + adaptive icon), the Android 12+ system splash, the in-app splash and the TV
launcher banner. Regenerate them any time the logo changes:

```bash
python3 tools/generate_icons.py
```

(`build_catalog.py` runs this automatically at the end.)

## Build and install

Debug build (for development):

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release build for a real Google TV / Android TV device:

```bash
./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

Release APKs are signed. The signing keystore and passwords are local-only and gitignored
(`keystore/` and `keystore.properties`). `keystore.properties.example` shows the expected format.
Keep a safe backup of the keystore and `keystore.properties` and reuse the **same** key for every
release, otherwise Android will refuse to upgrade the app on a device that already has it installed.

Requires Android SDK 35 and JDK 17. `minSdk` is 24. JitPack is used for NewPipeExtractor, and
JDK 8+ APIs are desugared for older Android versions.

## Native YouTube playback

`util/YouTubeExtractor.kt` resolves a watch/channel-live URL to a list of playable sources via
[NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (currently v0.27.1). The player
then treats them exactly like the bundled IPTV streams:

1. Live videos → HLS URL first, then progressive fallbacks
2. Other videos → adaptive HD video paired with the best audio track, using generated in-memory
   DASH manifests muxed via `MergingMediaSource`
3. Progressive video streams → direct URL
4. HLS URL → existing HLS playback

DASH manifest generation needs a known duration, so live streams stay on HLS.

Signed Google Video URLs expire, so **Try again** re-extracts the original YouTube link instead of
reusing a stale URL. Age-restricted, members-only, region-blocked or bot-challenged videos may still
fail; the external-app fallback covers those cases.

**Licence:** NewPipeExtractor is GPLv3-or-later, so this app is distributed under GPLv3 as well.
See `LICENSE`. YouTube extraction may also conflict with YouTube's Terms of Service and with app
store policies — this feature is intended for personal/sideloaded use.

## Remote controls

- **D-pad**: move between channels and buttons
- **OK**: open the selected channel
- **Volume up / down**: changes the in-app player volume (the level is remembered across channel switches). On TVs where the remote's volume buttons are handled by the TV itself, use the TV's own volume control.
- **CH+ / CH-**: changes to the next/previous channel **in the same genre**, wrapping around at the end. While watching a YouTube-extracted channel, it stays in YouTube mode and moves through the YouTube-enabled channels of that genre, so you don't have to choose again for every channel. Page Up/Down and Media Next/Previous work as substitutes on remotes without dedicated channel keys.
- While watching IPTV, large on-screen buttons are available: **Previous**, **Play/Pause**, **Next**, **Fit/Zoom/Fill**, **Back to channels**. The same channel buttons are shown for extracted YouTube playback. Focus starts on *Back* so exiting is always one press away.
- **Back**: also returns to the channel list

## Design notes

- Menus use a subtle deep-red → deep-blue gradient; cards and text stay dark/high-contrast so the yellow focus ring remains obvious.
- 14–32sp text, 180dp channel cards, 64dp buttons, 8dp focus borders.
- Focus is a **white pill with a thick yellow ring** (yellow pill with a white ring when the item is also the selected mode). No ripples or scaling on buttons; channel cards slide in briefly when they enter a row.
- Player controls sit in a small floating dock at the bottom: Previous, Play/Pause, Next, Fit/Zoom/Fill, Channels.
- Any channel with a YouTube link in `channel_list.json` first opens a plain chooser: **Live TV** or **YouTube**. Tap **YouTube** to play the extracted stream in-app; hold OK to open it in the external video app.
- Three text sizes scale the whole UI, including the top bar: **Smaller** (80%), **Normal** (100%), and **Bigger** (115%).
- Playback errors silently try the next stream; only after all sources fail is a large,
  plain-language error shown with *Try again* and *Open in video app* buttons.
- Sun Surya lists a 1080p SDR feed before its HDR10 feed. Some Android TV decoders render
  HDR10/PQ video as a solid green frame, so the SDR feed is used first and HDR stays as a fallback.
