package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SparkRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google to sync your sparks.")
        }
        return uid
    }

    private fun userDocRef(uid: String) = db.collection("users").document(uid)

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDocRef(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeIdeas(): Flow<List<SavedIdea>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/ideas"
        emitAll(
            userDocRef(uid).collection("ideas")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavedIdea::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChallenges(): Flow<List<DailyChallengeRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/challenges"
        emitAll(
            userDocRef(uid).collection("challenges")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailyChallengeRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePlans(): Flow<List<ProjectPlan>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/plans"
        emitAll(
            userDocRef(uid).collection("plans")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ProjectPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeEntitlement(): Flow<MembershipEntitlement?> = flow {
        val uid = requireUserId()
        val path = "membership_entitlements/$uid"
        emitAll(
            db.collection("membership_entitlements").document(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObject(MembershipEntitlement::class.java)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePaymentTransactions(): Flow<List<PaymentTransaction>> = flow {
        val uid = requireUserId()
        val path = "payment_transactions"
        emitAll(
            db.collection("payment_transactions")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PaymentTransaction::class.java)
                        .sortedByDescending { it.createdAtMs }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(defaultDisplayName: String?): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = defaultDisplayName?.trim()?.take(80)?.ifBlank { "Spark Seeker" } ?: "Spark Seeker"
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "membershipTier" to "FREE",
                    "themeMode" to "DARK",
                    "dailyAiCount" to 0L,
                    "dailyAiDate" to SparkLimits.todayUtcDateKey(),
                    "totalIdeasGenerated" to 0L,
                    "totalWhatIfGenerated" to 0L,
                    "totalPlansCreated" to 0L,
                    "completedChallengesCount" to 0L,
                    "unlockedAchievements" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                // Reset daily counter if UTC date changed
                val storedDate = snap.getString("dailyAiDate")
                val today = SparkLimits.todayUtcDateKey()
                if (storedDate != today) {
                    ref.update(
                        mapOf(
                            "dailyAiCount" to 0L,
                            "dailyAiDate" to today,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        displayName: String? = null,
        themeMode: String? = null
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.let {
                val trimmed = it.trim().take(80)
                require(trimmed.isNotEmpty()) { "Display name cannot be empty." }
                updates["displayName"] = trimmed
            }
            themeMode?.let {
                require(it in listOf("DARK", "LIGHT", "OBSIDIAN_GOLD", "AURORA_EMBER")) {
                    "Invalid theme mode."
                }
                updates["themeMode"] = it
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAiGeneration(
        profile: UserProfile?,
        ideasDelta: Long = 0L,
        whatIfDelta: Long = 0L,
        plansDelta: Long = 0L,
        extraAchievements: List<String> = emptyList()
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val today = SparkLimits.todayUtcDateKey()
            val currentDaily = if (profile?.dailyAiDate == today) profile.dailyAiCount else 0L
            val newIdeas = ((profile?.totalIdeasGenerated ?: 0L) + ideasDelta).coerceAtMost(100000L)
            val newWhatIf = ((profile?.totalWhatIfGenerated ?: 0L) + whatIfDelta).coerceAtMost(100000L)
            val newPlans = ((profile?.totalPlansCreated ?: 0L) + plansDelta).coerceAtMost(100000L)
            val achievements = (profile?.unlockedAchievements.orEmpty() + extraAchievements).toMutableSet()
            if (newIdeas >= 1L) achievements.add("first_spark")
            if (newWhatIf >= 1L) achievements.add("inventor_mind")
            if (newPlans >= 1L) achievements.add("blueprint_architect")
            if (newIdeas + newWhatIf >= 10L) achievements.add("power_thinker")

            ref.update(
                mapOf(
                    "dailyAiCount" to (currentDaily + 1L).coerceAtMost(1000L),
                    "dailyAiDate" to today,
                    "totalIdeasGenerated" to newIdeas,
                    "totalWhatIfGenerated" to newWhatIf,
                    "totalPlansCreated" to newPlans,
                    "unlockedAchievements" to achievements.toList().take(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun unlockAchievement(profile: UserProfile?, achievementId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val current = profile?.unlockedAchievements.orEmpty()
            if (achievementId in current) return Result.success(Unit)
            val updated = (current + achievementId).distinct().take(30)
            ref.update(
                mapOf(
                    "unlockedAchievements" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveIdea(idea: SavedIdea): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/ideas"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("ideas").document()
            path = ref.path
            val cleanTitle = idea.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Idea title is required." }
            val cleanDesc = idea.description.trim().take(2500).ifEmpty { cleanTitle }
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "category" to idea.category.trim().take(40).ifEmpty { "Technology" },
                "problemSolved" to idea.problemSolved.trim().take(1200),
                "targetUsers" to idea.targetUsers.trim().take(600),
                "howItWorks" to idea.howItWorks.trim().take(2500),
                "materials" to idea.materials.map { it.trim().take(200) }.filter { it.isNotEmpty() }.take(25),
                "firstSteps" to idea.firstSteps.map { it.trim().take(300) }.filter { it.isNotEmpty() }.take(25),
                "difficulty" to sanitizeDifficulty(idea.difficulty),
                "improvements" to idea.improvements.map { it.trim().take(300) }.filter { it.isNotEmpty() }.take(25),
                "collectionName" to idea.collectionName.trim().take(60).ifEmpty { "General" },
                "favorite" to idea.favorite,
                "source" to if (idea.source in listOf("IDEA_MACHINE", "WHAT_IF", "MANUAL")) idea.source else "MANUAL",
                "whatIfA" to idea.whatIfA?.trim()?.take(120)?.ifEmpty { null },
                "whatIfB" to idea.whatIfB?.trim()?.take(120)?.ifEmpty { null },
                "advantages" to idea.advantages?.map { it.trim().take(250) }?.filter { it.isNotEmpty() }?.take(20),
                "limitations" to idea.limitations?.map { it.trim().take(250) }?.filter { it.isNotEmpty() }?.take(20),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateIdea(
        ideaId: String,
        title: String,
        description: String,
        category: String,
        problemSolved: String,
        targetUsers: String,
        howItWorks: String,
        difficulty: String,
        collectionName: String,
        favorite: Boolean
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/ideas/$ideaId"
        return try {
            val uid = requireUserId()
            require(ideaId.isNotBlank()) { "Idea ID is required." }
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Idea title cannot be empty." }
            val ref = userDocRef(uid).collection("ideas").document(ideaId)
            path = ref.path
            ref.update(
                mapOf(
                    "title" to cleanTitle,
                    "description" to description.trim().take(2500).ifEmpty { cleanTitle },
                    "category" to category.trim().take(40).ifEmpty { "Technology" },
                    "problemSolved" to problemSolved.trim().take(1200),
                    "targetUsers" to targetUsers.trim().take(600),
                    "howItWorks" to howItWorks.trim().take(2500),
                    "difficulty" to sanitizeDifficulty(difficulty),
                    "collectionName" to collectionName.trim().take(60).ifEmpty { "General" },
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleIdeaFavorite(ideaId: String, favorite: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/ideas/$ideaId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("ideas").document(ideaId)
            path = ref.path
            ref.update(
                mapOf(
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteIdea(ideaId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/ideas/$ideaId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("ideas").document(ideaId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDailyChallenge(challenge: DailyChallengeRecord): Result<Unit> {
        val docId = "day-${challenge.dateKey}"
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/challenges/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("challenges").document(docId)
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "dateKey" to challenge.dateKey,
                "title" to challenge.title.trim().take(140).ifEmpty { "Daily Spark" },
                "instructions" to challenge.instructions.trim().take(2500),
                "category" to challenge.category.trim().take(40).ifEmpty { "Creative thinking" },
                "difficulty" to sanitizeDifficulty(challenge.difficulty),
                "durationMinutes" to challenge.durationMinutes.coerceIn(1L, 240L),
                "completed" to false,
                "reflection" to challenge.reflection?.trim()?.take(1000)?.ifEmpty { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeChallenge(
        profile: UserProfile?,
        challengeId: String,
        alreadyCompleted: Boolean,
        reflection: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/challenges/$challengeId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("challenges").document(challengeId)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "completed" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (reflection.isNotBlank()) {
                updates["reflection"] = reflection.trim().take(1000)
            }
            ref.update(updates).await()

            if (!alreadyCompleted) {
                val newCount = ((profile?.completedChallengesCount ?: 0L) + 1L).coerceAtMost(100000L)
                val achievements = profile?.unlockedAchievements.orEmpty().toMutableSet()
                achievements.add("daily_igniter")
                if (newCount >= 5L) achievements.add("streak_builder")
                userDocRef(uid).update(
                    mapOf(
                        "completedChallengesCount" to newCount,
                        "unlockedAchievements" to achievements.toList().take(30),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProjectPlan(plan: ProjectPlan): Result<ProjectPlan> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/plans"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("plans").document()
            path = ref.path
            val cleanTitle = plan.projectTitle.trim().take(160).ifEmpty { "Spark Project Plan" }
            val payload = mapOf(
                "userId" to uid,
                "ideaId" to plan.ideaId.trim().take(128),
                "projectTitle" to cleanTitle,
                "goal" to plan.goal.trim().take(1200).ifEmpty { cleanTitle },
                "description" to plan.description.trim().take(2500).ifEmpty { cleanTitle },
                "resources" to plan.resources.map { it.trim().take(250) }.filter { it.isNotEmpty() }.take(30),
                "stages" to plan.stages.map { it.trim().take(250) }.filter { it.isNotEmpty() }.take(20),
                "steps" to plan.steps.map { it.trim().take(400) }.filter { it.isNotEmpty() }.take(40),
                "difficulty" to sanitizeDifficulty(plan.difficulty),
                "potentialProblems" to plan.potentialProblems.map { it.trim().take(300) }.filter { it.isNotEmpty() }.take(20),
                "improvements" to plan.improvements.map { it.trim().take(300) }.filter { it.isNotEmpty() }.take(20),
                "finalSummary" to plan.finalSummary.trim().take(2500).ifEmpty { cleanTitle },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(plan.copy(id = ref.id, userId = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlan(planId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/plans/$planId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("plans").document(planId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
