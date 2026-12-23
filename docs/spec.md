# Specification: Cove

Living spec. One section at a time; keep it short enough to review.

The spec applies to the whole codebase: existing code is brought into compliance, it
is not grandfathered.

Written ground up: this is the target design, not a patch over what exists. No
compromises for legacy code, and time is not a constraint.

The spec changes only with explicit review and approval. Code never updates it silently.

## Product

- Product name: Cove. Application id and namespace: `com.campsite1191.cove`.
- An Android TV YouTube client for one user, installed and updated by sideloading.
- One opinionated configuration: one small settings screen for what is genuinely
  per-user; everything else is prebaked.
- Features are kept or deleted. A dropped feature is removed, never migrated or hidden.
- No telemetry. Nothing leaves the device that the user did not ask for.

## Features

One line per feature: name, status, why. No dormant toggles.

- Browse: Home, Subscriptions, History, Playlists, Channel, Search, Library. Kept.
- Playback: SABR video/audio, live, captions, speed, AFR, quality. Kept.
- Accounts: YouTube sign-in and switching. Kept.
- SponsorBlock: kept, always on. Per-category actions are prebaked compile-time
  defaults: dialog for intro, preview/recap and POI; none for filler; skip with toast
  for the rest.
- DeArrow: kept (community titles and thumbnails).
- Return YouTube Dislike: kept, real counts only.
- AiSList: kept (AI channel labels only, no hiding), warmed in the background at app
  start and resolved per card, cached in memory for the session.
- Clickbait remover: kept (thumbnail pattern).
- Diagnostics: kept as logs (see Diagnostics).
- Settings: kept, one small screen; everything it doesn't show is prebaked.
- Backup/restore and import/export: deleted.
- In-app updates: deleted, sideload only.
- Background playback: deleted.
- Telemetry: never added.
- Owner-dropped features (remote control/cast/pairing, PiP, sleep timer, theme editor,
  key remap, touch modules, share/QR, stream reminders, storage sync, dimming/screensaver,
  About links, language switch): stay deleted, never migrated or hidden.
- Skin selection: deleted. One skin is the whole UI; the classic and hybrid screens
  are removed, not kept behind a setting.

## Libraries

- Follow Google's official Android guidance: prefer its recommended libraries and
  patterns over third-party alternatives (e.g. Hilt for dependency injection, not
  kotlin-inject). A deviation needs a written reason.
- One module: everything ships as one app module. A module survives only for a hard
  tooling boundary (protobuf codegen, pure-JVM tests), never for package taste.
  SharedModules and MediaServiceCore are folded in; :common, :media and :sharedutils merge.
- One UI: Compose with Material 3 for TV (androidx.tv:tv-material), one skin. Leanback
  classes are legacy: no new screens, removed with the last screen on them.
- One player stack: Media3 with SABR. One HTTP stack: Cronet wherever supported (see
  Networking).
- One image loader: Coil 3. Glide removed.
- Immutable collections come from kotlinx.collections.immutable; no custom collection
  wrappers.
- Dependency injection: Hilt (@HiltViewModel, @Singleton repositories), not manual
  singletons or service locators.
- Serialization: kotlinx.serialization for all models, requests and responses.
- Navigation: Navigation Compose, single activity, type-safe routes.
- Voice search uses Android's built-in speech recognition (SpeechRecognizer /
  RecognizerIntent); no third-party speech library.
- Leverage libraries and platform capabilities to the max: before building anything,
  read the current docs and full interface of the library and the Android/Media3
  platform; wire every feature, flag, option and callback that fits the need instead of
  hand-writing code or wrapping it in a custom replacement.
- Use built-in capabilities first: speech recognition, search, media session/controls,
  codecs, captioning, network engines. A custom build needs a written reason.
- Stay on latest stable: dependencies, Gradle, AGP and Kotlin are upgraded routinely,
  never pinned old; a held-back version carries a why-comment.
- No reflection or runtime JSON tricks: compile-time serialization and generated code,
  so R8 can shrink and startup stays fast.
- Today: versions live in SharedModules/constants.gradle until the modules are folded in.
- Today: Gradle 9.9.4, AGP 9.5.3, Kotlin 2.4.21, Java 26 (its highest jvmTarget; 27 is
  rejected), minSdk 31, compileSdk 37.1.
- Forced versions live in the root resolutionStrategy and each carries a why-comment;
  AndroidX only, Jetifier off; compileSdk follows the dependencies.
- Today: the forces are in the root resolutionStrategy, Jetifier is off, compileSdk
  follows the dependencies.

## Architecture

- One app module, package by feature under `com.campsite1191.cove` (browse, playback,
  config, diagnostics, media). Package boundaries carry what module boundaries did,
  without the build cost. No upstream package names survive.
- Reachability: the navigation graph is the list of screens. An activity, fragment or
  path no registered entry point reaches is deleted, not migrated or hidden.
- Unidirectional data flow: view -> presenter/view model -> service/repository. State
  flows down as immutable values; events flow up.
- The media layer is a boundary: no Android UI or app types in SABR/playback plumbing,
  and no playback types leak into the UI beyond its public models.
- Dependencies are explicit: no mutable global state, no service locators. Instances are
  scoped to a lifecycle and passed in (Hilt). Singleton presenters are legacy to remove.
- Memory caches live in repositories owned by the DI scope or lifecycle; never in
  `object` singletons.
- Suspend for one-shot work, Flow for streams. Every coroutine has an owner scope.
- Errors are typed and propagated, never swallowed: a failure retries by policy or
  reaches the user.
- Immutable data classes at every layer boundary.
- One config source: compile-time configuration in a single Kotlin object, no scattered
  constants or BuildConfig fields beyond what is needed.
- Collections: the stdlib's List/Map/Set are read-only views, not immutable. Exposed
  collections use kotlinx.collections.immutable (PersistentList/PersistentMap/PersistentSet);
  Mutable* types never cross a boundary.
- Immutability by default: val and immutable collections. A mutable variable, collection
  or property exists only as an exception with a clear justification, tests included.
- Today: Gradle modules :smarttubetv (app), :common, :media, plus :sharedutils and
  :sharedtests from SharedModules (today only; they fold in).

## Code

- Kotlin only: no Java. Every source is Kotlin; Java interop exists only where a
  third-party library or the platform is Java. All code is idiomatic Kotlin (data
  classes, sealed hierarchies, extension functions, null-safety), existing code included.
- Coroutines, not callbacks or Rx: structured concurrency, Flow for streams, work scoped
  to a lifecycle. The main thread never blocks; no raw threads.
- Follow platform and library conventions before inventing a local one.
- Files are named after their one main type; functions are verbs, variables are nouns.
- Names are self-explanatory at the smallest scope: no type or storage prefixes (s-, m-,
  Hungarian) and no invented abbreviations. Booleans read as predicates (isDue,
  hasPending), collections are plural, constants are SCREAMING_SNAKE. A name a reader
  cannot decode without opening the declaration is wrong.
- No skin names: with one UI there is no "modern", "classic" or "hybrid" prefix in
  classes, packages or resources. Names say what a thing is (BrowseScreen, ColorScheme),
  never which skin it belonged to.
- One responsibility per file, function and class. A function that needs section
  comments is split.
- Small details matter: consistent ordering, no dead parameters, no duplicated logic,
  no magic numbers, every non-obvious choice explained.
- Lean code: the smallest code that does the job. Delete before adding; no speculative
  abstraction, wrapper, cache or flag; fewer lines win when behavior is equal.
- English only: source, comments and resources; no locale resources beyond values/.

## UI

- TV-first design: Material 3 for TV, 10-foot layout, focus always visible.
- 4K output: layouts, icons and images are crisp at 4K (vector icons, no upscaled bitmaps).
- High-resolution thumbnails on TV: the largest available source (maxres), never a
  low-res image scaled up. DeArrow's alternative always wins when present.
- Symmetry is checked on the rendered screen, not assumed: equal margins, a common
  baseline for icons, one spacing scale, aligned clocks and badges, consistent type.
- Every composable screen and component has an @Preview and a Roborazzi screenshot test.
- No screen is done until checked on the device or emulator, after its previews and
  screenshot tests.
- Compose performance: stable and immutable UI models, stable lambdas, key in lazy
  lists, no recomposition in hot paths; Compose compiler metrics are checked.

## Design System

- Use tv-material and Material 3 for every surface, always: components, typography,
  color roles, shapes, motion and focus. Hand-written UI exists only where the
  libraries offer nothing, and then it follows their patterns and is defined once in
  the TV theme.
- Player clocks use the default typography tokens; browse clocks use the TV theme's
  title and label tokens, time over date, end-aligned.
- The UI is fully Compose on TV: View interop exists only while a screen is being
  migrated.
- Colors come from the theme palette only; no literal colors in screens.
- Spacing uses a single 4dp-step scale (4/8/12/16dp) applied by layout; Material 3 has
  no spacing token, so this is the one hand-written convention.

## Accessibility

- Everything is reachable with the D-pad alone; touch is never required.
- Focus is always visible, and its order follows the layout, not the view creation order.

## Playback & Media

- One pipeline: Media3 ExoPlayer on the SABR chunk source. No second player.
- Track selection is product behavior in one place: video ranking (height, fps, HDR,
  premium, codec, efficiency), audio ranking (language, channels, bitrate), and the
  dialog picking the current video only. Never duplicated in UI code.
- Live and VOD share one code path; only policy differs.
- Nothing carries over between videos: each starts from the default format policy.
- Player concerns stay in the player: buffering, retries, host rotation, network changes.
  The UI observes, it does not retry.
- No background playback: leaving the app stops playback. The background playback
  service and the paths that return to a background player go with it.

## Error Handling & Recovery

- Every error is either recovered or explained: no raw exception reaches the user.
- One sealed AppError hierarchy mapped at the boundary (network, auth, playback, parse);
  the UI never sees a raw exception.
- Playback falls back in a fixed order (format, then host, then reload the stream),
  and each attempt is counted and bounded: no infinite retry.
- A retry uses a policy (backoff with a cap), never a busy loop.
- The UI shows the state it is in (loading, waiting for the live head, retrying), never
  a frozen screen.
- A permanent failure is logged once (see Diagnostics).

## Networking

- Cronet wherever it is supported, including Media3 playback (media3-datasource-cronet).
  OkHttp only where a library supports nothing else (e.g. Coil).
- One client per purpose, built once. No ad-hoc OkHttpClient or Retrofit instances.
- Every request has a timeout, a retry policy and a cancel path.
- No blocking network call on the main thread; all I/O runs on a coroutine dispatcher.
- Requests carry only what is needed: no plaintext identifier where the API allows a hash.
- Response parsing is streaming and bounded: no buffer is sized from an untrusted length.
- Input from the network is validated before use, never trusted for sizes or indexes.

## Data & Privacy

- No flash cache writes: caches are memory-only (images, prefetched segments);
  re-downloading is accepted over writing to disk.
- Nothing content-related is stored locally: history, watch position and similar are
  fetched from YouTube. The only local stores are the account store and what the
  platform requires.
- No telemetry, analytics or crash-reporting integration. Nothing leaves the device that
  the user didn't ask for; identifiers are hashed where the API allows a hash, and APIs
  that only accept a plain video id (RYD, DeArrow) send it.
- Settings are minimal: one user and one preference set, changed on one screen. What that
  screen doesn't show is prebaked. Backup/restore, import/export and storage sync are
  dropped: there is nothing to move.
- Credentials and tokens live only in the account store: never logged, never in
  BuildConfig, never in a prefs dump.
- Logs serve the user's diagnostics: no tokens, cookies or secret-bearing URLs.

## Diagnostics

- Logs first: Android Log with stable tags, read with logcat or an adb bugreport.
  Nothing is uploaded automatically.
- The log ring is kept in memory; the app writes no log files.
- Library facts before custom trackers: Media3 AnalyticsListener/PlaybackStatsListener
  for stalls, drops, errors and bitrate; OkHttp EventListener (and Cronet metrics) for
  request timing.
- A custom diagnostic exists only for what no library reports, added with the fix it
  explains and removed when it stops helping. The existing custom diagnostics are removed:
  the trackers, the report screen and the submitter are deleted. What remains is Log
  lines plus library listeners.
- Log lines carry no tokens, cookies or secret-bearing URLs (see Data & Privacy).

## Performance

- The TV is the budget: memory, CPU and flash. Nothing runs that isn't needed for what is
  on screen.
- No work on the main thread beyond measure, layout and draw. Parsing, I/O and JSON stay
  off it.
- Startup is measured: time to first frame is a tracked number, and a regression is a bug.
- Buffers and caches are bounded and reused: no allocation in hot loops, no unbounded map.
- Background work stops with the screen or the player. No polling outlives its use.
- Exiting the app closes it fully: no lingering activity, service, thread, coroutine or
  connection.

## Screens

- One shell: a sidebar and content rows, in Compose on TV. No nested activity stacks:
  one activity hosts every destination.
- The screens are Home, Subscriptions, Search, Channel, Library, History, Settings,
  Playback and Sign-in. Each has one state holder and one immutable state.
- Settings is one destination of the shell: a small screen for what is genuinely
  per-user. Everything else is compile-time configuration (see Data & Privacy).
- One skin: the screens are the ones the navigation graph registers. A classic or
  hybrid screen nothing reaches is deleted with its presenter, adapter and layout.
- Navigation is declarative (Navigation Compose, type-safe routes) and back is
  predictable: back goes up one level, and from the root it exits fully (see Performance).
- Playback is a screen like any other: the controls are an overlay state, not a separate
  activity.
- Screen state survives process death via SavedStateHandle or Compose Saver.
- Dialogs are the only modal surface; a message is never a full-screen activity.

## Browsing & Content

- Sections are data: Home, Subscriptions, Playlists, Channel, Search and Library each use
  one renderer, with no per-section screen classes. History is a screen whose content
  comes from YouTube.
- Continuations load in the background, one request per row, deduplicated. A slow row
  never blocks another.
- Filters (hide watched, shorts, mixes, live) are applied once, where content becomes
  rows, not in each presenter.
- One card model for thumbnails, badges, metadata and progress, rendered in Compose.
- The network search query is debounced and cancelable.

## Accounts & Sign-in

- Sign-in goes through YouTube's own flow. The app never asks for a password.
- Account data lives in the account store only (see Data & Privacy).
- Sign-in state is observable as Flow; screens react to it instead of polling.
- Signed out is a supported state: the app shows what YouTube allows, with no dead ends.
- Removing an account removes its stored data.

## Testing

- Tests are the contract: a behavior change comes with a test, and no test is weakened
  or deleted to make a build pass. Tests of a removed feature go with it.
- Coverage is 100% lines and branches. A gap is closed with a test, not with an exclusion.
- Every bug fix starts with a failing test that reproduces it.
- Coroutine dispatchers are injected (a standard DispatcherProvider), so tests run
  deterministically.
- Unit tests are fast and hermetic (Robolectric for Android APIs). Live network tests
  are separate and never gate CI.
- Test names say the behavior, not the method: `liveSeekRetriesAtSeekTarget`.
- One behavior per test, arranged and asserted plainly, with no comment needed to
  explain it.
- Stack: JUnit 5 as the runner for JVM tests (JUnit 4 only where a library requires it,
  e.g. compose-ui-test and Espresso), Kotest assertions, MockK, kotlinx-coroutines-test +
  Turbine for Flow, Robolectric, compose-ui-test + Roborazzi for JVM screenshots,
  MockWebServer for network, AndroidX Test + Espresso on device, Jimfs for files.
- Mockito, PowerMock, Hamcrest and retromock are legacy to remove.

## Build

- One Gradle build from the repo root: no sub-builds, no sibling checkout required.
- Parallel execution, configuration cache and build cache stay on. A change that breaks
  them is fixed, not disabled.
- One source of versions and plugins (a version catalog), one AGP/Gradle/Kotlin line.
- CI gates every push: lint, unit tests, assemble. A tag makes the release.
- Formatting and static analysis are enforced by tools (ktlint and detekt), not by
  review memory.
- Build output is reproducible: no timestamps or absolute paths in generated code.
- Signing uses one config per channel; versionCode increases monotonically.
- Warnings are errors: Kotlin, Java and lint warnings fail the build; a suppression
  needs a why-comment.
- Release builds are optimized: R8 full mode, resource shrinking, unused resources and
  ABIs stripped, a Baseline Profile for startup and Macrobenchmark to prove it.
- Secrets (keystores, tokens, local.properties) never enter the repo.

## Updates

- The app does not update itself: a new APK is sideloaded over the old one, signed with
  the same key so it replaces the install.
- An update never loses the account or platform-required state: they are all the local
  data there is.

## Definition of Done

- It builds: the app module assembles and the affected unit tests are green, and lint
  is clean.
- It is tested: new behavior has a test, and a fix has the one that reproduces it.
- It is verified on the TV when playback, focus or layout changed.
- It follows this spec. A deviation updates the spec first, with approval.
- Dead paths are deleted: no commented-out code, no unused flag or setting left behind.

## For AI Agents

- Read the whole spec before editing; it is the source of truth for the target design.
- Parallelize independent work: separate repos, files and read-only audits run at once.
  Never parallelize edits to shared files or dependent steps.
- Delegate every logical unit of work to a small, isolated subagent, and run
  independent units in parallel so work finishes faster. The main thread coordinates,
  integrates and verifies.
- Keep each task scoped to one concern; stop and ask before changing the spec or a
  product decision.
- Verify with the project's build and tests before reporting done; state anything not
  verified.
