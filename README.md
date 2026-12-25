<p align="center">
  <img src="docs/readme/banner.webp" width="100%" alt="w0y, YouTube Music without ads, on your phone">
</p>

<p align="center">
  <a href="../../releases/latest"><img src="https://img.shields.io/github/v/release/texfi-w0y/texfi-w0y?include_prereleases&style=flat-square&label=release&labelColor=141413&color=4a7dfb" alt="Latest release"></a>
  <a href="../../releases"><img src="https://img.shields.io/github/downloads/texfi-w0y/texfi-w0y/total?style=flat-square&label=downloads&labelColor=141413&color=3fb98b" alt="Downloads"></a>
  <a href="../../stargazers"><img src="https://img.shields.io/github/stars/texfi-w0y/texfi-w0y?style=flat-square&label=stars&labelColor=141413&color=e0a33a" alt="Stars"></a>
  <img src="https://img.shields.io/badge/Android-8%2B-F0EEE6?style=flat-square&labelColor=141413" alt="Android 8+">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0-F0EEE6?style=flat-square&labelColor=141413" alt="AGPL-3.0 license"></a>
</p>

<p align="center">
  <a href="../../releases/latest"><b>Download</b></a>
  &nbsp;&nbsp;&nbsp;
  <a href="https://almost-apps.vercel.app/en/download/w0y"><b>Website</b></a>
  &nbsp;&nbsp;&nbsp;
  <a href="https://almost-apps.vercel.app/en"><b>almost</b></a>
  &nbsp;&nbsp;&nbsp;
  <a href="../../issues/new/choose"><b>Report a bug</b></a>
</p>

w0y is an open YouTube Music client for Android, Android TV, Windows, macOS and
Linux. Tracks start fast, there are no
ads of its own and no telemetry, and almost everything can be set the way you
like. You can listen without an account, or sign in to bring your library,
playlists and likes along.

<p align="center">
  <img src="docs/readme/home.webp" width="24%" alt="Home with speed dial and quick picks">
  <img src="docs/readme/player.webp" width="24%" alt="The player with the cover">
  <img src="docs/readme/pulse.webp" width="24%" alt="The Pulse visualizer">
  <img src="docs/readme/capsule.webp" width="24%" alt="The mini player tucked into a capsule">
</p>
<p align="center">
  <img src="docs/readme/search.webp" width="24%" alt="Search">
  <img src="docs/readme/settings.webp" width="24%" alt="Settings">
  <img src="docs/readme/welcome.webp" width="24%" alt="First launch">
</p>

## Download

The project's site: [almost-apps.vercel.app/en/download/w0y](https://almost-apps.vercel.app/en/download/w0y).
w0y is made by [almost](https://almost-apps.vercel.app/en), a small family of apps.

| Where | File |
|---|---|
| Android 8.0 or newer | `TexFi-w0y-android.apk` |
| Windows | `w0y-windows-x64-setup.exe` or the portable zip |
| macOS | `w0y-macos-arm64.dmg` (Apple silicon), `w0y-macos-x64.dmg` (Intel) |
| Linux | `w0y-linux-x86_64.AppImage` or the tar.gz |
| Android TV and Google TV | `w0y-android-tv.apk`, in the releases whose tag starts with `tv-` |
| Checksums | `SHA256SUMS.txt`, `SHA256SUMS-desktop.txt` |

On the phone:

1. Download the APK from [Releases](../../releases/latest) and install it. Android asks to allow installs from this source.
2. Or add `https://github.com/texfi-w0y/texfi-w0y` to [Obtainium](https://github.com/ImranR98/Obtainium).
3. Later updates arrive inside the app: it checks this page on start and offers the update. The check can be turned off in Settings → App.

Updates install over the top as long as they are signed with the project key.

<p align="center">
  <img src="docs/readme/desktop.webp" width="100%" alt="w0y on the computer: likes as a table, the player and the queue on the right">
</p>

## What it can do

**A calm look.** Paper-coloured screens in light and dark, big covers and thin
lines. As you scroll, the mini player tucks into a capsule between two round
buttons: one switches between Home and Your music, the other opens Search.

**Covers that fly.** Tap a track anywhere and its cover flies into the mini
player, and on into the player when you open it.

**Visualizers.** Pulse sends a wave out from the centre on every beat; Pillars,
Bounce and String move on real physics. Sound is taken from playback itself, with
no microphone and no delay.

**Lyrics.** A full page, line by line in time with the voice, with translation
and an adjustable delay. Searched in [LRCLIB](https://lrclib.net) first, then
NetEase, lyrics.ovh and Genius (can be turned off). Lyrics embedded in your own
files show up at once.

**Quick start.** The next track is prefetched and stream links are cached; the
time from tap to first sound is measured, so "fast" is a number you can check.

**Your account.** Pick a Google account on the phone, or paste a cookie by hand.
Playlists, likes and subscriptions sync both ways. Without signing in,
everything stays on the phone.

**Your own files.** Add mp3, wav and other audio from the phone and edit the
title, artist, album and cover. They go into playlists and speed dial like any
track.

**Your own sound per track.** Speed, pitch and reverb (slowed, sped up),
remembered for that track only.

**Downloads.** Tracks, albums and playlists, a Wi-Fi only limit, and covers kept
on the phone so downloaded music looks right without internet.

**Speed dial, stats and a widget.** What you play most on the home screen,
listening stats counted on the device, and a widget in three sizes.

**Light mode for weak phones.** Keeps the screen at 60 Hz and the small looping
animations lighter. In Auto it turns itself on when a phone can't keep up.

**Settings.** Sections under a mountain photo, with a search across all of them:
quality, normalisation, queue, looks and colours, your own accent colour, export
and import.

**Languages.** English, Russian, Ukrainian and Polish.

## Privacy

**What leaves the app:** YouTube (search, music, sign-in) and GitHub (the update
check, which you can turn off). Everything else stays on your device. The full
list is in [docs/PRIVACY.md](docs/PRIVACY.md).

- Library, history, settings, downloads and stats are stored on the device.
  Nothing is uploaded to a server of this project; there is none, and there is no
  analytics or crash reporting.
- Requests the app makes, and why:
  - `music.youtube.com`: search, your library, stream links. If you sign in, the
    session cookie is sent there like a web browser would.
  - `accounts.google.com`: only the sign-in page.
  - `lrclib.net`: lyrics (artist, title and duration). If it has none and
    "Search lyrics everywhere" is on: `music.163.com`, `api.lyrics.ovh` and
    `genius.com` get the artist and title.
  - `translate.googleapis.com`: only if you turn lyrics translation on.
  - Public Piped servers: a fallback source of audio when YouTube gives no stream
    link; the video id is sent.
- The sign-in cookie stays on the device. Treat it like a password.

## How it works

- `data/` talks to YouTube Music through InnerTubeX, keeps the library in Room
  and settings in DataStore, and syncs with your account (`AccountSync`).
- `playback/` is a Media3 service with its own queue, prefetch, downloads and the
  per-track sound.
- `ui/` is the Compose app. The almost look lives in `ui/screens/Island*` and
  `ui/components/HairDock.kt`, the visualizers in `ui/components/AlmostVisualizers.kt`.
- `widget/` is the home screen widget (RemoteViews).
- `desktop/` is the Windows and Linux version on Compose Desktop with libmpv; its
  last build is in v0.0.4 beta-1, see [docs/DESKTOP_PARITY.md](docs/DESKTOP_PARITY.md).

## Build

```bash
./gradlew testMobileDebugUnitTest assembleMobileDebug
```

JDK 21 and the Android SDK (compileSdk 37) are required; put the SDK path into
`local.properties` (`sdk.dir=...`). The version lives in one place,
`version.properties`. Release builds are made by GitHub Actions
(`.github/workflows/build.yml`); the signing key is not in the repository, see
[docs/RELEASING.md](docs/RELEASING.md).

Some tests hit the real YouTube, because only a live request catches a change in
its responses. They are skipped in CI; set `W0Y_LIVE_TESTS=1` to run them.

## Report a problem

Open an [issue](../../issues/new/choose) and say what you did, what you expected
and what happened. Add the app version (Settings → About) and your Android
version. With the phone connected and w0y running, the system log shows crashes:

```bash
adb logcat -d --pid=$(adb shell pidof com.texfi.w0y) > w0y-log.txt
```

Remove anything personal from a log before posting it. This is a beta, mostly
tested on a Pixel; reports from other phones help a lot.

## License

w0y is licensed under [AGPL-3.0](LICENSE).

| Component | License |
| --- | --- |
| [InnerTubeX](https://github.com/MetrolistGroup/innertubex), access to YouTube Music | GPL-3.0 (copy in [licenses/](licenses/GPL-3.0-innertubex.txt)); GPLv3 §13 allows combining with AGPLv3 |
| Jetpack Compose, Material 3, AndroidX (Room, DataStore, Navigation, Media3, Core) | Apache-2.0 |
| Hilt / Dagger, Ktor, kotlinx.serialization, Kotlin, OkHttp, Coil, Timber | Apache-2.0 |
| [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass), liquid glass of the bottom bars | Apache-2.0 |
| [jump3r](https://github.com/Sciss/jump3r) (LAME in Java), MP3 export | LGPL-2.1 |
| Press Start 2P, Unbounded, JetBrains Mono fonts | OFL ([licenses/](licenses/)) |
| Desktop: Compose Multiplatform, dbus-java (LGPL/MIT), mpv (GPL/LGPL, run as a separate program) | see each project |

[Metrolist](https://github.com/MetrolistGroup/Metrolist) (GPL-3.0) was a
reference for the feature set; its code was not copied.

w0y is an independent project. It is not affiliated with, endorsed by or
connected to YouTube or Google. "YouTube Music" is used only to say what the app
works with. You are responsible for following the terms of the services you use
it with.

<p align="center"><sub>made by <a href="https://almost-apps.vercel.app/en">almost</a></sub></p>
