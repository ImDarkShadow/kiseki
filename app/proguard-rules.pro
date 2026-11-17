# Kiseki (LifeVault) ProGuard / R8 Rules

# SQLCipher native and Java bindings
-keep class net.zetetic.database.sqlcipher.** { *; }
-dontwarn net.zetetic.database.sqlcipher.**

# Bouncy Castle (Argon2id KDF & Crypto primitives)
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# AndroidX Biometric
-keep class androidx.biometric.** { *; }

# Domain models (keep data classes and enum entries intact)
-keep class com.kiseki.app.domain.model.** { *; }

# Coil image loading
-keep class coil.** { *; }
-dontwarn coil.**
