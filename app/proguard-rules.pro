# Add project specific ProGuard rules here.
-keepattributes *Annotation*
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { public <init>(); }
