# OkHttp (media3-datasource-okhttp) needs its public API kept:
# R8 otherwise strips/renames and playback dies with
# ERROR_CODE_FAILED_RUNTIME_CHECK (2027-01-02, v0.3.31).
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-keep class okio.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# NewPipeExtractor pulls Rhino, which references java.beans.* /
# javax.script classes that do not exist on Android (v0.3.38 CI
# minifyReleaseWithR8 failure). They are never called at runtime.
-dontwarn java.beans.**
-dontwarn javax.script.**
# BotGuard runs in a WebView and calls back through
# @JavascriptInterface methods; keep them and the potoken package.
-keep class com.hokwaicheng.teacherpodcast.potoken.** { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class org.schabi.newpipe.extractor.** { *; }
-dontwarn org.schabi.newpipe.extractor.**
