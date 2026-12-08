# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.jaleks71.bazeporttv.data.**$$serializer { *; }
-keepclassmembers class io.github.jaleks71.bazeporttv.data.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.jaleks71.bazeporttv.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
