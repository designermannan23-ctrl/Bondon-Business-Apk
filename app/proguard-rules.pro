# Add project specific ProGuard rules here.
# Preserves stack traces for Crash/Log diagnosis while obfuscating
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Required annotations & Kotlin metadata
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions
-keep class kotlin.Metadata { *; }

# Preserve @Keep annotated classes and members
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve all Firestore models, enums, and @DocumentId/@ServerTimestamp/@IgnoreExtraProperties fields
-keep class com.example.data.model.** { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.Exclude <fields>;
    @com.google.firebase.firestore.Exclude <methods>;
}
-keepclassmembers enum com.example.data.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public static kotlin.enums.EnumEntries getEntries();
}

# Preserve core utilities, PDF/Excel/Print exporter, and FCM service
-keep class com.example.BondhonApp { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.export.** { *; }
-keep class com.example.fcm.** { *; }
-keep class com.example.core.** { *; }
-keep class com.example.data.repository.** { *; }
-keep class com.example.ui.state.** { *; }

# Firebase SDKs (Auth, Firestore, Functions, Messaging, App Check Play Integrity)
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**
-keep class com.google.android.play.core.** { *; }
-dontwarn com.google.android.play.core.**

# Google Sign-In & Jetpack Credential Manager
-keep class androidx.credentials.** { *; }
-dontwarn androidx.credentials.**
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.android.libraries.identity.googleid.**

# AndroidX FileProvider, Print & Graphics
-keep class androidx.core.content.FileProvider { *; }
-keep class android.print.** { *; }

# Coroutines & Coil
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
-dontwarn coil.**
