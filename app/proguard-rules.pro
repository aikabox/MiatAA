# ProGuard / R8 rules for MiatAA release APK

# Preserve line numbers for readable crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Android Auto Car App Library reflection & host binder interfaces
-keep class androidx.car.app.** { *; }
-keep interface androidx.car.app.** { *; }
-dontwarn androidx.car.app.**

# Keep MiatAA manifest-declared Application, Activity, and Services
-keep class com.example.MiatAAApp { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.car.MiatAACarAppService { *; }
-keep class com.example.car.MiatAASession { *; }
-keep class com.example.car.MiatAACarScreen { *; }
-keep class com.example.ble.TelemetryForegroundService { *; }

# Keep DataStore preferences & coroutines metadata
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn kotlinx.coroutines.**
-dontwarn org.slf4j.**
