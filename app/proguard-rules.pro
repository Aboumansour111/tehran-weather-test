# --- Tapsell Plus (ads). The SDK ships consumer rules; these follow the Tapsell docs and silence
# optional mediation adapters that are not bundled. Release minify is currently off; kept for when it is on.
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
