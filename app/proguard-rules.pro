# kotlinx.serialization: keep generated serializers for @Serializable classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.ascend.fitness.**$$serializer { *; }
-keepclassmembers class com.ascend.fitness.** { *** Companion; }
-keepclasseswithmembers class com.ascend.fitness.** { kotlinx.serialization.KSerializer serializer(...); }
