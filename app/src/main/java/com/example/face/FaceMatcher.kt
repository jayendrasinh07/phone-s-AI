package com.example.face

import com.example.data.db.FaceEmbeddingEntity
import kotlin.math.sqrt

object FaceMatcher {
    /**
     * Calculates the cosine similarity between two float arrays.
     */
    fun calculateCosineSimilarity(vectorA: FloatArray, vectorB: FloatArray): Float {
        if (vectorA.size != vectorB.size || vectorA.isEmpty()) return 0f
        var dotProduct = 0f
        var normA = 0f
        var normB = 0f
        for (i in vectorA.indices) {
            dotProduct += vectorA[i] * vectorB[i]
            normA += vectorA[i] * vectorA[i]
            normB += vectorB[i] * vectorB[i]
        }
        val denom = sqrt(normA.toDouble()) * sqrt(normB.toDouble())
        return if (denom == 0.0) 0f else (dotProduct / denom).toFloat()
    }

    /**
     * Compares an input embedding against stored database templates.
     */
    fun isMatch(
        embedding: FloatArray,
        storedEmbeddings: List<FaceEmbeddingEntity>,
        threshold: Float = 0.75f
    ): MatchResult {
        if (storedEmbeddings.isEmpty()) {
            return MatchResult(false, 0f, isNoOwnerEnrolled = true)
        }

        var maxSimilarity = -1f
        for (stored in storedEmbeddings) {
            val storedVector = stringToFloatArray(stored.embeddingString)
            val similarity = calculateCosineSimilarity(embedding, storedVector)
            if (similarity > maxSimilarity) {
                maxSimilarity = similarity
            }
        }

        return MatchResult(
            isMatch = maxSimilarity >= threshold,
            confidence = maxSimilarity,
            isNoOwnerEnrolled = false
        )
    }

    fun floatArrayToString(array: FloatArray): String {
        return array.joinToString(",")
    }

    fun stringToFloatArray(str: String): FloatArray {
        if (str.isEmpty()) return FloatArray(0)
        return try {
            str.split(",").map { it.toFloat() }.toFloatArray()
        } catch (e: Exception) {
            FloatArray(0)
        }
    }
}

data class MatchResult(
    val isMatch: Boolean,
    val confidence: Float,
    val isNoOwnerEnrolled: Boolean = false
)
