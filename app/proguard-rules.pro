# La IA local se accede por JNI; no ofuscar las clases del motor.
-keep class com.iacreationart.deepseeklocal.engine.** { *; }
