# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sorot.studio.**$$serializer { *; }
-keepclassmembers class com.sorot.studio.** {
    *** Companion;
}
-keepclasseswithmembers class com.sorot.studio.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep RootEncoder & OpenGL filters
-keep class com.pedro.** { *; }
-dontwarn com.pedro.**

# Keep TikTok Open SDK
-keep class com.tiktok.open.sdk.** { *; }
-dontwarn com.tiktok.open.sdk.**

# Keep Google Tink crypto primitives
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**

# SLF4J optional static binder (transitive from SDK)
-dontwarn org.slf4j.impl.StaticLoggerBinder

# Keep custom Android XML Views inflated from layout XML
-keep class com.sorot.studio.**View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Strip verbose debug logs in release to avoid leaking sensitive data
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
