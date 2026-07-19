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
    val isConfirmedNotYou: Boolean = false // to let users confirm "not owner" to improve the model
)

@Entity(tableName = "face_embeddings")
data class FaceEmbeddingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String, // "owner"
    val embeddingString: String, // comma-separated floats representing 128/192-d vectors
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String
)

@Entity(tableName = "face_auth_logs")
data class FaceAuthLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val status: String,
    val details: String,
    val isOwnerMatched: Boolean
)

