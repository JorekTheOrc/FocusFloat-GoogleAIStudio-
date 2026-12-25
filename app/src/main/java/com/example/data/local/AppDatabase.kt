package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PresetEntity::class,
        SessionHistoryEntity::class,
        TagHistoryEntity::class,
        TitleColorEntity::class,
        ActivityScheduleEntity::class,
        DailyGoalItemEntity::class,
        ScheduledSessionEntity::class,
    ],
    version = 10,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao
    abstract fun sessionHistoryDao(): SessionHistoryDao
    abstract fun tagHistoryDao(): TagHistoryDao
    abstract fun titleColorDao(): TitleColorDao
    abstract fun activityScheduleDao(): ActivityScheduleDao
    abstract fun dailyGoalItemDao(): DailyGoalItemDao
    abstract fun scheduledSessionDao(): ScheduledSessionDao

    companion object {
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE session_history ADD COLUMN plannedEndTimeMillis INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `title_colors` (
                        `normalizedTitle` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `colorArgb` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`normalizedTitle`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN breakEnabled INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `activity_schedules` (
                        `normalizedTitle` TEXT NOT NULL,
                        `displayTitle` TEXT NOT NULL,
                        `preferredHour` INTEGER,
                        `preferredMinute` INTEGER NOT NULL,
                        `snoozedUntilMillis` INTEGER NOT NULL,
                        `dismissedDateKey` TEXT,
                        `lastNotifiedDateKey` TEXT,
                        `defaultWorkMinutes` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`normalizedTitle`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN purpose TEXT NOT NULL DEFAULT 'PRODUCTIVE'"
                )
                db.execSQL(
                    "ALTER TABLE session_history ADD COLUMN purpose TEXT NOT NULL DEFAULT 'PRODUCTIVE'"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_goal_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `normalizedTitle` TEXT NOT NULL,
                        `displayTitle` TEXT NOT NULL,
                        `targetMinutes` INTEGER NOT NULL,
                        `presetId` INTEGER,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN deletedAtMillis INTEGER DEFAULT NULL"
                )
                db.execSQL(
                    "ALTER TABLE session_history ADD COLUMN deletedAtMillis INTEGER DEFAULT NULL"
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `scheduled_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `purpose` TEXT NOT NULL,
                        `timingMode` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `startMinuteOfDay` INTEGER NOT NULL,
                        `endMinuteOfDay` INTEGER NOT NULL,
                        `stopwatchAlertMinutes` INTEGER NOT NULL,
                        `breakMinutes` INTEGER NOT NULL,
                        `breakEnabled` INTEGER NOT NULL,
                        `repeatType` TEXT NOT NULL,
                        `weekdaysMask` INTEGER NOT NULL,
                        `autoStartWithOverlay` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `lastTriggeredDateKey` TEXT,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE session_history ADD COLUMN pauseIntervals TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "focus_float.db",
                )
                    .addMigrations(
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
