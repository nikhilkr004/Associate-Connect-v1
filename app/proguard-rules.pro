# DataBinding Rules
-keep class androidx.databinding.** { *; }
-dontwarn androidx.databinding.**

# Keep data binding classes
-keep class * extends androidx.databinding.DataBinderMapper {
    public *;
}

# CurvedBottomNavigation
-keep class com.qamar.curvedbottomnaviagtion.** { *; }
-dontwarn com.qamar.curvedbottomnaviagtion.**