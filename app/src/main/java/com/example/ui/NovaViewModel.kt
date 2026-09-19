package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.db.NovaMemoryEntity
import com.example.data.repository.PrahariRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NovaViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val novaMemoryDao = database.novaMemoryDao()
    private val repository = PrahariRepository(database)

    val recentMemories: StateFlow<List<NovaMemoryEntity>> = novaMemoryDao.getRecentMemories()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val isNovaInjectionEnabled: StateFlow<Boolean> = repository.getSettingFlow("nova_injection_enabled", "false")
        .map { it.toBoolean() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    fun toggleNovaInjection(enabled: Boolean) {
        viewModelScope.launch {
            repository.saveSetting("nova_injection_enabled", enabled.toString())
        }
    }

    fun runStorageCleanup() {
        viewModelScope.launch {
            val thirtyDaysInMillis = 30L * 24 * 60 * 60 * 1000
            val thresholdTimestamp = System.currentTimeMillis() - thirtyDaysInMillis
            novaMemoryDao.deleteOldUnimportantMemories(thresholdTimestamp)
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            novaMemoryDao.deleteMemoryById(id)
        }
    }

    fun clearChatHistory(context: Context) {
        com.example.util.ChatStorageManager.clearChats(context)
    }

    fun injectMemory(text: String, source: String = "USER_DIRECT") {
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>().applicationContext
            com.example.data.NovaVectorEngine.init(context)
            val vectorArray = com.example.data.NovaVectorEngine.getEmbedding(text)
            val vectorString = vectorArray?.joinToString(",")

            val newMemory = NovaMemoryEntity(
                sourceApp = source,
                memoryCategory = "CORE_IDENTITY",
                rawContent = text,
                semanticTags = "{}",
                timestamp = System.currentTimeMillis(),
                importanceScore = 5,
                embeddingVector = vectorArray,
                embeddingData = vectorString
            )
            novaMemoryDao.insert(newMemory)
        }
    }
}

