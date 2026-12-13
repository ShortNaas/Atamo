<div align="center">

<br/>

<img src="Logo.png" alt="Atamo app icon" width="180" />

# Atamo

### Your music. Your device. Nothing in between.

A local-first music player for Android and the desktop, built on the music files
you already own.

<br/>

[![Latest release](https://img.shields.io/github/v/release/ShortNaas/Atamo?style=for-the-badge&labelColor=0d1117)](https://github.com/ShortNaas/Atamo/releases)
[![License](https://img.shields.io/github/license/ShortNaas/Atamo?style=for-the-badge&labelColor=0d1117)](https://github.com/ShortNaas/Atamo/blob/main/LICENSE)

<br/>

[**About**](#about) · [**Features**](#features) · [**Download**](#download) · [**Build**](#build) · [**Contributing**](#contributing) · [**Privacy**](#privacy) · [**Contact**](#contact)

<br/>

<img src="Banner.png" alt="Atamo" width="100%" />

</div>

> [!IMPORTANT]
> Atamo plays files that are already on your device. It does not download,
> stream, host or recommend music, and it is not affiliated with, endorsed by or
> connected to YouTube, Google or any streaming service.

---

<h2><a id="about"></a>Why Atamo exists</h2>

YouTube Music doesn't work in my country, and I wanted a player that is offline
and nothing else: my own files, no account, no streaming, no one watching what I
listen to. So I forked [BitChord](https://github.com/kushagrasinghx/BitChord), a
YouTube Music client by [Kushagra Singh](https://github.com/kushagrasinghx) and
its contributors, kept the parts I loved and took the network out.

A lot of the credit belongs to other people:

- **BitChord** is the foundation, and most of Atamo's look and feel comes from
  it. Thank you to Kushagra and everyone who contributed there.
- **[Musicolet](https://krosbits.in/musicolet/)** inspired much of the
  local-library side: play counts, Most Played, folders and playlist handling.
- **Spotify Wrapped** inspired Replay, the listening recap.

**A note on how this is built:** I'm not a mobile developer. Atamo is built with
a lot of help from AI coding tools (Claude). I decide what the app should do,
test it on my own devices and review what goes in, and the AI writes much of the
code. I think it's fair that you know that. If something is broken or doesn't
make sense, please tell me. Reports and fixes are very welcome.

---

<h2><a id="features"></a>Features</h2>

**Playback**

- Local library scanned from the device (MediaStore) or a folder you pick — albums,
  artists and folders are derived from the files' own tags.
- Background playback through a proper media session, with the queue, shuffle,
  repeat, sleep timer and playback-speed controls you expect.
- Gapless playback with a true crossfade (0–12 s).
- Output control: equalizer, hi-res output,
  DSD (DSF/DFF) decoding, and loudness normalization.
- Android Auto, a home-screen widget, and the system media notification.

**Library & discovery**

- Home shelves dealt from your own music and reshuffled each launch: recently
  added, artists, albums and genres.
- Library shelves for All Songs, Favorites, Recently Added, Recently Played, Most
  Played and Never Played, with their own full-screen views and time-window filters.
- Local playlists and a persistent **Favorites** list. Import from M3U/M3U8, PLS,
  XSPF, CSV (Exportify, TuneMyMusic, Soundiiz), plain text and Musicolet; export
  to the same formats.
- Search filters the local library as you type; recent searches are kept on device.

**Listening stats & Replay**

- Play counts, listening time and a wrapped-style **Replay** whose posters can be
  shared as images — computed entirely from local history.

**Files**

- Delete, move between folders, and edit tags *in the file itself* (title,
  artist, album, genre, year, lyrics, artwork and more) for MP3, FLAC, M4A,
  OGG/Opus, WAV and AIFF.
- Offline lyrics: embedded lyrics first, then the local cache/`.lrc` sidecar,
  and only then a provider fetch — which is cached to both for next time.

**Looks**

- Material 3 UI with artwork-driven colour, frosted glass bars, a full-screen
  player with word-synced lyrics, and a landscape/tablet layout.

---

<h2><a id="download"></a>Download</h2>

Grab the latest APK or desktop package from the
[Releases](https://github.com/ShortNaas/Atamo/releases) page. Sideloading the
APK requires enabling "Install unknown apps" for whichever app you download it
with.

For the desktop build, see [DESKTOP.md](DESKTOP.md).

---

<h2><a id="build"></a>Build</h2>

Requirements: JDK 21, the Android SDK for the phone app (with `sdk.dir` in
`local.properties`), and a JDK for the desktop app.

```bash
./gradlew :app:assembleDevDebug   # Android APK
./gradlew :desktopApp:run         # Desktop app
./gradlew test                    # Tests
```

The DSD decoders are built by CMake as part of the Android build; the FFmpeg
build script is in `native/ffmpeg`.

---

<h2><a id="contributing"></a>Contributing</h2>

Contributions are welcome. Please read the [Contributing Guide](CONTRIBUTING.md)
and [Code of Conduct](CODE_OF_CONDUCT.md) first.

[**Contributing Guide**](CONTRIBUTING.md) · [**Code of Conduct**](CODE_OF_CONDUCT.md) · [**Maintainers**](MAINTAINERS.md)

### Credits

- Atamo is a fork of [BitChord](https://github.com/kushagrasinghx/BitChord) by
  [Kushagra Singh](https://github.com/kushagrasinghx) and its contributors,
  turned into a local-first player. Licensed under the GPL-3.0, like the original.
- Inspired by [Musicolet](https://krosbits.in/musicolet/) and Spotify Wrapped.
- Lyrics providers: [LRCLIB](https://lrclib.net), [lrc.red](https://lrc.red),
  [BetterLyrics](https://github.com/better-lyrics/better-lyrics),
  [BiniLyrics](https://github.com/binimum),
  [PaxSenix](https://lyrics.paxsenix.org), [SimpMusic](https://github.com/maxrave-dev/SimpMusic),
  [Unison](https://unison.boidu.dev), [Megalobiz](https://www.megalobiz.com),
  [KuGou](https://www.kugou.com) and [Genius](https://genius.com).
- Lyrics animation inspired by [binimum/am-lyrics](https://github.com/binimum/am-lyrics).

---

<h2><a id="privacy"></a>Privacy</h2>

Atamo is local-first by design:

- **No account, no telemetry, no analytics, no crash reporting, no scrobbling.**
- **No remote library.** Nothing is uploaded or synced anywhere.
- **The only network traffic is lyrics**, fetched only while the lyrics view is
  open (LRCLIB first) and cached locally (JSON + `.lrc` sidecar). Settings →
  Offline mode turns even that off.

The app asks for `INTERNET` for lyrics and nothing else.

---

<h2><a id="contact"></a>Contact</h2>

Found a bug, have an idea, or something just feels off? Everyone is welcome,
whether you're a developer or not.

- **Bugs and feature requests:** [open an issue](https://github.com/ShortNaas/Atamo/issues)
- **Email:** [yo@naas.work](mailto:yo@naas.work)
- **Contact form:** [naas.work/contact](https://naas.work/contact)
- **X:** [@shortnaas](https://x.com/shortnaas)

Please be kind to each other in issues and discussions (see the
[Code of Conduct](CODE_OF_CONDUCT.md)).

---

<h2><a id="disclaimer"></a>Disclaimer</h2>

- **Local files only.** Atamo does not host, upload, store or distribute music.
  It indexes and plays the audio files on the device it is installed on.
- **Copyleft.** Atamo is free software under the GPLv3. The license does not
  let anyone forbid others from selling or redistributing copies, but any
  distribution must come with the Corresponding Source under the same license.
- Atamo is not associated with Google LLC, YouTube, or any streaming service.

<div align="center">

<br/>

Made with care by [Naas](https://naas.work) · [@shortnaas](https://x.com/shortnaas)

</div>
