# Local DJ (Windows and Android)

The DJ card in Home and Library opens a live session. Recommendation candidates are private, based on favorites, confirmed listening tops and existing opt-in ReplayMix analytics. Only a block of five or seven songs and its announcement are initially given to playback. `DjBlockDeck` selects and reserves a fresh block at each boundary, rechecks current content restrictions, and never reintroduces an already selected song when recommendation results refresh. An incomplete candidate set is retained until a complete block can be made.

While the last three songs of a block play, the session prepares its next block and local narration. It adds that block to the player when the current block reaches its last song. Radio recommendations refresh in the background using the block's music as seeds. The normal radio handler's automatic bulk expansion is disabled for this session ID, so it cannot silently fill the player with a long playlist. A failed refill has an explicit retry action and keeps the current music. The screen lists only the current block using `SongFullWidthItems` and `NowPlayingBottomSheet`; tapping a row selects that existing song without replacing the DJ session. Later blocks remain private until they become current.

Listeners choose Dora, Alex, or no voice, and blocks of five or seven songs. Block construction places the announcement before its music; ordinary transport controls can pause, seek or skip it. Navigating away does not own or stop the app-scoped session.

Presentations use the actual radio seed, available track metadata and confirmed local top-listening rows. Missing years or unknown listening frequency are never invented. Kokoro generates speech locally with normalized loudness, a limiter and a subtle metallic timbre. “DJ” is written phonetically as “disyéi” only in the speech script. Upcoming narration is generated with the next block before it is appended.

Spoken announcements are local WAV media items: one before each block of five or seven songs. They use DJ artwork and the title “DJ · Dora” or “DJ · Alex”. The normal bottom player, timeline, volume, pause, seek, previous and next controls own playback; there is no popup or parallel audio player. Music follows the clip naturally, and Next skips the voice like a song. Only the initial announcement is generated before starting; later ones are generated with the next block, with a short silent local fallback if synthesis fails.

The native mpv resolver and Android Media3 resolver recognize the reserved `simpmusic-dj:file:` IDs and open the app-generated files directly. Crossfade is suppressed across either side of a spoken item. DJ clips do not request lyrics, online track metadata, likes or scrobbles, and are excluded from listening analytics. File URIs remain available when a saved queue is restored. Disabling DJ removes its spoken rows through the existing queue handler and leaves the songs.

The voice and interval settings share two columns at wide sizes and stack on narrow screens. Button text and icons use explicit foreground colors for enabled and disabled states. The old “live session” card is removed; the current block's tracks appear directly beneath the header. Local voice metadata falls back to its media item's title, artist and artwork while the player's internal catalog is rebuilding, preventing a blank bottom bar. Four selectable illustrated mascots share a sprite sheet, move during playback and alternate speaking frames during voice tracks. See `dj-mascots.md` for the original generation prompt and asset details.

## Preparing the native speech runtime

Run on Windows before building:

```powershell
./scripts/setup-dj-runtime.ps1
./gradlew.bat :composeApp:jvmTest --tests 'com.maxrave.simpmusic.dj.*' :desktopApp:createDistributable :androidApp:assembleDebug
```

The setup script pins sherpa-onnx 1.13.8 and Kokoro multilingual v1.0 downloads with SHA-256 checks. An already verified extracted model can be supplied with `-ModelDirectory`. Downloaded JARs remain in `composeApp/build/dj-runtime`; model/native files are staged under ignored packaging directories. The Windows native engine sits with application resources; Android extracts packaged model assets once to app-private storage. These files must accompany the test executable/APK, and the model increases package size by several hundred megabytes. Python is not required at runtime.

The engine uses two CPU threads. First initialization and generation can take several seconds; cached upcoming narration reduces later delays. If generation fails, music remains available and the UI reports the voice error. Both the quick voice preview and session commentary use generated speech.

## Verification

Selector tests cover long mixes with one favorite, unresolved radio streams, deduplication, content restrictions and artist variety. Presentation tests cover intervals, repeated state emissions, real track metadata, missing facts, and PCM encoding. Windows JNI voice generation should also be checked with both Spanish speakers (28 and 29). Android compilation does not substitute for testing on a physical phone, including model extraction, audio interruptions, background playback and memory use.
