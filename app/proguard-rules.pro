# Keep enum names and valueOf/values for Room Converters, DataStore, and BackupCodec
-keepclassmembers enum com.example.data.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Room generated database implementation and entities
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep @androidx.room.Entity class com.example.data.local.** { *; }

# Keep Android entry points and components
-keep public class com.example.FocusFloatApplication
-keep public class com.example.MainActivity
-keep public class com.example.service.TimerForegroundService
-keep public class com.example.service.ScreenActivityAccessibilityService
-keep public class com.example.service.TypicalActivityReminderReceiver
-keep public class com.example.service.ScheduledSessionReceiver

# Keep line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
