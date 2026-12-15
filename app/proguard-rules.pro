# kotlinx.serialization models (library ships its own rules; these keep saved history and routes intact).
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keep,includedescriptorclasses class com.vknxworks.redctrl.**$$serializer { *; }
-keepclassmembers class com.vknxworks.redctrl.** {
    *** Companion;
}
-keepclasseswithmembers class com.vknxworks.redctrl.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# No debug, verbose or info logging in release builds (RedCtrl's own code doesn't log; this also
# silences libraries).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
