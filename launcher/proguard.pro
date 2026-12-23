# Modified by CELLOPOI for QuietLauncher (2026). See NOTICE for license scope.
# The rules from AOSP are located in proguard.flags file, we can just maintain Lawnchair related rules here.

# Optimization options.
-allowaccessmodification
-dontusemixedcaseclassnames
-allowaccessmodification
-keepattributes InnerClasses, *Annotation*, Signature, SourceFile, LineNumberTable

# Remove some Kotlin overhead
-processkotlinnullchecks remove

# Common rules.
-keep class android.window.** { *; }
-keep class android.view.** { *; }

-keepclassmembers class * implements android.os.Parcelable {
  public static final ** CREATOR;
}

# Lawnchair specific rules.
-keep,allowshrinking,allowoptimization class app.lawnchair.LawnchairProto$* { *; }
-keep,allowshrinking,allowoptimization class app.lawnchair.LawnchairApp { *; }
-keep,allowshrinking,allowoptimization class app.lawnchair.LawnchairLauncher { *; }
-keep,allowshrinking,allowoptimization class app.lawnchair.compatlib.** { *; }

-keepclassmembers class app.lawnchair.compatlib.** implements android.app.ActivityOptions$OnAnimationStartedListener {
    public void onAnimationStarted(...);
}

-keepclassmembers class app.lawnchair.compatlib.** implements android.app.ActivityOptions$OnAnimationFinishedListener {
    public void onAnimationFinished(...);
}

# Keep Android 17 (API 37) 2-arg IOnBackInvokedCallback.onBackStarted overload
-keepclassmembers class * extends android.window.IOnBackInvokedCallback$Stub {
    public void onBackStarted(android.window.BackMotionEvent, boolean);
}

# Keep Android 17 (API 37) IDisplayWindowListener.onDisplayAnimationsDisabledChanged callback
-keepclassmembers class * extends android.view.IDisplayWindowListener$Stub {
    public void onDisplayAnimationsDisabledChanged(int, boolean);
}

-keep,allowshrinking,allowoptimization class com.google.protobuf.Timestamp { *; }
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }

# We intentionally remove it to replace Smartspacer's widget popup with our own Launcher3 popup
-dontwarn com.skydoves.balloon.*

# This shouldn't concern us much
-dontwarn androidx.window.extensions.**
-dontwarn androidx.window.sidecar.**

# 保留桌面、设置和小组件的组件名，避免覆盖安装后旧快捷方式和小组件失效。
-keepnames class app.lawnchair.LawnchairLauncher
-keepnames class app.lawnchair.ui.preferences.PreferenceActivity
-keepnames class app.quietlauncher.workspace.LocalSearchWidget
# 设置字段名称同时用作 SharedPreferences 键。
-keep class app.quietlauncher.settings.QuietPrefs { *; }
