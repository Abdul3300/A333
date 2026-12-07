# Hardened R8/ProGuard rules for Zenvioco release builds

# Obfuscation & anti-reverse-engineering hardening
-repackageclasses 'z'
-allowaccessmodification
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Strip verbose/debug/info logs from release APKs
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Preserve @Keep annotated Firestore models and their zero-arg constructors/fields
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class com.example.data.** {
    public <init>(...);
    public *** get*(...);
    public *** set*(...);
    private <fields>;
}

# Preserve Firebase Firestore, Auth, AI Logic & App Check reflection metadata
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }
-dontwarn com.google.errorprone.annotations.**
