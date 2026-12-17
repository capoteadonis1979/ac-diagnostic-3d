# Las funciones que llama la página (window.AndroidClip, AndroidFile, AndroidBaro, AndroidPlate)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class ao.simuladorac.app.** { *; }
-keepattributes JavascriptInterface,*Annotation*
