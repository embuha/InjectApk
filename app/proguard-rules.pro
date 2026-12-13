# apksig / BouncyCastle keep the provider names reflective.
-keep class com.android.apksig.** { *; }
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# Room
-keep class app.froud.apkinject.data.history.** { *; }

# Shizuku
-keep class rikka.shizuku.** { *; }
