# kotlinx.serialization: conservar los serializers generados de los modelos del JSON
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.soporteit.checklist.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.soporteit.checklist.**$$serializer { *; }
