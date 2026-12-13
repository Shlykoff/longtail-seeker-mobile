# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Room (via WorkManager) instantiates the generated *_Impl through reflection; R8 otherwise strips its public no-arg constructor and the
# release build crashes at startup with "Failed to create an instance of androidx.work.impl.WorkDatabase".
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# WorkManager creates the input merger through reflection (Class.newInstance). R8 strips OverwritingInputMerger's no-arg constructor, so in the
# release build every work request fails with "Could not create Input Merger" and the home-screen widget (a Glance session worker) never loads.
-keep class * extends androidx.work.InputMerger { <init>(); }
