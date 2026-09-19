package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        NotificationEntity::class,
        IntruderEntity::class,
        FaceEmbeddingEntity::class,
        SettingEntity::class,
        FaceAuthLogEntity::class,
        TrustedContactEntity::class,
        NovaMemoryEntity::class
    ],
    version = 12,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun notificationDao(): NotificationDao
    abstract fun intruderLogDao(): IntruderLogDao
    abstract fun faceEmbeddingDao(): FaceEmbeddingDao
    abstract fun settingDao(): SettingDao
    abstract fun faceAuthLogDao(): FaceAuthLogDao
    abstract fun trustedContactDao(): TrustedContactDao
    abstract fun novaMemoryDao(): NovaMemoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trusted_contacts ADD COLUMN allowWhatsApp INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE trusted_contacts ADD COLUMN allowSms INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `nova_memory_vault` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sourceApp` TEXT NOT NULL,
                        `memoryCategory` TEXT NOT NULL,
                        `rawContent` TEXT NOT NULL,
                        `semanticTags` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `importanceScore` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE nova_memory_vault ADD COLUMN embeddingVector TEXT")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE nova_memory_vault ADD COLUMN embedding_data TEXT")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trusted_contacts ADD COLUMN allowRemoteCommands INTEGER NOT NULL DEFAULT 0")
            }
        }
        
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trusted_contacts ADD COLUMN allowFlashlight INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trusted_contacts ADD COLUMN allowVolume INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trusted_contacts ADD COLUMN allowNetworkToggles INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trusted_contacts ADD COLUMN isCameraConsentGranted INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "prahari_database"
                )
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
