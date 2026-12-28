# ============================================================
# General
# ============================================================
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes Exceptions
-keepattributes InnerClasses
-keepattributes EnclosingMethod
-keepattributes SourceFile,LineNumberTable

# ============================================================
# Kotlin
# ============================================================
-dontwarn kotlin.**
-keep class kotlin.Metadata { *; }

# ============================================================
# Room
# ============================================================
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-dontwarn androidx.room.paging.**

# ============================================================
# SQLCipher (net.zetetic:sqlcipher-android)
# The rules published by the library (sqlcipher/consumer-rules.pro, bundled in the AAR since
# 4.14.0). Repeated here so a dependency change cannot silently drop them: the native code
# looks classes, fields and method descriptors up by name.
# ============================================================
-keep,includedescriptorclasses class net.zetetic.database.** { *; }
-keep,includedescriptorclasses interface net.zetetic.database.** { *; }
-keepclasseswithmembernames class net.zetetic.database.** {
    native <methods>;
}
-dontwarn net.zetetic.database.**

# ============================================================
# Security Crypto / Google Tink
# ============================================================
-keep class androidx.security.crypto.** { *; }
-keep class com.google.crypto.tink.** { *; }

-dontwarn com.google.crypto.tink.**

# R8 generated missing rules
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.CheckReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.google.errorprone.annotations.RestrictedApi
-dontwarn javax.annotation.concurrent.GuardedBy

# ============================================================
# WorkManager
# ============================================================
-keep class androidx.work.** { *; }

# WorkManager recreates workers by their class name (stored in its own database) through the
# (Context, WorkerParameters) constructor. Keep the app's workers unrenamed so that work enqueued
# by one release can still be instantiated after an update that changes the obfuscation mapping.
-keep class ir.hamedan.budgetmanagement.worker.** extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# ============================================================
# Glance
# ============================================================
-keep class androidx.glance.** { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
# actionRunCallback<T>() stores T's class name in the widget's PendingIntent and recreates it by
# reflection, possibly from a widget drawn by the previous release.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }

# ============================================================
# Lottie
# ============================================================
-keep class com.airbnb.lottie.** { *; }
-dontwarn com.airbnb.lottie.**

# ============================================================
# Biometric
# ============================================================
-keep class androidx.biometric.** { *; }

# ============================================================
# FastExcel
# ============================================================
-keep class org.dhatim.fastexcel.** { *; }
-dontwarn org.dhatim.fastexcel.**

# ============================================================
# Kotlin Serialization
# ============================================================
-keep class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**

# ============================================================
# Parcelable
# ============================================================
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator CREATOR;
}

# ============================================================
# Serializable
# ============================================================
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# ============================================================
# Your Models
# ============================================================
-keep class ir.hamedan.budgetmanagement.data.local.models.** { *; }

# ============================================================
# Navigation Routes
# در بیلد ریلیز، R8 اسم کلاس‌ها رو کوتاه می‌کنه و چون تشخیص
# تب انتخاب‌شده در بات‌بار بر اساس ::class.simpleName انجام می‌شه،
# باید این کلاس‌ها از ماینیفای/آبفسکیت‌شدن مستثنی بشن وگرنه
# isSelected همیشه false برمی‌گرده.
# ============================================================
-keep class ir.hamedan.budgetmanagement.ui.navigation.** { *; }
-keepnames class ir.hamedan.budgetmanagement.ui.navigation.** { *; }

# ============================================================
# Nullable
# ============================================================
-dontwarn javax.annotation.Nullable