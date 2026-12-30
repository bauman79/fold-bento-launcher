# Fold Bento Launcher Release R8 / ProGuard Rules
# Safely shrinks ~35MB of unused material-icons-extended & library code while
# preserving kotlinx.serialization models, OkHttp, Coroutines, and AndroidX Window.

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations

# kotlinx.serialization (all @Serializable models & enums in LauncherModels / VoiceModels / Memory)
-keep,includedescriptorclasses class com.personal.foldbento.model.** { *; }
-keep,includedescriptorclasses class com.personal.foldbento.voice.** { *; }
-keep,includedescriptorclasses class com.personal.foldbento.companion.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
    @kotlinx.serialization.Serializable <methods>;
}
-keepclassmembers class **$Companion {
    *** serializer(...);
}
-keepclassmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class **$**serializer { *; }

# Keep Android custom classes referenced from Manifest
-keep class com.personal.foldbento.MainActivity { *; }

# OkHttp3 / Okio safe rules
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# MediaPipe Tasks GenAI (on-device Gemma 3n JNI bindings)
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**

# Preserve clean stack traces if anything ever logs
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable
