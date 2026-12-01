package com.example.data.firebase

import android.content.Context
import android.util.Log
import com.example.data.model.OrderEntity
import com.google.firebase.Firebase
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = Firebase.auth.currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

class FirestoreSyncManager(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirestoreClient.getDatabase(context)
    )

    private val auth: FirebaseAuth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun syncUserProfile(
        name: String,
        email: String,
        role: String,
        walletBalance: Int = 0,
        sparks: Int = 0
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
            val uid = user.uid.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("User UID must not be blank.")
            val userDoc = db.collection("users").document(uid)
            docPath = userDoc.path

            val cleanName = name.ifBlank { user.displayName ?: "User" }.take(100)
            val cleanEmail = email.ifBlank { user.email ?: "" }.take(120)
            val safeBalance = walletBalance.coerceAtLeast(0)
            val safeSparks = sparks.coerceAtLeast(0)

            val existingSnapshot = userDoc.get().await()
            if (existingSnapshot.exists()) {
                userDoc.update(
                    mapOf(
                        "name" to cleanName,
                        "walletBalanceInr" to safeBalance,
                        "sparks" to safeSparks
                    )
                ).await()
            } else {
                val safeRole = if (AuthManager.isAdminEmail(cleanEmail) && user.isEmailVerified) "ADMIN" else "USER"
                val data = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "email" to cleanEmail,
                    "role" to safeRole,
                    "status" to "VERIFIED",
                    "walletBalanceInr" to safeBalance,
                    "sparks" to safeSparks,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                userDoc.set(data).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncOrderToCloud(order: OrderEntity): Result<Unit> {
        var docPath = "orders/${order.id}"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
            val uid = user.uid.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("User UID must not be blank.")
            require(order.id.isNotBlank()) { "Order ID must not be blank" }
            require(order.denomination > 0) { "Order denomination must be positive" }
            require(order.quantity in 1..10) { "Order quantity must be between 1 and 10" }
            require(order.totalAmountInr > 0) { "Order total amount must be positive" }

            val orderDoc = db.collection("orders").document(order.id)
            docPath = orderDoc.path

            val rawData = mapOf<String, Any?>(
                "userId" to uid,
                "customerEmail" to (user.email ?: order.customerEmail).take(120),
                "idempotencyKey" to order.idempotencyKey.take(64),
                "variantId" to order.variantId.take(64),
                "productTitle" to order.productTitle.take(100),
                "denomination" to order.denomination,
                "quantity" to order.quantity,
                "totalAmountInr" to order.totalAmountInr,
                "assignedUpiAccountId" to order.assignedUpiAccountId.take(64),
                "assignedUpiVpa" to order.assignedUpiVpa.take(100),
                "utrNumber" to order.utrNumber?.takeIf { it.isNotBlank() },
                "screenshotAttached" to order.screenshotAttached,
                "status" to order.status,
                "paymentMethod" to order.paymentMethod,
                "sparksUsed" to order.sparksUsed.coerceAtLeast(0),
                "sparksDiscountInr" to order.sparksDiscountInr.coerceAtLeast(0),
                "codeExpirationDate" to order.codeExpirationDate?.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to order.expiresAt,
                "revealedCode" to order.revealedCode?.takeIf { it.isNotBlank() }?.take(2048),
                "recipientEmail" to order.recipientEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.take(120)
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawData.filterValues { it != null } as Map<String, Any>
            orderDoc.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncUtrSubmission(orderId: String, utrNumber: String, hasScreenshot: Boolean): Result<Unit> {
        var docPath = "orders/$orderId"
        return try {
            requireUserId()
            val cleanUtr = utrNumber.trim()
            require(orderId.isNotBlank()) { "Order ID must not be blank" }
            require(cleanUtr.matches(Regex("^[a-zA-Z0-9]{1,12}$"))) { "Payment reference must be 1 to 12 alphanumeric characters" }

            val orderDoc = db.collection("orders").document(orderId)
            docPath = orderDoc.path
            orderDoc.update(
                mapOf(
                    "utrNumber" to cleanUtr,
                    "screenshotAttached" to hasScreenshot,
                    "status" to "PROCESSING"
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncCompletedOrderToCloud(order: OrderEntity): Result<Unit> {
        var docPath = "orders/${order.id}"
        return try {
            requireUserId()
            val orderDoc = db.collection("orders").document(order.id)
            docPath = orderDoc.path
            val updateData = mutableMapOf<String, Any>(
                "status" to order.status
            )
            if (!order.revealedCode.isNullOrBlank()) {
                updateData["revealedCode"] = order.revealedCode.take(2048)
            }
            if (!order.codeExpirationDate.isNullOrBlank()) {
                updateData["codeExpirationDate"] = order.codeExpirationDate.take(64)
            }
            orderDoc.update(updateData).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeGiftedOrdersForEmail(email: String): Flow<List<OrderEntity>> = callbackFlow {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val listener = db.collection("orders")
            .whereEqualTo("recipientEmail", cleanEmail)
            .whereEqualTo("status", "COMPLETED")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("FirestoreSyncManager", "Listen failed for gifted orders: ${error.message}")
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val items = snapshot.documents.mapNotNull { doc ->
                        try {
                            val createdAtTs = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
                            OrderEntity(
                                id = doc.id,
                                userId = doc.getString("userId") ?: "",
                                customerEmail = doc.getString("customerEmail") ?: "",
                                idempotencyKey = doc.getString("idempotencyKey") ?: "",
                                variantId = doc.getString("variantId") ?: "",
                                productTitle = doc.getString("productTitle") ?: "Digital Gift Card",
                                denomination = (doc.getLong("denomination") ?: 0L).toInt(),
                                quantity = (doc.getLong("quantity") ?: 1L).toInt(),
                                totalAmountInr = (doc.getLong("totalAmountInr") ?: 0L).toInt(),
                                assignedUpiAccountId = doc.getString("assignedUpiAccountId") ?: "",
                                assignedUpiVpa = doc.getString("assignedUpiVpa") ?: "",
                                utrNumber = doc.getString("utrNumber"),
                                screenshotAttached = doc.getBoolean("screenshotAttached") ?: false,
                                status = doc.getString("status") ?: "COMPLETED",
                                paymentMethod = doc.getString("paymentMethod") ?: "UPI",
                                sparksUsed = (doc.getLong("sparksUsed") ?: 0L).toInt(),
                                sparksDiscountInr = (doc.getLong("sparksDiscountInr") ?: 0L).toInt(),
                                walletPaidInr = if ((doc.getString("paymentMethod") ?: "UPI") == "WALLET") (doc.getLong("totalAmountInr") ?: 0L).toInt() else 0,
                                codeExpirationDate = doc.getString("codeExpirationDate"),
                                createdAt = createdAtTs,
                                expiresAt = doc.getLong("expiresAt") ?: createdAtTs,
                                completedAt = createdAtTs,
                                revealedCode = doc.getString("revealedCode"),
                                recipientEmail = doc.getString("recipientEmail")
                            )
                        } catch (e: Exception) {
                            Log.e("FirestoreSyncManager", "Error parsing gifted order ${doc.id}", e)
                            null
                        }
                    }
                    trySend(items)
                }
            }
        awaitClose { listener.remove() }
    }
}

