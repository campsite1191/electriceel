# ElectricEel working spec

Android TV YouTube client (fork of cygnusx-1-org/electriceel). Mixed Java/Kotlin;
the modern skin is on Jetpack Compose. Goal: whole monorepo in idiomatic Kotlin.

## Build & test

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@25
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
export ANDROID_SDK_ROOT=$ANDROID_HOME
```

- Compile: `./gradlew :common:compileStbetaDebugKotlin :smarttubetv:compileStbetaDebugKotlin`
- Tests: `:common:testStbetaDebugUnitTest`, `:smarttubetv:testStbetaDebugUnitTest`,
  `:sharedutils:testDebugUnitTest`, `:mediaserviceinterfaces:testDebugUnitTest`,
  `:youtubeapi:testStbetaDebugUnitTest` (signed API tests need a signed-in test account).
- Targeted: add `--tests "*ClassName*"`.
- Gradle configuration cache is on.

## Modules

`:smarttubetv` `:common` `:chatkit` `:filepicker-lib` `:sabr`
`SharedModules/`: `:sharedutils` `:sharedtests`
`MediaServiceCore/`: `:youtubeapi` `:mediaserviceinterfaces`
Forks: `leanback-1.0.0` `fragment-1.1.0` (patched AndroidX, kept).

## Code rules

- Conversions preserve behavior; keep the Java-facing API callable (FR-004).
- Never weaken, disable or delete an existing test to make a build pass (FR-005).
  Trim only tests that covered a removed feature.
- New/rewritten code: idiomatic Kotlin; explicit APIs; concise why-comments.
- English only. No locale resources beyond `values/`.
- Don't touch governance files (`.swarm/`, CI, pins) unless asked.

## Feature policy

Owner-dropped features are deleted, never migrated or reintroduced: DNS/proxy/IPv6
settings, localization/language switch, custom theme editor, key remap/tester/trace,
touch modules, release notes, app updates, dimming/screensaver, leanbackassistant,
remote control/cast/DIAL/pairing, settings/master password, share/QR screens,
stream reminders, playlist import/export, backup/restore, storage sync, PiP,
video zoom/rotate/flip, sleep timer, About links.
Preset modern themes/palette and background playback stay.

## Verification

1. Kill compile errors (Kotlin and Java tasks).
2. Run the affected unit-test suites; confirm XML totals, 0 failures.
3. Commit only when green. TV installs/screenshots only when asked.

## Commits

Conventional subjects (`feat(scope)`, `fix(scope)`, `refactor(scope)`, `build:`),
imperative, <=72 chars. Fold corrections into the originating commit.

## Privacy

Never store device brand/model/serial or the ADB address in files, commits or replies.

## Deeper specs

`.swarm/spec.md` = the long migration spec (FR/SC). `.swarm/plan.json` predates the
recent feature drops, so trust this file for current scope.
