package com.dpouya.messages.ml

import android.content.Context
import org.json.JSONObject
import kotlin.collections.iterator
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

data class SpamPrediction(
    val label: String,       // "spam" or "ham"
    val spamProbability: Double,
    val confidence: Double,
    val isSpam: Boolean
)

class SpamClassifier private constructor(
    private val vocabulary: Map<String, Int>,
    private val idf: DoubleArray,
    private val featureLogProb: Array<DoubleArray>,
    private val classLogPrior: DoubleArray,
    private val labels: List<String>,
    private val spamThreshold: Double
) {
    fun predict(message: String): SpamPrediction {
        val tokens = TextPreprocessor.tokenize(message)
        val counts = HashMap<String, Int>()

        // Match TfidfVectorizer's word + bigram feature generation.
        for (i in tokens.indices) {
            counts[tokens[i]] = (counts[tokens[i]] ?: 0) + 1
            if (i > 0) {
                val bigram = tokens[i - 1] + " " + tokens[i]
                counts[bigram] = (counts[bigram] ?: 0) + 1
            }
        }

        // Match sublinear_tf=True and norm="l2".
        val weighted = ArrayList<Pair<Int, Double>>()
        var normSquared = 0.0
        for ((token, count) in counts) {
            val index = vocabulary[token] ?: continue
            val value = (1.0 + ln(count.toDouble())) * idf[index]
            weighted.add(index to value)
            normSquared += value * value
        }

        val norm = sqrt(normSquared)
        val scores = DoubleArray(labels.size) { classLogPrior[it] }

        if (norm > 0.0) {
            for ((featureIndex, value) in weighted) {
                val normalizedValue = value / norm
                for (classIndex in labels.indices) {
                    scores[classIndex] += normalizedValue *
                        featureLogProb[classIndex][featureIndex]
                }
            }
        }

        // Stable softmax over the two class scores.
        val maxScore = scores.maxOrNull() ?: 0.0
        val exps = DoubleArray(scores.size) { exp(scores[it] - maxScore) }
        val sum = exps.sum().coerceAtLeast(1e-12)
        val probabilities = DoubleArray(scores.size) { exps[it] / sum }

        val spamIndex = labels.indexOf("spam")
        val hamIndex = labels.indexOf("ham")
        require(spamIndex >= 0 && hamIndex >= 0) {
            "Model must contain 'ham' and 'spam' labels"
        }

        val spamProbability = probabilities[spamIndex]
        val predictedIndex = if (spamProbability >= spamThreshold) spamIndex else hamIndex
        val confidence = probabilities[predictedIndex]

        return SpamPrediction(
            label = labels[predictedIndex],
            spamProbability = spamProbability,
            confidence = confidence,
            isSpam = predictedIndex == spamIndex
        )
    }

    companion object {
        fun fromAssets(
            context: Context,
            assetName: String = "classifier.json"
        ): SpamClassifier {
            val jsonText = context.assets.open(assetName)
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(jsonText)

            require(root.optInt("formatVersion") == 1) {
                "Unsupported classifier model format"
            }

            val vocabularyArray = root.getJSONArray("vocabulary")
            val vocabulary = HashMap<String, Int>(vocabularyArray.length())
            for (i in 0 until vocabularyArray.length()) {
                val token = vocabularyArray.getString(i)
                if (token.isNotEmpty()) vocabulary[token] = i
            }

            val idfJson = root.getJSONArray("idf")
            val idf = DoubleArray(idfJson.length()) { idfJson.getDouble(it) }

            val featureJson = root.getJSONArray("featureLogProb")
            val featureLogProb = Array(featureJson.length()) { row ->
                val rowJson = featureJson.getJSONArray(row)
                DoubleArray(rowJson.length()) { col -> rowJson.getDouble(col) }
            }

            val priorJson = root.getJSONArray("classLogPrior")
            val priors = DoubleArray(priorJson.length()) { priorJson.getDouble(it) }

            val labelsJson = root.getJSONArray("labels")
            val labels = List(labelsJson.length()) { labelsJson.getString(it) }

            require(idf.size == vocabularyArray.length())
            require(featureLogProb.size == labels.size)
            require(featureLogProb.all { it.size == idf.size })
            require(priors.size == labels.size)

            return SpamClassifier(
                vocabulary = vocabulary,
                idf = idf,
                featureLogProb = featureLogProb,
                classLogPrior = priors,
                labels = labels,
                spamThreshold = root.optDouble("spamThreshold", 0.90)
                    .coerceIn(0.50, 0.999)
            )
        }
    }
}
