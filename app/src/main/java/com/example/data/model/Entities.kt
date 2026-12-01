package com.example.data.model

data class UserEntity(
    val id: String,
    val name: String,
    val email: String,
    val role: String, // "ADMIN" or "USER"
    val status: String, // "ACTIVE", "VERIFIED"
    val walletBalanceInr: Int = 0,
    val sparks: Int = 0, // 100 sparks = 1 rupee
    val tasksCompletedCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

data class CategoryEntity(
    val id: String,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val productCount: Int = 0
)

data class ProductEntity(
    val id: String,
    val categoryId: String,
    val title: String,
    val description: String,
    val brand: String,
    val badge: String,
    val rating: Float,
    val colorGradientStart: String,
    val colorGradientEnd: String,
    val imageUrl: String = "",
    val isActive: Boolean = true,
    val requiredTaskIds: List<String> = emptyList()
)

data class ProductVariantEntity(
    val id: String,
    val productId: String,
    val denominationInr: Int, // Original Price / MRP
    val discountPercent: Int,
    val priceInr: Int, // Selling Price
    val stockCount: Int = 15, // Number of cards available
    val promoOffer: String = "NONE" // "NONE", "BUY_1_GET_1", "BUY_2_GET_2", "BUY_3_GET_1"
)

data class InventoryCodeEntity(
    val id: String,
    val variantId: String,
    val encryptedCode: String,
    val hmacFingerprint: String,
    val expirationDate: String = "31 Dec 2027",
    val status: String, // "AVAILABLE", "RESERVED", "REDEEMED", "DELIVERED"
    val orderId: String? = null,
    val assignedAt: Long? = null
)

data class UpiAccountEntity(
    val id: String,
    val accountName: String,
    val upiVpa: String,
    val bankName: String,
    val isActive: Boolean = true,
    val priorityOrder: Int = 0,
    val receivedOrderCount: Int = 0,
    val dailyOrderCount: Int = 0,
    val dailyLimit: Int = 10,
    val lastUsedDate: String = "",
    val lastAssignedAt: Long = 0L,
    val isPausedByLimit: Boolean = false
)

object PaymentCheckoutMode {
    const val ONLY_UPI = "UPI"
    const val UPI_PLUS_SPARKS = "UPI_SPARKS"
    const val UPI_PLUS_WALLET = "UPI_WALLET"
    const val WALLET_PLUS_SPARKS = "WALLET_SPARKS"
    const val WALLET_ONLY = "WALLET"
}

data class OrderEntity(
    val id: String,
    val userId: String,
    val customerEmail: String,
    val idempotencyKey: String,
    val variantId: String,
    val productTitle: String,
    val denomination: Int,
    val quantity: Int,
    val totalAmountInr: Int,
    val assignedUpiAccountId: String,
    val assignedUpiVpa: String,
    val utrNumber: String? = null,
    val screenshotAttached: Boolean = false,
    val status: String, // "PENDING", "PROCESSING", "COMPLETED", "CANCELLED", "EXPIRED"
    val paymentMethod: String = "UPI", // "UPI" or "WALLET"
    val sparksUsed: Int = 0,
    val sparksDiscountInr: Int = 0,
    val walletPaidInr: Int = 0,
    val codeExpirationDate: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + (5 * 60 * 1000L), // 5 minute reservation window
    val completedAt: Long? = null,
    val revealedCode: String? = null,
    val recipientEmail: String? = null
)

data class WalletTransactionEntity(
    val id: String,
    val userId: String,
    val title: String,
    val amount: Int, // positive for credit, negative for debit
    val type: String, // "PURCHASE", "TOPUP", "REWARD", "CASHBACK"
    val timestamp: Long = System.currentTimeMillis()
)

data class NotificationEntity(
    val id: String,
    val userId: String,
    val title: String,
    val message: String,
    val type: String, // "ORDER", "SYSTEM", "SECURITY", "PROMO"
    val isRead: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class TaskEntity(
    val id: String,
    val title: String,
    val description: String,
    val rewardCoins: Int = 50,
    val category: String = "GENERAL",
    val rewardType: String = "COINS", // "COINS" or "WALLET"
    val rewardAmount: Int = rewardCoins,
    val proofType: String = "NONE", // "NONE", "TEXT", or "IMAGE"
    val extractorHint: String = "",
    val isCompleted: Boolean = false
)

data class TaskSubmissionEntity(
    val id: String,
    val taskId: String,
    val userId: String,
    val userEmail: String,
    val taskTitle: String,
    val proofContent: String, // Text or Image URL
    val proofType: String = "TEXT", // "TEXT" or "IMAGE"
    val extractorHint: String = "",
    val rewardCoins: Int = 50,
    val rewardType: String = "COINS", // "COINS" or "WALLET"
    val rewardAmount: Int = rewardCoins,
    val status: String = "PENDING", // "PENDING", "APPROVED", "REJECTED"
    val timestamp: Long = System.currentTimeMillis()
)

data class TournamentEntity(
    val id: String,
    val title: String,
    val gameType: String, // "SPEED_ARENA", "REACTION", "MATH"
    val mode: String, // "SOLO" or "GROUP"
    val prizePoolSparks: Int,
    val roomCode: String = "",
    val inviteLink: String = "",
    val maxSlots: Int = 50,
    val enrolledCount: Int = 0,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class GameScoreEntity(
    val id: String,
    val userId: String = "",
    val gameType: String, // "REACTION", "MATH", "SPEED_ARENA"
    val score: Int,
    val rating: String,
    val challengeToken: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class HeroBannerEntity(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String = "EXCLUSIVE",
    val imageUrl: String, // Google Drive URL or direct image URL
    val sortOrder: Int = 0,
    val isActive: Boolean = true
)

data class LeaderboardProfile(
    val userId: String = "",
    val displayName: String = "",
    val sparks: Int = 0,
    val tasksCompletedCount: Int = 0,
    val combinedScore: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

fun calculateLeaderboardScore(sparks: Int, tasksCompletedCount: Int): Int {
    return sparks.coerceAtLeast(0) + (tasksCompletedCount.coerceAtLeast(0) * 100)
}

object AdminAlertType {
    const val ORDER_APPROVAL = "ORDER_APPROVAL"
    const val TASK_PROOF = "TASK_PROOF"
    const val UPI_LIMIT = "UPI_LIMIT"
    const val UPI_EXHAUSTED = "UPI_EXHAUSTED"
    const val LOW_STOCK = "LOW_STOCK"
    const val SYSTEM = "SYSTEM"
}

data class AdminAlertEntity(
    val id: String = "",
    val alertType: String = AdminAlertType.SYSTEM,
    val title: String = "",
    val message: String = "",
    val targetTab: String = "APPROVALS",
    val isRead: Boolean = false,
    val triggeredByUid: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
