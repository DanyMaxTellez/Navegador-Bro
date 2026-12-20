-dontwarn kotlinx.coroutines.**
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.apps.aicore.**
-keepattributes *Annotation*
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.apps.aicore.** { *; }
-keep class com.google.android.gms.internal.mlkit_genai_prompt.** { *; }
-keep class com.google.firebase.components.** { *; }
-keep class com.danymaxapps.navegadorbro.cast.BroCastOptionsProvider { *; }
-dontwarn com.google.android.gms.cast.**
