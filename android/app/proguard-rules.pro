# kotlinx.serialization keeps the generated serializers of the data classes
-keepclassmembers class ** {
    *** Companion;
}
-keepclasseswithmembers class ** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class ch.rolfwalker.arbeitsplan.core.**$$serializer { *; }
-keepclassmembers class ch.rolfwalker.arbeitsplan.core.** {
    *** Companion;
}
