# Keep the generated catalog models (parsed reflectively-free, but safe for release builds).
-keep class com.keralatv.app.data.** { *; }

## Rules for NewPipeExtractor
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**
