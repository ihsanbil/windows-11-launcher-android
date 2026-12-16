# Keep line numbers so crash reports stay readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# The browser's JavaScript bridges are called by name from page scripts.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
