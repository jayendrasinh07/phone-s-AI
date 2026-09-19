package com.example.data.db

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromFloatArray(array: FloatArray?): String? {
        return array?.joinToString(",")
    }

    @TypeConverter
    fun toFloatArray(data: String?): FloatArray? {
        if (data.isNullOrEmpty()) return null
        return try {
            data.split(",").mapNotNull { it.trim().toFloatOrNull() }.toFloatArray()
        } catch (e: Exception) {
            null
        }
    }
}
