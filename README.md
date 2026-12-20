# Offline

Offline is an Android music app being developed to bring YouTube Music, Spotify, and eventually SoundCloud into one place. The goal is a music library with background audio playback, a local collection for offline listening, and playlists that stay up to date automatically.

The intended use is everyday music listening on a phone, including listening without a connection after permitted audio has been saved. The interface uses dark glass surfaces, soft violet and blue lighting, a floating navigation dock, and a full-screen player with circular artwork and playback motion.

## Project direction

- A unified library for tracks and playlists from supported sources.
- Music-focused browsing and search, with song lists and playback queues.
- Audio-only playback in the background to reduce data use.
- Offline listening with download progress, retries, and storage controls.
- Automatic playlist checks and downloads of new tracks on unmetered Wi-Fi, with a manual sync option.
- Spotify playlist integration, with SoundCloud support as a later goal.

These are the product goals. Provider support and playback reliability are still being developed.

## Current prototype and planned integrations

| Source or feature | Current status | Planned work |
| --- | --- | --- |
| YouTube and YouTube Music | Public playlist links, audio extraction through NewPipe Extractor, and a local download pipeline are implemented. Stream availability and real-device reliability need ongoing testing. | Improve reliability, music browsing, search, and playlist synchronization. |
| Spotify | Public playlists owned by or shared with the signed-in user can supply track metadata through configured Spotify OAuth. This metadata is used to look for matching audio on YouTube. | Improve account setup and playlist matching. Evaluate additional library support, including Liked Songs. |
| SoundCloud | Planned. | Evaluate a source integration for browsing, playlists, and supported playback. |
| Player interface | Discover, searchable offline Library, Activity, and Settings are implemented alongside a glass mini-player and full-screen Now Playing with an Up next queue. | Refine the listening experience. |
| Offline library | Local audio indexing, playback, download progress, and retry handling are implemented. | Continue testing interrupted transfers, automatic refresh, and background behavior. |

Spotify metadata integration and playback of Spotify audio involve different capabilities. The current prototype does not provide native Spotify audio downloads.

## Reusing existing projects

Offline aims to build on suitable existing code instead of recreating mature media components. It currently uses NewPipe Extractor. Grayjay, its source plugins, and other relevant projects are being evaluated for integration or reuse. A Grayjay-based implementation remains an architectural option.

Any adopted components must fit the app's requirements and their respective licenses. Upstream attribution and notices must be preserved. Source integrations should be replaceable so that a platform change can be addressed within the affected provider.

## Interface and motion

Rendered Android previews use a small test collection:

| Discover | Library | Now Playing |
| --- | --- | --- |
| ![Discover](docs/ui/discover.png) | ![Library](docs/ui/library.png) | ![Now Playing](docs/ui/now-playing.png) |

Version 0.2.1

- **Discover:** connected playlists, recently saved songs, and Wi-Fi sync status.
- **Library:** saved songs, title/artist search, Play all, and Import audio. Choose one or more files in the system picker. Offline stores a private copy of each unique track (512 MiB maximum per file).
- **Now Playing:** circular generative artwork, a progress ring, scrubbing, shuffle, repeat queue, previous/play/next controls, horizontal artwork swipes, and up to three upcoming songs from the actual playback queue.
- **Activity and Settings:** download diagnostics, Spotify connection, and retry controls.

Artwork is a local generative placeholder, not the recording's original album cover. Motion honors Android's animator setting. Continuous record motion runs only while playback is active and the view is visible; leaving the player or the application stops its animation. The transparent surfaces have a static gradient fallback and do not require GPU blur support.

## Use the app

1. Install the APK on Android 8.0 or newer.
2. Open **Discover → Add playlist** and paste a public YouTube or YouTube Music playlist link. The playlist can belong to anyone. Use a regular playlist link with a `list=` parameter.
3. Leave the phone on unmetered Wi-Fi or tap **sync now**. The first sync queues existing tracks. Later checks queue additions and keep previously saved audio. Android may delay jobs for battery or storage. Large queues continue in batches while constraints are met.
4. Play saved tracks from **Library** or a tracked playlist. Untracking a playlist leaves its downloads in the library.

## Connect Spotify

1. Create a Web API app in the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard). Spotify requires the Development Mode app owner to have Premium and limits new apps to five authorized users.
2. Register this exact redirect URI in the dashboard:

   ```text
   com.ayaanshaikh.offline://spotify/callback
   ```

3. In Offline, open **Settings → Connect Spotify**, paste the **Client ID**, then sign in in your browser. The app uses PKCE and keeps the session tokens encrypted with Android Keystore.
4. Paste the link for a public playlist you own or collaborate on. Spotify Development Mode restricts track access to those playlists, even when a followed playlist is public. A Spotify link supplies track metadata. Offline looks for the same recording on YouTube and lets you choose a YouTube URL when the match is uncertain.

YouTube extraction uses [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) and depends on the stream formats YouTube currently makes available. Save audio you have permission to download. Playlist information and audio are stored on the device. The app has no backend or analytics. Disconnecting Spotify clears the Spotify session and tracked Spotify playlists while keeping already saved audio.

## Build from source

Use JDK 17 and Android SDK Platform 35.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The debug APK is under `app/build/outputs/apk/debug/`. On Windows, use `gradlew.bat`. Use the same signing key when building an update for an already installed APK.

The unit test task includes Robolectric tests for Android 8 and Android 15 lifecycle and scheduling behavior, plus SQLite storage, input validation, matching, and HTTP response handling. These tests do not require an emulator or Spotify credentials. See [TESTING.md](TESTING.md) for the test report and remaining device checks.

### Automatic pull request checks

The [Android checks workflow](.github/workflows/android.yml) runs the same build, test, and lint tasks for pull requests and pushes to `main`, using JDK 17 and Android SDK Platform 35. It can also be started from GitHub's **Actions** tab once the workflow is on the default branch.

Open a workflow run to download the `android-check-reports` artifact, including test results and lint diagnostics when available. Successful runs also provide `offline-debug-apk`. Artifacts are kept for seven days. The APK uses the runner's debug signing key; use a test device or emulator rather than attempting to update an installed signed release with it. These checks do not exercise live Spotify/YouTube services or replace device playback tests.

## Test locally on Windows

### Test the signed APK on a phone

1. Install [Android SDK Platform Tools](https://developer.android.com/tools/releases/platform-tools) or use the copy installed by Android Studio.
2. Enable **USB debugging** under **Developer options**, connect the unlocked phone with a USB data cable, and approve the computer on the phone.
3. Download the signed APK to **Downloads**. Run these commands in PowerShell, adjusting the paths if needed. If you downloaded Platform Tools separately, point `$adb` to the extracted `adb.exe`.

   ```powershell
   $adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
   & $adb devices
   & $adb -d install -r "$env:USERPROFILE\Downloads\Offline-0.2.1-debug.apk"
   ```

   The phone should appear as `device`. The signed APK can update an earlier release signed with the same key and keep its data. Leave Play Protect enabled and stop if it blocks the install.

### Build and test changes from source

Open the repository in Android Studio and install **Android SDK Platform 35** in **SDK Manager**. Create and start an Android 15 or newer virtual device in **Device Manager**, then select it and press **Run**. Use an emulator for the debug build if your phone already has the signed release, since Android checks that an in-place update uses the same signing key.

For a command-line build, set `JAVA_HOME` to JDK 17 and `ANDROID_HOME` to your Android SDK directory. From the repository root in PowerShell, run:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

### Verify a download

1. Open Offline and check the version below the app name. Start on unmetered Wi-Fi.
2. Add a small public YouTube or YouTube Music playlist containing audio you have permission to save, or open one you already track. Tap **Sync now**.
3. Watch the sync card on **Discover** or on the playlist page. While a track is transferring, the ring shows a percentage if the server provides a size. It spins if the size is unknown. The playlist's **available offline** count increases when a track finishes.
4. Open **Library** and confirm the track appears. Enable airplane mode, then play that track from Library to verify playback without a connection.
5. If a track fails, open **Activity** and note the latest retry or error. If the app crashes, collect the Android crash log with `& $adb logcat -b crash -d` in PowerShell.

Source is available under GPL-3.0-or-later. See [LICENSE](LICENSE).

## Ongoing maintenance

See [MAINTENANCE.md](MAINTENANCE.md) for the daily improvement backlog, working process, completed work, and checks that need external setup. Report bugs through GitHub Issues so scheduled maintenance can find them reliably.
