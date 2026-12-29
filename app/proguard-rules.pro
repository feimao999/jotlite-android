# Keep JNI bridge & callback entrypoints called from Rust
-keep class io.github.feimao999.jotlite.bridge.NativeBridge { *; }
-keep interface io.github.feimao999.jotlite.bridge.NativeEventListener { *; }
-keep class * implements io.github.feimao999.jotlite.bridge.NativeEventListener {
    public void onRuntimeEvent(java.lang.String);
}

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.feimao999.jotlite.**$$serializer { *; }
-keepclassmembers class io.github.feimao999.jotlite.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.feimao999.jotlite.** {
    kotlinx.serialization.KSerializer serializer(...);
}
