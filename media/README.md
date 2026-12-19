# Media library module #

The media stack of the app in one module: the media service interfaces
(`com.liskovsoft.mediaserviceinterfaces`), the YouTube API client
(`com.liskovsoft.youtubeapi`, `com.liskovsoft.googleapi`, `com.liskovsoft.googlecommon`)
and YouTube's SABR protocol (`com.liskovsoft.smartyoutubetv2.sabr`) on Media3's APIs.
The sources keep the packages they had in the three modules this one was merged
from (`mediaserviceinterfaces`, `youtubeapi` and `sabr`); the module only unifies
their build, resources and manifest.

## SABR ##

Provides support for YouTube Dynamic Adaptive Streaming (SABR) content. To
play SABR content, instantiate a `SabrMediaSource` and pass it to
`ExoPlayer.prepare`.

The module is the app's own: its classes live in
`com.liskovsoft.smartyoutubetv2.sabr`, not in a package ExoPlayer owns. Its
protocol code came from ExoPlayer 2's SABR library and keeps its tests and
license headers.

## Subtitles ##

Subtitle tracks supplied by `MediaItemFormatInfo` are external caption files.
They are fetched with an HTTP GET, including the manifest's visitor cookie when
available, and loaded as a single sample covering the period. They must not be
sent to the SABR endpoint or registered as SABR format selections. Audio and
video continue to use SABR container requests.

To run the module's tests from the repository root:

```sh
./gradlew :media:testStbetaDebugUnitTest
```

## Links ##

* [Javadoc][]: Classes matching `com.liskovsoft.smartyoutubetv2.sabr.*`
  belong to this module.

[Javadoc]: https://exoplayer.dev/doc/reference/index.html
