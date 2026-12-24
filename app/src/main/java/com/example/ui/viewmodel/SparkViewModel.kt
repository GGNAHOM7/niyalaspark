package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminPaymentSummary
import com.example.data.AiState
import com.example.data.DailyChallengeRecord
import com.example.data.MembershipEntitlement
import com.example.data.PaymentTransaction
import com.example.data.PayoPaymentClient
import com.example.data.PayoPaymentConfig
import com.example.data.ProjectPlan
import com.example.data.SavedIdea
import com.example.data.SparkAiService
import com.example.data.SparkLimits
import com.example.data.SparkRepository
import com.example.data.StreamState
import com.example.data.UserProfile
import com.example.data.WhatIfPair
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "SparkViewModel"

class SparkViewModel(
    private val repository: SparkRepository,
    private val aiService: SparkAiService,
    private val defaultDisplayName: String?,
    private val payoClient: PayoPaymentClient = PayoPaymentClient()
) : ViewModel() {

    val profileState: StateFlow<StreamState<UserProfile?>> = repository.observeProfile()
        .map<UserProfile?, StreamState<UserProfile?>> { StreamState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(StreamState.Error((firestoreError ?: error).message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    val ideasState: StateFlow<StreamState<List<SavedIdea>>> = repository.observeIdeas()
        .map<List<SavedIdea>, StreamState<List<SavedIdea>>> { StreamState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(StreamState.Error((firestoreError ?: error).message ?: "Failed to load ideas"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    val challengesState: StateFlow<StreamState<List<DailyChallengeRecord>>> = repository.observeChallenges()
        .map<List<DailyChallengeRecord>, StreamState<List<DailyChallengeRecord>>> { StreamState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(StreamState.Error((firestoreError ?: error).message ?: "Failed to load challenges"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    val plansState: StateFlow<StreamState<List<ProjectPlan>>> = repository.observePlans()
        .map<List<ProjectPlan>, StreamState<List<ProjectPlan>>> { StreamState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(StreamState.Error((firestoreError ?: error).message ?: "Failed to load project plans"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    val entitlementState: StateFlow<StreamState<MembershipEntitlement?>> = repository.observeEntitlement()
        .map<MembershipEntitlement?, StreamState<MembershipEntitlement?>> { StreamState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(StreamState.Success(null))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    val paymentTransactionsState: StateFlow<StreamState<List<PaymentTransaction>>> =
        repository.observePaymentTransactions()
            .map<List<PaymentTransaction>, StreamState<List<PaymentTransaction>>> { StreamState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(StreamState.Error((firestoreError ?: error).message ?: "Failed to load payments"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    private val _payoConfig = MutableStateFlow(PayoPaymentConfig())
    val payoConfig: StateFlow<PayoPaymentConfig> = _payoConfig.asStateFlow()

    private val _checkoutOrderState = MutableStateFlow<AiState<PaymentTransaction>>(AiState.Idle)
    val checkoutOrderState: StateFlow<AiState<PaymentTransaction>> = _checkoutOrderState.asStateFlow()

    private val _verifiedBackendEntitlement = MutableStateFlow<MembershipEntitlement?>(null)
    val verifiedBackendEntitlement: StateFlow<MembershipEntitlement?> = _verifiedBackendEntitlement.asStateFlow()

    private val _isCheckingPaymentStatus = MutableStateFlow(false)
    val isCheckingPaymentStatus: StateFlow<Boolean> = _isCheckingPaymentStatus.asStateFlow()

    private val _paymentStatusError = MutableStateFlow<String?>(null)
    val paymentStatusError: StateFlow<String?> = _paymentStatusError.asStateFlow()

    private val _awaitingBrowserReturnTxId = MutableStateFlow<String?>(null)
    val awaitingBrowserReturnTxId: StateFlow<String?> = _awaitingBrowserReturnTxId.asStateFlow()

    private var lastAutoStatusCheckMs: Long = 0L

    private val _adminSummaryState = MutableStateFlow<AiState<AdminPaymentSummary>>(AiState.Idle)
    val adminSummaryState: StateFlow<AiState<AdminPaymentSummary>> = _adminSummaryState.asStateFlow()

    private val _ideaMachineState = MutableStateFlow<AiState<SavedIdea>>(AiState.Idle)
    val ideaMachineState: StateFlow<AiState<SavedIdea>> = _ideaMachineState.asStateFlow()

    private val _whatIfState = MutableStateFlow<AiState<SavedIdea>>(AiState.Idle)
    val whatIfState: StateFlow<AiState<SavedIdea>> = _whatIfState.asStateFlow()

    private val _randomPairState = MutableStateFlow<AiState<WhatIfPair>>(AiState.Idle)
    val randomPairState: StateFlow<AiState<WhatIfPair>> = _randomPairState.asStateFlow()

    private val _dailyChallengeAiState = MutableStateFlow<AiState<DailyChallengeRecord>>(AiState.Idle)
    val dailyChallengeAiState: StateFlow<AiState<DailyChallengeRecord>> = _dailyChallengeAiState.asStateFlow()

    private val _sparkCreatorState = MutableStateFlow<AiState<ProjectPlan>>(AiState.Idle)
    val sparkCreatorState: StateFlow<AiState<ProjectPlan>> = _sparkCreatorState.asStateFlow()

    private val _selectedIdeaForCreator = MutableStateFlow<SavedIdea?>(null)
    val selectedIdeaForCreator: StateFlow<SavedIdea?> = _selectedIdeaForCreator.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val recentIdeaTitles = mutableListOf<String>()

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(defaultDisplayName)
        }
        refreshPayoConfig()
    }

    val isBackendConnected: Boolean
        get() = payoClient.isBackendConfigured

    private fun currentProfile(): UserProfile? =
        (profileState.value as? StreamState.Success)?.data

    fun currentEntitlement(): MembershipEntitlement? {
        val firestoreEnt = (entitlementState.value as? StreamState.Success)?.data
        val backendEnt = _verifiedBackendEntitlement.value
        return when {
            firestoreEnt?.isActivePremium() == true -> firestoreEnt
            backendEnt?.isActivePremium() == true -> backendEnt
            else -> firestoreEnt ?: backendEnt
        }
    }

    fun isVerifiedPremium(): Boolean =
        currentEntitlement()?.isActivePremium() == true

    fun currentDailyUsed(): Int {
        val profile = currentProfile() ?: return 0
        return if (profile.dailyAiDate == SparkLimits.todayUtcDateKey()) {
            profile.dailyAiCount.toInt()
        } else 0
    }

    fun currentDailyLimit(): Int =
        SparkLimits.limitFor(if (isVerifiedPremium()) "PREMIUM" else "FREE")

    private fun canRunAi(): Boolean {
        val used = currentDailyUsed()
        val limit = currentDailyLimit()
        return used < limit
    }

    private fun quotaExceededMessage(): String {
        val premium = isVerifiedPremium()
        val limit = currentDailyLimit()
        return if (!premium) {
            "Daily limit reached ($limit/$limit Free AI sparks used today). Upgrade to Premium via Payo for higher daily limits, or try again tomorrow (UTC reset)."
        } else {
            "Daily limit reached ($limit/$limit Premium AI sparks used today). Your allowance resets tomorrow at 00:00 UTC."
        }
    }

    fun selectIdeaForSparkCreator(idea: SavedIdea?) {
        _selectedIdeaForCreator.value = idea
    }

    fun clearSparkCreatorState() {
        _sparkCreatorState.value = AiState.Idle
    }

    fun emitMessage(msg: String) {
        _events.tryEmit(msg)
    }

    fun generateIdea(category: String, interests: String, innovationMode: String = "Standard") {
        if (!canRunAi()) {
            _ideaMachineState.value = AiState.Error(quotaExceededMessage())
            return
        }
        viewModelScope.launch {
            _ideaMachineState.value = AiState.Loading
            try {
                val effectiveMode = if (isVerifiedPremium()) innovationMode else "Standard"
                val idea = aiService.generateIdea(category, interests, recentIdeaTitles.toList(), effectiveMode)
                recentIdeaTitles.add(idea.title)
                if (recentIdeaTitles.size > 12) recentIdeaTitles.removeAt(0)
                _ideaMachineState.value = AiState.Success(idea)
                repository.recordAiGeneration(currentProfile(), ideasDelta = 1L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Idea Machine generation failed", e)
                _ideaMachineState.value = AiState.Error(aiService.readableError(e))
            }
        }
    }

    fun generateRandomWhatIfPair() {
        viewModelScope.launch {
            _randomPairState.value = AiState.Loading
            try {
                val pair = aiService.generateRandomWhatIfPair()
                _randomPairState.value = AiState.Success(pair)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Random pair generation failed", e)
                _randomPairState.value = AiState.Error(aiService.readableError(e))
                emitMessage(aiService.readableError(e))
            }
        }
    }

    fun generateWhatIf(conceptA: String, conceptB: String, twistStyle: String = "Playful") {
        if (!canRunAi()) {
            _whatIfState.value = AiState.Error(quotaExceededMessage())
            return
        }
        viewModelScope.launch {
            _whatIfState.value = AiState.Loading
            try {
                val effectiveTwist = if (isVerifiedPremium()) twistStyle else "Playful"
                val invention = aiService.generateWhatIfInvention(conceptA, conceptB, effectiveTwist)
                _whatIfState.value = AiState.Success(invention)
                repository.recordAiGeneration(currentProfile(), whatIfDelta = 1L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "What If generation failed", e)
                _whatIfState.value = AiState.Error(aiService.readableError(e))
            }
        }
    }

    fun generateTodayChallenge(category: String) {
        if (!canRunAi()) {
            _dailyChallengeAiState.value = AiState.Error(quotaExceededMessage())
            return
        }
        viewModelScope.launch {
            _dailyChallengeAiState.value = AiState.Loading
            try {
                val dateKey = SparkLimits.todayUtcDateKey()
                val challenge = aiService.generateDailyChallenge(category, dateKey)
                val saveResult = repository.saveDailyChallenge(challenge)
                if (saveResult.isSuccess) {
                    _dailyChallengeAiState.value = AiState.Success(challenge.copy(id = "day-$dateKey"))
                    repository.recordAiGeneration(currentProfile())
                    emitMessage("Today's Daily Spark is ready!")
                } else {
                    _dailyChallengeAiState.value = AiState.Error(
                        saveResult.exceptionOrNull()?.localizedMessage ?: "Failed to save challenge."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Daily Spark generation failed", e)
                _dailyChallengeAiState.value = AiState.Error(aiService.readableError(e))
            }
        }
    }

    fun completeChallenge(challenge: DailyChallengeRecord, reflection: String) {
        viewModelScope.launch {
            val result = repository.completeChallenge(
                profile = currentProfile(),
                challengeId = challenge.id.ifBlank { "day-${challenge.dateKey}" },
                alreadyCompleted = challenge.completed,
                reflection = reflection
            )
            if (result.isSuccess) {
                emitMessage(
                    if (challenge.completed) "Reflection updated!" else "Challenge completed! Keep sparking."
                )
            } else {
                emitMessage(result.exceptionOrNull()?.localizedMessage ?: "Could not update challenge.")
            }
        }
    }

    fun saveIdea(idea: SavedIdea, collectionName: String = idea.collectionName) {
        viewModelScope.launch {
            val result = repository.saveIdea(idea.copy(collectionName = collectionName))
            if (result.isSuccess) {
                val currentCount = (ideasState.value as? StreamState.Success)?.data?.size ?: 0
                if (currentCount + 1 >= 3) {
                    repository.unlockAchievement(currentProfile(), "lab_curator")
                }
                emitMessage("Saved to Idea Lab ($collectionName)")
            } else {
                emitMessage(result.exceptionOrNull()?.localizedMessage ?: "Could not save idea.")
            }
        }
    }

    fun updateIdea(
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
    ) {
        viewModelScope.launch {
            val result = repository.updateIdea(
                ideaId = ideaId,
                title = title,
                description = description,
                category = category,
                problemSolved = problemSolved,
                targetUsers = targetUsers,
                howItWorks = howItWorks,
                difficulty = difficulty,
                collectionName = collectionName,
                favorite = favorite
            )
            if (result.isSuccess) {
                emitMessage("Idea updated")
            } else {
                emitMessage(result.exceptionOrNull()?.localizedMessage ?: "Could not update idea.")
            }
        }
    }

    fun toggleFavorite(idea: SavedIdea) {
        viewModelScope.launch {
            val result = repository.toggleIdeaFavorite(idea.id, !idea.favorite)
            if (result.isFailure) {
                emitMessage(result.exceptionOrNull()?.localizedMessage ?: "Could not update favorite.")
            }
        }
    }

    fun deleteIdea(ideaId: String) {
        viewModelScope.launch {
            val result = repository.deleteIdea(ideaId)
            if (result.isSuccess) {
                emitMessage("Idea removed from Idea Lab")
            } else {
                emitMessage(result.exceptionOrNull()?.localizedMessage ?: "Could not delete idea.")
            }
        }
    }

    fun generateProjectPlan(
        title: String,
        description: String,
        extraGoals: String,
        ideaId: String,
        blueprintDepth: String = "Standard Plan"
    ) {
        if (title.isBlank()) {
            _sparkCreatorState.value = AiState.Error("Please select an idea or enter a project concept first.")
            return
        }
        if (!canRunAi()) {
            _sparkCreatorState.value = AiState.Error(quotaExceededMessage())
            return
        }
        viewModelScope.launch {
            _sparkCreatorState.value = AiState.Loading
            try {
                val effectiveDepth = if (isVerifiedPremium()) blueprintDepth else "Standard Plan"
                val generated = aiService.generateProjectPlan(title, description, extraGoals, ideaId, effectiveDepth)
                val savedResult = repository.saveProjectPlan(generated)
                if (savedResult.isSuccess) {
                    _sparkCreatorState.value = AiState.Success(savedResult.getOrThrow())
                    repository.recordAiGeneration(currentProfile(), plansDelta = 1L)
                    emitMessage("Project blueprint generated & saved!")
                } else {
                    _sparkCreatorState.value = AiState.Success(generated)
                    emitMessage("Plan generated, but cloud save failed: ${savedResult.exceptionOrNull()?.localizedMessage}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Spark Creator failed", e)
                _sparkCreatorState.value = AiState.Error(aiService.readableError(e))
            }
        }
    }

    fun deletePlan(planId: String) {
        viewModelScope.launch {
            val result = repository.deletePlan(planId)
            if (result.isSuccess) {
                emitMessage("Project plan deleted")
            } else {
                emitMessage(result.exceptionOrNull()?.localizedMessage ?: "Could not delete plan.")
            }
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            val result = repository.updateProfilePreferences(displayName = name)
            if (result.isSuccess) emitMessage("Display name updated")
            else emitMessage(result.exceptionOrNull()?.localizedMessage ?: "Could not update name.")
        }
    }

    fun setThemeMode(darkMode: Boolean) {
        selectThemeMode(if (darkMode) "DARK" else "LIGHT")
    }

    fun selectThemeMode(themeMode: String) {
        viewModelScope.launch {
            if (!isVerifiedPremium() && themeMode in listOf("OBSIDIAN_GOLD", "AURORA_EMBER")) {
                emitMessage("Upgrade to NIYALA SPARK Premium with Payo to unlock this theme.")
                return@launch
            }
            val result = repository.updateProfilePreferences(themeMode = themeMode)
            if (result.isFailure) {
                emitMessage(result.exceptionOrNull()?.localizedMessage ?: "Could not save theme preference.")
            }
        }
    }

    fun refreshPayoConfig() {
        viewModelScope.launch {
            payoClient.fetchPublicConfig().onSuccess { cfg ->
                _payoConfig.value = cfg
            }
        }
    }

    fun startPayoCheckout(planId: String = "premium_monthly") {
        viewModelScope.launch {
            _paymentStatusError.value = null
            _checkoutOrderState.value = AiState.Loading
            val res = payoClient.createPremiumOrder(planId = planId)
            res.onSuccess { tx ->
                _checkoutOrderState.value = AiState.Success(tx)
                emitMessage("Payo order created. Open the payment link to complete transfer.")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not create Payo order."
                _checkoutOrderState.value = AiState.Error(msg)
                emitMessage(msg)
            }
        }
    }

    fun markOpenedPayoCheckout(transactionId: String) {
        if (transactionId.isNotBlank()) {
            _awaitingBrowserReturnTxId.value = transactionId.trim()
            _paymentStatusError.value = null
        }
    }

    fun resolvePendingTransactionId(): String? {
        val awaiting = _awaitingBrowserReturnTxId.value
        if (!awaiting.isNullOrBlank()) return awaiting
        val activeTx = (_checkoutOrderState.value as? AiState.Success)?.data
        if (activeTx != null && activeTx.displayRef.isNotBlank() && !activeTx.demoOnly) {
            return activeTx.displayRef
        }
        val history = (paymentTransactionsState.value as? StreamState.Success)?.data.orEmpty()
        return history.firstOrNull {
            !it.demoOnly && it.status.uppercase() in setOf("PENDING", "UNDER_REVIEW", "INITIATING")
        }?.displayRef
    }

    fun onResumeCheckPaymentStatus() {
        if (!isBackendConnected) return
        val hasAwaiting = !_awaitingBrowserReturnTxId.value.isNullOrBlank()
        val history = (paymentTransactionsState.value as? StreamState.Success)?.data.orEmpty()
        val hasPendingInHistory = history.any {
            !it.demoOnly && it.status.uppercase() in setOf("PENDING", "UNDER_REVIEW", "INITIATING")
        }
        if (hasAwaiting || hasPendingInHistory) {
            refreshPaymentStatus(silent = true)
        }
    }

    fun refreshPaymentStatus(transactionId: String? = null, silent: Boolean = false) {
        if (!isBackendConnected) {
            if (!silent) emitMessage("Payment server URL is not configured yet.")
            return
        }
        if (_isCheckingPaymentStatus.value) return
        val targetId = (transactionId?.trim()?.takeIf { it.isNotEmpty() }) ?: resolvePendingTransactionId()
        if (targetId.isNullOrBlank()) {
            if (!silent) emitMessage("No payment transaction to check yet.")
            return
        }
        val nowMs = System.currentTimeMillis()
        if (silent && nowMs - lastAutoStatusCheckMs < 4_000L) return
        lastAutoStatusCheckMs = nowMs

        viewModelScope.launch {
            _isCheckingPaymentStatus.value = true
            _paymentStatusError.value = null
            val wasPremium = isVerifiedPremium()
            val res = payoClient.checkPaymentStatus(targetId)
            res.onSuccess { statusResp ->
                val tx = statusResp.transaction
                _checkoutOrderState.value = AiState.Success(tx)
                if (statusResp.premiumVerified && statusResp.entitlement != null) {
                    _verifiedBackendEntitlement.value = statusResp.entitlement
                    _awaitingBrowserReturnTxId.value = null
                    if (!wasPremium) {
                        emitMessage("Payment approved! Welcome to NIYALA SPARK Premium.")
                    } else if (!silent) {
                        emitMessage("Premium subscription is verified and active.")
                    }
                } else {
                    if (statusResp.entitlement != null && !statusResp.entitlement.isActivePremium()) {
                        _verifiedBackendEntitlement.value = statusResp.entitlement
                    }
                    when (tx.status.uppercase()) {
                        "REJECTED", "EXPIRED", "FAILED" -> {
                            if (_awaitingBrowserReturnTxId.value == targetId) {
                                _awaitingBrowserReturnTxId.value = null
                            }
                            if (!silent) {
                                emitMessage(
                                    when (tx.status.uppercase()) {
                                        "REJECTED" -> "Payment was not approved."
                                        "EXPIRED" -> "Payment link expired. Create a new order to continue."
                                        else -> "Payment could not be completed. Please try again."
                                    }
                                )
                            }
                        }
                        "APPROVED" -> {
                            // Approved tx but entitlement not active (e.g., expired period)
                            _awaitingBrowserReturnTxId.value = null
                            if (!silent) emitMessage("Payment approved. Checking subscription window.")
                        }
                        else -> {
                            if (!silent) emitMessage("Payment is still pending verification.")
                        }
                    }
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not refresh payment status. Check your connection and retry."
                _paymentStatusError.value = msg
                if (!silent) emitMessage(msg)
            }
            _isCheckingPaymentStatus.value = false
        }
    }

    fun createIsolatedDemoRecord() {
        viewModelScope.launch {
            val res = payoClient.createIsolatedDemoRecord()
            res.onSuccess {
                emitMessage("Demo record created (isolated — does NOT grant Premium).")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Demo mode is disabled on the backend.")
            }
        }
    }

    fun clearCheckoutOrder() {
        _checkoutOrderState.value = AiState.Idle
        _paymentStatusError.value = null
        _awaitingBrowserReturnTxId.value = null
    }

    fun loadAdminSummary() {
        viewModelScope.launch {
            _adminSummaryState.value = AiState.Loading
            val res = payoClient.fetchAdminSummary()
            res.onSuccess { summary ->
                _adminSummaryState.value = AiState.Success(summary)
            }.onFailure { err ->
                _adminSummaryState.value = AiState.Error(
                    err.localizedMessage ?: "Unable to load admin payment dashboard."
                )
            }
        }
    }

    fun submitAdminReview(txId: String, action: String, reason: String) {
        viewModelScope.launch {
            val res = payoClient.submitAdminReview(txId, action, reason)
            res.onSuccess {
                emitMessage("Review recorded in audit log.")
                loadAdminSummary()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not submit review.")
            }
        }
    }
}
