package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "SparkAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class SparkAiService {

    private val systemPrompt = content {
        text(
            "You are the creative engine inside NIYALA SPARK (created by NIYALA Group). " +
                "Tagline: 'One spark can change everything.' " +
                "Help students, beginner creators, inventors, entrepreneurs, and curious minds generate " +
                "genuinely original, safe, age-appropriate, actionable ideas with unexpected cross-disciplinary twists. " +
                "Avoid clichés and generic suggestions. Keep responses crisp, vivid, practical, and inspiring."
        )
    }

    private fun jsonSchemaConfig(schema: Schema, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // 1. Idea Machine Schema & Models
    private val ideaSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Original creative title"),
            "description" to Schema.string(description = "Rich detailed description (2-4 sentences)"),
            "category" to Schema.string(description = "Idea category"),
            "problemSolved" to Schema.string(description = "Specific real-world problem it solves"),
            "targetUsers" to Schema.string(description = "Who would benefit and use it"),
            "howItWorks" to Schema.string(description = "Clear explanation of how it works"),
            "materials" to Schema.array(Schema.string(), description = "3-6 practical materials or resources"),
            "firstSteps" to Schema.array(Schema.string(), description = "3-5 immediate first steps"),
            "difficulty" to Schema.enumeration(DIFFICULTY_LEVELS, description = "Difficulty level"),
            "improvements" to Schema.array(Schema.string(), description = "2-4 future improvements")
        )
    )

    private val primaryIdeaModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = jsonSchemaConfig(ideaSchema, ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }
    private val fallbackIdeaModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = jsonSchemaConfig(ideaSchema, ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    // 2. What If? Invention Schema & Models
    private val whatIfSchema = Schema.obj(
        properties = mapOf(
            "inventionName" to Schema.string(description = "Memorable name of the fictional invention"),
            "conceptA" to Schema.string(description = "First concept combined"),
            "conceptB" to Schema.string(description = "Second concept combined"),
            "description" to Schema.string(description = "Vivid description of the invention"),
            "howItWorks" to Schema.string(description = "Imaginative yet plausible mechanics"),
            "problemAddressed" to Schema.string(description = "Unusual or everyday problem it addresses"),
            "advantages" to Schema.array(Schema.string(), description = "3-4 potential advantages"),
            "limitations" to Schema.array(Schema.string(), description = "2-3 realistic limitations"),
            "difficulty" to Schema.enumeration(DIFFICULTY_LEVELS, description = "Build difficulty if attempted")
        )
    )

    private val primaryWhatIfModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = jsonSchemaConfig(whatIfSchema, ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }
    private val fallbackWhatIfModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = jsonSchemaConfig(whatIfSchema, ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    // Random Concept Pair Model
    private val pairSchema = Schema.obj(
        properties = mapOf(
            "conceptA" to Schema.string(description = "First everyday or surprising object/concept (1-3 words)"),
            "conceptB" to Schema.string(description = "Second completely unrelated object/concept (1-3 words)")
        )
    )

    private val fastPairModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = jsonSchemaConfig(pairSchema, ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    // 3. Daily Spark Challenge Schema & Models
    private val challengeSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Engaging challenge title"),
            "instructions" to Schema.string(description = "Clear safe step-by-step instructions requiring no expensive materials"),
            "category" to Schema.enumeration(CHALLENGE_CATEGORIES, description = "Challenge category"),
            "difficulty" to Schema.enumeration(DIFFICULTY_LEVELS, description = "Challenge difficulty"),
            "durationMinutes" to Schema.integer(description = "Estimated duration between 10 and 45 minutes")
        )
    )

    private val primaryChallengeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = jsonSchemaConfig(challengeSchema, ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }
    private val fallbackChallengeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = jsonSchemaConfig(challengeSchema, ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    // 4. Spark Creator Project Plan Schema & Models
    private val planSchema = Schema.obj(
        properties = mapOf(
            "projectTitle" to Schema.string(description = "Polished project title"),
            "goal" to Schema.string(description = "Clear, measurable project goal"),
            "description" to Schema.string(description = "Detailed project overview"),
            "resources" to Schema.array(Schema.string(), description = "4-8 required tools, materials, or skills"),
            "stages" to Schema.array(Schema.string(), description = "4-6 clear development stages"),
            "steps" to Schema.array(Schema.string(), description = "6-10 actionable step-by-step instructions"),
            "difficulty" to Schema.enumeration(DIFFICULTY_LEVELS, description = "Estimated difficulty"),
            "potentialProblems" to Schema.array(Schema.string(), description = "3-5 likely risks and how to mitigate them"),
            "improvements" to Schema.array(Schema.string(), description = "3-5 future upgrades or expansions"),
            "finalSummary" to Schema.string(description = "Inspiring concise summary of the finished project")
        )
    )

    private val primaryPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = jsonSchemaConfig(planSchema, ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }
    private val fallbackPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = jsonSchemaConfig(planSchema, ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String {
        val attempt: suspend (GenerativeModel) -> String = { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { attempt(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { attempt(fallback) }
    }

    private fun JSONArray?.toStringList(maxItems: Int = 25): List<String> {
        if (this == null) return emptyList()
        return (0 until length().coerceAtMost(maxItems))
            .mapNotNull { optString(it).trim().takeIf { s -> s.isNotEmpty() } }
    }

    suspend fun generateIdea(
        category: String,
        interests: String,
        previousTitles: List<String> = emptyList(),
        innovationMode: String = "Standard"
    ): SavedIdea {
        val safeCategory = category.trim().ifEmpty { "Completely random" }
        val avoidNote = if (previousTitles.isNotEmpty()) {
            " Avoid repeating or closely resembling these previous titles: ${previousTitles.takeLast(6).joinToString(", ")}."
        } else ""
        val modeGuidance = when (innovationMode) {
            "Deep Dive" -> " Go deeper with richer technical/strategic reasoning, concrete user insight, and multi-stage improvements."
            "Moonshot" -> " Think ambitiously and futuristically—propose an audacious breakthrough concept that still has a grounded first prototype step."
            "Low-Budget Hustle" -> " Optimize strictly for zero-to-minimal cost, rapid weekend validation, and realistic solo execution."
            else -> ""
        }
        val prompt = buildString {
            append("Generate ONE fresh, original creative idea for the category: '$safeCategory'. ")
            if (interests.isNotBlank()) {
                append("Tailor it thoughtfully to the user's interests and goals: '${interests.trim().take(500)}'. ")
            } else {
                append("Surprise the user with an unexpected cross-disciplinary combination. ")
            }
            append(modeGuidance)
            append(avoidNote)
            append(" Provide practical materials and concrete first steps a student or solo creator could start this week.")
        }

        val raw = streamJsonWithFallback(primaryIdeaModel, fallbackIdeaModel, prompt)
        if (raw.isBlank()) throw IllegalStateException("AI returned an empty response. Please try again.")
        val json = JSONObject(raw)
        val returnedCategory = json.optString("category", safeCategory).ifBlank {
            if (safeCategory == "Completely random") "Technology" else safeCategory
        }
        return SavedIdea(
            title = json.getString("title").take(120),
            description = json.getString("description").take(2500),
            category = returnedCategory.take(40),
            problemSolved = json.optString("problemSolved").take(1200),
            targetUsers = json.optString("targetUsers").take(600),
            howItWorks = json.optString("howItWorks").take(2500),
            materials = json.optJSONArray("materials").toStringList(25),
            firstSteps = json.optJSONArray("firstSteps").toStringList(25),
            difficulty = sanitizeDifficulty(json.optString("difficulty", "Beginner")),
            improvements = json.optJSONArray("improvements").toStringList(25),
            collectionName = "General",
            favorite = false,
            source = "IDEA_MACHINE"
        )
    }

    suspend fun generateRandomWhatIfPair(): WhatIfPair {
        val prompt = "Invent a delightfully unexpected pair of two completely unrelated tangible objects or everyday concepts " +
            "for a creative 'What If?' invention challenge. Return short 1-3 word phrases."
        val raw = withTimeout(PRIMARY_TIMEOUT_MS) {
            val buffer = StringBuilder()
            fastPairModel.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }
        if (raw.isBlank()) throw IllegalStateException("AI returned an empty concept pair.")
        val json = JSONObject(raw)
        return WhatIfPair(
            conceptA = json.getString("conceptA").trim().take(100),
            conceptB = json.getString("conceptB").trim().take(100)
        )
    }

    suspend fun generateWhatIfInvention(
        conceptA: String,
        conceptB: String,
        twistStyle: String = "Playful"
    ): SavedIdea {
        val cleanA = conceptA.trim().take(100)
        val cleanB = conceptB.trim().take(100)
        val styleNote = when (twistStyle) {
            "Realistic Engineering" -> " Ground it in plausible physics, sensors, materials, and realistic trade-offs."
            "Sci-Fi Future" -> " Imagine a bold 2045 speculative invention with vivid futuristic mechanics."
            "Eco-Friendly" -> " Center sustainability, zero-waste materials, and positive environmental impact."
            else -> " Keep the tone playfully imaginative, surprising, and fun."
        }
        val prompt = if (cleanA.isBlank() || cleanB.isBlank()) {
            "Pick two wildly unrelated everyday concepts yourself and fuse them into a clever, memorable fictional invention.$styleNote"
        } else {
            "Combine '$cleanA' and '$cleanB' into a clever, memorable fictional invention. " +
                "Explore unusual yet thoughtfully reasoned possibilities, clear advantages, and honest limitations.$styleNote"
        }
        val raw = streamJsonWithFallback(primaryWhatIfModel, fallbackWhatIfModel, prompt)
        if (raw.isBlank()) throw IllegalStateException("AI returned an empty invention. Please try again.")
        val json = JSONObject(raw)
        val finalA = json.optString("conceptA", cleanA).take(120)
        val finalB = json.optString("conceptB", cleanB).take(120)
        val advantages = json.optJSONArray("advantages").toStringList(20)
        val limitations = json.optJSONArray("limitations").toStringList(20)
        return SavedIdea(
            title = json.getString("inventionName").take(120),
            description = json.getString("description").take(2500),
            category = "Everyday problems",
            problemSolved = json.optString("problemAddressed").take(1200),
            targetUsers = "Curious creators, students, and everyday problem solvers",
            howItWorks = json.optString("howItWorks").take(2500),
            materials = listOf(finalA, finalB).filter { it.isNotBlank() },
            firstSteps = listOf(
                "Sketch how $finalA connects with $finalB",
                "Build a low-cost paper or digital concept mockup",
                "Test the core idea with a friend and note reactions"
            ),
            difficulty = sanitizeDifficulty(json.optString("difficulty", "Intermediate")),
            improvements = advantages.take(4),
            collectionName = "General",
            favorite = false,
            source = "WHAT_IF",
            whatIfA = finalA,
            whatIfB = finalB,
            advantages = advantages,
            limitations = limitations
        )
    }

    suspend fun generateDailyChallenge(category: String, dateKey: String): DailyChallengeRecord {
        val chosen = category.trim().ifEmpty { CHALLENGE_CATEGORIES.random() }
        val prompt = "Create ONE original, safe, age-appropriate Daily Spark creative challenge for date $dateKey " +
            "in category '$chosen'. It MUST be doable at home or school with everyday, free, or inexpensive items " +
            "(paper, pen, household objects, phone camera, or pure imagination). Duration between 10 and 45 minutes."
        val raw = streamJsonWithFallback(primaryChallengeModel, fallbackChallengeModel, prompt)
        if (raw.isBlank()) throw IllegalStateException("AI returned an empty challenge. Please try again.")
        val json = JSONObject(raw)
        return DailyChallengeRecord(
            dateKey = dateKey,
            title = json.getString("title").take(140),
            instructions = json.getString("instructions").take(2500),
            category = json.optString("category", chosen).take(40),
            difficulty = sanitizeDifficulty(json.optString("difficulty", "Beginner")),
            durationMinutes = json.optLong("durationMinutes", 15L).coerceIn(10L, 45L),
            completed = false
        )
    }

    suspend fun generateProjectPlan(
        sourceIdeaTitle: String,
        sourceIdeaDescription: String,
        extraGoals: String,
        ideaId: String,
        blueprintDepth: String = "Standard Plan"
    ): ProjectPlan {
        val depthInstruction = when (blueprintDepth) {
            "Startup Pitch Ready" -> "Blueprint style: Startup Pitch Ready — frame the goal, risks, and summary around customer value, validation experiments, MVP scope, and scalability."
            "Weekend Sprint" -> "Blueprint style: Weekend Sprint — break every stage and step into crisp, fast tasks doable within 48 hours."
            "Science Fair Ready" -> "Blueprint style: Science Fair Ready — structure stages around hypothesis, prototype build, testing trials, data logging, and presentation."
            else -> "Blueprint style: Standard Plan — clear, approachable, and well-balanced."
        }
        val prompt = buildString {
            append("Turn this idea into a practical, detailed, motivating project blueprint.\n")
            append("Idea Title: ${sourceIdeaTitle.trim().take(160)}\n")
            append("Idea Details: ${sourceIdeaDescription.trim().take(1500)}\n")
            if (extraGoals.isNotBlank()) {
                append("User Preferences / Constraints: ${extraGoals.trim().take(500)}\n")
            }
            append("$depthInstruction\n")
            append(
                "Include clear resources, sequential development stages, concrete step-by-step actions, " +
                    "realistic potential problems with brief mitigation ideas, smart future improvements, and a crisp final summary."
            )
        }
        val raw = streamJsonWithFallback(primaryPlanModel, fallbackPlanModel, prompt)
        if (raw.isBlank()) throw IllegalStateException("AI returned an empty project plan. Please try again.")
        val json = JSONObject(raw)
        return ProjectPlan(
            ideaId = ideaId.take(128),
            projectTitle = json.getString("projectTitle").take(160),
            goal = json.getString("goal").take(1200),
            description = json.getString("description").take(2500),
            resources = json.optJSONArray("resources").toStringList(30),
            stages = json.optJSONArray("stages").toStringList(20),
            steps = json.optJSONArray("steps").toStringList(40),
            difficulty = sanitizeDifficulty(json.optString("difficulty", "Intermediate")),
            potentialProblems = json.optJSONArray("potentialProblems").toStringList(20),
            improvements = json.optJSONArray("improvements").toStringList(20),
            finalSummary = json.getString("finalSummary").take(2500)
        )
    }

    fun readableError(e: Exception): String {
        val msg = e.localizedMessage.orEmpty()
        val lower = msg.lowercase()
        return when {
            e is TimeoutCancellationException -> "AI request timed out. Please check your connection and try again."
            "app check" in lower || "403" in lower ->
                "AI verification is temporarily unavailable (App Check). Please reopen the app and try again."
            "429" in lower || "quota" in lower || "resource_exhausted" in lower ->
                "AI service is currently busy or hit a temporary rate limit. Please wait a moment and try again."
            "offline" in lower || "unable to resolve host" in lower || "network" in lower ->
                "You appear to be offline. Connect to the internet to spark fresh AI ideas."
            else -> msg.ifBlank { "Unable to reach NIYALA SPARK AI right now. Please try again." }
        }
    }
}
