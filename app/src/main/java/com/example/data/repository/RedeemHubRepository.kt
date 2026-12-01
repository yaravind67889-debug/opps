package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.crypto.InventoryCrypto
import com.example.data.firebase.AuthManager
import com.example.data.firebase.FirestoreClient
import com.example.data.model.*
import com.example.notifications.AdminAlertNotifier
import com.example.notifications.UserNotificationNotifier
import com.example.util.CatalogValidation
import com.example.util.PromoUtils
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class CartItem(
    val product: ProductEntity,
    val variant: ProductVariantEntity,
    val quantity: Int = 1
)

data class CronResult(
    val processedCount: Int,
    val expiredCount: Int,
    val stockReturnedCount: Int,
    val timestamp: Long = System.currentTimeMillis(),
    val message: String = ""
)

data class ImportResult(
    val successCount: Int,
    val duplicateCount: Int,
    val totalProcessed: Int
)

class RedeemHubRepository(
    private val context: Context,
    parentScope: CoroutineScope
) {
    private val TAG = "FirestoreRepo"

    private val repoExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Suppressed repository coroutine error: ${throwable.message}", throwable)
    }
    private val scope: CoroutineScope = parentScope + repoExceptionHandler

    // Direct Cloud Firestore instance configured with MemoryCacheSettings (zero local disk storage)
    val firestore: FirebaseFirestore = FirestoreClient.getDatabase(context)

    private val upiRotationMutex = Mutex()
    private val _activeUserId = MutableStateFlow("")
    val activeUserId: StateFlow<String> = _activeUserId.asStateFlow()

    private fun safeCurrentUserEmail(): String? = FirestoreClient.safeCurrentUserEmail()

    // 1. Current User Live Flow directly from Firestore
    val currentUser: StateFlow<UserEntity?> = _activeUserId.flatMapLatest { uid ->
        if (uid.isBlank()) flowOf<UserEntity?>(null)
        else callbackFlow<UserEntity?> {
            val listener = firestore.collection("users").document(uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null || !snapshot.exists()) {
                        trySend(null)
                        return@addSnapshotListener
                    }
                    trySend(snapshot.toUser())
                }
            awaitClose { listener.remove() }
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), null)

    // 2. All Users Live Flow for Admin (scoped to admin email to align with security rules)
    val allUsers: Flow<List<UserEntity>> = _activeUserId.flatMapLatest { uid ->
        val email = safeCurrentUserEmail()
        if (uid.isBlank() || !AuthManager.isAdminEmail(email)) {
            flowOf(emptyList())
        } else {
            callbackFlow {
                val listener = firestore.collection("users")
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "allUsers error: ${error.message}")
                            return@addSnapshotListener
                        }
                        val list = snapshot?.documents?.mapNotNull { it.toUser() } ?: emptyList()
                        trySend(list)
                        if (list.isNotEmpty()) {
                            scope.launch(Dispatchers.IO) {
                                list.forEach { u ->
                                    upsertLeaderboardEntry(
                                        userId = u.id,
                                        name = u.name,
                                        email = u.email,
                                        sparks = u.sparks,
                                        tasksCompletedCount = u.tasksCompletedCount
                                    )
                                }
                            }
                        }
                    }
                awaitClose { listener.remove() }
            }
        }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    // 2b. Public PII-free Top Performers Leaderboard Flow
    val leaderboardProfiles: Flow<List<LeaderboardProfile>> = _activeUserId.flatMapLatest { uid ->
        if (uid.isBlank()) {
            flowOf(emptyList())
        } else {
            callbackFlow {
                val listener = firestore.collection("leaderboard_profiles")
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "leaderboardProfiles error: ${error.message}")
                            return@addSnapshotListener
                        }
                        val list = snapshot?.documents?.mapNotNull { it.toLeaderboardProfile() }
                            ?.sortedWith(
                                compareByDescending<LeaderboardProfile> { it.combinedScore }
                                    .thenByDescending { it.tasksCompletedCount }
                                    .thenByDescending { it.sparks }
                            ) ?: emptyList()
                        trySend(list)
                    }
                awaitClose { listener.remove() }
            }
        }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    // 3. Categories Live Flow
    val allCategories: Flow<List<CategoryEntity>> = callbackFlow {
        val listener = firestore.collection("categories")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "allCategories error: ${error.message}")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toCategory() } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    // 4. Products Live Flow
    val allProducts: Flow<List<ProductEntity>> = callbackFlow {
        val listener = firestore.collection("products")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "allProducts error: ${error.message}")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toProduct() } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    // 5. Product Variants Live Flow
    val allVariants: Flow<List<ProductVariantEntity>> = callbackFlow {
        val listener = firestore.collection("product_variants")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "allVariants error: ${error.message}")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toProductVariant() } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    // 6. UPI Accounts Live Flow
    val allUpiAccounts: Flow<List<UpiAccountEntity>> = callbackFlow {
        val listener = firestore.collection("upi_accounts")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "allUpiAccounts error: ${error.message}")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toUpiAccount() } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    val activeUpiAccounts: Flow<List<UpiAccountEntity>> = allUpiAccounts.map { list ->
        list.filter { it.isActive && !it.isPausedByLimit }
    }

    // 7. Hero Banners Live Flow
    val allHeroBanners: Flow<List<HeroBannerEntity>> = callbackFlow {
        val listener = firestore.collection("hero_banners")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "allHeroBanners error: ${error.message}")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toHeroBanner() }
                    ?.sortedBy { it.sortOrder } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    val activeHeroBanners: Flow<List<HeroBannerEntity>> = allHeroBanners.map { list ->
        list.filter { it.isActive }
    }

    // 8. Admin Config: Sparks Max Discount % and Carousel Interval
    private val _adminSparksMaxDiscountPercent = MutableStateFlow(20)
    val adminSparksMaxDiscountPercent: StateFlow<Int> = _adminSparksMaxDiscountPercent.asStateFlow()

    private val _carouselIntervalSeconds = MutableStateFlow(4)
    val carouselIntervalSeconds: StateFlow<Int> = _carouselIntervalSeconds.asStateFlow()

    // 8b. Primary Admin Alerts Live Flow (ONLY yaravind67889@gmail.com)
    val adminAlerts: StateFlow<List<AdminAlertEntity>> = _activeUserId.flatMapLatest { uid ->
        val email = safeCurrentUserEmail()
        if (uid.isBlank() || !AuthManager.isPrimaryAlertAdminEmail(email)) {
            flowOf(emptyList())
        } else {
            callbackFlow {
                val listener = firestore.collection("admin_alerts")
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "adminAlerts error: ${error.message}")
                            return@addSnapshotListener
                        }
                        val now = System.currentTimeMillis()
                        val docs = snapshot?.documents ?: emptyList()
                        val expiredRefs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
                        val activeAlerts = mutableListOf<AdminAlertEntity>()
                        for (doc in docs) {
                            val alert = doc.toAdminAlert() ?: continue
                            if (AdminAlertNotifier.isAlertExpired(alert.createdAt, now)) {
                                expiredRefs.add(doc.reference)
                            } else {
                                activeAlerts.add(alert)
                            }
                        }
                        val sortedActive = activeAlerts.sortedByDescending { it.createdAt }
                        trySend(sortedActive)

                        sortedActive.filter { !it.isRead }
                            .sortedBy { it.createdAt }
                            .forEach { alert ->
                                AdminAlertNotifier.notifyAlertIfPrimaryAdmin(context, alert)
                            }

                        if (expiredRefs.isNotEmpty()) {
                            scope.launch(Dispatchers.IO) {
                                expiredRefs.forEach { ref ->
                                    runCatching { ref.delete().await() }
                                }
                            }
                        }
                    }
                awaitClose { listener.remove() }
            }
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Observe system configuration from Firestore
        scope.launch {
            try {
                firestore.collection("system_config").document("app_settings")
                    .addSnapshotListener { snap, _ ->
                        if (snap != null && snap.exists()) {
                            val sparks = (snap.getLong("sparksMaxDiscountPercent") ?: 20L).toInt()
                            val interval = (snap.getLong("carouselIntervalSeconds") ?: 4L).toInt()
                            _adminSparksMaxDiscountPercent.value = sparks
                            _carouselIntervalSeconds.value = interval

                            val speedPaused = snap.getBoolean("game_paused_SPEED_ARENA") ?: false
                            val reactionPaused = snap.getBoolean("game_paused_REACTION") ?: false
                            val mathPaused = snap.getBoolean("game_paused_MATH") ?: false
                            _isSpeedArenaPaused.value = speedPaused
                            _isReactionGamePaused.value = reactionPaused
                            _isMathGamePaused.value = mathPaused
                        }
                    }
            } catch (e: Exception) {
                Log.w(TAG, "Config listener error: ${e.message}")
            }
        }
    }

    fun setAdminSparksMaxDiscountPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        _adminSparksMaxDiscountPercent.value = clamped
        if (!AuthManager.isAdminEmail(safeCurrentUserEmail())) return
        scope.launch(Dispatchers.IO) {
            try {
                firestore.collection("system_config").document("app_settings")
                    .set(mapOf("sparksMaxDiscountPercent" to clamped), com.google.firebase.firestore.SetOptions.merge())
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "setAdminSparksMaxDiscountPercent warning: ${e.message}")
            }
        }
    }

    fun setCarouselIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(2, 20)
        _carouselIntervalSeconds.value = clamped
        if (!AuthManager.isAdminEmail(safeCurrentUserEmail())) return
        scope.launch(Dispatchers.IO) {
            try {
                firestore.collection("system_config").document("app_settings")
                    .set(mapOf("carouselIntervalSeconds" to clamped), com.google.firebase.firestore.SetOptions.merge())
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "setCarouselIntervalSeconds warning: ${e.message}")
            }
        }
    }

    // Banner Operations directly in Firestore
    suspend fun addHeroBanner(
        title: String,
        subtitle: String,
        badge: String,
        imageUrl: String,
        sortOrder: Int = 0
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanTitle = title.trim().take(120)
            val cleanUrl = imageUrl.trim().take(2000)
            if (cleanTitle.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Banner title is required"))
            }
            if (cleanUrl.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Banner image URL is required"))
            }
            val bannerId = "banner_${UUID.randomUUID().toString().take(8)}"
            val data = mapOf(
                "id" to bannerId,
                "title" to cleanTitle,
                "subtitle" to subtitle.trim().ifBlank { "Instant digital delivery" }.take(240),
                "badge" to badge.trim().ifBlank { "FEATURED" }.take(40),
                "imageUrl" to cleanUrl,
                "sortOrder" to sortOrder,
                "isActive" to true
            )
            firestore.collection("hero_banners").document(bannerId).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "addHeroBanner error", e)
            Result.failure(e)
        }
    }

    suspend fun toggleBannerActive(banner: HeroBannerEntity): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            firestore.collection("hero_banners").document(banner.id)
                .update("isActive", !banner.isActive).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteHeroBanner(bannerId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            firestore.collection("hero_banners").document(bannerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Game pause states
    private val _isSpeedArenaPaused = MutableStateFlow(false)
    val isSpeedArenaPaused: StateFlow<Boolean> = _isSpeedArenaPaused.asStateFlow()

    private val _isReactionGamePaused = MutableStateFlow(false)
    val isReactionGamePaused: StateFlow<Boolean> = _isReactionGamePaused.asStateFlow()

    private val _isMathGamePaused = MutableStateFlow(false)
    val isMathGamePaused: StateFlow<Boolean> = _isMathGamePaused.asStateFlow()

    // Tournaments Flow
    val allTournaments: Flow<List<TournamentEntity>> = callbackFlow {
        val listener = firestore.collection("tournaments")
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { it.toTournament() }
                    ?.sortedByDescending { it.createdAt } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    // Task Submissions Flow (Admin views all; regular users view their own)
    val allTaskSubmissions: Flow<List<TaskSubmissionEntity>> = _activeUserId.flatMapLatest { uid ->
        if (uid.isBlank()) {
            flowOf(emptyList())
        } else {
            val email = safeCurrentUserEmail()
            val query = if (AuthManager.isAdminEmail(email)) {
                firestore.collection("task_submissions")
            } else {
                firestore.collection("task_submissions").whereEqualTo("userId", uid)
            }
            callbackFlow {
                val listener = query.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "allTaskSubmissions error: ${error.message}")
                        return@addSnapshotListener
                    }
                    val list = snapshot?.documents?.mapNotNull { it.toTaskSubmission() }
                        ?.sortedByDescending { it.timestamp } ?: emptyList()
                    trySend(list)
                }
                awaitClose { listener.remove() }
            }
        }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    fun setGamePaused(gameKey: String, paused: Boolean) {
        when (gameKey) {
            "SPEED_ARENA" -> _isSpeedArenaPaused.value = paused
            "REACTION" -> _isReactionGamePaused.value = paused
            "MATH" -> _isMathGamePaused.value = paused
        }
        if (!AuthManager.isAdminEmail(safeCurrentUserEmail())) return
        scope.launch(Dispatchers.IO) {
            try {
                firestore.collection("system_config").document("app_settings")
                    .set(mapOf("game_paused_$gameKey" to paused), com.google.firebase.firestore.SetOptions.merge())
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "setGamePaused warning: ${e.message}")
            }
        }
    }

    suspend fun createTournament(
        title: String,
        gameType: String,
        mode: String,
        prizePoolSparks: Int,
        roomCode: String,
        inviteLink: String,
        maxSlots: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanTitle = title.trim().take(120)
            if (cleanTitle.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Tournament title is required"))
            }
            if (maxSlots < 1) {
                return@withContext Result.failure(IllegalArgumentException("Max slots must be at least 1"))
            }
            val id = "tourn_${UUID.randomUUID().toString().take(8)}"
            val data = mapOf(
                "id" to id,
                "title" to cleanTitle,
                "gameType" to gameType.trim().ifBlank { "SPEED_ARENA" },
                "mode" to mode.trim().ifBlank { "SOLO" },
                "prizePoolSparks" to prizePoolSparks.coerceAtLeast(0),
                "roomCode" to roomCode.trim().take(64),
                "inviteLink" to inviteLink.trim().take(500),
                "maxSlots" to maxSlots.coerceIn(1, 10000),
                "enrolledCount" to 0,
                "isActive" to true,
                "createdAt" to System.currentTimeMillis()
            )
            firestore.collection("tournaments").document(id).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "createTournament error", e)
            Result.failure(e)
        }
    }

    suspend fun toggleTournamentActive(id: String, isActive: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            firestore.collection("tournaments").document(id).update("isActive", isActive).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTournament(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            firestore.collection("tournaments").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun registerForTournament(tournamentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val uid = _activeUserId.value.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(Exception("User not authenticated"))
            val tournDoc = firestore.collection("tournaments").document(tournamentId)
            val snap = tournDoc.get().await()
            if (!snap.exists()) {
                return@withContext Result.failure(Exception("Tournament no longer exists"))
            }
            if (snap.getBoolean("isActive") != true) {
                return@withContext Result.failure(Exception("This tournament is currently closed"))
            }
            val currentEnrolled = (snap.getLong("enrolledCount") ?: 0L).toInt()
            val maxSlots = (snap.getLong("maxSlots") ?: 50L).toInt()
            if (currentEnrolled >= maxSlots) {
                return@withContext Result.failure(Exception("Tournament is already full!"))
            }
            tournDoc.update("enrolledCount", FieldValue.increment(1)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createTask(
        title: String,
        description: String,
        rewardType: String = "COINS", // "COINS" or "WALLET"
        rewardAmount: Int = 50,
        category: String = "GENERAL",
        proofType: String = "NONE", // "NONE", "TEXT", "IMAGE"
        extractorHint: String = "" // Information/code/screenshot admin expects to extract
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanTitle = title.trim().take(160)
            if (cleanTitle.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Task title is required"))
            }
            val safeReward = rewardAmount.coerceAtLeast(0)
            val safeRewardType = if (rewardType == "WALLET") "WALLET" else "COINS"
            val safeProofType = if (proofType in listOf("TEXT", "IMAGE", "NONE")) proofType else "NONE"
            val id = "task_${UUID.randomUUID().toString().take(8)}"
            val data = mapOf(
                "id" to id,
                "title" to cleanTitle,
                "description" to description.trim().ifBlank { "Complete this mission and submit required proof." }.take(500),
                "rewardCoins" to safeReward,
                "rewardType" to safeRewardType,
                "rewardAmount" to safeReward,
                "category" to category.trim().ifBlank { "GENERAL" }.take(40),
                "proofType" to safeProofType,
                "extractorHint" to if (safeProofType == "NONE") "" else extractorHint.trim().take(500),
                "isCompleted" to false
            )
            firestore.collection("tasks").document(id).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "createTask error", e)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            firestore.collection("tasks").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitTaskProof(
        taskId: String,
        taskTitle: String,
        proofContent: String,
        proofType: String,
        rewardType: String = "COINS",
        rewardAmount: Int = 50,
        extractorHint: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val uid = _activeUserId.value.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(Exception("User not authenticated"))
            val cleanProof = proofContent.trim()
            if (cleanProof.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Please enter or upload your proof"))
            }
            if (cleanProof.length > 245_000) {
                return@withContext Result.failure(IllegalArgumentException("Proof image/text is too large for upload"))
            }
            val userDoc = firestore.collection("users").document(uid).get().await()
            val userEmail = (userDoc.getString("email") ?: safeCurrentUserEmail() ?: "").take(160)

            val safeTaskTitle = taskTitle.trim().take(160)
            val safeProofType = if (proofType == "IMAGE") "IMAGE" else "TEXT"
            val safeRewardType = if (rewardType == "WALLET") "WALLET" else "COINS"
            val safeRewardAmount = rewardAmount.coerceAtLeast(0)
            val subId = "sub_${UUID.randomUUID().toString().take(8)}"
            val data = mapOf(
                "id" to subId,
                "taskId" to CatalogValidation.sanitizeFirestoreId(taskId, "task"),
                "userId" to uid,
                "userEmail" to userEmail,
                "taskTitle" to safeTaskTitle,
                "proofContent" to cleanProof,
                "proofType" to safeProofType,
                "extractorHint" to extractorHint.trim().take(500),
                "rewardCoins" to safeRewardAmount,
                "rewardType" to safeRewardType,
                "rewardAmount" to safeRewardAmount,
                "status" to "PENDING",
                "timestamp" to System.currentTimeMillis()
            )
            firestore.collection("task_submissions").document(subId).set(data).await()
            val rewardLabel = if (safeRewardType == "WALLET") "₹$safeRewardAmount Wallet" else "$safeRewardAmount Sparks"
            publishAdminAlert(
                alertId = "alert_task_$subId",
                alertType = AdminAlertType.TASK_PROOF,
                title = "New Task Proof Submitted",
                message = "$userEmail submitted $safeProofType proof for '$safeTaskTitle' ($rewardLabel).",
                targetTab = "TASKS"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reviewTaskSubmission(
        submissionId: String,
        approved: Boolean,
        userId: String,
        rewardType: String = "COINS",
        rewardAmount: Int = 50,
        taskTitle: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val subRef = firestore.collection("task_submissions").document(submissionId)
            val subSnap = subRef.get().await()
            if (!subSnap.exists()) {
                return@withContext Result.failure(Exception("Submission no longer exists"))
            }
            val currentStatus = subSnap.getString("status") ?: "PENDING"
            if (currentStatus != "PENDING") {
                return@withContext Result.failure(Exception("Submission was already $currentStatus"))
            }

            val status = if (approved) "APPROVED" else "REJECTED"
            subRef.update("status", status).await()

            if (approved) {
                val userDoc = firestore.collection("users").document(userId)
                val now = System.currentTimeMillis()
                val safeTitle = taskTitle.trim().take(150)

                if (rewardAmount > 0 && rewardType == "WALLET") {
                    userDoc.update(
                        mapOf(
                            "walletBalanceInr" to FieldValue.increment(rewardAmount.toLong()),
                            "tasksCompletedCount" to FieldValue.increment(1)
                        )
                    ).await()

                    val txId = "tx_task_${UUID.randomUUID().toString().take(8)}"
                    firestore.collection("wallet_transactions").document(txId).set(
                        mapOf(
                            "id" to txId,
                            "userId" to userId,
                            "title" to "Task Reward Credited: $safeTitle".take(200),
                            "amount" to rewardAmount,
                            "type" to "TOPUP",
                            "timestamp" to now
                        )
                    ).await()
                } else if (rewardAmount > 0) {
                    userDoc.update(
                        mapOf(
                            "sparks" to FieldValue.increment(rewardAmount.toLong()),
                            "tasksCompletedCount" to FieldValue.increment(1)
                        )
                    ).await()

                    val txId = "tx_task_${UUID.randomUUID().toString().take(8)}"
                    firestore.collection("wallet_transactions").document(txId).set(
                        mapOf(
                            "id" to txId,
                            "userId" to userId,
                            "title" to "Task Reward Approved: $safeTitle".take(200),
                            "amount" to 0,
                            "type" to "REWARD",
                            "timestamp" to now
                        )
                    ).await()
                } else {
                    userDoc.update("tasksCompletedCount", FieldValue.increment(1)).await()
                }

                val notifMsg = when {
                    rewardAmount > 0 && rewardType == "WALLET" ->
                        "You received +₹$rewardAmount Wallet balance for '$safeTitle'. Any linked purchases are unlocked!"
                    rewardAmount > 0 ->
                        "You earned +$rewardAmount Sparks for '$safeTitle'. Any linked purchases are unlocked!"
                    else ->
                        "Your proof for '$safeTitle' was approved! Linked purchases are now unlocked."
                }.take(500)

                val notifId = "notif_task_$submissionId"
                firestore.collection("notifications").document(notifId).set(
                    mapOf(
                        "id" to notifId,
                        "userId" to userId,
                        "title" to "Task Proof Approved!",
                        "message" to notifMsg,
                        "type" to "TASK",
                        "isRead" to false,
                        "timestamp" to now
                    )
                ).await()

                syncLeaderboardProfile(userId)
            }
            markAdminAlertReadIfPrimary("alert_task_$submissionId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Cart State
    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    // 9. Orders Live Flow from Firestore (Admin only unfiltered listener)
    val allOrders: Flow<List<OrderEntity>> = _activeUserId.flatMapLatest { uid ->
        val email = safeCurrentUserEmail()
        if (uid.isBlank() || !AuthManager.isAdminEmail(email)) {
            flowOf(emptyList())
        } else {
            callbackFlow {
                val listener = firestore.collection("orders")
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "allOrders error: ${error.message}")
                            return@addSnapshotListener
                        }
                        val list = snapshot?.documents?.mapNotNull { it.toOrder() }
                            ?.sortedByDescending { it.createdAt } ?: emptyList()
                        trySend(list)
                    }
                awaitClose { listener.remove() }
            }
        }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    // Scoped user orders (own orders + completed gifts received by email)
    val userOrders: StateFlow<List<OrderEntity>> = combine(_activeUserId, currentUser) { uid, user ->
        uid to (user?.email?.trim()?.lowercase() ?: safeCurrentUserEmail()?.trim()?.lowercase() ?: "")
    }.flatMapLatest { (uid, email) ->
        if (uid.isBlank()) {
            flowOf(emptyList())
        } else {
            val ownOrdersFlow = callbackFlow<List<OrderEntity>> {
                val listener = firestore.collection("orders")
                    .whereEqualTo("userId", uid)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "ownOrders error: ${error.message}")
                            return@addSnapshotListener
                        }
                        trySend(snapshot?.documents?.mapNotNull { it.toOrder() } ?: emptyList())
                    }
                awaitClose { listener.remove() }
            }
            val giftedOrdersFlow = if (email.isBlank()) {
                flowOf(emptyList())
            } else {
                callbackFlow<List<OrderEntity>> {
                    val listener = firestore.collection("orders")
                        .whereEqualTo("recipientEmail", email)
                        .whereEqualTo("status", "COMPLETED")
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                Log.w(TAG, "giftedOrders error: ${error.message}")
                                return@addSnapshotListener
                            }
                            trySend(snapshot?.documents?.mapNotNull { it.toOrder() } ?: emptyList())
                        }
                    awaitClose { listener.remove() }
                }
            }
            combine(ownOrdersFlow, giftedOrdersFlow) { own, gifted ->
                (own + gifted)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt }
            }
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 10. Inventory Codes Live Flow from Firestore
    val allInventoryCodes: Flow<List<InventoryCodeEntity>> = callbackFlow {
        val listener = firestore.collection("inventory_codes")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "allInventoryCodes error: ${error.message}")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toInventoryCode() } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    // 11. User Wallet Transactions Live Flow from Firestore
    val walletTransactions: StateFlow<List<WalletTransactionEntity>> = _activeUserId.flatMapLatest { uid ->
        if (uid.isBlank()) flowOf(emptyList())
        else callbackFlow {
            val listener = firestore.collection("wallet_transactions")
                .whereEqualTo("userId", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) return@addSnapshotListener
                    val list = snapshot?.documents?.mapNotNull { it.toWalletTransaction() }
                        ?.sortedByDescending { it.timestamp } ?: emptyList()
                    trySend(list)
                }
            awaitClose { listener.remove() }
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 12. User Notifications Live Flow from Firestore
    val notifications: StateFlow<List<NotificationEntity>> = _activeUserId.flatMapLatest { uid ->
        if (uid.isBlank()) flowOf(emptyList())
        else callbackFlow {
            val listener = firestore.collection("notifications")
                .whereEqualTo("userId", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) return@addSnapshotListener
                    val now = System.currentTimeMillis()
                    val docs = snapshot?.documents ?: emptyList()
                    val expiredRefs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
                    val activeList = mutableListOf<NotificationEntity>()
                    for (doc in docs) {
                        val notif = doc.toNotification() ?: continue
                        if (UserNotificationNotifier.isNotificationExpired(notif.timestamp, now)) {
                            expiredRefs.add(doc.reference)
                        } else {
                            activeList.add(notif)
                        }
                    }
                    trySend(activeList.sortedByDescending { it.timestamp })
                    if (expiredRefs.isNotEmpty()) {
                        scope.launch(Dispatchers.IO) {
                            expiredRefs.forEach { ref ->
                                runCatching { ref.delete().await() }
                            }
                        }
                    }
                }
            awaitClose { listener.remove() }
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 13. Tasks Live Flow from Firestore
    val tasks: Flow<List<TaskEntity>> = callbackFlow {
        val listener = firestore.collection("tasks")
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { it.toTask() } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    // 14. Game Scores Live Flow from Firestore
    val reactionLeaderboard: Flow<List<GameScoreEntity>> = callbackFlow {
        val listener = firestore.collection("game_scores")
            .whereEqualTo("gameType", "REACTION")
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { it.toGameScore() }
                    ?.sortedBy { it.score }
                    ?.take(20) ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    val mathLeaderboard: Flow<List<GameScoreEntity>> = callbackFlow {
        val listener = firestore.collection("game_scores")
            .whereEqualTo("gameType", "MATH")
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { it.toGameScore() }
                    ?.sortedByDescending { it.score }
                    ?.take(20) ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    fun switchUser(userId: String) {
        _activeUserId.value = userId
    }

    /**
     * Synchronizes authenticated Google account with Firestore cloud user profile.
     * Persists across app uninstalls & reinstalls.
     */
    suspend fun syncUserFromAuth(email: String, displayName: String): UserEntity = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        val authUser = FirestoreClient.safeCurrentUser()
        val isVerifiedAdmin = AuthManager.isAdminEmail(cleanEmail) && (authUser?.isEmailVerified == true)
        val role = if (isVerifiedAdmin) "ADMIN" else "USER"
        val userUid = authUser?.uid?.takeIf { it.isNotBlank() } ?: "usr_${UUID.randomUUID().toString().take(8)}"

        // Ensure live flows start observing this user immediately even if cloud write is delayed/offline
        _activeUserId.value = userUid

        val fallbackName = displayName.ifBlank { cleanEmail.substringBefore("@").ifBlank { "Member" } }.take(120)
        val fallbackUser = UserEntity(
            id = userUid,
            name = fallbackName,
            email = cleanEmail,
            role = role,
            status = "VERIFIED",
            walletBalanceInr = 0,
            sparks = 500,
            createdAt = System.currentTimeMillis()
        )

        try {
            val userDoc = firestore.collection("users").document(userUid)
            val snap = userDoc.get().await()

            if (snap.exists()) {
                val existing = snap.toUser() ?: fallbackUser
                val nextName = displayName.ifBlank { existing.name }.ifBlank { fallbackName }.take(120)
                val updated = existing.copy(
                    name = nextName,
                    role = if (isVerifiedAdmin) "ADMIN" else existing.role
                )
                try {
                    val updates = mutableMapOf<String, Any>("name" to updated.name)
                    if (isVerifiedAdmin && existing.role != "ADMIN") {
                        updates["role"] = "ADMIN"
                    }
                    userDoc.update(updates).await()
                } catch (e: Exception) {
                    Log.w(TAG, "syncUserFromAuth update skipped: ${e.message}")
                }
                upsertLeaderboardEntry(
                    userId = userUid,
                    name = updated.name,
                    email = updated.email,
                    sparks = updated.sparks,
                    tasksCompletedCount = updated.tasksCompletedCount
                )
                updated
            } else {
                val data = mapOf(
                    "userId" to userUid,
                    "id" to userUid,
                    "name" to fallbackUser.name,
                    "email" to fallbackUser.email,
                    "role" to fallbackUser.role,
                    "status" to fallbackUser.status,
                    "walletBalanceInr" to fallbackUser.walletBalanceInr,
                    "sparks" to fallbackUser.sparks,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                try {
                    userDoc.set(data).await()
                    val notifId = "notif_welcome_$userUid"
                    firestore.collection("notifications").document(notifId).set(
                        mapOf(
                            "id" to notifId,
                            "userId" to userUid,
                            "title" to "Welcome to RedeemHub!",
                            "message" to "You received 500 Sparks (₹5 discount value) as your welcome bonus.",
                            "type" to "SYSTEM",
                            "isRead" to false,
                            "timestamp" to System.currentTimeMillis()
                        )
                    ).await()
                } catch (e: Exception) {
                    Log.w(TAG, "syncUserFromAuth create skipped: ${e.message}")
                }
                upsertLeaderboardEntry(
                    userId = userUid,
                    name = fallbackUser.name,
                    email = fallbackUser.email,
                    sparks = fallbackUser.sparks,
                    tasksCompletedCount = fallbackUser.tasksCompletedCount
                )
                fallbackUser
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "syncUserFromAuth fallback used: ${e.message}")
            fallbackUser
        }
    }

    private suspend fun upsertLeaderboardEntry(
        userId: String,
        name: String,
        email: String,
        sparks: Int,
        tasksCompletedCount: Int
    ) {
        if (userId.isBlank()) return
        try {
            val safeName = name.ifBlank { email.substringBefore("@").ifBlank { "Member" } }.take(120)
            val safeSparks = sparks.coerceAtLeast(0)
            val safeTasks = tasksCompletedCount.coerceAtLeast(0)
            val combinedScore = calculateLeaderboardScore(safeSparks, safeTasks)
            firestore.collection("leaderboard_profiles").document(userId).set(
                mapOf(
                    "userId" to userId,
                    "displayName" to safeName,
                    "sparks" to safeSparks,
                    "tasksCompletedCount" to safeTasks,
                    "combinedScore" to combinedScore,
                    "updatedAt" to System.currentTimeMillis()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
        } catch (e: Exception) {
            Log.w(TAG, "upsertLeaderboardEntry warning: ${e.message}")
        }
    }

    private suspend fun syncLeaderboardProfile(userId: String) {
        if (userId.isBlank()) return
        try {
            val snap = firestore.collection("users").document(userId).get().await()
            val u = snap.toUser() ?: return
            upsertLeaderboardEntry(
                userId = u.id,
                name = u.name,
                email = u.email,
                sparks = u.sparks,
                tasksCompletedCount = u.tasksCompletedCount
            )
        } catch (e: Exception) {
            Log.w(TAG, "syncLeaderboardProfile warning: ${e.message}")
        }
    }

    fun toggleRole() {
        val current = currentUser.value ?: return
        if (AuthManager.isAdminEmail(current.email)) {
            val nextRole = if (current.role == "ADMIN") "USER" else "ADMIN"
            scope.launch(Dispatchers.IO) {
                try {
                    firestore.collection("users").document(current.id)
                        .update("role", nextRole).await()
                } catch (e: Exception) {
                    Log.w(TAG, "toggleRole warning: ${e.message}")
                }
            }
        }
    }

    // Cart operations
    fun addToCart(product: ProductEntity, variant: ProductVariantEntity) {
        val current = _cartItems.value.toMutableList()
        val index = current.indexOfFirst { it.variant.id == variant.id }
        if (index >= 0) {
            val existing = current[index]
            current[index] = existing.copy(quantity = existing.quantity + 1)
        } else {
            current.add(CartItem(product, variant, 1))
        }
        _cartItems.value = current
    }

    fun updateCartQuantity(variantId: String, delta: Int) {
        val current = _cartItems.value.toMutableList()
        val index = current.indexOfFirst { it.variant.id == variantId }
        if (index >= 0) {
            val item = current[index]
            val newQty = item.quantity + delta
            if (newQty <= 0) {
                current.removeAt(index)
            } else {
                current[index] = item.copy(quantity = newQty)
            }
            _cartItems.value = current
        }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
    }

    fun getEffectiveCodesCount(promoOffer: String, quantity: Int): Int {
        return PromoUtils.getEffectiveCodesCount(promoOffer, quantity)
    }

    /**
     * Transactional checkout directly in Firestore.
     */
    suspend fun createOrder(
        product: ProductEntity,
        variant: ProductVariantEntity,
        quantity: Int = 1,
        paymentMethod: String = PaymentCheckoutMode.ONLY_UPI,
        applySparks: Boolean = false,
        recipientEmail: String? = null
    ): Result<OrderEntity> = withContext(Dispatchers.IO) {
        try {
            val uid = _activeUserId.value.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(Exception("User not authenticated"))

            checkDailyOrderLimit(uid).getOrElse { err ->
                return@withContext Result.failure(err)
            }

            // Enforce linked task completion + admin approval before allowing purchase
            if (product.requiredTaskIds.isNotEmpty()) {
                val tasksSnap = firestore.collection("tasks").get().await()
                val activeTaskTitleMap = tasksSnap.documents.associate { doc ->
                    doc.id to (doc.getString("title") ?: doc.id)
                }
                val effectiveRequired = product.requiredTaskIds.filter { it in activeTaskTitleMap }
                if (effectiveRequired.isNotEmpty()) {
                    val approvedSubsSnap = firestore.collection("task_submissions")
                        .whereEqualTo("userId", uid)
                        .whereEqualTo("status", "APPROVED")
                        .get()
                        .await()
                    val approvedTaskIds = approvedSubsSnap.documents
                        .mapNotNull { it.getString("taskId") }
                        .toSet()
                    val missingTaskIds = effectiveRequired.filter { it !in approvedTaskIds }
                    if (missingTaskIds.isNotEmpty()) {
                        val missingNames = missingTaskIds.joinToString(", ") { id -> activeTaskTitleMap[id] ?: id }
                        return@withContext Result.failure(
                            Exception("Purchase locked! Complete & get admin approval for required task(s): $missingNames")
                        )
                    }
                }
            }

            val userDoc = firestore.collection("users").document(uid).get().await()
            val user = userDoc.toUser() ?: return@withContext Result.failure(Exception("User profile not found in cloud"))

            val safeQuantity = quantity.coerceIn(1, 10)
            val codesNeeded = getEffectiveCodesCount(variant.promoOffer, safeQuantity)
            val resolvedMode = when {
                paymentMethod == PaymentCheckoutMode.WALLET_PLUS_SPARKS -> PaymentCheckoutMode.WALLET_PLUS_SPARKS
                paymentMethod == PaymentCheckoutMode.WALLET_ONLY && applySparks -> PaymentCheckoutMode.WALLET_PLUS_SPARKS
                paymentMethod == PaymentCheckoutMode.WALLET_ONLY -> PaymentCheckoutMode.WALLET_ONLY
                paymentMethod == PaymentCheckoutMode.UPI_PLUS_SPARKS -> PaymentCheckoutMode.UPI_PLUS_SPARKS
                paymentMethod == PaymentCheckoutMode.ONLY_UPI && applySparks -> PaymentCheckoutMode.UPI_PLUS_SPARKS
                paymentMethod == PaymentCheckoutMode.UPI_PLUS_WALLET -> PaymentCheckoutMode.UPI_PLUS_WALLET
                else -> PaymentCheckoutMode.ONLY_UPI
            }

            // 1. Fetch available codes from Firestore
            val codesQuery = firestore.collection("inventory_codes")
                .whereEqualTo("variantId", variant.id)
                .whereEqualTo("status", "AVAILABLE")
                .limit(codesNeeded.toLong())
                .get()
                .await()

            val availableCodes = codesQuery.documents.mapNotNull { it.toInventoryCode() }
            if (availableCodes.size < codesNeeded) {
                val offerName = PromoUtils.describePromo(variant.promoOffer)
                return@withContext Result.failure(
                    Exception("Insufficient stock: $offerName requires $codesNeeded available codes, but only ${availableCodes.size} available in cloud database")
                )
            }

            // 2. Pricing & Sparks Calculation
            val basePrice = variant.priceInr * safeQuantity
            val activeCapPercent = _adminSparksMaxDiscountPercent.value.coerceIn(0, 100)
            val usesSparksDiscount = resolvedMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS ||
                resolvedMode == PaymentCheckoutMode.UPI_PLUS_SPARKS
            if (usesSparksDiscount && activeCapPercent <= 0) {
                return@withContext Result.failure(Exception("Sparks discount is currently disabled by Admin."))
            }
            val maxDiscountAllowedInr = (basePrice * activeCapPercent) / 100
            val cappedMaxDiscountInr = minOf(maxDiscountAllowedInr, (basePrice - 1).coerceAtLeast(0))
            val maxSparksUsable = minOf(user.sparks, cappedMaxDiscountInr * 100)
            val sparksDiscountInr = if (usesSparksDiscount) maxSparksUsable / 100 else 0
            val sparksUsed = sparksDiscountInr * 100
            val finalPayableInr = (basePrice - sparksDiscountInr).coerceAtLeast(1)

            val orderId = "ORD-${UUID.randomUUID().toString().take(8).uppercase()}"
            val idempotencyKey = "IDEM-${UUID.randomUUID().toString().take(8).uppercase()}"
            val cleanRecipient = recipientEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.take(160)
            val safeProductTitle = (product.title.trim() + if (cleanRecipient != null) " (Gift)" else "")
                .ifBlank { "Digital Gift Card" }
                .take(140)
            val safeCustomerEmail = user.email.trim().take(160)

            // 3. Instant Wallet Modes
            if (resolvedMode == PaymentCheckoutMode.WALLET_ONLY || resolvedMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS) {
                if (resolvedMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS && sparksDiscountInr <= 0) {
                    return@withContext Result.failure(Exception("Need at least 100 Sparks to use Wallet + Sparks."))
                }
                if (user.walletBalanceInr < finalPayableInr) {
                    return@withContext Result.failure(Exception("Insufficient wallet balance. Required ₹$finalPayableInr, your balance is ₹${user.walletBalanceInr}."))
                }

                val newWallet = user.walletBalanceInr - finalPayableInr
                val newSparks = user.sparks - sparksUsed
                firestore.collection("users").document(uid).update(
                    mapOf(
                        "walletBalanceInr" to newWallet,
                        "sparks" to newSparks
                    )
                ).await()
                if (sparksUsed > 0) {
                    syncLeaderboardProfile(uid)
                }

                val modeLabel = if (resolvedMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS) "Wallet + Sparks" else "Wallet"
                val txId = "tx_${UUID.randomUUID().toString().take(8)}"
                firestore.collection("wallet_transactions").document(txId).set(
                    mapOf(
                        "id" to txId,
                        "userId" to uid,
                        "title" to ("$modeLabel Purchase: ${product.title} (x$safeQuantity)" + (if (cleanRecipient != null) " [Gift for $cleanRecipient]" else "")).take(200),
                        "amount" to -finalPayableInr,
                        "type" to "PURCHASE",
                        "timestamp" to System.currentTimeMillis()
                    )
                ).await()

                val now = System.currentTimeMillis()
                for (code in availableCodes) {
                    firestore.collection("inventory_codes").document(code.id).update(
                        mapOf(
                            "status" to "DELIVERED",
                            "orderId" to orderId,
                            "assignedAt" to now
                        )
                    ).await()
                }
                syncVariantStockCount(variant.id, notifyLowStock = true)

                val joinedRevealedCodes = availableCodes.joinToString("|||") { it.encryptedCode }
                val firstExpiration = availableCodes.first().expirationDate.take(64)
                val order = OrderEntity(
                    id = orderId,
                    userId = uid,
                    customerEmail = safeCustomerEmail,
                    idempotencyKey = idempotencyKey,
                    variantId = variant.id,
                    productTitle = safeProductTitle,
                    denomination = variant.denominationInr.coerceAtLeast(1),
                    quantity = safeQuantity,
                    totalAmountInr = finalPayableInr,
                    assignedUpiAccountId = "wallet_direct",
                    assignedUpiVpa = "WALLET_BALANCE",
                    status = "COMPLETED",
                    paymentMethod = "WALLET",
                    sparksUsed = sparksUsed,
                    sparksDiscountInr = sparksDiscountInr,
                    walletPaidInr = finalPayableInr,
                    revealedCode = joinedRevealedCodes,
                    codeExpirationDate = firstExpiration,
                    createdAt = now,
                    completedAt = now,
                    recipientEmail = cleanRecipient
                )
                saveOrderToFirestore(order)

                // Notifications
                val notifId = "notif_ord_$orderId"
                firestore.collection("notifications").document(notifId).set(
                    mapOf(
                        "id" to notifId,
                        "userId" to uid,
                        "title" to "$modeLabel Purchase: $orderId".take(200),
                        "message" to "Paid ₹$finalPayableInr via $modeLabel. Voucher code & expiry delivered to Vault!".take(500),
                        "type" to "ORDER",
                        "isRead" to false,
                        "timestamp" to now
                    )
                ).await()

                return@withContext Result.success(order)
            }

            // 4. UPI Modes
            val walletPaidInr: Int
            val upiPayableInr: Int
            val appliedSparks: Int
            val appliedSparksDiscount: Int
            when (resolvedMode) {
                PaymentCheckoutMode.UPI_PLUS_WALLET -> {
                    if (user.walletBalanceInr <= 0) {
                        return@withContext Result.failure(Exception("Your wallet balance is ₹0."))
                    }
                    if (user.walletBalanceInr >= basePrice) {
                        return@withContext Result.failure(Exception("Your wallet balance covers the full price — select Wallet Only instead."))
                    }
                    walletPaidInr = user.walletBalanceInr
                    upiPayableInr = (basePrice - walletPaidInr).coerceAtLeast(1)
                    appliedSparks = 0
                    appliedSparksDiscount = 0
                }
                PaymentCheckoutMode.UPI_PLUS_SPARKS -> {
                    walletPaidInr = 0
                    upiPayableInr = finalPayableInr
                    appliedSparks = sparksUsed
                    appliedSparksDiscount = sparksDiscountInr
                }
                else -> {
                    walletPaidInr = 0
                    upiPayableInr = basePrice
                    appliedSparks = 0
                    appliedSparksDiscount = 0
                }
            }

            val assignedUpi = acquireNextUpiAccountForOrder().getOrElse { err ->
                return@withContext Result.failure(err)
            }

            if (appliedSparks > 0) {
                firestore.collection("users").document(uid).update("sparks", user.sparks - appliedSparks).await()
                syncLeaderboardProfile(uid)
            }
            if (walletPaidInr > 0) {
                firestore.collection("users").document(uid).update("walletBalanceInr", 0).await()
                val txId = "tx_${UUID.randomUUID().toString().take(8)}"
                firestore.collection("wallet_transactions").document(txId).set(
                    mapOf(
                        "id" to txId,
                        "userId" to uid,
                        "title" to "UPI + Wallet Split ($orderId): ${product.title} (x$safeQuantity)".take(200),
                        "amount" to -walletPaidInr,
                        "type" to "PURCHASE",
                        "timestamp" to System.currentTimeMillis()
                    )
                ).await()
            }

            val now = System.currentTimeMillis()
            for (code in availableCodes) {
                firestore.collection("inventory_codes").document(code.id).update(
                    mapOf(
                        "status" to "RESERVED",
                        "orderId" to orderId,
                        "assignedAt" to now
                    )
                ).await()
            }
            syncVariantStockCount(variant.id, notifyLowStock = true)

            val order = OrderEntity(
                id = orderId,
                userId = uid,
                customerEmail = safeCustomerEmail,
                idempotencyKey = idempotencyKey,
                variantId = variant.id,
                productTitle = safeProductTitle,
                denomination = variant.denominationInr.coerceAtLeast(1),
                quantity = safeQuantity,
                totalAmountInr = upiPayableInr,
                assignedUpiAccountId = assignedUpi.id.take(128),
                assignedUpiVpa = assignedUpi.upiVpa.take(140),
                status = "PENDING",
                paymentMethod = "UPI",
                sparksUsed = appliedSparks,
                sparksDiscountInr = appliedSparksDiscount,
                walletPaidInr = walletPaidInr,
                codeExpirationDate = availableCodes.firstOrNull()?.expirationDate?.take(64),
                createdAt = now,
                expiresAt = now + (5 * 60 * 1000L),
                recipientEmail = cleanRecipient
            )
            saveOrderToFirestore(order)

            val notifId = "notif_ord_$orderId"
            firestore.collection("notifications").document(notifId).set(
                mapOf(
                    "id" to notifId,
                    "userId" to uid,
                    "title" to "Order Initiated: $orderId".take(200),
                    "message" to "Pay ₹$upiPayableInr to ${assignedUpi.upiVpa} and submit UTR within 5 mins.".take(500),
                    "type" to "ORDER",
                    "isRead" to false,
                    "timestamp" to now
                )
            ).await()

            Result.success(order)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "createOrder error", e)
            Result.failure(e)
        }
    }

    private suspend fun saveOrderToFirestore(order: OrderEntity) {
        val data = mapOf(
            "id" to order.id,
            "userId" to order.userId,
            "customerEmail" to order.customerEmail,
            "idempotencyKey" to order.idempotencyKey,
            "variantId" to order.variantId,
            "productTitle" to order.productTitle,
            "denomination" to order.denomination,
            "quantity" to order.quantity,
            "totalAmountInr" to order.totalAmountInr,
            "assignedUpiAccountId" to order.assignedUpiAccountId,
            "assignedUpiVpa" to order.assignedUpiVpa,
            "utrNumber" to order.utrNumber,
            "screenshotAttached" to order.screenshotAttached,
            "status" to order.status,
            "paymentMethod" to order.paymentMethod,
            "sparksUsed" to order.sparksUsed,
            "sparksDiscountInr" to order.sparksDiscountInr,
            "walletPaidInr" to order.walletPaidInr,
            "codeExpirationDate" to order.codeExpirationDate,
            "createdAt" to FieldValue.serverTimestamp(),
            "expiresAt" to order.expiresAt,
            "completedAt" to order.completedAt,
            "revealedCode" to order.revealedCode,
            "recipientEmail" to order.recipientEmail
        ).filterValues { it != null }

        firestore.collection("orders").document(order.id).set(data).await()
    }

    suspend fun submitPaymentUtr(orderId: String, utrNumber: String, hasScreenshot: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanUtr = utrNumber.trim()
            if (cleanUtr.length !in 1..12 || !cleanUtr.all { it.isLetterOrDigit() }) {
                return@withContext Result.failure(Exception("Please enter a valid UTR or Transaction ID (1 to 12 characters)"))
            }

            val orderDoc = firestore.collection("orders").document(orderId)
            val snap = orderDoc.get().await()
            val order = snap.toOrder() ?: return@withContext Result.failure(Exception("Order not found in cloud"))

            if (order.status != "PENDING") {
                return@withContext Result.failure(Exception("Order is no longer in pending status"))
            }

            orderDoc.update(
                mapOf(
                    "utrNumber" to cleanUtr,
                    "screenshotAttached" to hasScreenshot,
                    "status" to "PROCESSING"
                )
            ).await()

            val notifId = "notif_utr_$orderId"
            firestore.collection("notifications").document(notifId).set(
                mapOf(
                    "id" to notifId,
                    "userId" to order.userId,
                    "title" to "Payment Submitted: $orderId".take(200),
                    "message" to "UTR $cleanUtr received! Administrator is independently verifying credit.".take(500),
                    "type" to "ORDER",
                    "isRead" to false,
                    "timestamp" to System.currentTimeMillis()
                )
            ).await()

            publishAdminAlert(
                alertId = "alert_utr_$orderId",
                alertType = AdminAlertType.ORDER_APPROVAL,
                title = "New Payment Approval Needed: #$orderId",
                message = "${order.productTitle} (₹${order.totalAmountInr}) • UTR $cleanUtr submitted by ${order.customerEmail}.",
                targetTab = "APPROVALS"
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "submitPaymentUtr error", e)
            Result.failure(e)
        }
    }

    suspend fun adminVerifyAndCompleteOrder(orderId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val orderDoc = firestore.collection("orders").document(orderId)
            val snap = orderDoc.get().await()
            val order = snap.toOrder() ?: return@withContext Result.failure(Exception("Order not found in cloud"))

            if (order.status == "COMPLETED") {
                return@withContext Result.failure(Exception("Order is already completed"))
            }

            val now = System.currentTimeMillis()

            // Handle Wallet Top-Up
            if (order.variantId == "WALLET_TOPUP") {
                val userDoc = firestore.collection("users").document(order.userId)
                val userSnap = userDoc.get().await()
                val user = userSnap.toUser() ?: return@withContext Result.failure(Exception("User account not found"))

                val newBalance = user.walletBalanceInr + order.totalAmountInr
                userDoc.update("walletBalanceInr", newBalance).await()

                val txId = "tx_topup_${UUID.randomUUID().toString().take(8)}"
                firestore.collection("wallet_transactions").document(txId).set(
                    mapOf(
                        "id" to txId,
                        "userId" to user.id,
                        "title" to "Verified UPI Top-Up (${order.id})".take(200),
                        "amount" to order.totalAmountInr,
                        "type" to "TOPUP",
                        "timestamp" to now
                    )
                ).await()

                orderDoc.update(
                    mapOf(
                        "status" to "COMPLETED",
                        "completedAt" to now
                    )
                ).await()

                val notifId = "notif_topup_approved_$orderId"
                firestore.collection("notifications").document(notifId).set(
                    mapOf(
                        "id" to notifId,
                        "userId" to order.userId,
                        "title" to "Wallet Top-Up Approved!",
                        "message" to "Your UPI top-up of ₹${order.totalAmountInr} has been verified and added to your wallet.",
                        "type" to "ORDER",
                        "isRead" to false,
                        "timestamp" to now
                    )
                ).await()

                markAdminAlertReadIfPrimary("alert_utr_$orderId")
                return@withContext Result.success(Unit)
            }

            // Retrieve reserved codes from Firestore first; fallback to AVAILABLE codes if hold expired
            val reservedCodesSnap = firestore.collection("inventory_codes")
                .whereEqualTo("orderId", orderId)
                .get()
                .await()

            var codesToDeliver = reservedCodesSnap.documents.mapNotNull { it.toInventoryCode() }
            if (codesToDeliver.isEmpty()) {
                val variantDoc = firestore.collection("product_variants").document(order.variantId).get().await()
                val promoOffer = variantDoc.getString("promoOffer") ?: "NONE"
                val codesNeeded = getEffectiveCodesCount(promoOffer, order.quantity)
                val availableSnap = firestore.collection("inventory_codes")
                    .whereEqualTo("variantId", order.variantId)
                    .whereEqualTo("status", "AVAILABLE")
                    .limit(codesNeeded.toLong())
                    .get()
                    .await()
                val availableList = availableSnap.documents.mapNotNull { it.toInventoryCode() }
                if (availableList.size < codesNeeded) {
                    return@withContext Result.failure(
                        Exception("Insufficient voucher stock in inventory: needs $codesNeeded available code(s), found ${availableList.size}")
                    )
                }
                codesToDeliver = availableList
            }

            for (code in codesToDeliver) {
                firestore.collection("inventory_codes").document(code.id).update(
                    mapOf(
                        "status" to "DELIVERED",
                        "orderId" to orderId,
                        "assignedAt" to now
                    )
                ).await()
            }
            val finalCodePayload = codesToDeliver.joinToString("|||") { it.encryptedCode }
            val expirationVal = codesToDeliver.first().expirationDate.take(64)
            syncVariantStockCount(order.variantId, notifyLowStock = true)

            orderDoc.update(
                mapOf(
                    "status" to "COMPLETED",
                    "completedAt" to now,
                    "revealedCode" to finalCodePayload,
                    "codeExpirationDate" to expirationVal
                )
            ).await()

            // Award bonus sparks
            val sparksReward = (order.totalAmountInr * 10).coerceAtLeast(50)
            firestore.collection("users").document(order.userId).update(
                "sparks", FieldValue.increment(sparksReward.toLong())
            ).await()
            syncLeaderboardProfile(order.userId)

            val notifId = "notif_order_approved_$orderId"
            firestore.collection("notifications").document(notifId).set(
                mapOf(
                    "id" to notifId,
                    "userId" to order.userId,
                    "title" to "Order Approved & Delivered!",
                    "message" to "Your order for '${order.productTitle}' has been approved and delivered to your Vault.",
                    "type" to "ORDER",
                    "isRead" to false,
                    "timestamp" to now
                )
            ).await()

            markAdminAlertReadIfPrimary("alert_utr_$orderId")

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "adminVerifyAndCompleteOrder error", e)
            Result.failure(e)
        }
    }

    suspend fun upsertGiftedOrdersFromCloud(cloudOrders: List<OrderEntity>) = withContext(Dispatchers.IO) {
        for (order in cloudOrders) {
            saveOrderToFirestore(order)
        }
    }

    suspend fun adminCancelOrder(orderId: String, reason: String = "Payment credit not verified"): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val orderDoc = firestore.collection("orders").document(orderId)
            val snap = orderDoc.get().await()
            val order = snap.toOrder() ?: return@withContext Result.failure(Exception("Order not found in cloud"))

            if (order.status == "CANCELLED" || order.status == "EXPIRED") {
                return@withContext Result.failure(Exception("Order is already ${order.status.lowercase()}"))
            }

            // Release reserved codes back to AVAILABLE in Firestore
            if (order.variantId != "WALLET_TOPUP") {
                val codesSnap = firestore.collection("inventory_codes")
                    .whereEqualTo("orderId", orderId)
                    .get()
                    .await()
                for (doc in codesSnap.documents) {
                    doc.reference.update(
                        mapOf(
                            "status" to "AVAILABLE",
                            "orderId" to null,
                            "assignedAt" to null
                        )
                    ).await()
                }
                syncVariantStockCount(order.variantId)
            }

            // Refund sparks and split wallet if applicable
            if (order.sparksUsed > 0) {
                firestore.collection("users").document(order.userId).update(
                    "sparks", FieldValue.increment(order.sparksUsed.toLong())
                ).await()
                syncLeaderboardProfile(order.userId)
            }

            if (order.status != "COMPLETED" && order.walletPaidInr > 0 && order.variantId != "WALLET_TOPUP") {
                firestore.collection("users").document(order.userId).update(
                    "walletBalanceInr", FieldValue.increment(order.walletPaidInr.toLong())
                ).await()
                val txId = "tx_refund_${UUID.randomUUID().toString().take(8)}"
                firestore.collection("wallet_transactions").document(txId).set(
                    mapOf(
                        "id" to txId,
                        "userId" to order.userId,
                        "title" to "Refund: Cancelled Order $orderId".take(200),
                        "amount" to order.walletPaidInr,
                        "type" to "CASHBACK",
                        "timestamp" to System.currentTimeMillis()
                    )
                ).await()
            }

            orderDoc.update("status", "CANCELLED").await()
            markAdminAlertReadIfPrimary("alert_utr_$orderId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "adminCancelOrder error", e)
            Result.failure(e)
        }
    }

    suspend fun runExpiryCron(): CronResult = withContext(Dispatchers.IO) {
        try {
            val authEmail = safeCurrentUserEmail()
            val uid = _activeUserId.value
            if (uid.isBlank()) {
                return@withContext CronResult(0, 0, 0, message = "Skipped: no active user")
            }

            val now = System.currentTimeMillis()
            val baseQuery = if (AuthManager.isAdminEmail(authEmail)) {
                firestore.collection("orders")
                    .whereEqualTo("status", "PENDING")
                    .whereLessThan("expiresAt", now)
                    .limit(100)
            } else {
                firestore.collection("orders")
                    .whereEqualTo("userId", uid)
                    .whereEqualTo("status", "PENDING")
                    .whereLessThan("expiresAt", now)
                    .limit(50)
            }

            val expiredPendingSnap = baseQuery.get().await()
            val expiredOrders = expiredPendingSnap.documents.mapNotNull { it.toOrder() }
            var expiredCount = 0
            var stockReturned = 0

            val isAdminUser = AuthManager.isAdminEmail(authEmail)
            for (order in expiredOrders) {
                firestore.collection("orders").document(order.id).update("status", "EXPIRED").await()
                expiredCount++

                if (order.variantId != "WALLET_TOPUP") {
                    runCatching {
                        val codesSnap = firestore.collection("inventory_codes")
                            .whereEqualTo("orderId", order.id)
                            .get()
                            .await()
                        for (doc in codesSnap.documents) {
                            doc.reference.update(
                                mapOf(
                                    "status" to "AVAILABLE",
                                    "orderId" to null,
                                    "assignedAt" to null
                                )
                            ).await()
                        }
                        syncVariantStockCount(order.variantId)
                        stockReturned += codesSnap.size()
                    }.onFailure { err ->
                        Log.w(TAG, "runExpiryCron code release warning for ${order.id}: ${err.message}")
                    }
                }

                if (order.sparksUsed > 0) {
                    runCatching {
                        firestore.collection("users").document(order.userId).update(
                            "sparks", FieldValue.increment(order.sparksUsed.toLong())
                        ).await()
                        syncLeaderboardProfile(order.userId)
                    }.onFailure { err ->
                        Log.w(TAG, "runExpiryCron sparks refund warning for ${order.id}: ${err.message}")
                    }
                }

                if (order.walletPaidInr > 0 && order.variantId != "WALLET_TOPUP") {
                    runCatching {
                        firestore.collection("users").document(order.userId).update(
                            "walletBalanceInr", FieldValue.increment(order.walletPaidInr.toLong())
                        ).await()
                    }.onFailure { err ->
                        Log.w(TAG, "runExpiryCron wallet refund warning for ${order.id}: ${err.message}")
                    }
                }
            }

            CronResult(
                processedCount = expiredOrders.size,
                expiredCount = expiredCount,
                stockReturnedCount = stockReturned,
                message = "Cron execution completed: $expiredCount orders expired, $stockReturned codes returned."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "runExpiryCron skipped: ${e.message}")
            CronResult(0, 0, 0, message = "Cron check deferred")
        }
    }

    private suspend fun syncVariantStockCount(variantId: String, notifyLowStock: Boolean = false) {
        if (variantId.isBlank() || variantId == "WALLET_TOPUP") return
        try {
            val availableSnap = firestore.collection("inventory_codes")
                .whereEqualTo("variantId", variantId)
                .whereEqualTo("status", "AVAILABLE")
                .get()
                .await()
            val count = availableSnap.size()
            firestore.collection("product_variants").document(variantId)
                .update("stockCount", count).await()

            if (notifyLowStock && count <= 2) {
                val variantDoc = firestore.collection("product_variants").document(variantId).get().await()
                val productId = variantDoc.getString("productId") ?: ""
                val denom = (variantDoc.getLong("denominationInr") ?: 0L).toInt()
                val productTitle = if (productId.isNotBlank()) {
                    firestore.collection("products").document(productId).get().await().getString("title") ?: "Gift Card"
                } else "Gift Card"
                val today = currentDateKey()
                val level = if (count == 0) "out" else "low"
                publishAdminAlert(
                    alertId = "alert_stock_${variantId}_${today}_$level",
                    alertType = AdminAlertType.LOW_STOCK,
                    title = if (count == 0) "Out of Stock: $productTitle" else "Low Stock Warning: $productTitle",
                    message = if (count == 0) {
                        "$productTitle (₹$denom) now has 0 codes left in inventory."
                    } else {
                        "$productTitle (₹$denom) is down to $count available voucher code(s)."
                    },
                    targetTab = "INVENTORY"
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "syncVariantStockCount error: ${e.message}")
        }
    }

    suspend fun addCodesByProductId(
        productId: String,
        variantId: String? = null,
        rawCodesText: String,
        expirationDate: String = "31 Dec 2027"
    ): Result<Pair<ProductEntity, ImportResult>> = withContext(Dispatchers.IO) {
        try {
            val cleanId = productId.trim()
            if (cleanId.isBlank()) return@withContext Result.failure(Exception("Please enter a Product ID"))

            val prodDoc = firestore.collection("products").document(cleanId).get().await()
            val product = prodDoc.toProduct()
                ?: return@withContext Result.failure(Exception("No product found with ID '$cleanId' in cloud"))

            val variantsSnap = firestore.collection("product_variants")
                .whereEqualTo("productId", product.id)
                .get()
                .await()
            val productVariants = variantsSnap.documents.mapNotNull { it.toProductVariant() }
            val targetVariant = if (!variantId.isNullOrBlank()) {
                productVariants.find { it.id == variantId } ?: productVariants.firstOrNull()
            } else {
                productVariants.firstOrNull()
            } ?: run {
                val defaultVar = ProductVariantEntity(
                    id = "var_${UUID.randomUUID().toString().take(8)}",
                    productId = product.id,
                    denominationInr = 500,
                    discountPercent = 0,
                    priceInr = 500,
                    stockCount = 0
                )
                firestore.collection("product_variants").document(defaultVar.id).set(
                    mapOf(
                        "id" to defaultVar.id,
                        "productId" to defaultVar.productId,
                        "denominationInr" to defaultVar.denominationInr,
                        "discountPercent" to defaultVar.discountPercent,
                        "priceInr" to defaultVar.priceInr,
                        "stockCount" to defaultVar.stockCount,
                        "promoOffer" to defaultVar.promoOffer
                    )
                ).await()
                defaultVar
            }

            val parsedLines = rawCodesText.split("\n", ",", ";")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(250)

            if (parsedLines.isEmpty()) return@withContext Result.failure(Exception("Please enter at least one gift card code"))

            val uniqueLines = parsedLines.distinct()
            var duplicateCount = parsedLines.size - uniqueLines.size
            var successCount = 0
            val safeExpiry = expirationDate.trim().ifBlank { "31 Dec 2027" }.take(64)

            for (plainCode in uniqueLines) {
                val fingerprint = InventoryCrypto.generateFingerprint(plainCode)
                val existing = firestore.collection("inventory_codes")
                    .whereEqualTo("hmacFingerprint", fingerprint)
                    .limit(1)
                    .get()
                    .await()

                if (!existing.isEmpty) {
                    duplicateCount++
                } else {
                    val encrypted = InventoryCrypto.encryptCode(plainCode)
                    val codeId = "code_${UUID.randomUUID().toString().take(10)}"
                    firestore.collection("inventory_codes").document(codeId).set(
                        mapOf(
                            "id" to codeId,
                            "variantId" to targetVariant.id,
                            "encryptedCode" to encrypted,
                            "hmacFingerprint" to fingerprint,
                            "expirationDate" to safeExpiry,
                            "status" to "AVAILABLE"
                        )
                    ).await()
                    successCount++
                }
            }

            syncVariantStockCount(targetVariant.id)
            Result.success(product to ImportResult(successCount, duplicateCount, parsedLines.size))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "addCodesByProductId error", e)
            Result.failure(e)
        }
    }

    suspend fun importInventoryCodes(
        variantId: String,
        rawCodesText: String,
        expirationDate: String = "31 Dec 2027"
    ): Result<ImportResult> = withContext(Dispatchers.IO) {
        try {
            val cleanVariantId = variantId.trim()
            if (cleanVariantId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Please select a product variant"))
            }
            val parsedLines = rawCodesText.split("\n", ",", ";")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(250)
            if (parsedLines.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Please enter at least one code"))
            }

            val uniqueLines = parsedLines.distinct()
            var duplicateCount = parsedLines.size - uniqueLines.size
            var successCount = 0
            val safeExpiry = expirationDate.trim().ifBlank { "31 Dec 2027" }.take(64)

            for (plainCode in uniqueLines) {
                val fingerprint = InventoryCrypto.generateFingerprint(plainCode)
                val existing = firestore.collection("inventory_codes")
                    .whereEqualTo("hmacFingerprint", fingerprint)
                    .limit(1)
                    .get()
                    .await()

                if (!existing.isEmpty) {
                    duplicateCount++
                } else {
                    val encrypted = InventoryCrypto.encryptCode(plainCode)
                    val codeId = "code_${UUID.randomUUID().toString().take(10)}"
                    firestore.collection("inventory_codes").document(codeId).set(
                        mapOf(
                            "id" to codeId,
                            "variantId" to cleanVariantId,
                            "encryptedCode" to encrypted,
                            "hmacFingerprint" to fingerprint,
                            "expirationDate" to safeExpiry,
                            "status" to "AVAILABLE"
                        )
                    ).await()
                    successCount++
                }
            }

            syncVariantStockCount(cleanVariantId)
            Result.success(ImportResult(successCount, duplicateCount, parsedLines.size))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "importInventoryCodes error", e)
            Result.failure(e)
        }
    }

    suspend fun generateStockCodes(
        variantId: String,
        count: Int,
        brandPrefix: String = "RED",
        expirationDate: String = "31 Dec 2027"
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val cleanVariantId = variantId.trim()
            if (cleanVariantId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("No variant selected"))
            }
            val safeCount = count.coerceIn(1, 100)
            val safeExpiry = expirationDate.trim().ifBlank { "31 Dec 2027" }.take(64)
            for (i in 1..safeCount) {
                val plain = InventoryCrypto.generateRandomVoucherCode(brandPrefix)
                val encrypted = InventoryCrypto.encryptCode(plain)
                val hmac = InventoryCrypto.generateFingerprint(plain)
                val codeId = "gen_${UUID.randomUUID().toString().take(10)}"
                firestore.collection("inventory_codes").document(codeId).set(
                    mapOf(
                        "id" to codeId,
                        "variantId" to cleanVariantId,
                        "encryptedCode" to encrypted,
                        "hmacFingerprint" to hmac,
                        "expirationDate" to safeExpiry,
                        "status" to "AVAILABLE"
                    )
                ).await()
            }
            syncVariantStockCount(cleanVariantId)
            Result.success(safeCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateStockCodes error", e)
            Result.failure(e)
        }
    }

    private fun currentDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private suspend fun acquireNextUpiAccountForOrder(): Result<UpiAccountEntity> = upiRotationMutex.withLock {
        withContext(Dispatchers.IO) {
            val accountsSnap = firestore.collection("upi_accounts")
                .whereEqualTo("isActive", true)
                .get()
                .await()

            val activeAccounts = accountsSnap.documents.mapNotNull { it.toUpiAccount() }
            if (activeAccounts.isEmpty()) {
                return@withContext Result.failure(Exception("No active UPI accounts configured by Admin"))
            }

            val today = currentDateKey()
            val valid = activeAccounts.filter {
                it.lastUsedDate != today || (!it.isPausedByLimit && it.dailyOrderCount < it.dailyLimit)
            }
            val chosen = valid.minByOrNull { if (it.lastUsedDate == today) it.dailyOrderCount else 0 }
                ?: activeAccounts.minByOrNull { it.lastAssignedAt }
                ?: activeAccounts.first()

            val newCount = if (chosen.lastUsedDate == today) chosen.dailyOrderCount + 1 else 1
            val reachedLimit = newCount >= chosen.dailyLimit
            firestore.collection("upi_accounts").document(chosen.id).update(
                mapOf(
                    "dailyOrderCount" to newCount,
                    "receivedOrderCount" to FieldValue.increment(1),
                    "lastUsedDate" to today,
                    "lastAssignedAt" to System.currentTimeMillis(),
                    "isPausedByLimit" to reachedLimit
                )
            ).await()

            if (reachedLimit) {
                publishAdminAlert(
                    alertId = "alert_upi_limit_${chosen.id}_$today",
                    alertType = AdminAlertType.UPI_LIMIT,
                    title = "UPI Daily Limit Reached",
                    message = "${chosen.upiVpa} (${chosen.accountName}) reached $newCount/${chosen.dailyLimit} orders today and was auto-paused.",
                    targetTab = "UPI"
                )
                val otherRemaining = valid.any { it.id != chosen.id }
                if (!otherRemaining) {
                    publishAdminAlert(
                        alertId = "alert_upi_exhausted_$today",
                        alertType = AdminAlertType.UPI_EXHAUSTED,
                        title = "URGENT: All UPI IDs At Daily Limit",
                        message = "All active receiving UPI accounts have hit their daily limit. Unpause or add a VPA to keep checkout smooth.",
                        targetTab = "UPI"
                    )
                }
            }

            Result.success(chosen.copy(dailyOrderCount = newCount, lastUsedDate = today, isPausedByLimit = reachedLimit))
        }
    }

    suspend fun addUpiAccount(name: String, vpa: String, bank: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanName = name.trim().take(120)
            val cleanVpa = vpa.trim()
            val cleanBank = bank.trim().ifBlank { "UPI Bank" }.take(100)
            if (cleanName.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Account holder name is required"))
            }
            if (!CatalogValidation.isValidUpiVpa(cleanVpa)) {
                return@withContext Result.failure(IllegalArgumentException("Enter a valid UPI VPA (e.g. name@bank)"))
            }
            val accountId = "upi_${UUID.randomUUID().toString().take(8)}"
            val data = mapOf(
                "id" to accountId,
                "accountName" to cleanName,
                "upiVpa" to cleanVpa,
                "bankName" to cleanBank,
                "isActive" to true,
                "priorityOrder" to 0,
                "receivedOrderCount" to 0,
                "dailyOrderCount" to 0,
                "dailyLimit" to 10,
                "lastUsedDate" to "",
                "lastAssignedAt" to 0L,
                "isPausedByLimit" to false
            )
            firestore.collection("upi_accounts").document(accountId).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "addUpiAccount error", e)
            Result.failure(e)
        }
    }

    suspend fun toggleUpiAccountStatus(account: UpiAccountEntity): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val today = currentDateKey()
            val unpausingLimit = account.isPausedByLimit
            val newActive = if (unpausingLimit) true else !account.isActive
            val updates = mutableMapOf<String, Any>(
                "isActive" to newActive,
                "isPausedByLimit" to false
            )
            if (newActive) {
                updates["dailyOrderCount"] = 0
                updates["lastUsedDate"] = today
            }
            firestore.collection("upi_accounts").document(account.id).update(updates).await()
            if (newActive) {
                markAdminAlertReadIfPrimary("alert_upi_limit_${account.id}_$today")
                markAdminAlertReadIfPrimary("alert_upi_exhausted_$today")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun initiateWalletTopUp(amount: Int): Result<OrderEntity> = withContext(Dispatchers.IO) {
        try {
            if (amount !in 1..50000) {
                return@withContext Result.failure(IllegalArgumentException("Enter a valid top-up amount"))
            }
            val uid = _activeUserId.value.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(Exception("User not authenticated"))

            checkDailyOrderLimit(uid).getOrElse { err ->
                return@withContext Result.failure(err)
            }

            val userDoc = firestore.collection("users").document(uid).get().await()
            val user = userDoc.toUser() ?: return@withContext Result.failure(Exception("User not found"))

            val assignedUpi = acquireNextUpiAccountForOrder().getOrElse { err ->
                return@withContext Result.failure(err)
            }

            val now = System.currentTimeMillis()
            val orderId = "TOPUP-${UUID.randomUUID().toString().take(8).uppercase()}"
            val topUpOrder = OrderEntity(
                id = orderId,
                userId = uid,
                customerEmail = user.email.trim().take(160),
                idempotencyKey = "IDEM-${UUID.randomUUID().toString().take(8).uppercase()}",
                variantId = "WALLET_TOPUP",
                productTitle = "Wallet Balance Top-Up (₹$amount)".take(140),
                denomination = amount,
                quantity = 1,
                totalAmountInr = amount,
                assignedUpiAccountId = assignedUpi.id.take(128),
                assignedUpiVpa = assignedUpi.upiVpa.take(140),
                status = "PENDING",
                paymentMethod = "UPI",
                createdAt = now,
                expiresAt = now + (5 * 60 * 1000L)
            )

            saveOrderToFirestore(topUpOrder)
            Result.success(topUpOrder)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "initiateWalletTopUp error", e)
            Result.failure(e)
        }
    }

    suspend fun completeTask(taskId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val uid = _activeUserId.value.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(Exception("User not authenticated"))
            val taskRef = firestore.collection("tasks").document(taskId)
            val taskDoc = taskRef.get().await()
            if (!taskDoc.exists()) {
                return@withContext Result.failure(Exception("Task not found"))
            }
            if (taskDoc.getBoolean("isCompleted") == true) {
                return@withContext Result.failure(Exception("Task is already completed"))
            }
            val rewardType = taskDoc.getString("rewardType") ?: "COINS"
            val reward = (taskDoc.getLong("rewardAmount") ?: taskDoc.getLong("rewardCoins") ?: 100L).toInt().coerceAtLeast(1)
            val taskTitle = (taskDoc.getString("title") ?: "Task").take(150)
            val now = System.currentTimeMillis()

            val userDoc = firestore.collection("users").document(uid)
            if (rewardType == "WALLET") {
                userDoc.update(
                    mapOf(
                        "walletBalanceInr" to FieldValue.increment(reward.toLong()),
                        "tasksCompletedCount" to FieldValue.increment(1)
                    )
                ).await()
                val txId = "tx_task_${UUID.randomUUID().toString().take(8)}"
                firestore.collection("wallet_transactions").document(txId).set(
                    mapOf(
                        "id" to txId,
                        "userId" to uid,
                        "title" to "Completed Task: $taskTitle".take(200),
                        "amount" to reward,
                        "type" to "TOPUP",
                        "timestamp" to now
                    )
                ).await()
            } else {
                userDoc.update(
                    mapOf(
                        "sparks" to FieldValue.increment(reward.toLong()),
                        "tasksCompletedCount" to FieldValue.increment(1)
                    )
                ).await()
                val txId = "tx_task_${UUID.randomUUID().toString().take(8)}"
                firestore.collection("wallet_transactions").document(txId).set(
                    mapOf(
                        "id" to txId,
                        "userId" to uid,
                        "title" to "Completed Task: $taskTitle".take(200),
                        "amount" to 0,
                        "type" to "REWARD",
                        "timestamp" to now
                    )
                ).await()
            }

            taskRef.update("isCompleted", true).await()
            syncLeaderboardProfile(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "completeTask error", e)
            Result.failure(e)
        }
    }

    suspend fun recordGameScore(gameType: String, score: Int, rating: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val uid = _activeUserId.value.takeIf { it.isNotBlank() } ?: FirestoreClient.safeCurrentUserUid() ?: ""
            if (uid.isBlank()) return@withContext Result.failure(Exception("User not authenticated"))
            if (gameType !in listOf("REACTION", "MATH", "SPEED_ARENA")) {
                return@withContext Result.failure(Exception("Invalid game type"))
            }

            val startOfToday = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val scoresSnap = firestore.collection("game_scores")
                .whereEqualTo("userId", uid)
                .whereEqualTo("gameType", gameType)
                .get()
                .await()
            val todayPlays = scoresSnap.documents.mapNotNull { it.toGameScore() }
                .count { it.timestamp >= startOfToday }
            if (todayPlays >= 3) {
                return@withContext Result.failure(Exception("Daily play limit reached: you can play each game up to 3 times per day."))
            }

            val scoreId = "score_${UUID.randomUUID().toString().take(8)}"
            val data = mapOf(
                "id" to scoreId,
                "userId" to uid,
                "gameType" to gameType,
                "score" to score,
                "rating" to rating.take(80),
                "challengeToken" to UUID.randomUUID().toString().take(12),
                "timestamp" to System.currentTimeMillis()
            )
            firestore.collection("game_scores").document(scoreId).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "recordGameScore error: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun markNotificationsRead() = withContext(Dispatchers.IO) {
        try {
            val uid = _activeUserId.value.takeIf { it.isNotBlank() } ?: return@withContext
            val unreadSnap = firestore.collection("notifications")
                .whereEqualTo("userId", uid)
                .whereEqualTo("isRead", false)
                .get()
                .await()
            for (doc in unreadSnap.documents) {
                doc.reference.update("isRead", true).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "markNotificationsRead warning: ${e.message}")
        }
    }

    private suspend fun publishAdminAlert(
        alertId: String,
        alertType: String,
        title: String,
        message: String,
        targetTab: String
    ) {
        val uid = FirestoreClient.safeCurrentUserUid()?.takeIf { it.isNotBlank() } ?: _activeUserId.value
        if (uid.isBlank()) return
        val safeId = alertId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        if (safeId.isBlank()) return
        try {
            val now = System.currentTimeMillis()
            val payload = mapOf(
                "id" to safeId,
                "alertType" to alertType,
                "title" to title.trim().take(150),
                "message" to message.trim().take(380),
                "targetTab" to targetTab,
                "isRead" to false,
                "triggeredByUid" to uid,
                "createdAt" to now
            )
            firestore.collection("admin_alerts").document(safeId).set(payload).await()

            // Only primary alert admin has delete permissions per firestore.rules
            if (AuthManager.isPrimaryAlertAdminEmail(safeCurrentUserEmail())) {
                val oneHourAgo = now - AdminAlertNotifier.NOTIFICATION_TTL_MS
                val oldDocs = firestore.collection("admin_alerts")
                    .whereLessThan("createdAt", oneHourAgo)
                    .get()
                    .await()
                for (doc in oldDocs.documents) {
                    runCatching { doc.reference.delete().await() }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "publishAdminAlert warning: ${e.message}")
        }
    }

    private suspend fun markAdminAlertReadIfPrimary(alertId: String) {
        if (!AuthManager.isPrimaryAlertAdminEmail(safeCurrentUserEmail())) return
        val safeId = alertId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        if (safeId.isBlank()) return
        try {
            firestore.collection("admin_alerts").document(safeId).update("isRead", true).await()
        } catch (_: Exception) {
            // Document may not exist if alert was already dismissed
        }
    }

    suspend fun markAllAdminAlertsRead() = withContext(Dispatchers.IO) {
        if (!AuthManager.isPrimaryAlertAdminEmail(safeCurrentUserEmail())) return@withContext
        try {
            val unreadSnap = firestore.collection("admin_alerts")
                .whereEqualTo("isRead", false)
                .get()
                .await()
            for (doc in unreadSnap.documents) {
                doc.reference.update("isRead", true).await()
            }
        } catch (e: Exception) {
            Log.w(TAG, "markAllAdminAlertsRead warning: ${e.message}")
        }
    }

    suspend fun adminSendCampaignNotification(title: String, message: String, targetEmail: String?): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!AuthManager.isAdminEmail(safeCurrentUserEmail())) {
                return@withContext Result.failure(Exception("Admin Google account required"))
            }
            val cleanTitle = title.trim().take(150)
            val cleanMsg = message.trim().take(500)
            if (cleanTitle.isEmpty() || cleanMsg.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Title and message are required"))
            }
            val now = System.currentTimeMillis()

            if (!targetEmail.isNullOrBlank()) {
                val target = targetEmail.trim().lowercase()
                val userSnap = firestore.collection("users")
                    .whereEqualTo("email", target)
                    .get()
                    .await()
                val targetUid = userSnap.documents.firstOrNull()?.id ?: target
                val notifId = "notif_campaign_${UUID.randomUUID().toString().take(8)}"
                firestore.collection("notifications").document(notifId).set(
                    mapOf(
                        "id" to notifId,
                        "userId" to targetUid,
                        "title" to cleanTitle,
                        "message" to cleanMsg,
                        "type" to "PROMO",
                        "isRead" to false,
                        "timestamp" to now
                    )
                ).await()
            } else {
                val usersSnap = firestore.collection("users").get().await()
                for (userDoc in usersSnap.documents) {
                    val uid = userDoc.id
                    val notifId = "notif_campaign_${UUID.randomUUID().toString().take(8)}"
                    firestore.collection("notifications").document(notifId).set(
                        mapOf(
                            "id" to notifId,
                            "userId" to uid,
                            "title" to cleanTitle,
                            "message" to cleanMsg,
                            "type" to "PROMO",
                            "isRead" to false,
                            "timestamp" to now
                        )
                    ).await()
                }
            }
            // Clean up any user notifications older than 1 hour to save database space
            runCatching {
                val oneHourAgo = now - UserNotificationNotifier.NOTIFICATION_TTL_MS
                val expiredNotifs = firestore.collection("notifications")
                    .whereLessThan("timestamp", oneHourAgo)
                    .get()
                    .await()
                for (doc in expiredNotifs.documents) {
                    runCatching { doc.reference.delete().await() }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "adminSendCampaignNotification error", e)
            Result.failure(e)
        }
    }

    suspend fun transferGiftCode(codeId: String, recipientEmail: String, currentUserId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanEmail = recipientEmail.trim().lowercase().take(160)
            if (!CatalogValidation.isValidEmail(cleanEmail)) {
                return@withContext Result.failure(IllegalArgumentException("Enter a valid recipient email address"))
            }
            val orderSnap = firestore.collection("orders")
                .whereEqualTo("userId", currentUserId)
                .whereEqualTo("status", "COMPLETED")
                .get()
                .await()

            val matchingOrder = orderSnap.documents.firstOrNull { it.id == codeId || it.getString("revealedCode") == codeId }
            if (matchingOrder != null) {
                matchingOrder.reference.update("recipientEmail", cleanEmail).await()
                Result.success(Unit)
            } else {
                Result.failure(Exception("Order code not found in cloud"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addProduct(
        title: String,
        categoryId: String,
        brand: String,
        description: String,
        badge: String,
        rating: Float = 4.8f,
        startColor: String = "#1E88E5",
        endColor: String = "#0D47A1",
        denominationInr: Int = 500,
        sellingPriceInr: Int = 450,
        stockCount: Int = 0,
        promoOffer: String = "NONE",
        customProductId: String = "",
        imageUrl: String = "",
        requiredTaskIds: List<String> = emptyList()
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val uid = _activeUserId.value.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(Exception("User session missing. Please sign in again."))
            if (!AuthManager.isAdminEmail(safeCurrentUserEmail())) {
                return@withContext Result.failure(Exception("Admin Google account required to create products."))
            }

            val cleanTitle = title.trim().take(120)
            if (cleanTitle.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Product title cannot be empty"))
            }
            val cleanBrand = brand.trim().ifBlank { cleanTitle.split(" ").firstOrNull().orEmpty().ifBlank { "RedeemHub" } }.take(100)
            val cleanCategoryId = CatalogValidation.sanitizeFirestoreId(categoryId.ifBlank { "cat_gaming" }, "cat")
            val safeOrig = denominationInr.coerceAtLeast(1)
            val safeSell = sellingPriceInr.coerceIn(1, safeOrig)
            val safeStock = stockCount.coerceAtLeast(0)

            val prodId = if (customProductId.isNotBlank()) {
                CatalogValidation.sanitizeFirestoreId(customProductId, "prod")
            } else {
                "prod_${UUID.randomUUID().toString().take(8)}"
            }
            if (!CatalogValidation.isValidFirestoreId(prodId)) {
                return@withContext Result.failure(IllegalArgumentException("Invalid product ID format"))
            }

            if (customProductId.isNotBlank()) {
                val existingDoc = firestore.collection("products").document(prodId).get().await()
                if (existingDoc.exists()) {
                    return@withContext Result.failure(IllegalArgumentException("Product ID '$prodId' already exists. Choose a different ID."))
                }
            }

            val variantId = "var_${UUID.randomUUID().toString().take(8)}"
            val prodData = mapOf(
                "id" to prodId,
                "categoryId" to cleanCategoryId,
                "title" to cleanTitle,
                "description" to description.trim().take(1000),
                "brand" to cleanBrand,
                "badge" to badge.trim().ifBlank { "FEATURED" }.take(60),
                "rating" to rating.toDouble().coerceIn(0.0, 5.0),
                "colorGradientStart" to startColor.ifBlank { "#1E88E5" }.take(20),
                "colorGradientEnd" to endColor.ifBlank { "#0D47A1" }.take(20),
                "imageUrl" to imageUrl.trim().take(2000),
                "isActive" to true,
                "requiredTaskIds" to requiredTaskIds
            )

            val disc = ((safeOrig - safeSell) * 100 / safeOrig).coerceAtLeast(0)
            val varData = mapOf(
                "id" to variantId,
                "productId" to prodId,
                "denominationInr" to safeOrig,
                "discountPercent" to disc,
                "priceInr" to safeSell,
                "stockCount" to safeStock,
                "promoOffer" to promoOffer.ifBlank { "NONE" }
            )

            val batch = firestore.batch()
            batch.set(firestore.collection("products").document(prodId), prodData)
            batch.set(firestore.collection("product_variants").document(variantId), varData)
            batch.commit().await()

            Log.d(TAG, "Created product $prodId with variant $variantId by $uid")
            Result.success(prodId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "addProduct error", e)
            Result.failure(e)
        }
    }

    suspend fun updateProduct(product: ProductEntity): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanTitle = product.title.trim().take(120)
            if (cleanTitle.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Product title cannot be empty"))
            }
            val cleanBrand = product.brand.trim().ifBlank { "RedeemHub" }.take(100)
            firestore.collection("products").document(product.id).update(
                mapOf(
                    "title" to cleanTitle,
                    "description" to product.description.trim().take(1000),
                    "brand" to cleanBrand,
                    "badge" to product.badge.trim().ifBlank { "FEATURED" }.take(60),
                    "rating" to product.rating.toDouble().coerceIn(0.0, 5.0),
                    "colorGradientStart" to product.colorGradientStart.ifBlank { "#1E88E5" }.take(20),
                    "colorGradientEnd" to product.colorGradientEnd.ifBlank { "#0D47A1" }.take(20),
                    "imageUrl" to product.imageUrl.trim().take(2000),
                    "isActive" to product.isActive,
                    "requiredTaskIds" to product.requiredTaskIds
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "updateProduct error", e)
            Result.failure(e)
        }
    }

    suspend fun updateVariantPromoOffer(variantId: String, promoOffer: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!AuthManager.isAdminEmail(safeCurrentUserEmail())) {
                return@withContext Result.failure(Exception("Admin Google account required"))
            }
            firestore.collection("product_variants").document(variantId)
                .update("promoOffer", promoOffer.ifBlank { "NONE" })
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "updateVariantPromoOffer error", e)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val varsSnap = firestore.collection("product_variants").whereEqualTo("productId", productId).get().await()
            for (doc in varsSnap.documents) {
                val codesSnap = firestore.collection("inventory_codes").whereEqualTo("variantId", doc.id).get().await()
                for (codeDoc in codesSnap.documents) {
                    codeDoc.reference.delete().await()
                }
                doc.reference.delete().await()
            }
            firestore.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "deleteProduct error", e)
            Result.failure(e)
        }
    }

    suspend fun toggleProductActive(productId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val doc = firestore.collection("products").document(productId)
            val snap = doc.get().await()
            val cur = snap.getBoolean("isActive") ?: true
            doc.update("isActive", !cur).await()
            Result.success(!cur)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun revokeCode(codeId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            firestore.collection("inventory_codes").document(codeId).update("status", "REVOKED").await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun bulkRevokeCodes(codeIds: List<String>): Result<Int> = withContext(Dispatchers.IO) {
        try {
            for (id in codeIds) {
                firestore.collection("inventory_codes").document(id).update("status", "REVOKED").await()
            }
            Result.success(codeIds.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun bulkUpdateExpiry(codeIds: List<String>, newExpiry: String): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val safeExpiry = newExpiry.trim().ifBlank { "31 Dec 2027" }.take(64)
            for (id in codeIds) {
                firestore.collection("inventory_codes").document(id).update("expirationDate", safeExpiry).await()
            }
            Result.success(codeIds.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCode(codeId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val ref = firestore.collection("inventory_codes").document(codeId)
            val variantId = ref.get().await().getString("variantId")
            ref.delete().await()
            if (!variantId.isNullOrBlank()) {
                syncVariantStockCount(variantId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteUser(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            firestore.collection("users").document(userId).delete().await()
            runCatching { firestore.collection("leaderboard_profiles").document(userId).delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllNonAdminUsers(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val usersSnap = firestore.collection("users").whereEqualTo("role", "USER").get().await()
            for (doc in usersSnap.documents) {
                doc.reference.delete().await()
                runCatching { firestore.collection("leaderboard_profiles").document(doc.id).delete().await() }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteVariant(variantId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val codesSnap = firestore.collection("inventory_codes").whereEqualTo("variantId", variantId).get().await()
            for (codeDoc in codesSnap.documents) {
                codeDoc.reference.delete().await()
            }
            firestore.collection("product_variants").document(variantId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllProducts(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val prods = firestore.collection("products").get().await()
            for (doc in prods.documents) doc.reference.delete().await()
            val vars = firestore.collection("product_variants").get().await()
            for (doc in vars.documents) doc.reference.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCodesByStatus(status: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val codes = firestore.collection("inventory_codes").whereEqualTo("status", status).get().await()
            val affectedVariants = mutableSetOf<String>()
            for (doc in codes.documents) {
                doc.getString("variantId")?.let { if (it.isNotBlank()) affectedVariants.add(it) }
                doc.reference.delete().await()
            }
            affectedVariants.forEach { syncVariantStockCount(it) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllCodes(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val codes = firestore.collection("inventory_codes").get().await()
            for (doc in codes.documents) doc.reference.delete().await()
            val vars = firestore.collection("product_variants").get().await()
            for (vDoc in vars.documents) vDoc.reference.update("stockCount", 0).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteOrder(orderId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val orderDoc = firestore.collection("orders").document(orderId)
            val order = orderDoc.get().await().toOrder()
            if (order != null && order.variantId != "WALLET_TOPUP" && (order.status == "PENDING" || order.status == "PROCESSING")) {
                val codesSnap = firestore.collection("inventory_codes").whereEqualTo("orderId", orderId).get().await()
                for (codeDoc in codesSnap.documents) {
                    if (codeDoc.getString("status") == "RESERVED") {
                        codeDoc.reference.update(
                            mapOf("status" to "AVAILABLE", "orderId" to null, "assignedAt" to null)
                        ).await()
                    }
                }
                syncVariantStockCount(order.variantId)
            }
            orderDoc.delete().await()
            markAdminAlertReadIfPrimary("alert_utr_$orderId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteOrdersByStatus(status: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val ordersSnap = firestore.collection("orders").whereEqualTo("status", status).get().await()
            for (doc in ordersSnap.documents) {
                deleteOrder(doc.id)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllOrders(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val ordersSnap = firestore.collection("orders").get().await()
            for (doc in ordersSnap.documents) {
                deleteOrder(doc.id)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteUpiAccount(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            firestore.collection("upi_accounts").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkDailyOrderLimit(uid: String): Result<Unit> {
        val startOfToday = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val userOrdersSnap = firestore.collection("orders")
            .whereEqualTo("userId", uid)
            .get()
            .await()
        val todayOrderCount = userOrdersSnap.documents.mapNotNull { it.toOrder() }
            .count { it.createdAt >= startOfToday }
        if (todayOrderCount >= 3) {
            return Result.failure(Exception("Daily order limit reached: you can make up to 3 orders per day."))
        }
        return Result.success(Unit)
    }

    suspend fun purgeAllCollections(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!AuthManager.isAdminEmail(safeCurrentUserEmail())) {
                return@withContext Result.failure(Exception("Admin Google account required to purge database."))
            }
            val collections = listOf(
                "orders", "inventory_codes", "wallet_transactions", "notifications",
                "task_submissions", "game_scores", "leaderboard_profiles", "admin_alerts",
                "products", "product_variants", "tasks", "tournaments", "hero_banners", "upi_accounts"
            )
            for (colName in collections) {
                val snap = firestore.collection(colName).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            val usersSnap = firestore.collection("users").get().await()
            for (doc in usersSnap.documents) {
                val role = doc.getString("role") ?: "USER"
                val email = doc.getString("email") ?: ""
                if (role != "ADMIN" && !AuthManager.isAdminEmail(email)) {
                    doc.reference.delete().await()
                }
            }
            seedFirestoreIfEmpty()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "purgeAllCollections error", e)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUpiAccounts(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val accounts = firestore.collection("upi_accounts").get().await()
            for (doc in accounts.documents) doc.reference.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllTasks(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val tasksSnap = firestore.collection("tasks").get().await()
            for (doc in tasksSnap.documents) doc.reference.delete().await()
            val subsSnap = firestore.collection("task_submissions").get().await()
            for (doc in subsSnap.documents) doc.reference.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllTournaments(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val tournsSnap = firestore.collection("tournaments").get().await()
            for (doc in tournsSnap.documents) doc.reference.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllHeroBanners(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val bannersSnap = firestore.collection("hero_banners").get().await()
            for (doc in bannersSnap.documents) doc.reference.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Initializes structural storefront categories and system configuration defaults only.
     * Does NOT seed any sample products, sample tasks, or sample UPI accounts.
     */
    suspend fun seedFirestoreIfEmpty() = withContext(Dispatchers.IO) {
        if (!AuthManager.isAdminEmail(safeCurrentUserEmail())) return@withContext
        try {
            val catsSnap = firestore.collection("categories").limit(1).get().await()
            if (catsSnap.isEmpty) {
                val categories = listOf(
                    CategoryEntity("cat_gaming", "Gaming", "sports_esports", "#7C4DFF", 0),
                    CategoryEntity("cat_shopping", "Shopping", "shopping_bag", "#E91E63", 0),
                    CategoryEntity("cat_streaming", "Streaming", "live_tv", "#FF5252", 0),
                    CategoryEntity("cat_food", "Food & Dining", "restaurant", "#FF9800", 0),
                    CategoryEntity("cat_travel", "Travel & Tech", "flight", "#00E5FF", 0)
                )
                for (cat in categories) {
                    firestore.collection("categories").document(cat.id).set(
                        mapOf(
                            "id" to cat.id,
                            "name" to cat.name,
                            "iconName" to cat.iconName,
                            "colorHex" to cat.colorHex,
                            "productCount" to cat.productCount
                        )
                    ).await()
                }
            }

            val configDoc = firestore.collection("system_config").document("app_settings").get().await()
            if (!configDoc.exists()) {
                firestore.collection("system_config").document("app_settings").set(
                    mapOf(
                        "sparksMaxDiscountPercent" to 20,
                        "carouselIntervalSeconds" to 4
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "seedFirestoreIfEmpty error: ${e.message}")
        }
    }
}

// ==========================================
// Extension mapping helpers for Firestore DocumentSnapshot
// ==========================================

fun DocumentSnapshot.toUser(): UserEntity? {
    return try {
        UserEntity(
            id = id,
            name = getString("name") ?: "",
            email = getString("email") ?: "",
            role = getString("role") ?: "USER",
            status = getString("status") ?: "VERIFIED",
            walletBalanceInr = (getLong("walletBalanceInr") ?: 0L).toInt(),
            sparks = (getLong("sparks") ?: 0L).toInt(),
            tasksCompletedCount = (getLong("tasksCompletedCount") ?: 0L).toInt(),
            createdAt = getTimestamp("createdAt")?.toDate()?.time ?: (getLong("createdAt") ?: System.currentTimeMillis())
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toCategory(): CategoryEntity? {
    return try {
        CategoryEntity(
            id = id,
            name = getString("name") ?: "",
            iconName = getString("iconName") ?: "sports_esports",
            colorHex = getString("colorHex") ?: "#7C4DFF",
            productCount = (getLong("productCount") ?: 0L).toInt()
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toProduct(): ProductEntity? {
    return try {
        val taskIdsList = (get("requiredTaskIds") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
        ProductEntity(
            id = id,
            categoryId = getString("categoryId") ?: "",
            title = getString("title") ?: "",
            description = getString("description") ?: "",
            brand = getString("brand") ?: "",
            badge = getString("badge") ?: "FEATURED",
            rating = (getDouble("rating") ?: 4.8).toFloat(),
            colorGradientStart = getString("colorGradientStart") ?: "#1E88E5",
            colorGradientEnd = getString("colorGradientEnd") ?: "#0D47A1",
            imageUrl = getString("imageUrl") ?: "",
            isActive = getBoolean("isActive") ?: true,
            requiredTaskIds = taskIdsList
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toProductVariant(): ProductVariantEntity? {
    return try {
        ProductVariantEntity(
            id = id,
            productId = getString("productId") ?: "",
            denominationInr = (getLong("denominationInr") ?: 500L).toInt(),
            discountPercent = (getLong("discountPercent") ?: 0L).toInt(),
            priceInr = (getLong("priceInr") ?: 500L).toInt(),
            stockCount = (getLong("stockCount") ?: 0L).toInt(),
            promoOffer = getString("promoOffer") ?: "NONE"
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toInventoryCode(): InventoryCodeEntity? {
    return try {
        InventoryCodeEntity(
            id = id,
            variantId = getString("variantId") ?: "",
            encryptedCode = getString("encryptedCode") ?: "",
            hmacFingerprint = getString("hmacFingerprint") ?: "",
            expirationDate = getString("expirationDate") ?: "31 Dec 2027",
            status = getString("status") ?: "AVAILABLE",
            orderId = getString("orderId"),
            assignedAt = getLong("assignedAt")
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toUpiAccount(): UpiAccountEntity? {
    return try {
        UpiAccountEntity(
            id = id,
            accountName = getString("accountName") ?: "",
            upiVpa = getString("upiVpa") ?: "",
            bankName = getString("bankName") ?: "",
            isActive = getBoolean("isActive") ?: true,
            priorityOrder = (getLong("priorityOrder") ?: 0L).toInt(),
            receivedOrderCount = (getLong("receivedOrderCount") ?: 0L).toInt(),
            dailyOrderCount = (getLong("dailyOrderCount") ?: 0L).toInt(),
            dailyLimit = (getLong("dailyLimit") ?: 10L).toInt(),
            lastUsedDate = getString("lastUsedDate") ?: "",
            lastAssignedAt = getLong("lastAssignedAt") ?: 0L,
            isPausedByLimit = getBoolean("isPausedByLimit") ?: false
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toOrder(): OrderEntity? {
    return try {
        val createdAtTs = getTimestamp("createdAt")?.toDate()?.time
            ?: (getLong("createdAt") ?: System.currentTimeMillis())
        OrderEntity(
            id = id,
            userId = getString("userId") ?: "",
            customerEmail = getString("customerEmail") ?: "",
            idempotencyKey = getString("idempotencyKey") ?: "",
            variantId = getString("variantId") ?: "",
            productTitle = getString("productTitle") ?: "Digital Gift Card",
            denomination = (getLong("denomination") ?: 0L).toInt(),
            quantity = (getLong("quantity") ?: 1L).toInt(),
            totalAmountInr = (getLong("totalAmountInr") ?: 0L).toInt(),
            assignedUpiAccountId = getString("assignedUpiAccountId") ?: "",
            assignedUpiVpa = getString("assignedUpiVpa") ?: "",
            utrNumber = getString("utrNumber"),
            screenshotAttached = getBoolean("screenshotAttached") ?: false,
            status = getString("status") ?: "PENDING",
            paymentMethod = getString("paymentMethod") ?: "UPI",
            sparksUsed = (getLong("sparksUsed") ?: 0L).toInt(),
            sparksDiscountInr = (getLong("sparksDiscountInr") ?: 0L).toInt(),
            walletPaidInr = (getLong("walletPaidInr") ?: 0L).toInt(),
            codeExpirationDate = getString("codeExpirationDate"),
            createdAt = createdAtTs,
            expiresAt = getLong("expiresAt") ?: (createdAtTs + 300000L),
            completedAt = getLong("completedAt"),
            revealedCode = getString("revealedCode"),
            recipientEmail = getString("recipientEmail")
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toWalletTransaction(): WalletTransactionEntity? {
    return try {
        WalletTransactionEntity(
            id = id,
            userId = getString("userId") ?: "",
            title = getString("title") ?: "",
            amount = (getLong("amount") ?: 0L).toInt(),
            type = getString("type") ?: "PURCHASE",
            timestamp = getLong("timestamp") ?: System.currentTimeMillis()
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toNotification(): NotificationEntity? {
    return try {
        NotificationEntity(
            id = id,
            userId = getString("userId") ?: "",
            title = getString("title") ?: "",
            message = getString("message") ?: "",
            type = getString("type") ?: "SYSTEM",
            isRead = getBoolean("isRead") ?: false,
            timestamp = getLong("timestamp") ?: System.currentTimeMillis()
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toTournament(): TournamentEntity? {
    return try {
        TournamentEntity(
            id = id,
            title = getString("title") ?: "",
            gameType = getString("gameType") ?: "SPEED_ARENA",
            mode = getString("mode") ?: "SOLO",
            prizePoolSparks = (getLong("prizePoolSparks") ?: 500L).toInt(),
            roomCode = getString("roomCode") ?: "",
            inviteLink = getString("inviteLink") ?: "",
            maxSlots = (getLong("maxSlots") ?: 50L).toInt(),
            enrolledCount = (getLong("enrolledCount") ?: 0L).toInt(),
            isActive = getBoolean("isActive") ?: true,
            createdAt = getLong("createdAt") ?: System.currentTimeMillis()
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toTaskSubmission(): TaskSubmissionEntity? {
    return try {
        val rCoins = (getLong("rewardCoins") ?: 50L).toInt()
        val rAmount = (getLong("rewardAmount") ?: rCoins.toLong()).toInt()
        TaskSubmissionEntity(
            id = id,
            taskId = getString("taskId") ?: "",
            userId = getString("userId") ?: "",
            userEmail = getString("userEmail") ?: "",
            taskTitle = getString("taskTitle") ?: "",
            proofContent = getString("proofContent") ?: "",
            proofType = getString("proofType") ?: "TEXT",
            extractorHint = getString("extractorHint") ?: "",
            rewardCoins = rCoins,
            rewardType = getString("rewardType") ?: "COINS",
            rewardAmount = rAmount,
            status = getString("status") ?: "PENDING",
            timestamp = getLong("timestamp") ?: System.currentTimeMillis()
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toTask(): TaskEntity? {
    return try {
        val rCoins = (getLong("rewardCoins") ?: 50L).toInt()
        val rAmount = (getLong("rewardAmount") ?: rCoins.toLong()).toInt()
        TaskEntity(
            id = id,
            title = getString("title") ?: "",
            description = getString("description") ?: "",
            rewardCoins = rCoins,
            category = getString("category") ?: "GENERAL",
            rewardType = getString("rewardType") ?: "COINS",
            rewardAmount = rAmount,
            proofType = getString("proofType") ?: "NONE",
            extractorHint = getString("extractorHint") ?: "",
            isCompleted = getBoolean("isCompleted") ?: false
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toGameScore(): GameScoreEntity? {
    return try {
        GameScoreEntity(
            id = id,
            userId = getString("userId") ?: "",
            gameType = getString("gameType") ?: "REACTION",
            score = (getLong("score") ?: 0L).toInt(),
            rating = getString("rating") ?: "",
            challengeToken = getString("challengeToken") ?: "",
            timestamp = getLong("timestamp") ?: System.currentTimeMillis()
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toHeroBanner(): HeroBannerEntity? {
    return try {
        HeroBannerEntity(
            id = id,
            title = getString("title") ?: "",
            subtitle = getString("subtitle") ?: "",
            badge = getString("badge") ?: "FEATURED",
            imageUrl = getString("imageUrl") ?: "",
            sortOrder = (getLong("sortOrder") ?: 0L).toInt(),
            isActive = getBoolean("isActive") ?: true
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toLeaderboardProfile(): LeaderboardProfile? {
    return try {
        val sparks = (getLong("sparks") ?: 0L).toInt().coerceAtLeast(0)
        val tasks = (getLong("tasksCompletedCount") ?: 0L).toInt().coerceAtLeast(0)
        val combined = (getLong("combinedScore") ?: calculateLeaderboardScore(sparks, tasks).toLong()).toInt()
        LeaderboardProfile(
            userId = getString("userId") ?: id,
            displayName = getString("displayName") ?: "Member",
            sparks = sparks,
            tasksCompletedCount = tasks,
            combinedScore = combined,
            updatedAt = getLong("updatedAt") ?: System.currentTimeMillis()
        )
    } catch (_: Exception) { null }
}

fun DocumentSnapshot.toAdminAlert(): AdminAlertEntity? {
    return try {
        AdminAlertEntity(
            id = getString("id") ?: id,
            alertType = getString("alertType") ?: AdminAlertType.SYSTEM,
            title = getString("title") ?: "",
            message = getString("message") ?: "",
            targetTab = getString("targetTab") ?: "APPROVALS",
            isRead = getBoolean("isRead") ?: false,
            triggeredByUid = getString("triggeredByUid") ?: "",
            createdAt = getLong("createdAt") ?: System.currentTimeMillis()
        )
    } catch (_: Exception) { null }
}

