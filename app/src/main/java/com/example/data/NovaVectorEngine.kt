package com.example.data

import android.content.Context
import android.net.Uri
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.text.textembedder.TextEmbedder
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.sqrt

object NovaVectorEngine {
    private var textEmbedder: TextEmbedder? = null

    fun isModelLoaded(): Boolean {
        return textEmbedder != null
    }

    fun isModelLoaded(context: Context): Boolean {
        if (textEmbedder != null) return true
        val internalFile = File(context.filesDir, "text_embedder.tflite")
        return internalFile.exists()
    }

    // 1. Initialize the Engine using ByteBuffer for internal storage files
    fun init(context: Context) {
        if (textEmbedder != null) return
        try {
            val internalFile = File(context.filesDir, "text_embedder.tflite")
            val baseOptionsBuilder = BaseOptions.builder()

            if (internalFile.exists()) {
                val fileInputStream = FileInputStream(internalFile)
                val fileChannel = fileInputStream.channel
                val mappedByteBuffer: ByteBuffer = fileChannel.map(FileChannel.MapMode.READ_ONLY, 0, fileChannel.size())
                baseOptionsBuilder.setModelAssetBuffer(mappedByteBuffer)
            } else {
                baseOptionsBuilder.setModelAssetPath("text_embedder.tflite")
            }

            val baseOptions = baseOptionsBuilder.build()
            val options = TextEmbedder.TextEmbedderOptions.builder()
                .setBaseOptions(baseOptions)
                .build()

            textEmbedder = TextEmbedder.createFromOptions(context, options)
        } catch (e: Exception) {
            e.printStackTrace()
            textEmbedder = null
        }
    }

    // Function called when user picks a file from phone storage
    fun importModelFromFile(context: Context, uri: Uri): Boolean {
        return try {
            val destFile = File(context.filesDir, "text_embedder.tflite")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            textEmbedder = null
            init(context)
            textEmbedder != null
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // 2. Convert Text to Vector (384-D or similar)
    fun getEmbedding(text: String): FloatArray? {
        if (text.isBlank() || textEmbedder == null) return null
        return try {
            val result = textEmbedder?.embed(text)
            result?.embeddingResult()?.embeddings()?.firstOrNull()?.floatEmbedding()
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // 3. Mathematical Meaning Comparison (Closer to 1.0 means exact match)
    fun cosineSimilarity(vectorA: FloatArray, vectorB: FloatArray): Float {
        var dotProduct = 0f
        var normA = 0f
        var normB = 0f
        for (i in vectorA.indices) {
            dotProduct += vectorA[i] * vectorB[i]
            normA += vectorA[i] * vectorA[i]
            normB += vectorB[i] * vectorB[i]
        }
        return if (normA == 0f || normB == 0f) 0f else (dotProduct / (sqrt(normA) * sqrt(normB)))
    }
}
