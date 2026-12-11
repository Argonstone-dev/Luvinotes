# UniFFI generated bindings + JNA (dipanggil lewat refleksi/JNI)
-keep class uniffi.** { *; }
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { public *; }
-dontwarn java.awt.**
-dontwarn com.sun.jna.**

# Jangan obfuscate method native
-keepclasseswithmembernames class * {
    native <methods>;
}
