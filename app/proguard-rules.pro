# D-Player ProGuard Rules
# Keep core classes
-keep class com.dplayer.** { *; }

# Media3
-keep class androidx.media3.** { *; }
-keep interface androidx.media3.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-keep class * implements androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep class * extends androidx.room.TypeConverter

# Signalsmith DSP
-keep class com.signalsmith.** { *; }

# OkHttp
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# Coroutines
-keep class kotlinx.coroutines.** { *; }

# Billing
-keep class com.android.billingclient.** { *; }

# Keep native methods
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep resource IDs
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}
