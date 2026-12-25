# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /usr/local/google/home/cartland/android-sdk/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Add any project specific keep options here:

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Begin Enable minification

#-ignorewarnings
-dontobfuscate

# Cronet 500.1.0: native code looks up JniZero.init(Z) by its exact signature. Cronet's own
# rule allows optimization, which lets R8 drop the unused boolean and aborts the release app.
# https://issues.chromium.org/issues/571496921
-keepclasseswithmembers,includedescriptorclasses class ** {
    @**org.jni_zero.CalledByNative <methods>;
}

# The JS runtime's bridge methods are called by name from the hidden WebView page
-keepclassmembers class com.campsite1191.cove.media.googlecommon.common.js.JsBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# LiveDashManifestParser accesses Media3 DASH fields via reflection
-keepclassmembers class androidx.media3.exoplayer.dash.manifest.Period {
    public long startMs;
}
-keepclassmembers class androidx.media3.exoplayer.dash.manifest.Representation$MultiSegmentRepresentation {
    androidx.media3.exoplayer.dash.manifest.SegmentBase$MultiSegmentBase segmentBase;
}
-keepclassmembers class androidx.media3.exoplayer.dash.manifest.SegmentBase$SegmentList {
    long presentationTimeOffset;
    long startNumber;
    java.util.List mediaSegments;
    java.util.List segmentTimeline;
}
-keepclassmembers class androidx.media3.exoplayer.dash.manifest.SegmentBase$SegmentTimelineElement {
    long duration;
    long startTime;
}

# SecondSubtitles / SentenceSubtitles read SubtitleOutputBuffer.subtitle via reflection
-keepclassmembers class androidx.media3.extractor.text.SubtitleOutputBuffer {
    androidx.media3.extractor.text.Subtitle subtitle;
}

-keepattributes SourceFile,LineNumberTable
-keepattributes Signature
-keepattributes *Annotation*
#-keepattributes InnerClasses

#-keep public class com.campsite1191.cove.media.youtubeapi.** { *; }
#-keep class okhttp3.**{*;}
#-keep interface okhttp3.** { *; }

-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn org.slf4j.**

# End Enable minification
