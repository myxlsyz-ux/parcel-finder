# PaddleOCR SDK 相关（集成后启用）
-keep class com.paddle.ocr.** { *; }
-keep class ai.onnxruntime.** { *; }

# OkHttp / Kotlinx
-dontwarn okhttp3.**
-dontwarn kotlinx.coroutines.**
