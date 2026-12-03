# Reglas R8 / ProGuard para Reporte de Barreras

# Mantener modelos serializables de kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.example.reportebarreras.data.**$$serializer { *; }
-keepclassmembers class com.example.reportebarreras.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.reportebarreras.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
