package com.example.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun getAllNotifications(): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications WHERE isPrivate = 1 ORDER BY timestamp DESC")
    fun getPrivateNotifications(): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications WHERE isImportant = 1 ORDER BY timestamp DESC")
    fun getImportantNotifications(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications")
    fun getCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(notification: NotificationEntity)

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notifications")
    suspend fun deleteAll()
}

@Dao
interface IntruderLogDao {
    @Query("SELECT * FROM intruder_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<IntruderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: IntruderEntity) : Long

    @Update
    suspend fun update(log: IntruderEntity)

    @Query("DELETE FROM intruder_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM intruder_logs")
    suspend fun deleteAll()
}

@Dao
interface FaceEmbeddingDao {
    @Query("SELECT * FROM face_embeddings WHERE label = :label")
    suspend fun getEmbeddingsByLabel(label: String): List<FaceEmbeddingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(embedding: FaceEmbeddingEntity)

    @Query("DELETE FROM face_embeddings WHERE label = :label")
    suspend fun deleteByLabel(label: String)

    @Query("DELETE FROM face_embeddings")
    suspend fun deleteAll()
}

@Dao
interface SettingDao {
    @Query("SELECT * FROM settings WHERE `key` = :key")
    suspend fun getSetting(key: String): SettingEntity?

    @Query("SELECT * FROM settings WHERE `key` = :key")
    fun getSettingFlow(key: String): Flow<SettingEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(setting: SettingEntity)

    @Query("DELETE FROM settings WHERE `key` = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface FaceAuthLogDao {
    @Query("SELECT * FROM face_auth_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<FaceAuthLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: FaceAuthLogEntity): Long

    @Query("DELETE FROM face_auth_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM face_auth_logs")
    suspend fun deleteAll()
}

@Dao
interface TrustedContactDao {
    @Query("SELECT * FROM trusted_contacts ORDER BY timestamp DESC")
    fun getAllContacts(): Flow<List<TrustedContactEntity>>

    @Query("SELECT * FROM trusted_contacts")
    suspend fun getContactsList(): List<TrustedContactEntity>

    @Query("SELECT * FROM trusted_contacts WHERE phoneNumber = :phoneNumber LIMIT 1")
    suspend fun getContactByNumber(phoneNumber: String): TrustedContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contact: TrustedContactEntity)

    @Query("DELETE FROM trusted_contacts WHERE phoneNumber = :phoneNumber")
    suspend fun deleteByNumber(phoneNumber: String)

    @Query("DELETE FROM trusted_contacts")
    suspend fun deleteAll()
}

