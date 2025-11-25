# Add project specific ProGuard rules here.

# ========== BASIC KEEP RULES ==========
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes *Annotation*

# ========== KOTLIN ==========
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.**

# ========== ESSENTIAL LIBRARIES ==========
# Agora SDK
-keep class io.agora.** { *; }
-dontwarn io.agora.**

# Firebase
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# AndroidX
-keep class androidx.** { *; }
-dontwarn androidx.**

# Material Components
-keep class com.google.android.material.** { *; }

# ========== APP SPECIFIC ==========
# Keep your app classes
-keep class com.example.associateconnect.** { *; }

# Keep data classes with constructors
-keepclassmembers class * {
    public <init>(...);
}

# Keep Parcelable
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# Keep View Binding
-keep class * extends androidx.viewbinding.ViewBinding {
    *;
}

# ========== REMOVE LOGGING ==========
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
}