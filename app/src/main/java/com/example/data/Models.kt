package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object SparkLimits {
    const val FREE_DAILY_AI_LIMIT = 8
    const val PREMIUM_PREVIEW_DAILY_AI_LIMIT = 40

    fun limitFor(tier: String): Int =
        if (tier == "PREMIUM") PREMIUM_PREVIEW_DAILY_AI_LIMIT else FREE_DAILY_AI_LIMIT

    fun todayUtcDateKey(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone("UTC")
        return formatter.format(Date())
    }
}

val IDEA_CATEGORIES = listOf(
    "Technology",
    "Business",
    "Education",
    "Science",
    "Entertainment",
    "Everyday problems",
    "Art and creativity",
    "Completely random"
)

val CHALLENGE_CATEGORIES = listOf(
    "Creative thinking",
    "Education",
    "Art",
    "Technology",
    "Problem solving",
    "Imagination"
)

val DEFAULT_COLLECTIONS = listOf(
    "General",
    "School",
    "Startup",
    "Weekend Build",
    "Story & Art"
)

val DIFFICULTY_LEVELS = listOf("Beginner", "Intermediate", "Advanced")

val IDEA_INNOVATION_MODES = listOf(
    "Standard",
    "Deep Dive",
    "Moonshot",
    "Low-Budget Hustle"
)

val WHAT_IF_TWIST_STYLES = listOf(
    "Playful",
    "Realistic Engineering",
    "Sci-Fi Future",
    "Eco-Friendly"
)

val CREATOR_BLUEPRINT_DEPTHS = listOf(
    "Standard Plan",
    "Startup Pitch Ready",
    "Weekend Sprint",
    "Science Fair Ready"
)

data class SparkThemeOption(
    val id: String,
    val label: String,
    val description: String,
    val premiumOnly: Boolean
)

val SPARK_THEME_OPTIONS = listOf(
    SparkThemeOption("DARK", "Deep Navy", "Classic NIYALA SPARK look", false),
    SparkThemeOption("LIGHT", "Clean Light", "Bright minimalist daylight", false),
    SparkThemeOption("OBSIDIAN_GOLD", "Obsidian Gold", "Charcoal & warm brushed gold", true),
    SparkThemeOption("AURORA_EMBER", "Aurora Ember", "Midnight plum & glowing coral", true)
)

fun sanitizeDifficulty(raw: String): String =
    DIFFICULTY_LEVELS.firstOrNull { it.equals(raw.trim(), ignoreCase = true) } ?: "Beginner"

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Spark Seeker",
    val membershipTier: String = "FREE",
    val themeMode: String = "DARK",
    val dailyAiCount: Long = 0L,
    val dailyAiDate: String = SparkLimits.todayUtcDateKey(),
    val totalIdeasGenerated: Long = 0L,
    val totalWhatIfGenerated: Long = 0L,
    val totalPlansCreated: Long = 0L,
    val completedChallengesCount: Long = 0L,
    val unlockedAchievements: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedIdea(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Technology",
    val problemSolved: String = "",
    val targetUsers: String = "",
    val howItWorks: String = "",
    val materials: List<String> = emptyList(),
    val firstSteps: List<String> = emptyList(),
    val difficulty: String = "Beginner",
    val improvements: List<String> = emptyList(),
    val collectionName: String = "General",
    val favorite: Boolean = false,
    val source: String = "IDEA_MACHINE",
    val whatIfA: String? = null,
    val whatIfB: String? = null,
    val advantages: List<String>? = null,
    val limitations: List<String>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toShareText(): String = buildString {
        appendLine("✨ $title ($difficulty)")
        appendLine("Category: $category")
        if (!whatIfA.isNullOrBlank() && !whatIfB.isNullOrBlank()) {
            appendLine("Fusion: $whatIfA + $whatIfB")
        }
        appendLine()
        appendLine(description)
        if (problemSolved.isNotBlank()) {
            appendLine()
            appendLine("Problem it solves: $problemSolved")
        }
        if (targetUsers.isNotBlank()) {
            appendLine("Who could use it: $targetUsers")
        }
        if (howItWorks.isNotBlank()) {
            appendLine("How it works: $howItWorks")
        }
        if (materials.isNotEmpty()) {
            appendLine("Materials: ${materials.joinToString(", ")}")
        }
        if (firstSteps.isNotEmpty()) {
            appendLine("First steps:")
            firstSteps.forEachIndexed { idx, step -> appendLine("${idx + 1}. $step") }
        }
        if (improvements.isNotEmpty()) {
            appendLine("Possible improvements: ${improvements.joinToString("; ")}")
        }
        appendLine()
        append("Generated with NIYALA SPARK — Made by NIYALA Group")
    }
}

@Keep
@IgnoreExtraProperties
data class DailyChallengeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = SparkLimits.todayUtcDateKey(),
    val title: String = "",
    val instructions: String = "",
    val category: String = "Creative thinking",
    val difficulty: String = "Beginner",
    val durationMinutes: Long = 15L,
    val completed: Boolean = false,
    val reflection: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ideaId: String = "",
    val projectTitle: String = "",
    val goal: String = "",
    val description: String = "",
    val resources: List<String> = emptyList(),
    val stages: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val difficulty: String = "Beginner",
    val potentialProblems: List<String> = emptyList(),
    val improvements: List<String> = emptyList(),
    val finalSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toShareText(): String = buildString {
        appendLine("🚀 $projectTitle ($difficulty)")
        appendLine("Goal: $goal")
        appendLine()
        appendLine(description)
        appendLine()
        appendLine("Required resources: ${resources.joinToString(", ")}")
        appendLine("Development stages: ${stages.joinToString(" → ")}")
        appendLine("Step-by-step plan:")
        steps.forEachIndexed { idx, step -> appendLine("${idx + 1}. $step") }
        appendLine("Potential problems: ${potentialProblems.joinToString("; ")}")
        appendLine("Possible improvements: ${improvements.joinToString("; ")}")
        appendLine()
        appendLine("Summary: $finalSummary")
        append("Created in Spark Creator — NIYALA SPARK by NIYALA Group")
    }
}

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String
)

val ACHIEVEMENT_CATALOG = listOf(
    AchievementDef("first_spark", "First Spark", "Generate your very first AI idea."),
    AchievementDef("inventor_mind", "Wild Inventor", "Fuse two concepts in What If?."),
    AchievementDef("lab_curator", "Lab Curator", "Save at least 3 ideas to your Idea Lab."),
    AchievementDef("daily_igniter", "Daily Igniter", "Complete your first Daily Spark challenge."),
    AchievementDef("streak_builder", "Momentum Maker", "Complete 5 Daily Spark challenges."),
    AchievementDef("blueprint_architect", "Blueprint Architect", "Build a project plan in Spark Creator."),
    AchievementDef("power_thinker", "Relentless Thinker", "Generate 10 total ideas or inventions.")
)

sealed interface AiState<out T> {
    data object Idle : AiState<Nothing>
    data object Loading : AiState<Nothing>
    data class Success<T>(val data: T) : AiState<T>
    data class Error(val message: String) : AiState<Nothing>
}

sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Success<T>(val data: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}

data class WhatIfPair(val conceptA: String, val conceptB: String)
