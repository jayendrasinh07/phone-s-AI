package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RemoveFaceDataMigrationTest {
    @Test
    fun upgradeRemovesBiometricsAndPreservesPersonalData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "remove-face-migration-test"
        context.deleteDatabase(name)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(12) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE notifications (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, packageName TEXT NOT NULL, title TEXT NOT NULL, text TEXT NOT NULL, timestamp INTEGER NOT NULL, isPrivate INTEGER NOT NULL, isImportant INTEGER NOT NULL, sender TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE intruder_logs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, timestamp INTEGER NOT NULL, photoPath TEXT, isConfirmedNotYou INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE settings (`key` TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE trusted_contacts (phoneNumber TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, timestamp INTEGER NOT NULL, isVip INTEGER NOT NULL, canSeeLocation INTEGER NOT NULL, canSeeDeviceStatus INTEGER NOT NULL, customContext TEXT NOT NULL, allowWhatsApp INTEGER NOT NULL, allowSms INTEGER NOT NULL, allowRemoteCommands INTEGER NOT NULL, allowFlashlight INTEGER NOT NULL, allowVolume INTEGER NOT NULL, allowNetworkToggles INTEGER NOT NULL, isCameraConsentGranted INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE nova_memory_vault (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, sourceApp TEXT NOT NULL, memoryCategory TEXT NOT NULL, rawContent TEXT NOT NULL, semanticTags TEXT NOT NULL, timestamp INTEGER NOT NULL, importanceScore INTEGER NOT NULL, embeddingVector TEXT, embedding_data TEXT)")
                        db.execSQL("CREATE TABLE face_embeddings (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, label TEXT NOT NULL, embeddingString TEXT NOT NULL, timestamp INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE face_auth_logs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, timestamp INTEGER NOT NULL, status TEXT NOT NULL, details TEXT NOT NULL, isOwnerMatched INTEGER NOT NULL)")
                        db.execSQL("INSERT INTO face_embeddings VALUES (1, 'owner', '0.1,0.2', 1)")
                        db.execSQL("INSERT INTO face_auth_logs VALUES (1, 1, 'matched', 'old log', 1)")
                        db.execSQL("INSERT INTO settings VALUES ('confidence_threshold', '0.75'), ('voice_mfa_enabled', 'true'), ('voice_mfa_passphrase', 'old phrase'), ('bedtime_time', '22:30')")
                        db.execSQL("INSERT INTO notifications VALUES (1, 'test.app', 'Title', 'Keep this message', 1, 1, 0, 'Friend')")
                        db.execSQL("INSERT INTO trusted_contacts VALUES ('123', 'Friend', 1, 0, 0, 0, '', 1, 0, 0, 0, 0, 0, 0)")
                        db.execSQL("INSERT INTO nova_memory_vault VALUES (1, 'USER_DIRECT', 'CORE_IDENTITY', 'Keep this memory', '{}', 1, 5, '0.1,0.2', '0.1,0.2')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build()
        )
        helper.writableDatabase
        helper.close()

        val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_12_13)
            .allowMainThreadQueries()
            .build()
        try {
            // Opening runs the migration and Room's full destination-schema validation.
            val db = room.openHelper.writableDatabase
            assertEquals(13, db.version)
            db.query("SELECT name FROM sqlite_master WHERE name IN ('face_embeddings', 'face_auth_logs')").use {
                assertFalse(it.moveToFirst())
            }
            db.query("SELECT `key`, value FROM settings").use {
                assertEquals(1, it.count)
                it.moveToFirst()
                assertEquals("bedtime_time", it.getString(0))
                assertEquals("22:30", it.getString(1))
            }
            for ((table, column, expected) in listOf(
                Triple("notifications", "text", "Keep this message"),
                Triple("trusted_contacts", "name", "Friend"),
                Triple("nova_memory_vault", "rawContent", "Keep this memory")
            )) {
                db.query("SELECT $column FROM $table").use {
                    assertEquals(1, it.count)
                    it.moveToFirst()
                    assertEquals(expected, it.getString(0))
                }
            }
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }
}
