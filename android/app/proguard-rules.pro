# Keep kotlinx.serialization metadata
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.tabby.app.**$$serializer { *; }
-keepclassmembers class com.tabby.app.** { *** Companion; }
