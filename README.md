# OTT Player: HLS, DASH, live DVR and Widevine on phone and TV

![CI](https://github.com/namdevlondhe/ott-player-sample/actions/workflows/ci.yml/badge.svg)
![Media3](https://img.shields.io/badge/Media3-1.5-4285F4)
![Android TV](https://img.shields.io/badge/Android%20TV-Leanback-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![License](https://img.shields.io/badge/license-MIT-blue)

A streaming player built the way an OTT app needs one: **one APK for phones and Android TV**, Media3 ExoPlayer
underneath, and the parts that decide how playback *feels* (retries, live DVR, track menus, quality of experience,
remote-control rules) written as plain Kotlin and tested without a device.

![Demo on a TV: home rows, quality ladder, audio and subtitles, stats, live DVR, reconnecting, a DRM error](docs/demo.gif)

*Rendered by the tests on the JVM at TV size. The poster stands in for the video picture, which needs a real decoder.*

- **HLS, DASH and progressive** from one catalog. The format comes from the catalog, not from guessing the URL.
- **Widevine** with license headers, through the same HTTP stack as the segments. The home screen shows the device's
  Widevine level (L1/L3) and HDCP version.
- **Live with DVR.** The player stays a target offset behind the edge, adjusting speed slightly to hold it. A badge
  counts back (`-1:30`), the seek bar spans the DVR window, and *Go live* returns. Falling out of the window jumps
  back to the edge instead of failing.
- **Retries that behave.** Network errors and 5xx back off exponentially with jitter (1, 2, 4, 8, 16 s); a license
  failure is retried once; device limits (no decoder, DRM level too low) fail at once with a reason and no
  pointless *Try again* button.
- **Track menus a viewer understands.** *Auto · 720p* while adapting, highest quality first, wide films labelled
  by resolution class (1920×800 is *1080p*), languages written out with channel layout (*German · 5.1*), forced
  subtitles hidden.
- **Quality cap by context.** Phones on mobile data stop at 720p; TVs on any network do not; data saver caps at
  480p. Adaptive bitrate still works below the cap.
- **QoE, the numbers an OTT backend collects.** Start-up time, rebuffers and rebuffer ratio (a seek is not a stall),
  quality switches, bandwidth estimate, dropped frames, shown in a *Stats* panel.
- **TV remote rules.** With the controls hidden, left/right seek at once and holding seeks further (10 s → 30 s →
  60 s). Center only reveals the controls and never presses an invisible button. Back closes a menu, then the
  controls, then the player. Media keys always work.
- **Phone extras.** Picture in picture, a draggable seek bar, *Continue from 12:34*, and a MediaSession for the
  notification, headsets and Bluetooth.

## Architecture

```mermaid
flowchart LR
    subgraph App["app (Android)"]
        UI["Compose UI<br/>CatalogScreen · PlayerScreen<br/>PlayerOverlay (keys, back)"]
        Ctl["PlayerController<br/>state · actions · QoE hooks"]
        Fac["PlayerFactory<br/>HTTP · DRM · LoadControl · cap"]
        Map["MediaItems · PlaybackErrors<br/>TrackSelection"]
        Exo["ExoPlayer + MediaSession<br/>PlayerView (picture, subtitles)"]
    end
    subgraph Core["player-core (pure Kotlin)"]
        Cat["Catalog<br/>validated JSON"]
        Retry["RetryPolicy"]
        Live["LiveWindow"]
        Menu["TrackMenu"]
        Qoe["QoeTracker"]
        Keys["ControlsState<br/>remote rules"]
        Pol["StreamingPolicy · ResumePolicy"]
    end
    UI -- PlayerAction --> Ctl
    Ctl -- PlayerUiState --> UI
    Ctl --> Exo
    Fac --> Exo
    Ctl --> Map
    Map --> Menu
    Ctl --> Retry & Live & Qoe & Pol
    UI --> Keys
    UI --> Cat
```

The UI never touches the player; it sends `PlayerAction`s and draws `PlayerUiState`. Media3 types stop at the
`playback` package, which maps them to the core: error codes to `ErrorKind`, `Tracks` to menus, the timeline to a
`LiveWindow`.

### What happens on an error

| Media3 error | Kind | What the viewer sees |
|---|---|---|
| connection failed / timeout, HTTP 5xx | Network | *Connection lost · retrying in 4 s (attempt 3)*, then a message with *Try again* |
| HTTP 4xx, file not found | HttpClient | *The stream is not available.* + *Try again* |
| behind live window | BehindLiveWindow | nothing: playback jumps to the live edge |
| license acquisition failed | DrmLicense | one silent retry, then a message |
| provisioning failed, scheme unsupported, … | DrmUnsupported | a reason, no retry button |
| decoder init failed, format exceeds capabilities | Decoder | a reason, no retry button |

## Streams

The catalog ([`catalog.json`](app/src/main/assets/catalog.json)) uses public test streams only:

| Row | Streams |
|---|---|
| Video on demand | *Tears of Steel* in DASH (Google's Widevine test bucket) and HLS (Unified Streaming demo, with audio and subtitle tracks), Apple's *Bip-Bop* fMP4 HLS, *Big Buck Bunny* HLS over MPEG-TS (Mux) |
| Live with DVR | DASH-IF live simulator with a 5-minute window, a 24/7 live HLS test channel |
| Protected | *Tears of Steel*, Widevine cenc, H.264 and HEVC, keys from the Widevine UAT license server |
| Formats | a 10-second progressive MP4 |

*Tears of Steel* and *Big Buck Bunny* are Blender Foundation open movies (CC BY). The posters are abstract art drawn
by [`scripts/make_posters.py`](scripts/make_posters.py); no frames, logos or artwork from the streams are used.

## Run it

Requires JDK 17 and the Android SDK (platform 35).

```bash
./gradlew :app:installDebug
```

- **Phone:** open *OTT Player*. Tap a card; tap the picture for controls; leave the app while playing for picture in
  picture.
- **Android TV (or the TV emulator):** the app appears in the TV launcher with its banner. Use the D-pad; with the
  controls hidden, left/right seek and center brings the controls up.
- **Widevine:** emulators and most phones are L3, which these test streams accept. The home screen shows the level.

Checked on an API 37 phone emulator (Widevine L3): DASH and HLS adapt up the ladder, rotation keeps playing, live
DVR seeks back and returns to the edge, the Widevine H.264 stream plays, *Continue from* resumes, and turning the
network off shows the reconnect banner and recovers once it is back. Not yet checked on a TV device or emulator,
or with the HEVC stream.

## Tests

```bash
./gradlew detekt :player-core:test testDebugUnitTest
./gradlew :app:recordRoborazziDebug && python3 scripts/make_demo_gif.py   # re-render docs/demo.gif and screenshots
```

69 tests, all on the JVM:

- **player-core (35):** catalog validation (including the app's real catalog), back-off with jitter and its reset,
  live window labels and clamping, track menus (ladder order, resolution classes, languages, forced subtitles),
  quality caps, QoE rules (start-up is not a rebuffer, a seek is not a stall, pauses are not watch time), remote
  rules, resume rules
- **Playback (16, Robolectric):** a real ExoPlayer driving the controller (state, seek clamping, resume across
  players, a live DVR window, and a **refused connection retried with back-off until it fails with a message**);
  real HLS and DASH manifests through Media3's parsers into the menus; `Tracks` → menus → `TrackSelectionParameters`;
  error code mapping (5xx vs 4xx); `MediaItem`s with DRM and live configuration
- **UI (14, Compose):** D-pad focus and the hero on TV, taps on phone, controls hiding while playing, hidden-control
  seeking, center not pressing play, media keys, quality and track panels, live badge and *Go live*, stats, error
  panels with and without retry, the back sequence, picture in picture
- **Demo (4):** the scripted tour and the screenshots

| Phone home | Phone, live |
|---|---|
| ![Phone home screen](docs/screenshot-phone-home.png) | ![Phone player on a live stream](docs/screenshot-phone-live.png) |

## Project layout

```text
player-core/  Catalog, RetryPolicy, LiveWindow, TrackMenu, StreamingPolicy, QoeTracker, RemoteControls, Resume
app/          playback/  PlayerController, PlayerFactory, MediaItems, PlaybackErrors, TrackSelection
              device/    DeviceInfo (form factor, metered network, Widevine level)
              catalog/   CatalogRepository, PosterLoader
              ui/        CatalogScreen, PlayerScreen, PlayerOverlay, PlayerControls, PlayerPanels, VideoSurface
              assets/    catalog.json, posters
scripts/      make_posters.py, make_demo_gif.py
```

## License

[MIT](LICENSE) © Namdev Londhe
