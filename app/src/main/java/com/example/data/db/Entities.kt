package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val title: String,
    val text: String,
    val timestamp: Long,
    val isPrivate: Boolean,
    val isImportant: Boolean,
    val sender: String
)

@Entity(tableName = "intruder_logs")
data class IntruderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val photoPath: String?, // local file path to the intruder photo
    val isConfirmedNotYou: Boolean = false // user annotation for the security event
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String
)

data class ContactPolicy(
    val allowWhatsApp: Boolean = true,
    val allowSms: Boolean = false,
    val canSeeLocation: Boolean = false,
    val canSeeDeviceStatus: Boolean = false,
    val isVip: Boolean = false,
    val customContext: String = ""
)

@Entity(tableName = "trusted_contacts")
data class TrustedContactEntity(
    @PrimaryKey val phoneNumber: String, // Clean/normalized phone number
    val name: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isVip: Boolean = false,
    val canSeeLocation: Boolean = false,
    val canSeeDeviceStatus: Boolean = false,
    val customContext: String = "",
    val allowWhatsApp: Boolean = true,
    val allowSms: Boolean = false,
    val allowRemoteCommands: Boolean = false,
    val allowFlashlight: Boolean = false,
    val allowVolume: Boolean = false,
    val allowNetworkToggles: Boolean = false,
    val isCameraConsentGranted: Boolean = false
)

