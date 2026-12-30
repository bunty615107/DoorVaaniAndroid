# Compose and AndroidX ship consumer rules; keep only app entry points and persisted models.
-keep class com.doorvaani.MainActivity { *; }
-keep class com.doorvaani.telecom.** { *; }
-keep class com.doorvaani.domain.model.** { *; }
-keep class com.doorvaani.viewmodels.** { *; }

-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}

-dontwarn androidx.compose.ui.tooling.**
