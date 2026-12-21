# Horologium – © 2026 Lutor
# Datenmodelle (kotlinx.serialization)
-keep class com.lutor.horologium.shared.** { *; }
-keep class com.lutor.horologium.mobile.City { *; }
-keepattributes *Annotation*, InnerClasses, Signature
-dontwarn org.slf4j.**
-dontwarn com.google.errorprone.annotations.**

# Bettmodus-Test arbeitet per Reflexion mit dem Wear SDK
-dontwarn com.google.wear.**
