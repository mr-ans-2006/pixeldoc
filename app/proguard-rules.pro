# PixelDoc: keep WebView / asset-loader plumbing intact under R8.
-keep class androidx.webkit.** { *; }
-keep class android.webkit.** { *; }
-dontwarn androidx.webkit.**
