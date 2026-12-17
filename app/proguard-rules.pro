# --- Tapsell Plus (ads). The SDK ships consumer rules; these follow the Tapsell docs and silence
# optional mediation adapters that are not bundled. Release minify (R8) is on since 0.9.0.
-keep class ir.tapsell.plus.** { *; }
-keep interface ir.tapsell.plus.** { *; }
-keep class ir.tapsell.sdk.** { *; }
-keep interface ir.tapsell.sdk.** { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
-dontwarn ir.tapsell.**
-dontwarn com.google.android.gms.**
-dontwarn com.unity3d.**
-dontwarn com.applovin.**
-dontwarn com.chartboost.**
-dontwarn com.mbridge.**
-dontwarn com.facebook.**
-dontwarn com.adcolony.**
-dontwarn com.vungle.**
-dontwarn com.ironsource.**
-dontwarn androidx.media3.**

# --- kotlinx.serialization: the library ships R8 rules; these keep the generated serializers of our
# @Serializable caches (Details, DoeAir, MetNo cache) explicit so an obfuscated release reads old cache files.
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-keepclassmembers @kotlinx.serialization.Serializable class ir.tehranweather.test.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class ir.tehranweather.test.**$$serializer { *; }
-keepclassmembers class ir.tehranweather.test.** { *** Companion; }
-keepnames @kotlinx.serialization.Serializable class ir.tehranweather.test.**

# --- OkHttp ships its own consumer rules; keep the optional TLS providers quiet.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# --- osmdroid (trip map, 0.10.0): no reflection on our side; silence optional references.
-dontwarn org.osmdroid.**
