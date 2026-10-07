# Line numbers and source attributes for de-obfuscation in crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve JNI methods and Tor native interface
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class org.torproject.jni.** { *; }
-dontwarn org.torproject.jni.**
-keep class net.freehaven.tor.control.** { *; }
-dontwarn net.freehaven.tor.control.**

# Appyx navigation and Parcelable states
-keepclassmembers class * extends com.bumble.appyx.core.node.Node {
    <init>(...);
}
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}
-keepnames class dev.taureg.cathode.ui.navigation.** { *; }

# kotlinx.serialization
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * implements kotlinx.serialization.internal.GeneratedSerializer {
    <fields>;
    <methods>;
}
-keep,allowobfuscation,allowshrinking class * {
    @kotlinx.serialization.Serializable class *;
}

# Ktorfit & Ktor
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers interface * {
    @de.jensklingenberg.ktorfit.http.* <methods>;
}
-keep class de.jensklingenberg.ktorfit.** { *; }
-dontwarn io.ktor.**

# Arrow Core & Optics
-keep class arrow.core.** { *; }
-keep class arrow.optics.** { *; }

# Coil
-dontwarn coil3.**

# Media3 ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Room Database
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.**