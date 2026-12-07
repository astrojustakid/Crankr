# ==============================================================================
# Crankr Release R8 / ProGuard Rules
# ==============================================================================

# Preserve line numbers and source file names for readable crash reports
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# Kotlin & Coroutines
-keep class kotlin.Metadata { *; }
-dontwarn kotlinx.coroutines.**

# Kotlinx Serialization (including Navigation3 @Serializable routes)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.spotifyclone.**$$serializer { *; }
-keepclassmembers class com.example.spotifyclone.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.spotifyclone.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class ** { *; }

# Crankr Data Models & Entities
-keep class com.example.spotifyclone.data.model.** { *; }
-keep class com.example.spotifyclone.service.update.CrankrUpdateInfo { *; }

# Media3 / ExoPlayer & MediaSession
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keep class androidx.media.** { *; }
-dontwarn androidx.media.**

# Ktor Client & OkHttp
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.slf4j.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn java.lang.invoke.**

# Coil
-dontwarn coil.**

# Firebase Analytics & Crashlytics
-renamesourcefileattribute SourceFile
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Strip verbose/debug/info logs from release APK
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
