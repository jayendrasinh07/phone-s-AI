package com.example.data.repository

import android.content.Context
import com.example.data.DebugLogManager
import com.example.data.db.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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

    fun getSettingFlow(key: String, defaultValue: String): Flow<String> {
        return settingDao.getSettingFlow(key).map { it?.value ?: defaultValue }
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

    // --- Trusted Contacts (Agentic Bot Whitelist) ---
    private val trustedContactDao = database.trustedContactDao()

    val allTrustedContacts: Flow<List<TrustedContactEntity>> = trustedContactDao.getAllContacts()

    suspend fun insertTrustedContact(contact: TrustedContactEntity) = withContext(Dispatchers.IO) {
        trustedContactDao.insert(contact)
    }

    suspend fun deleteTrustedContactByNumber(phoneNumber: String) = withContext(Dispatchers.IO) {
        trustedContactDao.deleteByNumber(phoneNumber)
    }

    suspend fun clearAllTrustedContacts() = withContext(Dispatchers.IO) {
        trustedContactDao.deleteAll()
    }

    suspend fun isNumberWhitelisted(phoneNumber: String): Boolean = withContext(Dispatchers.IO) {
        val normNumber = normalizePhoneNumber(phoneNumber)
        if (normNumber.isEmpty()) return@withContext false
        val contacts = trustedContactDao.getContactsList()
        contacts.any { 
            val normDbNumber = normalizePhoneNumber(it.phoneNumber)
            normDbNumber == normNumber || 
            (normNumber.length >= 10 && normDbNumber.endsWith(normNumber.takeLast(10))) || 
            (normDbNumber.length >= 10 && normNumber.endsWith(normDbNumber.takeLast(10)))
        }
    }

    suspend fun isSenderWhitelisted(sender: String): Boolean = withContext(Dispatchers.IO) {
        if (sender.isBlank()) return@withContext false
        val contacts = trustedContactDao.getContactsList()
        val cleanSender = sender.trim().lowercase()
        val normSenderNumber = normalizePhoneNumber(sender)
        contacts.any { contact ->
            val contactName = contact.name.trim().lowercase()
            val normContactNumber = normalizePhoneNumber(contact.phoneNumber)
            contactName == cleanSender ||
            (normSenderNumber.isNotEmpty() && normContactNumber.isNotEmpty() && (
                normContactNumber == normSenderNumber ||
                (normSenderNumber.length >= 10 && normContactNumber.endsWith(normSenderNumber.takeLast(10))) ||
                (normContactNumber.length >= 10 && normSenderNumber.endsWith(normContactNumber.takeLast(10)))
            ))
        }
    }

    suspend fun getMatchingContact(sender: String): TrustedContactEntity? = withContext(Dispatchers.IO) {
        if (sender.isBlank()) return@withContext null
        val contacts = trustedContactDao.getContactsList()
        val cleanSender = sender.trim().lowercase()
        val normSenderNumber = normalizePhoneNumber(sender)
        contacts.find { contact ->
            val contactName = contact.name.trim().lowercase()
            val normContactNumber = normalizePhoneNumber(contact.phoneNumber)
            contactName == cleanSender ||
            (normSenderNumber.isNotEmpty() && normContactNumber.isNotEmpty() && (
                normContactNumber == normSenderNumber ||
                (normSenderNumber.length >= 10 && normContactNumber.endsWith(normSenderNumber.takeLast(10))) ||
                (normContactNumber.length >= 10 && normSenderNumber.endsWith(normContactNumber.takeLast(10)))
            ))
        }
    }

    suspend fun resolvePhoneNumber(context: Context, sender: String): String = withContext(Dispatchers.IO) {
        if (sender.isBlank()) return@withContext ""

        // 1. Direct matched contact in Room DB
        val matchedContact = getMatchingContact(sender)
        if (matchedContact != null && matchedContact.phoneNumber.isNotBlank()) {
            return@withContext matchedContact.phoneNumber
        }

        // 2. If sender string itself contains phone digits (>= 7 digits)
        val digits = sender.replace(Regex("[^0-9]"), "")
        if (digits.length >= 7) {
            return@withContext sender
        }

        // 3. System ContactsContract lookup if name was provided in notification
        try {
            if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                val cursor = context.contentResolver.query(
                    android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                    arrayOf("%$sender%"),
                    null
                )
                if (cursor != null) {
                    try {
                        if (cursor.moveToFirst()) {
                            val numberIdx = cursor.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER)
                            if (numberIdx >= 0) {
                                val foundNumber = cursor.getString(numberIdx)
                                if (!foundNumber.isNullOrBlank()) {
                                    return@withContext foundNumber
                                }
                            }
                        }
                    } finally {
                        cursor.close()
                    }
                }
            }
        } catch (e: Exception) {
            DebugLogManager.log(context, "[SYS-TRACE] ContactsContract query error: ${e.message}")
        }

        return@withContext sender
    }

    fun normalizePhoneNumber(number: String): String {
        if (number.isBlank()) return ""
        var digits = number.replace(Regex("[^0-9]"), "")
        if (digits.startsWith("91") && digits.length == 12) {
            digits = digits.substring(2)
        } else if (digits.startsWith("0") && digits.length == 11) {
            digits = digits.substring(1)
        } else if (digits.length > 10) {
            digits = digits.takeLast(10)
        }
        return digits
    }

    fun isAutomatedSystemMessage(text: String): Boolean {
        if (text.isBlank()) return false
        val spamKeywords = listOf(
            // Telecom/System
            "dear customer",
            "missed call from",
            "available to take calls",
            "is now reachable",
            "team jio",
            "airtel",
            "vi care",
            // Financial/Banking
            "otp",
            "verification code",
            "credited",
            "debited",
            "a/c",
            "account holder",
            "available balance",
            "upi pin",
            "transaction",
            "txn",
            "sbi",
            "hdfc",
            "icici",
            // Delivery/E-commerce
            "out for delivery",
            "order shipped",
            "delivery partner",
            "swiggy",
            "zomato",
            "amazon",
            "flipkart",
            "otp to share"
        )
        return spamKeywords.any { text.contains(it, ignoreCase = true) }
    }
}
