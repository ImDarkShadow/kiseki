# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /usr/local/Cellar/android-sdk/24.3.3/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.

# React Native
-keep class com.facebook.react.** { *; }
-keepclassmembers class * extends com.facebook.react.bridge.NativeModule {
    @com.facebook.react.bridge.ReactMethod *;
}

# Bouncy Castle (Argon2id KDF)
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# AndroidX Biometric
-keep class androidx.biometric.** { *; }

# op-sqlite (SQLCipher)
-keep class com.op.** { *; }
-keep class com.opsqlite.** { *; }

# react-native-aes-crypto
-keep class com.tectiv3.aes.** { *; }

# react-native-fs
-keep class com.rnfs.** { *; }

# App native modules
-keep class com.kiseki.app.** { *; }
