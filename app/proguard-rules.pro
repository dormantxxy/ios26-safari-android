# release 当前 isMinifyEnabled=false，此文件为后续开启 R8 预留。
# 序列化与 Hilt 的反射/注解相关保留规则，开启混淆后需复查。
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.**
-keep class kotlinx.serialization.json.** { *; }
-keep class com.ios26.safari.data.remote.dto.** { *; }
