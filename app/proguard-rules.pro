# ==============================================================================
# Fleearn Release R8 Minification, Obfuscation & Anti-Reverse-Engineering Rules
# ==============================================================================

# 1. Aggressive Obfuscation & Package Flattening
-repackageclasses 'o'
-allowaccessmodification
-renamesourcefileattribute SourceFile

# Strip all Android Log calls in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
}

# 2. Core Kotlin / Annotations / Generics required by Retrofit & Moshi
-keepattributes Signature,InnerClasses,EnclosingMethod,Exceptions,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,RuntimeVisibleTypeAnnotations
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.Metadata

# 3. Retrofit 2 + OkHttp
-keep interface com.example.data.remote.FleearnApiService { *; }
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# 4. Moshi (Codegen JsonAdapters + KotlinJsonAdapterFactory fallback)
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}
-keepclassmembers class * extends com.squareup.moshi.JsonAdapter {
    public <init>(...);
}
-keep class * extends com.squareup.moshi.JsonAdapter { *; }
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep enum com.example.domain.model.** { *; }
-keep enum com.example.domain.logic.AdminFunction { *; }

# 5. Room Database
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class * {
    @androidx.room.* <methods>;
}

# 6. WebRTC (io.getstream:stream-webrtc-android)
-keep class org.webrtc.** { *; }
-dontwarn org.webrtc.**

# 7. AndroidX Biometric, Security & ZXing
-keep class androidx.biometric.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# 8. Coroutines & DataStore
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**
-dontwarn sun.misc.Unsafe

# 9. Coil
-keep class coil.** { *; }
-dontwarn coil.**

# 10. Preserve explicit Compose activity-alias entry points & receivers declared in Manifest
-keep class com.example.MainActivity { *; }
-keep class com.example.core.payments.SmsPaymentReceiver { *; }
