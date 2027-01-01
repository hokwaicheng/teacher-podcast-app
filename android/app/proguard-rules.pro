# OkHttp (media3-datasource-okhttp) needs its public API kept:
# R8 otherwise strips/renames and playback dies with
# ERROR_CODE_FAILED_RUNTIME_CHECK (2027-01-02, v0.3.31).
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-keep class okio.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
