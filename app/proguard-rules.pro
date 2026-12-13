# Keep Firestore @Keep models and Moshi adapters intact
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.example.data.remote.** { *; }
-keep class com.example.data.backup.** { *; }
-keep class com.example.data.weather.** { *; }
