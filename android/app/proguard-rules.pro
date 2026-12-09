# Keep kotlinx.serialization metadata
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.tabby.app.**$$serializer { *; }
-keepclassmembers class com.tabby.app.** { *** Companion; }

# ML Kit text recognition finds its parts by reflection; keep them whole so receipt scanning works in release builds.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_** { *; }
-keep class com.google.android.gms.vision.** { *; }

# Push (only present when built with google-services.json): found by reflection.
-keep class com.tabby.app.push.PushSetup { public static void start(android.content.Context); }
-dontwarn com.tabby.app.push.**
