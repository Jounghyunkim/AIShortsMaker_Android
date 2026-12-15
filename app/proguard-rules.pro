# Keep Kotlinx Serialization generated classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.shortsmaker.app.**$$serializer { *; }
-keepclassmembers class com.shortsmaker.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.shortsmaker.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
