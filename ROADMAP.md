# Roadmap

The path from the current codebase (~200k lines across common/smarttubetv/sabr/leanbackassistant: 782
source files, 128 importing Leanback, 63 RxJava, 91 Kotlin files) to a lean, Compose-based player.

## Done

- **SABR in Kotlin** (`855b90e6`): protocol client, manifest, chunk source; Java-visible surface kept; 151 tests.
- **SABR refactor batches**: dead code, unreachable embedded machinery, clean splits, modern Kotlin
  (`40772da4`, `88717380`, `1ba66d2a`, `eef57b21`, `810dc237`, `c6b1e39c`, `50818c51`).
- **Protocol ranking**: SABR > DASH (+HLS merge) > DASH live > HLS > URL list (`0ec93623`).
- **Log hygiene**: routine chunk/ignored-part lines at debug (`8a3f5e93`, `0f8598c0`).
- **Super resolution**: `sr=1` parsed end to end, `AI` mark, equal-height tie-break (`22b87d35`).
- **Stuck detection + one bandwidth meter** (`0fc4a301`): Media3 `StuckPlayerException` surfaced,
  timeouts 60/30/60/120 s, `DefaultBandwidthMeter` singleton shared by player and data sources.
- **Dead code sweep** (3 repos): 30 classes in electriceel, 12 in SharedModules, 10 in MediaServiceCore,
  452 commented-out lines, unused deps and layouts; ~5,750 lines removed.

## Investigate

- **Stock track selector**: replace `TrackSelectorManager` (1,510 lines, 68 private methods) with
  `TrackSelectionParameters` + one small `TrackSelector` override.
  - Stock can express: resolution/fps/bitrate caps, viewport, preferred mime types/languages/labels/
    role flags, channel and audio bitrate caps, adaptiveness flags, `SelectionOverride` for dialog
    picks, disabled renderers, force lowest/highest bitrate.
  - Stock cannot express (must stay custom): SR tie-break, Premium flag, DRC/VB audio variants,
    original-vs-dubbed audio preference, error-driven re-selection (`TrackErrorFixer`), presets,
    per-video picks.
- **Scrubbing mode**: `ScrubbingModeParameters` + `setScrubbingModeEnabled` during the seek gesture
  (the storyboard carousel stays custom; Media3 has no thumbnail API).
- **Network engines**: keep Default/OkHttp/Cronet. OkHttp is forced for broken IPv6 and for a video
  whose SABR response read out of step (20/628 plays on Cronet vs 0/679 on OkHttp); Cronet is fastest
  on some TVs; Default is the fallback when Cronet is unavailable.
- **Image tracks**: revisit only if the service layer ever emits image adaptation sets; the current
  storyboard carousel is out-of-band sprite sheets and stays.

## Ground-up rebuild

### Keep (irreplaceable)

- SABR protocol client and its tests (wire behavior is the spec).
- Format ranking/selection policy, player tweaks (buffer sizing, codec/HDR/tunneling gating),
  diagnostics.
- YouTube API layer (MediaServiceCore) and the preferences model.

### Port deliberately

- Presenters become ViewModels; adapters become Composables; `VideoCardPresenter` (686 lines)
  becomes ~150 lines of Compose.
- Policy expressed through `TrackSelectionParameters` plus one small selector override.
- Wire behavior ported against the existing test suites, byte-identical.

### Never bring over

- Leanback (128 files): both vendored AndroidX forks (`leanback-1.0.0`, `fragment-1.1.0`) are retired for the upstream artifacts.
- RxJava (63 files), Guava, ExoPlayer 2 remnants, `filepicker-lib` (use the SAF document picker).
- `Custom`/`Manager`/`Impl`/`Helper` naming, mutable state, commented-out blocks.

### Stack

- Kotlin only, coroutines + Flow, immutable data.
- Compose for TV (`tv-material3`), `minSdkVersion 31`.
- Media3 1.11.1 (already current).

### Build order (verified on device each step)

1. **Playback slice**: Compose screen -> MediaSourceFactory -> SABR -> Media3, ranking policy ported
   with its tests. If playback isn't right, nothing else matters.
2. **Preferences + settings UI** (Compose), reusing existing pref keys.
3. **Browse**: sections/home, one card component, then rows.
4. **Search, subscriptions, playlists, history**, then the long tail (sign-in, QR, casts).
5. **Diagnostics** (starts, stalls, drops) from day one.

### Risk

The player quirks are the product: tunneling fallback, decoder blacklists, buffer-to-heap sizing,
network engine selection, HDR/DV gating. Freeze them behind tests; spend the simplicity on the UI.

If a full rewrite isn't on the table, apply the same plan as a strangler migration: Compose screens
mount into the existing activities one route at a time, starting with playback.
