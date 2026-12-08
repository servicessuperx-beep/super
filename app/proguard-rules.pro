# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve Firestore models & POJOs used via reflection
-keepclassmembers class com.example.data.model.** { *; }
-keep class com.example.data.model.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Preserve dynamically referenced classes via ComponentName / Broadcast / Service / Worker
-keep class com.example.MainActivity
-keep class com.example.service.ScreenOffAlertSyncService
-keep class com.example.receiver.BootAlertRescheduleReceiver
-keep class com.example.worker.TaskAlertBackgroundWorker

# Firebase & Google Play Services
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

