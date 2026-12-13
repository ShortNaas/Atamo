# Keep rules for the packaged release build.
#
# Shrinking only — see the build script. Everything here is something the shrinker cannot see being
# used, because it is reached by reflection, by a service loader, or from native code.

# The entry point.
-keep class work.naas.atamo.desktop.MainKt { *; }

# Kotlin metadata and coroutines' internals.
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations
-keep class kotlin.Metadata { *; }
-dontwarn kotlinx.coroutines.**
-keep class kotlinx.coroutines.** { *; }

# kotlinx.serialization generates serializers and looks them up by name.
-keep,includedescriptorclasses class work.naas.atamo.**$$serializer { *; }
-keepclassmembers class work.naas.atamo.** {
    *** Companion;
    *** serializer(...);
}
-keepclasseswithmembers class work.naas.atamo.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**

# JavaCPP resolves every binding class and native library by name.
-keep class org.bytedeco.** { *; }
-dontwarn org.bytedeco.**

# Skiko and Compose's own native bridge.
-keep class org.jetbrains.skia.** { *; }
-keep class org.jetbrains.skiko.** { *; }
-dontwarn org.jetbrains.skiko.**

# dbus-java builds proxies from interfaces.
-keep class org.freedesktop.** { *; }
-keep class com.github.hypfvieh.** { *; }
-dontwarn org.freedesktop.**
-dontwarn com.github.hypfvieh.**

# Anything with a native method, and whatever it is called from.
-keepclasseswithmembernames class * {
    native <methods>;
}

# Referenced but not on the path, and never reached at runtime either.
#
# kotlin.concurrent.atomics is the experimental API kotlin-stdlib 2.3 ships references to without
# the classes.
-dontwarn kotlin.concurrent.atomics.**
-dontwarn org.newsclub.net.unix.**
