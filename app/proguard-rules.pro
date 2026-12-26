# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /root/fcc-tv-error-reporter/build.gradle.
# You can control optimization and obfuscation using the following options:
# -dontoptimize
# -dontshrink
# -dontusemixedcaseclassnames
# -dontskipnonpubliclibraryclassmembers

# Keep Leanback classes used reflectively.
-keep class androidx.leanback.widget.** { *; }

# Keep our entry points.
-keep class com.example.fcctv.MainActivity { *; }
-keep class com.example.fcctv.ErrorCollectorService { *; }

-keepnames class * implements android.os.Parcelable
