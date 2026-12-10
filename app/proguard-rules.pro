# FaceGuard ProGuard rules

# ONNX Runtime — keep all classes so the model session loads at runtime
-keep class ai.onnxruntime.** { *; }
-keepclassmembers class ai.onnxruntime.** { *; }

# ML Kit face detection
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }

# Security Crypto — MasterKey + EncryptedSharedPreferences
-keep class androidx.security.crypto.** { *; }
