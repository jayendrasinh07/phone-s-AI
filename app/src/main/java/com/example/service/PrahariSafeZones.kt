package com.example.service

import android.content.Context

object PrahariSafeZones {
    const val GEOFENCE_RADIUS_METERS = 150.0f

    fun getHomeCoords(context: Context): Pair<Double, Double> {
        val prefs = context.getSharedPreferences("PrahariPrefs", Context.MODE_PRIVATE)
        return Pair(
            prefs.getFloat("HOME_LAT", 0.0f).toDouble(),
            prefs.getFloat("HOME_LNG", 0.0f).toDouble()
        )
    }

    fun getClassesCoords(context: Context): Pair<Double, Double> {
        val prefs = context.getSharedPreferences("PrahariPrefs", Context.MODE_PRIVATE)
        return Pair(
            prefs.getFloat("CLASSES_LAT", 0.0f).toDouble(),
            prefs.getFloat("CLASSES_LNG", 0.0f).toDouble()
        )
    }
}
