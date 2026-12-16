# Add project specific ProGuard rules here.
# Keep Glance ActionCallback zero-argument constructors under R8
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# Keep Kotlinx Serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
