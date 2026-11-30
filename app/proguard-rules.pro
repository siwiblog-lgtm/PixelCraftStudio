# Keep line numbers for readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization (project files are saved as JSON)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.pixelcraft.studio.**$$serializer { *; }
-keepclassmembers class com.pixelcraft.studio.** {
    *** Companion;
}
-keepclasseswithmembers class com.pixelcraft.studio.** {
    kotlinx.serialization.KSerializer serializer(...);
}
