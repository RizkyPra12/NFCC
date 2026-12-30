# Keep Firebase RTDB data model properties
-keepclassmembers class com.heimdall.nfcc.model.** {
    public <methods>;
}

# Keep JNI bridges & native methods for Rust (libnfcc_rust.so) and C++ (libnfcc_media.so)
-keep class com.heimdall.nfcc.security.NativeRustBridge {
    native <methods>;
    *;
}
-keep class com.heimdall.nfcc.security.NativeCryptoBridge {
    public static <methods>;
}
-keep class com.heimdall.nfcc.core.NativeMediaBridge {
    native <methods>;
    *;
}

# Strip verbose, debug, and info logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
