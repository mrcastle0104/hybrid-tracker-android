-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.hybridtracker.app.model.**$$serializer { *; }
-keepclassmembers class com.hybridtracker.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.hybridtracker.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
