# Keep JNI bridge methods intact for C++ NDK linkage
-keep class com.narutotrans.app.NativeEngine {
    *;
}

-dontwarn com.google.mlkit.**
-keep class com.google.mlkit.** { *; }
