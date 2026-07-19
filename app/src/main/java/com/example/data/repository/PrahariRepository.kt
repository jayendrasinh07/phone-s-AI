package com.example.data.repository

import com.example.data.db.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class PrahariRepository(private val database: AppDatabase) {
    private val notificationDao = database.notificationDao()
    private val intruderLogDao = database.intruderLogDao()
    private val faceEmbeddingDao = database.faceEmbeddingDao()
    private val settingDao = database.settingDao()
    private val faceAuthLogDao = database.faceAuthLogDao()

    val allNotifications: Flow<List<NotificationEntity>> = notificationDao.getAllNotifications()
    val privateNotifications: Flow<List<NotificationEntity>> = notificationDao.getPrivateNotifications()
    val importantNotifications: Flow<List<NotificationEntity>> = notificationDao.getImportantNotifications()
    val notificationCount: Flow<Int> = notificationDao.getCount()

    val allIntruderLogs: Flow<List<IntruderEntity>> = intruderLogDao.getAllLogs()
    val allFaceAuthLogs: Flow<List<FaceAuthLogEntity>> = faceAuthLogDao.getAllLogs()

    suspend fun insertNotification(notification: NotificationEntity) = withContext(Dispatchers.IO) {
        notificationDao.insert(notification)
    }

    suspend fun deleteNotificationById(id: Long) = withContext(Dispatchers.IO) {
        notificationDao.deleteById(id)
    }

    suspend fun clearAllNotifications() = withContext(Dispatchers.IO) {
        notificationDao.deleteAll()
    }

    suspend fun insertIntruderLog(log: IntruderEntity): Long = withContext(Dispatchers.IO) {
        intruderLogDao.insert(log)
    }

    suspend fun updateIntruderLog(log: IntruderEntity) = withContext(Dispatchers.IO) {
        intruderLogDao.update(log)
    }

    suspend fun deleteIntruderLogById(id: Long) = withContext(Dispatchers.IO) {
        intruderLogDao.deleteById(id)
    }

    suspend fun clearAllIntruderLogs() = withContext(Dispatchers.IO) {
        intruderLogDao.deleteAll()
    }

    suspend fun getEmbeddings(label: String): List<FaceEmbeddingEntity> = withContext(Dispatchers.IO) {
        faceEmbeddingDao.getEmbeddingsByLabel(label)
    }

    suspend fun insertFaceEmbedding(embedding: FaceEmbeddingEntity) = withContext(Dispatchers.IO) {
        faceEmbeddingDao.insert(embedding)
    }

    suspend fun clearFaceEmbeddings(label: String) = withContext(Dispatchers.IO) {
        faceEmbeddingDao.deleteByLabel(label)
    }

    suspend fun clearAllFaceEmbeddings() = withContext(Dispatchers.IO) {
        faceEmbeddingDao.deleteAll()
    }

    suspend fun saveSetting(key: String, value: String) = withContext(Dispatchers.IO) {
        settingDao.insert(SettingEntity(key, value))
    }

    suspend fun getSetting(key: String, defaultValue: String): String = withContext(Dispatchers.IO) {
        settingDao.getSetting(key)?.value ?: defaultValue
    }

    suspend fun insertFaceAuthLog(log: FaceAuthLogEntity): Long = withContext(Dispatchers.IO) {
        faceAuthLogDao.insert(log)
    }

    suspend fun deleteFaceAuthLogById(id: Long) = withContext(Dispatchers.IO) {
        faceAuthLogDao.deleteById(id)
    }

    suspend fun clearAllFaceAuthLogs() = withContext(Dispatchers.IO) {
        faceAuthLogDao.deleteAll()
    }
}
