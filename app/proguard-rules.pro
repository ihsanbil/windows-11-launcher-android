# Keep line numbers so crash reports stay readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# The browser's JavaScript bridges are called by name from page scripts.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# SMB client (File Explorer > Network): its message bus finds handlers by annotation
-keep class com.hierynomus.** { *; }
-keepclassmembers class * {
    @net.engio.mbassy.listener.Handler <methods>;
}
-dontwarn org.slf4j.**
-dontwarn javax.**
-dontwarn org.ietf.jgss.**
