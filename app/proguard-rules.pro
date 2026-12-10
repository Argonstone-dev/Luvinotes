# Keep UniFFI generated classes
-keep class com.rustvideoplayer.player.** { *; }
-keep interface com.rustvideoplayer.player.** { *; }

# Keep ExoPlayer
-keep class com.google.android.exoplayer2.** { *; }

# Keep Coil
-keep class coil3.** { *; }

# Keep Room
-keep class androidx.room.** { *; }
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *

# Keep Compose
-keep class androidx.compose.** { *; }

# Keep our model classes
-keep class com.rustvideoplayer.model.** { *; }

# Keep ViewModels
-keep class com.rustvideoplayer.player.PlayerViewModel { *; }

# Don't obfuscate JNI methods
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep Parcelable
-keep class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
