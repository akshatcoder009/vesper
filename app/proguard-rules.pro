# AAPT2 automatically keeps Manifest-declared components (MainActivity, LockActivity,
# AppLockApplication, AppLockMonitorService, AppLockAccessibilityService, BootReceiver).
# Allowing R8 to shrink, inline, and merge all internal Compose & UI classes cuts DEX size
# and improves cold-start & animation frame times.

-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.CheckReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.google.errorprone.annotations.RestrictedApi
-dontwarn javax.annotation.Nullable
-dontwarn javax.annotation.concurrent.GuardedBy
