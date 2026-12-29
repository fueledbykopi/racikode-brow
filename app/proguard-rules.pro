# Keep WebView JavaScript interfaces
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.racikode.browser.browser.BlobDownloadBridge { *; }
-keepclassmembers class com.racikode.browser.browser.BlobDownloadBridge {
    public *;
}
-keep class com.racikode.browser.browser.MediaPlaybackBridge { *; }
-keepclassmembers class com.racikode.browser.browser.MediaPlaybackBridge {
    public *;
}
-keep class com.racikode.browser.browser.VideoSnifferBridge { *; }
-keepclassmembers class com.racikode.browser.browser.VideoSnifferBridge {
    public *;
}

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**

# AndroidX WebKit
-keep class androidx.webkit.** { *; }

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# AndroidX Media3 ExoPlayer (Core, HLS, Extractors, OkHttp DataSource)
-dontwarn androidx.media3.**
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.extractor.** { *; }
-keep class androidx.media3.datasource.** { *; }
-keep class androidx.media3.common.** { *; }
