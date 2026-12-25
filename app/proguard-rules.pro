# Keep JNI native bridge methods intact under R8 minification.
-keep class com.flaply.focus.nativecore.FlaplyNative {
    native <methods>;
}
