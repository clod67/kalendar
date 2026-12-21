-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations

-keepclasseswithmembers class kotlinx.serialization.** {
    *** Companion;
}

-keep,includedescriptorclasses class com.kalendar.**$$serializer { *; }
-keepclassmembers class com.kalendar.** {
    *** Companion;
}
-keepclasseswithmembers class com.kalendar.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-dontwarn com.google.android.play.core.**
-keep class com.google.android.play.core.integrity.** { *; }
