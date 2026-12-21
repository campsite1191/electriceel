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

# The JSON and RegExp adapters instantiate the response models reflectively. R8 merges such
# classes when it can't see that use (a Gson model became kotlin.io.CloseableKt) and marks
# AppInfo abstract, so keep the response models as they are.
-keep class com.campsite1191.cove.media.googlecommon.**.models.** { *; }
-keep class com.campsite1191.cove.media.youtubeapi.**.models.** { *; }
-keep class com.campsite1191.cove.media.youtubeapi.**.gen.** { *; }
-keep class com.campsite1191.cove.media.youtubeapi.**.result.** { *; }
-keep class com.campsite1191.cove.media.youtubeapi.next.infocards.** { *; }
-keep class com.campsite1191.cove.media.youtubeapi.block.data.** { *; }

# Gson reads the generic superclass of the anonymous TypeToken classes. R8 merges them away,
# and the classes named only by that signature (the solver's output) are shrunk.
-keep class * extends com.google.gson.reflect.TypeToken { *; }
-keep class com.campsite1191.cove.media.youtubeapi.app.nsigsolver.** { *; }

# Cronet 500.1.0: native code looks up JniZero.init(Z) by its exact signature. Cronet's own
# rule allows optimization, which lets R8 drop the unused boolean and aborts the release app.
# https://issues.chromium.org/issues/571496921
-keepclasseswithmembers,includedescriptorclasses class ** {
    @**org.jni_zero.CalledByNative <methods>;
}

# Glide instantiates its manifest modules reflectively, so R8 can't see their constructors.
# Glide's own rules keep the legacy GlideModule classes, but not these constructors.
-keep public class * implements com.bumptech.glide.module.GlideModule {
    public <init>();
}
-keep public class * extends com.bumptech.glide.module.LibraryGlideModule {
    public <init>();
}

# j2v8's JNI_OnLoad looks these classes up by name, V8Inspector among them at runtime.
-keep class com.eclipsesource.v8.** { *; }

# protobuf-lite resolves generated message fields by their declared names. R8 shrinks fields
# it can't see being used, and the SABR manifest then fails on a missing field.
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}

-keepattributes SourceFile,LineNumberTable
-keepattributes Signature
-keepattributes *Annotation*
#-keepattributes InnerClasses

#-keep public class com.campsite1191.cove.media.youtubeapi.** { *; }
#-keep class okhttp3.**{*;}
#-keep interface okhttp3.** { *; }

-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn com.jayway.jsonpath.**
-dontwarn retrofit2.**
-dontwarn org.slf4j.**
# dnsjava's Java-only resolvers (Windows, JNDI) and its lombok annotations
-dontwarn com.sun.jna.**
-dontwarn javax.naming.**
-dontwarn lombok.**

# End Enable minification
