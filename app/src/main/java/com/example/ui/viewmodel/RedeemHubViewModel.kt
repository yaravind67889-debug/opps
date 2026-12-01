package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.crypto.InventoryCrypto
import com.example.data.firebase.AuthManager
import com.example.data.firebase.FirestoreClient
import com.example.data.model.*
import com.example.data.repository.CartItem
import com.example.data.repository.CronResult
import com.example.data.repository.ImportResult
import com.example.data.repository.RedeemHubRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed class ReactionGameState {
    object Idle : ReactionGameState()
    object Waiting : ReactionGameState()
    data class Ready(val startTime: Long) : ReactionGameState()
    data class Result(val timeMs: Long, val rating: String, val isCheat: Boolean) : ReactionGameState()
    object TooEarly : ReactionGameState()
}

data class MathQuestion(
    val num1: Int,
    val num2: Int,
    val op: String,
    val correctAnswer: Int,
    val options: List<Int>
)

data class CodeAnalytics(
    val totalCodes: Int = 0,
    val activeCount: Int = 0,
    val redeemedCount: Int = 0,
    val revokedCount: Int = 0,
    val expiredCount: Int = 0,
    val totalRedeemedVolumeInr: Int = 0,
    val redemptionRatePercent: Float = 0f
)

class RedeemHubViewModel(application: Application) : AndroidViewModel(application) {
    val repository = RedeemHubRepository(application, viewModelScope)

    // UI Message / Toast
    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    private val vmExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("RedeemHubVM", "Suppressed ViewModel coroutine error: ${throwable.message}", throwable)
    }

    private fun launchSafe(
        fallbackMessage: String? = null,
        block: suspend () -> Unit
    ): Job = viewModelScope.launch(vmExceptionHandler) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e("RedeemHubVM", "Handled action failure: ${t.message}", t)
            fallbackMessage?.let { showMessage("$it: ${t.localizedMessage ?: "Please try again"}") }
        }
    }

    fun showMessage(msg: String) {
        _uiMessage.value = msg
    }

    fun clearMessage() {
        _uiMessage.value = null
    }

    // Current User
    val currentUser = repository.currentUser
    val activeUserId = repository.activeUserId

    // Sparks admin max discount setting
    val adminSparksMaxDiscountPercent = repository.adminSparksMaxDiscountPercent

    fun setAdminSparksMaxDiscountPercent(percent: Int) {
        if (!AuthManager.isAdminEmail(FirestoreClient.safeCurrentUserEmail())) {
            showMessage("Admin Google account required")
            return
        }
        val clamped = percent.coerceIn(0, 100)
        repository.setAdminSparksMaxDiscountPercent(clamped)
        if (clamped == 0) {
            showMessage("Sparks discount disabled for customers")
        } else {
            showMessage("Sparks max discount cap set to $clamped%")
        }
    }

    // Hero Banners (supports Google Drive URL) & Carousel Time
    val activeHeroBanners = repository.activeHeroBanners.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allHeroBanners = repository.allHeroBanners.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val carouselIntervalSeconds = repository.carouselIntervalSeconds

    fun setCarouselInterval(seconds: Int) {
        if (!AuthManager.isAdminEmail(FirestoreClient.safeCurrentUserEmail())) {
            showMessage("Admin Google account required")
            return
        }
        repository.setCarouselIntervalSeconds(seconds)
        showMessage("Carousel interval updated to ${seconds}s")
    }

    fun addHeroBanner(
        title: String,
        subtitle: String,
        badge: String,
        imageUrl: String,
        sortOrder: Int = 0,
        onComplete: (Boolean) -> Unit = {}
    ) {
        launchSafe("Could not add banner") {
            val res = repository.addHeroBanner(title, subtitle, badge, imageUrl, sortOrder)
            res.onSuccess {
                showMessage("Added new hero banner!")
                onComplete(true)
            }.onFailure { err ->
                showMessage(err.message ?: "Could not add banner")
                onComplete(false)
            }
        }
    }

    fun toggleBannerActive(banner: HeroBannerEntity) {
        launchSafe("Could not update banner") {
            repository.toggleBannerActive(banner).onSuccess {
                val st = if (!banner.isActive) "activated" else "deactivated"
                showMessage("Banner $st")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not update banner")
            }
        }
    }

    fun deleteHeroBanner(bannerId: String) {
        launchSafe("Could not delete banner") {
            repository.deleteHeroBanner(bannerId).onSuccess {
                showMessage("Hero banner removed")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not delete banner")
            }
        }
    }

    // Categories & Search Filter
    val categories = repository.allCategories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val selectedCategory = MutableStateFlow<String?>(null)
    val searchQuery = MutableStateFlow("")

    val products = combine(
        repository.allProducts,
        selectedCategory,
        searchQuery
    ) { allProds, catId, query ->
        allProds.filter { prod ->
            val matchesCategory = catId == null || prod.categoryId == catId
            val matchesSearch = query.isBlank() ||
                    prod.title.contains(query, ignoreCase = true) ||
                    prod.brand.contains(query, ignoreCase = true) ||
                    prod.description.contains(query, ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val variants = repository.allVariants.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val cartItems = repository.cartItems

    val cartTotalInr = cartItems.map { items ->
        items.sumOf { it.variant.priceInr * it.quantity }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val userOrders = repository.userOrders
    val allUsers = repository.allUsers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val leaderboardProfiles = repository.leaderboardProfiles.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allOrders = repository.allOrders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allInventoryCodes = repository.allInventoryCodes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allUpiAccounts = repository.allUpiAccounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val activeUpiAccounts = repository.activeUpiAccounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val walletTransactions = repository.walletTransactions
    val notifications = repository.notifications
    val adminAlerts = repository.adminAlerts
    val tasks = repository.tasks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allTournaments = repository.allTournaments.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allTaskSubmissions = repository.allTaskSubmissions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val reactionLeaderboard = repository.reactionLeaderboard.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val mathLeaderboard = repository.mathLeaderboard.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isSpeedArenaPaused = repository.isSpeedArenaPaused
    val isReactionGamePaused = repository.isReactionGamePaused
    val isMathGamePaused = repository.isMathGamePaused

    fun setGamePaused(gameKey: String, paused: Boolean) {
        if (!AuthManager.isAdminEmail(FirestoreClient.safeCurrentUserEmail())) {
            showMessage("Admin Google account required")
            return
        }
        repository.setGamePaused(gameKey, paused)
        val st = if (paused) "paused" else "resumed"
        showMessage("Game $gameKey $st successfully")
    }

    fun createTournament(
        title: String,
        gameType: String,
        mode: String,
        prizePool: Int,
        roomCode: String,
        inviteLink: String,
        slots: Int,
        onComplete: (Boolean) -> Unit = {}
    ) {
        launchSafe("Could not create tournament") {
            repository.createTournament(title, gameType, mode, prizePool, roomCode, inviteLink, slots)
                .onSuccess {
                    showMessage("Tournament created successfully!")
                    onComplete(true)
                }.onFailure { err ->
                    showMessage(err.message ?: "Could not create tournament")
                    onComplete(false)
                }
        }
    }

    fun toggleTournamentActive(id: String, isActive: Boolean) {
        launchSafe("Could not update tournament") {
            repository.toggleTournamentActive(id, isActive).onSuccess {
                showMessage("Tournament status updated")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not update tournament")
            }
        }
    }

    fun deleteTournament(id: String) {
        launchSafe("Could not delete tournament") {
            repository.deleteTournament(id).onSuccess {
                showMessage("Tournament removed")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not delete tournament")
            }
        }
    }

    fun registerForTournament(tournamentId: String) {
        launchSafe("Could not register") {
            val res = repository.registerForTournament(tournamentId)
            res.onSuccess {
                showMessage("Successfully enrolled in tournament! 🏆")
            }.onFailure {
                showMessage(it.message ?: "Could not register")
            }
        }
    }

    fun createTask(
        title: String,
        description: String,
        rewardType: String = "COINS",
        rewardAmount: Int = 50,
        category: String = "GENERAL",
        proofType: String = "NONE",
        extractorHint: String = "",
        onComplete: (Boolean) -> Unit = {}
    ) {
        launchSafe("Could not create task") {
            repository.createTask(title, description, rewardType, rewardAmount, category, proofType, extractorHint)
                .onSuccess {
                    showMessage("New task created successfully!")
                    onComplete(true)
                }.onFailure { err ->
                    showMessage(err.message ?: "Could not create task")
                    onComplete(false)
                }
        }
    }

    fun deleteTask(id: String) {
        launchSafe("Could not delete task") {
            repository.deleteTask(id).onSuccess {
                showMessage("Task deleted")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not delete task")
            }
        }
    }

    fun submitTaskProof(
        taskId: String,
        taskTitle: String,
        proofContent: String,
        proofType: String,
        rewardType: String = "COINS",
        rewardAmount: Int = 50,
        extractorHint: String = ""
    ) {
        launchSafe {
            val res = repository.submitTaskProof(taskId, taskTitle, proofContent, proofType, rewardType, rewardAmount, extractorHint)
            res.onSuccess {
                showMessage("Proof submitted for admin review!")
            }.onFailure {
                showMessage("Error submitting proof: ${it.message}")
            }
        }
    }

    fun reviewTaskSubmission(
        submissionId: String,
        approved: Boolean,
        userId: String,
        rewardType: String = "COINS",
        rewardAmount: Int = 50,
        taskTitle: String
    ) {
        launchSafe {
            val res = repository.reviewTaskSubmission(submissionId, approved, userId, rewardType, rewardAmount, taskTitle)
            res.onSuccess {
                val st = if (approved) "Approved & reward disbursed" else "Rejected"
                showMessage("Task submission $st")
            }.onFailure {
                showMessage("Error reviewing submission: ${it.message}")
            }
        }
    }

    // Active order for UPI Checkout Dialog
    private val _activeCheckoutOrder = MutableStateFlow<OrderEntity?>(null)
    val activeCheckoutOrder: StateFlow<OrderEntity?> = _activeCheckoutOrder.asStateFlow()

    // Active voucher to decrypt in Vault
    private val _activeVaultOrder = MutableStateFlow<OrderEntity?>(null)
    val activeVaultOrder: StateFlow<OrderEntity?> = _activeVaultOrder.asStateFlow()

    // Selected product for Details Sheet
    private val _selectedProduct = MutableStateFlow<ProductEntity?>(null)
    val selectedProduct: StateFlow<ProductEntity?> = _selectedProduct.asStateFlow()

    // Reaction Game State
    private val _reactionState = MutableStateFlow<ReactionGameState>(ReactionGameState.Idle)
    val reactionState: StateFlow<ReactionGameState> = _reactionState.asStateFlow()
    private var reactionJob: Job? = null

    // Math Game State
    val isMathGameRunning = MutableStateFlow(false)
    val mathTimeLeftSeconds = MutableStateFlow(30)
    val mathScore = MutableStateFlow(0)
    val mathStreak = MutableStateFlow(0)
    val currentMathQuestion = MutableStateFlow<MathQuestion?>(null)
    private var mathGameJob: Job? = null

    // Auto-updating current timestamp for 5-minute expiry countdowns
    val currentTimestamp = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), System.currentTimeMillis())

    init {
        launchSafe {
            try {
                repository.seedFirestoreIfEmpty()
            } catch (_: Exception) {}
        }
        // Background order expiry check ticker every 60 seconds
        launchSafe {
            while (true) {
                delay(60000L)
                try {
                    repository.runExpiryCron()
                } catch (_: Exception) {}
            }
        }
    }

    fun openProductDetails(product: ProductEntity) {
        _selectedProduct.value = product
    }

    fun closeProductDetails() {
        _selectedProduct.value = null
    }

    fun selectCategory(categoryId: String?) {
        selectedCategory.value = categoryId
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    val approvedTaskIdsForCurrentUser: StateFlow<Set<String>> = combine(
        repository.activeUserId,
        repository.allTaskSubmissions
    ) { uid, subs ->
        if (uid.isBlank()) emptySet()
        else subs.filter { it.userId == uid && it.status == "APPROVED" }.map { it.taskId }.toSet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val pendingTaskIdsForCurrentUser: StateFlow<Set<String>> = combine(
        repository.activeUserId,
        repository.allTaskSubmissions
    ) { uid, subs ->
        if (uid.isBlank()) emptySet()
        else subs.filter { it.userId == uid && it.status == "PENDING" }.map { it.taskId }.toSet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    fun addToCart(product: ProductEntity, variant: ProductVariantEntity) {
        val activeTasksMap = tasks.value.associateBy { it.id }
        val unapproved = product.requiredTaskIds
            .filter { it in activeTasksMap }
            .filter { it !in approvedTaskIdsForCurrentUser.value }
        if (unapproved.isNotEmpty()) {
            val names = unapproved.joinToString(", ") { activeTasksMap[it]?.title ?: it }
            showMessage("Locked: Complete & get admin approval for task(s) first: $names")
            return
        }
        repository.addToCart(product, variant)
        showMessage("Added ${product.title} (₹${variant.denominationInr}) to cart!")
    }

    fun updateCartQuantity(variantId: String, delta: Int) {
        repository.updateCartQuantity(variantId, delta)
    }

    fun clearCart() {
        repository.clearCart()
    }

    fun toggleRole() {
        repository.toggleRole()
        val user = currentUser.value
        val newRole = if (user?.role == "ADMIN") "Administrator" else "Customer"
        showMessage("Switched context to: $newRole")
    }

    fun openCheckoutOrder(order: OrderEntity) {
        _activeCheckoutOrder.value = order
    }

    fun dismissCheckoutOrder() {
        _activeCheckoutOrder.value = null
    }

    fun openVaultOrder(order: OrderEntity) {
        _activeVaultOrder.value = order
    }

    fun dismissVaultOrder() {
        _activeVaultOrder.value = null
    }

    /**
     * Buy Now supporting 5 payment modes:
     * - PaymentCheckoutMode.ONLY_UPI ("UPI") -> Delivery under 15 mins
     * - PaymentCheckoutMode.UPI_PLUS_SPARKS ("UPI_SPARKS") -> Delivery under 15 mins
     * - PaymentCheckoutMode.UPI_PLUS_WALLET ("UPI_WALLET") -> Delivery under 15 mins
     * - PaymentCheckoutMode.WALLET_PLUS_SPARKS ("WALLET_SPARKS") -> Delivery under 15 mins
     * - PaymentCheckoutMode.WALLET_ONLY ("WALLET") -> Delivery under 15 mins
     */
    fun buyNow(
        product: ProductEntity,
        variant: ProductVariantEntity,
        paymentMode: String = PaymentCheckoutMode.ONLY_UPI,
        recipientEmail: String? = null,
        quantity: Int = 1,
        onSuccess: () -> Unit = {}
    ) {
        launchSafe {
            val usesSparks = paymentMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS ||
                paymentMode == PaymentCheckoutMode.UPI_PLUS_SPARKS
            val result = repository.createOrder(
                product = product,
                variant = variant,
                quantity = quantity,
                paymentMethod = paymentMode,
                applySparks = usesSparks,
                recipientEmail = recipientEmail
            )
            result.onSuccess { order ->
                _selectedProduct.value = null
                onSuccess()
                if (order.status == "COMPLETED") {
                    val modeLabel = if (order.sparksUsed > 0) "Wallet + Sparks" else "Wallet"
                    if (!order.recipientEmail.isNullOrBlank()) {
                        showMessage("🎁 Delivered! Paid ₹${order.totalAmountInr} via $modeLabel. Gift delivered in-app to ${order.recipientEmail}!")
                    } else {
                        _activeVaultOrder.value = order
                        showMessage("🎉 Order Completed! Paid ₹${order.totalAmountInr} via $modeLabel. Code ready in Vault!")
                    }
                } else {
                    _activeCheckoutOrder.value = order
                    when {
                        order.walletPaidInr > 0 -> showMessage("₹${order.walletPaidInr} deducted from Wallet. Pay remaining ₹${order.totalAmountInr} via UPI (delivery under 15 mins).")
                        order.sparksDiscountInr > 0 -> showMessage("Saved ₹${order.sparksDiscountInr} with Sparks! Pay ₹${order.totalAmountInr} via UPI (delivery under 15 mins).")
                        else -> showMessage("Order ${order.id} generated! Submit UPI UTR for delivery under 15 mins.")
                    }
                }
            }.onFailure { err ->
                showMessage(err.message ?: "Could not complete purchase")
            }
        }
    }

    /**
     * Cart checkout supporting single or multiple cart items across all 5 payment modes.
     * - For WALLET / WALLET_SPARKS: processes all cart items.
     * - For UPI / UPI_SPARKS / UPI_WALLET: checks out the first cart item and opens UPI QR checkout.
     */
    fun checkoutCart(
        items: List<CartItem>,
        paymentMode: String,
        recipientEmail: String? = null,
        onComplete: () -> Unit = {}
    ) {
        if (items.isEmpty()) return
        launchSafe {
            val isWalletCheckout = paymentMode == PaymentCheckoutMode.WALLET_ONLY ||
                paymentMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS
            val usesSparks = paymentMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS ||
                paymentMode == PaymentCheckoutMode.UPI_PLUS_SPARKS

            if (!isWalletCheckout || items.size == 1) {
                val item = items.first()
                val result = repository.createOrder(
                    product = item.product,
                    variant = item.variant,
                    quantity = item.quantity,
                    paymentMethod = paymentMode,
                    applySparks = usesSparks,
                    recipientEmail = recipientEmail
                )
                result.onSuccess { order ->
                    repository.updateCartQuantity(item.variant.id, -item.quantity)
                    onComplete()
                    if (order.status == "COMPLETED") {
                        val modeLabel = if (order.sparksUsed > 0) "Wallet + Sparks" else "Wallet"
                        if (!order.recipientEmail.isNullOrBlank()) {
                            showMessage("🎁 Delivered! Paid ₹${order.totalAmountInr} via $modeLabel. Gift delivered in-app to ${order.recipientEmail}!")
                        } else {
                            _activeVaultOrder.value = order
                            showMessage("🎉 Order Completed! Paid ₹${order.totalAmountInr} via $modeLabel. Code ready in Vault!")
                        }
                    } else {
                        _activeCheckoutOrder.value = order
                        when {
                            order.walletPaidInr > 0 -> showMessage("₹${order.walletPaidInr} deducted from Wallet. Pay remaining ₹${order.totalAmountInr} via UPI (delivery under 15 mins).")
                            order.sparksDiscountInr > 0 -> showMessage("Saved ₹${order.sparksDiscountInr} with Sparks! Pay ₹${order.totalAmountInr} via UPI (delivery under 15 mins).")
                            else -> showMessage("Order ${order.id} generated! Submit UPI UTR for delivery under 15 mins.")
                        }
                    }
                }.onFailure { err ->
                    showMessage(err.message ?: "Could not complete purchase")
                }
            } else {
                // Multi-item wallet / wallet+sparks checkout
                var firstDeliveredOrder: OrderEntity? = null
                var deliveredCount = 0
                var totalPaid = 0
                for (item in items) {
                    val effectiveMode = if (paymentMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS) {
                        val userSparks = repository.currentUser.value?.sparks ?: 0
                        val maxDisc = (item.variant.priceInr * item.quantity * adminSparksMaxDiscountPercent.value) / 100
                        if (userSparks >= 100 && maxDisc > 0) PaymentCheckoutMode.WALLET_PLUS_SPARKS else PaymentCheckoutMode.WALLET_ONLY
                    } else {
                        PaymentCheckoutMode.WALLET_ONLY
                    }
                    val res = repository.createOrder(
                        product = item.product,
                        variant = item.variant,
                        quantity = item.quantity,
                        paymentMethod = effectiveMode,
                        applySparks = effectiveMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS,
                        recipientEmail = recipientEmail
                    )
                    res.onSuccess { order ->
                        deliveredCount++
                        totalPaid += order.totalAmountInr
                        if (firstDeliveredOrder == null) firstDeliveredOrder = order
                        repository.updateCartQuantity(item.variant.id, -item.quantity)
                    }.onFailure { err ->
                        showMessage(err.message ?: "Stopped cart checkout after $deliveredCount item(s)")
                        return@launchSafe
                    }
                }
                onComplete()
                val orderToShow = firstDeliveredOrder
                if (orderToShow != null) {
                    if (!orderToShow.recipientEmail.isNullOrBlank()) {
                        showMessage("🎁 Delivered! $deliveredCount gift card(s) delivered to ${orderToShow.recipientEmail} (₹$totalPaid total).")
                    } else {
                        _activeVaultOrder.value = orderToShow
                        showMessage("🎉 Order Completed! $deliveredCount gift card(s) delivered to your Vault (₹$totalPaid total).")
                    }
                }
            }
        }
    }

    // Submit UTR for order
    fun submitUtr(orderId: String, utr: String, hasScreenshot: Boolean) {
        launchSafe {
            val result = repository.submitPaymentUtr(orderId, utr, hasScreenshot)
            result.onSuccess {
                _activeCheckoutOrder.value = null
                showMessage("UTR submitted! Status: PROCESSING (Under Review)")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to submit UTR")
            }
        }
    }

    fun syncUserProfile(name: String, email: String, role: String = "USER") {
        launchSafe {
            try {
                repository.syncUserFromAuth(email, name)
            } catch (_: Exception) {}
        }
    }

    // Admin verify & approve order
    fun adminApproveOrder(orderId: String) {
        launchSafe {
            val isWalletTopUp = allOrders.value.find { it.id == orderId }?.variantId == "WALLET_TOPUP"
            val result = repository.adminVerifyAndCompleteOrder(orderId)
            result.onSuccess {
                if (isWalletTopUp) {
                    showMessage("Wallet top-up $orderId verified & credited to user wallet!")
                } else {
                    showMessage("Order $orderId verified! Encrypted voucher code & expiration dispatched.")
                }
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to verify order")
            }
        }
    }

    // Admin cancel order
    fun adminCancelOrder(orderId: String, reason: String) {
        launchSafe {
            val result = repository.adminCancelOrder(orderId, reason)
            result.onSuccess {
                showMessage("Order $orderId cancelled. Stock & sparks refunded.")
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to cancel order")
            }
        }
    }

    // Admin trigger cron
    fun triggerCronNow() {
        launchSafe {
            val result = repository.runExpiryCron()
            showMessage("Cron: ${result.expiredCount} expired orders, ${result.stockReturnedCount} codes returned.")
        }
    }

    // Admin import codes with expiration date
    fun importCodes(variantId: String, rawText: String, expirationDate: String = "31 Dec 2027", onComplete: (ImportResult) -> Unit) {
        launchSafe("Import failed") {
            repository.importInventoryCodes(variantId, rawText, expirationDate).onSuccess { result ->
                showMessage("Imported: ${result.successCount} valid (Exp: $expirationDate), ${result.duplicateCount} duplicates.")
                onComplete(result)
            }.onFailure { err ->
                showMessage(err.message ?: "Could not import codes")
            }
        }
    }

    // Admin generate codes with expiration date
    fun generateStock(variantId: String, count: Int, prefix: String, expirationDate: String = "31 Dec 2027") {
        launchSafe("Could not generate codes") {
            repository.generateStockCodes(variantId, count, prefix, expirationDate).onSuccess { generated ->
                showMessage("Generated $generated encrypted codes expiring $expirationDate.")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not generate codes")
            }
        }
    }

    // Admin UPI management
    fun addUpiAccount(name: String, vpa: String, bank: String, onComplete: (Boolean) -> Unit = {}) {
        launchSafe("Could not add UPI receiver") {
            repository.addUpiAccount(name, vpa, bank).onSuccess {
                showMessage("Added UPI receiver: $vpa ($bank)")
                onComplete(true)
            }.onFailure { err ->
                showMessage(err.message ?: "Could not add UPI receiver")
                onComplete(false)
            }
        }
    }

    fun toggleUpiStatus(account: UpiAccountEntity) {
        launchSafe("Could not update UPI status") {
            repository.toggleUpiAccountStatus(account).onSuccess {
                if (!account.isActive || account.isPausedByLimit) {
                    showMessage("UPI ${account.upiVpa} UNPAUSED & active in rotation (0/${account.dailyLimit} today).")
                } else {
                    showMessage("UPI ${account.upiVpa} PAUSED.")
                }
            }.onFailure { err ->
                showMessage(err.message ?: "Could not update UPI status")
            }
        }
    }

    // Wallet top-up via UPI QR Checkout (credited only after payment proof verification)
    fun topUpWallet(amount: Int, onSuccess: () -> Unit = {}) {
        launchSafe {
            val result = repository.initiateWalletTopUp(amount)
            result.onSuccess { topUpOrder ->
                _selectedProduct.value = null
                onSuccess()
                _activeCheckoutOrder.value = topUpOrder
                showMessage("Scan QR & submit UTR to add ₹$amount to wallet")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not initiate wallet top-up")
            }
        }
    }

    // Tasks: awards Sparks!
    fun completeTask(taskId: String) {
        launchSafe("Could not complete task") {
            repository.completeTask(taskId).onSuccess {
                showMessage("Task completed! Reward credited to your account.")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not complete task")
            }
        }
    }

    // Mark notifications read
    fun markNotificationsRead() {
        launchSafe {
            repository.markNotificationsRead()
        }
    }

    // Reaction Speed Game Logic
    fun startReactionGame() {
        if (isSpeedArenaPaused.value || isReactionGamePaused.value) {
            showMessage("Reaction game is currently paused by Admin")
            return
        }
        reactionJob?.cancel()
        _reactionState.value = ReactionGameState.Waiting
        val randomDelay = (1500..4000).random().toLong()

        reactionJob = viewModelScope.launch {
            delay(randomDelay)
            _reactionState.value = ReactionGameState.Ready(System.currentTimeMillis())
        }
    }

    fun onReactionScreenTapped() {
        when (val state = _reactionState.value) {
            is ReactionGameState.Waiting -> {
                reactionJob?.cancel()
                _reactionState.value = ReactionGameState.TooEarly
            }
            is ReactionGameState.Ready -> {
                val now = System.currentTimeMillis()
                val delta = now - state.startTime
                val isCheat = delta < 100

                val rating = when {
                    isCheat -> "Suspicious / Bot (Disqualified)"
                    delta < 190 -> "⚡ Godlike Esports Reflexes"
                    delta < 230 -> "🔥 Pro Gamer Level"
                    delta < 300 -> "✨ Sharp & Fast"
                    else -> "🐢 Average Human"
                }

                _reactionState.value = ReactionGameState.Result(delta, rating, isCheat)

                if (!isCheat) {
                    launchSafe {
                        repository.recordGameScore("REACTION", delta.toInt(), rating).onFailure { err ->
                            showMessage(err.message ?: "Failed to record score")
                        }
                    }
                }
            }
            else -> {
                startReactionGame()
            }
        }
    }

    // Math Speed Game Logic
    fun startMathGame() {
        if (isSpeedArenaPaused.value || isMathGamePaused.value) {
            showMessage("Math Speed Rush is currently paused by Admin")
            return
        }
        mathGameJob?.cancel()
        mathScore.value = 0
        mathStreak.value = 0
        mathTimeLeftSeconds.value = 30
        isMathGameRunning.value = true
        nextMathQuestion()

        mathGameJob = viewModelScope.launch {
            while (mathTimeLeftSeconds.value > 0) {
                delay(1000L)
                mathTimeLeftSeconds.value -= 1
            }
            isMathGameRunning.value = false
            val finalScore = mathScore.value
            val rating = when {
                finalScore > 20 -> "🏆 Math Grandmaster"
                finalScore > 12 -> "⚡ Fast Mentalist"
                finalScore > 6 -> "👍 Good Counter"
                else -> "🌱 Needs Practice"
            }
            launchSafe {
                repository.recordGameScore("MATH", finalScore, rating).onFailure { err ->
                    showMessage(err.message ?: "Failed to record score")
                }
            }
            showMessage("Math rush ended! Final Score: $finalScore ($rating)")
        }
    }

    private fun nextMathQuestion() {
        val op = listOf("+", "-", "*").random()
        val num1: Int
        val num2: Int
        val ans: Int

        when (op) {
            "+" -> {
                num1 = (10..99).random()
                num2 = (10..99).random()
                ans = num1 + num2
            }
            "-" -> {
                num1 = (20..99).random()
                num2 = (1..num1).random()
                ans = num1 - num2
            }
            else -> {
                num1 = (2..12).random()
                num2 = (2..12).random()
                ans = num1 * num2
            }
        }

        val options = mutableSetOf(ans)
        while (options.size < 4) {
            val offset = (-15..15).random()
            if (offset != 0) options.add((ans + offset).coerceAtLeast(1))
        }

        currentMathQuestion.value = MathQuestion(num1, num2, op, ans, options.toList().shuffled())
    }

    fun answerMathQuestion(selected: Int) {
        if (!isMathGameRunning.value) return
        val current = currentMathQuestion.value ?: return

        if (selected == current.correctAnswer) {
            mathStreak.value += 1
            val bonus = if (mathStreak.value >= 3) 2 else 1
            mathScore.value += bonus
            nextMathQuestion()
        } else {
            mathStreak.value = 0
            nextMathQuestion()
        }
    }

    // Stock counts per variant
    val stockCountsPerVariant: StateFlow<Map<String, Int>> = allInventoryCodes.map { codes ->
        codes.filter { it.status == "AVAILABLE" }
            .groupBy { it.variantId }
            .mapValues { it.value.size }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Code Analytics for Cardify Admin / Dashboard
    val codeAnalytics: StateFlow<CodeAnalytics> = combine(allInventoryCodes, variants) { codes, vars ->
        val total = codes.size
        val active = codes.count { it.status == "AVAILABLE" || it.status == "DELIVERED" }
        val redeemed = codes.count { it.status == "REDEEMED" }
        val revoked = codes.count { it.status == "REVOKED" }
        val expired = codes.count { it.status == "EXPIRED" }

        val variantMap = vars.associateBy { it.id }
        val redeemedVolume = codes.filter { it.status == "REDEEMED" }.sumOf { code ->
            variantMap[code.variantId]?.denominationInr ?: 250
        }
        val rate = if (total > 0) (redeemed.toFloat() / total) * 100f else 0f

        CodeAnalytics(
            totalCodes = total,
            activeCount = active,
            redeemedCount = redeemed,
            revokedCount = revoked,
            expiredCount = expired,
            totalRedeemedVolumeInr = redeemedVolume,
            redemptionRatePercent = rate
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CodeAnalytics())

    fun transferGiftCode(codeId: String, recipientEmail: String) {
        launchSafe {
            val res = repository.transferGiftCode(codeId, recipientEmail, activeUserId.value)
            res.onSuccess {
                showMessage("Gift voucher forwarded to $recipientEmail")
            }.onFailure {
                showMessage("Transfer failed: ${it.message}")
            }
        }
    }

    fun addNewProduct(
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
        requiredTaskIds: List<String> = emptyList(),
        onComplete: (Boolean) -> Unit = {}
    ) {
        launchSafe("Error adding product") {
            val res = repository.addProduct(
                title = title,
                categoryId = categoryId,
                brand = brand,
                description = description,
                badge = badge,
                rating = rating,
                startColor = startColor,
                endColor = endColor,
                denominationInr = denominationInr,
                sellingPriceInr = sellingPriceInr,
                stockCount = stockCount,
                promoOffer = promoOffer,
                customProductId = customProductId,
                imageUrl = imageUrl,
                requiredTaskIds = requiredTaskIds
            )
            res.onSuccess { createdId ->
                showMessage("Created product '$title' (ID: $createdId)")
                onComplete(true)
            }.onFailure { err ->
                showMessage("Error adding product: ${err.message ?: "Please check inputs and admin sign-in"}")
                onComplete(false)
            }
        }
    }

    fun addCodesByProductId(
        productId: String,
        variantId: String? = null,
        rawCodesText: String,
        expirationDate: String = "31 Dec 2027",
        onComplete: (Boolean) -> Unit = {}
    ) {
        launchSafe("Failed to add codes") {
            val res = repository.addCodesByProductId(
                productId = productId,
                variantId = variantId,
                rawCodesText = rawCodesText,
                expirationDate = expirationDate
            )
            res.onSuccess { (product, importRes) ->
                showMessage(
                    "Added ${importRes.successCount} code(s) to ${product.title} (${product.id}). Card stock auto-updated!" +
                        if (importRes.duplicateCount > 0) " (${importRes.duplicateCount} duplicates skipped)" else ""
                )
                onComplete(true)
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to add codes")
                onComplete(false)
            }
        }
    }

    fun updateProduct(
        product: ProductEntity,
        promoUpdates: Map<String, String> = emptyMap(),
        onComplete: (Boolean) -> Unit = {}
    ) {
        launchSafe("Could not update product") {
            repository.updateProduct(product).onSuccess {
                for ((variantId, promo) in promoUpdates) {
                    repository.updateVariantPromoOffer(variantId, promo)
                }
                showMessage("Product '${product.title}' updated")
                onComplete(true)
            }.onFailure { err ->
                showMessage(err.message ?: "Could not update product")
                onComplete(false)
            }
        }
    }

    fun deleteProduct(productId: String) {
        launchSafe("Could not remove product") {
            repository.deleteProduct(productId).onSuccess {
                showMessage("Product removed from catalog")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not remove product")
            }
        }
    }

    fun toggleProductActive(productId: String) {
        launchSafe("Could not update product status") {
            val res = repository.toggleProductActive(productId)
            res.onSuccess { active ->
                val status = if (active) "Available" else "Hidden"
                showMessage("Product status: $status")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not update product status")
            }
        }
    }

    fun generateStockCodes(
        variantId: String,
        count: Int,
        brandPrefix: String = "HUB",
        expirationDate: String = "31 Dec 2027"
    ) {
        launchSafe("Could not generate codes") {
            repository.generateStockCodes(variantId, count, brandPrefix, expirationDate).onSuccess { generated ->
                showMessage("Generated $generated voucher codes for variant")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not generate codes")
            }
        }
    }

    fun revokeCode(codeId: String) {
        launchSafe("Could not revoke code") {
            repository.revokeCode(codeId).onSuccess {
                showMessage("Code has been revoked")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not revoke code")
            }
        }
    }

    fun bulkRevokeCodes(codeIds: List<String>) {
        launchSafe("Could not revoke codes") {
            val res = repository.bulkRevokeCodes(codeIds)
            res.onSuccess {
                showMessage("Revoked $it voucher code(s)")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not revoke codes")
            }
        }
    }

    fun bulkUpdateExpiry(codeIds: List<String>, newExpiry: String) {
        launchSafe("Could not update expiry") {
            val res = repository.bulkUpdateExpiry(codeIds, newExpiry)
            res.onSuccess {
                showMessage("Updated expiry for $it code(s) to $newExpiry")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not update expiry")
            }
        }
    }

    fun deleteCode(codeId: String) {
        launchSafe("Could not delete code") {
            repository.deleteCode(codeId).onSuccess {
                showMessage("Voucher code deleted from inventory")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not delete code")
            }
        }
    }

    // ==========================================
    // ADMIN DATA PURGE & DELETION METHODS
    // ==========================================

    fun deleteUser(userId: String) {
        launchSafe {
            val res = repository.deleteUser(userId)
            res.onSuccess {
                showMessage("User and associated records removed successfully")
            }.onFailure {
                showMessage("Error deleting user: ${it.message}")
            }
        }
    }

    fun deleteAllNonAdminUsers() {
        launchSafe {
            val res = repository.deleteAllNonAdminUsers()
            res.onSuccess {
                showMessage("All customer accounts purged")
            }.onFailure {
                showMessage("Error purging users: ${it.message}")
            }
        }
    }

    fun deleteVariant(variantId: String) {
        launchSafe {
            val res = repository.deleteVariant(variantId)
            res.onSuccess {
                showMessage("Denomination variant and linked codes removed")
            }.onFailure {
                showMessage("Error removing variant: ${it.message}")
            }
        }
    }

    fun deleteAllProducts() {
        launchSafe {
            val res = repository.deleteAllProducts()
            res.onSuccess {
                showMessage("All gift cards and catalog products deleted")
            }.onFailure {
                showMessage("Error deleting products: ${it.message}")
            }
        }
    }

    fun deleteCodesByStatus(status: String) {
        launchSafe {
            val res = repository.deleteCodesByStatus(status)
            res.onSuccess {
                showMessage("Deleted all '$status' codes from inventory")
            }.onFailure {
                showMessage("Error deleting codes: ${it.message}")
            }
        }
    }

    fun deleteAllCodes() {
        launchSafe {
            val res = repository.deleteAllCodes()
            res.onSuccess {
                showMessage("All inventory voucher codes deleted")
            }.onFailure {
                showMessage("Error deleting codes: ${it.message}")
            }
        }
    }

    fun deleteOrder(orderId: String) {
        launchSafe {
            val res = repository.deleteOrder(orderId)
            res.onSuccess {
                showMessage("Order #$orderId deleted")
            }.onFailure {
                showMessage("Error deleting order: ${it.message}")
            }
        }
    }

    fun deleteOrdersByStatus(status: String) {
        launchSafe {
            val res = repository.deleteOrdersByStatus(status)
            res.onSuccess {
                showMessage("All '$status' orders deleted")
            }.onFailure {
                showMessage("Error deleting orders: ${it.message}")
            }
        }
    }

    fun deleteAllOrders() {
        launchSafe {
            val res = repository.deleteAllOrders()
            res.onSuccess {
                showMessage("All order history wiped")
            }.onFailure {
                showMessage("Error wiping orders: ${it.message}")
            }
        }
    }

    fun deleteUpiAccount(id: String) {
        launchSafe {
            val res = repository.deleteUpiAccount(id)
            res.onSuccess {
                showMessage("Receiving UPI account deleted")
            }.onFailure {
                showMessage("Error deleting UPI account: ${it.message}")
            }
        }
    }

    fun deleteAllUpiAccounts() {
        launchSafe {
            val res = repository.deleteAllUpiAccounts()
            res.onSuccess {
                showMessage("All receiving UPI accounts removed")
            }.onFailure {
                showMessage("Error removing UPI accounts: ${it.message}")
            }
        }
    }

    fun deleteAllTasks() {
        launchSafe {
            val res = repository.deleteAllTasks()
            res.onSuccess {
                showMessage("All tasks and submissions removed")
            }.onFailure {
                showMessage("Error removing tasks: ${it.message}")
            }
        }
    }

    fun deleteAllTournaments() {
        launchSafe {
            val res = repository.deleteAllTournaments()
            res.onSuccess {
                showMessage("All tournaments removed")
            }.onFailure {
                showMessage("Error removing tournaments: ${it.message}")
            }
        }
    }

    fun deleteAllHeroBanners() {
        launchSafe {
            val res = repository.deleteAllHeroBanners()
            res.onSuccess {
                showMessage("All hero banners removed")
            }.onFailure {
                showMessage("Error removing hero banners: ${it.message}")
            }
        }
    }

    fun purgeAllDatabaseCollections(onDone: (Boolean) -> Unit = {}) {
        if (!AuthManager.isAdminEmail(currentUser.value?.email)) {
            showMessage("Admin Google account required")
            onDone(false)
            return
        }
        launchSafe {
            val res = repository.purgeAllCollections()
            res.onSuccess {
                showMessage("Database successfully purged and refreshed with clean defaults!")
                onDone(true)
            }.onFailure {
                showMessage("Purge failed: ${it.message}")
                onDone(false)
            }
        }
    }

    fun adminSendCampaignNotification(title: String, message: String, targetEmail: String?, onDone: (Boolean) -> Unit = {}) {
        if (!AuthManager.isAdminEmail(currentUser.value?.email)) {
            showMessage("Admin Google account required")
            onDone(false)
            return
        }
        launchSafe {
            val res = repository.adminSendCampaignNotification(title, message, targetEmail)
            res.onSuccess {
                showMessage("Campaign push notification sent successfully!")
                onDone(true)
            }.onFailure {
                showMessage("Failed to send campaign: ${it.message}")
                onDone(false)
            }
        }
    }

    fun markAllAdminAlertsRead() {
        launchSafe {
            repository.markAllAdminAlertsRead()
            showMessage("Admin alerts marked as read")
        }
    }



    fun replayUnreadAdminAlerts(context: android.content.Context) {
        try {
            val email = FirestoreClient.safeCurrentUserEmail()
            if (!AuthManager.isPrimaryAlertAdminEmail(email)) return
            adminAlerts.value
                .filter { !it.isRead }
                .sortedBy { it.createdAt }
                .forEach { alert ->
                    com.example.notifications.AdminAlertNotifier.notifyAlertIfPrimaryAdmin(context, alert)
                }
        } catch (_: Exception) {}
    }

    // Export Database Snapshot
    fun exportDatabaseJson(): String {
        val orderList = allOrders.value
        val codeCount = allInventoryCodes.value.size
        val upiCount = allUpiAccounts.value.size

        return buildString {
            append("{\n")
            append("  \"store\": \"RedeemHub\",\n")
            append("  \"timestamp\": ${System.currentTimeMillis()},\n")
            append("  \"total_orders\": ${orderList.size},\n")
            append("  \"total_inventory_codes\": $codeCount,\n")
            append("  \"active_upi_receivers\": $upiCount,\n")
            append("  \"orders\": [\n")
            orderList.forEachIndexed { idx, o ->
                append("    {\"id\": \"${o.id}\", \"status\": \"${o.status}\", \"payment\": \"${o.paymentMethod}\", \"sparks\": ${o.sparksUsed}, \"amount\": ${o.totalAmountInr}, \"exp\": \"${o.codeExpirationDate ?: ""}\"}")
                if (idx < orderList.size - 1) append(",")
                append("\n")
            }
            append("  ]\n")
            append("}")
        }
    }
}
