package com.example

import com.example.data.crypto.InventoryCrypto
import com.example.data.firebase.AuthManager
import com.example.data.model.AdminAlertEntity
import com.example.data.model.AdminAlertType
import com.example.data.model.PaymentCheckoutMode
import com.example.data.model.TaskEntity
import com.example.data.model.TournamentEntity
import com.example.data.model.calculateLeaderboardScore
import com.example.ui.components.calculateCheckoutPricing
import com.example.util.GoogleDriveUtils
import com.example.util.ProofImageUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleRobolectricTest {

    @Test
    fun `leaderboard combined score weights sparks and completed tasks`() {
        assertEquals(1500, calculateLeaderboardScore(sparks = 1200, tasksCompletedCount = 3))
        assertEquals(0, calculateLeaderboardScore(sparks = -50, tasksCompletedCount = -2))
    }

    @Test
    fun `sparks checkout pricing supports custom percentage caps and disabled zero percent`() {
        val customCap = calculateCheckoutPricing(
            basePrice = 500,
            userWallet = 1000,
            userSparks = 50000,
            adminMaxDiscountPercent = 37,
            selectedMode = PaymentCheckoutMode.UPI_PLUS_SPARKS
        )
        assertEquals(185, customCap.sparksDiscountInr)
        assertEquals(315, customCap.upiSparksPayable)
        assertTrue(customCap.canUseUpiSparks)

        val disabled = calculateCheckoutPricing(
            basePrice = 500,
            userWallet = 1000,
            userSparks = 50000,
            adminMaxDiscountPercent = 0,
            selectedMode = PaymentCheckoutMode.UPI_PLUS_SPARKS
        )
        assertEquals(0, disabled.sparksDiscountInr)
        assertEquals(0, disabled.sparksUsed)
        assertFalse(disabled.canUseUpiSparks)
        assertFalse(disabled.canUseWalletSparks)
        assertFalse(disabled.canProceedCheckout)
    }

    @Test
    fun `proof image resolver recognizes data uri and formats drive links`() {
        val dataUri = "data:image/jpeg;base64,/9j/4AAQSkZJRg=="
        assertTrue(ProofImageUtils.isImageDataUri(dataUri))
        assertFalse(ProofImageUtils.isImageDataUri("https://example.com/proof.png"))

        val driveUrl = "https://drive.google.com/file/d/xyz987/view?usp=sharing"
        assertEquals(
            "https://lh3.googleusercontent.com/d/xyz987",
            ProofImageUtils.resolveProofImageModel(driveUrl)
        )
    }

    @Test
    fun `task entity default reward types and amounts support coins and wallet credit`() {
        val coinTask = TaskEntity("t1", "Daily Checkin", "Claim sparks", 50, "DAILY", "COINS", 50, "NONE")
        assertEquals("COINS", coinTask.rewardType)
        assertEquals(50, coinTask.rewardAmount)

        val walletTask = TaskEntity("t2", "Referral Mission", "Refer 3 users", 100, "REFERRAL", "WALLET", 100, "TEXT")
        assertEquals("WALLET", walletTask.rewardType)
        assertEquals(100, walletTask.rewardAmount)
        assertEquals("TEXT", walletTask.proofType)
    }

    @Test
    fun `tournament entity holds group participation and solo configurations`() {
        val tourn = TournamentEntity(
            id = "tourn_1",
            title = "Weekend Reflex Cup",
            gameType = "SPEED_ARENA",
            mode = "GROUP",
            prizePoolSparks = 2000,
            roomCode = "ROOM-882",
            inviteLink = "https://redeemhub.app/join/ROOM-882",
            maxSlots = 100,
            enrolledCount = 12,
            isActive = true
        )
        assertEquals("GROUP", tourn.mode)
        assertEquals("ROOM-882", tourn.roomCode)
        assertEquals(2000, tourn.prizePoolSparks)
    }

    @Test
    fun `inventory crypto encrypts and decrypts voucher code securely`() {
        val plain = "GOOGLE-PLAY-ABCD-1234"
        val encrypted = InventoryCrypto.encryptCode(plain)
        assertTrue(encrypted.startsWith("ENC:"))
        val decrypted = InventoryCrypto.decryptCode(encrypted)
        assertEquals(plain, decrypted)
    }

    @Test
    fun `inventory crypto generates HMAC SHA-256 fingerprint`() {
        val plain = "AMAZON-PAY-9999"
        val fingerprint1 = InventoryCrypto.generateFingerprint(plain)
        val fingerprint2 = InventoryCrypto.generateFingerprint(plain)
        assertEquals(fingerprint1, fingerprint2)
        assertEquals(16, fingerprint1.length)
    }

    @Test
    fun `google drive utility formats shareable links for direct display`() {
        val rawUrl = "https://drive.google.com/file/d/abc123XYZ/view?usp=sharing"
        val formatted = GoogleDriveUtils.formatImageUrl(rawUrl)
        assertEquals("https://lh3.googleusercontent.com/d/abc123XYZ", formatted)
    }

    @Test
    fun `admin email validation identifies authorized administrator accounts`() {
        assertTrue(AuthManager.isAdminEmail("yaravind67889@gmail.com"))
        assertTrue(AuthManager.isAdminEmail("wow219084@gmail.com"))
        assertTrue(!AuthManager.isAdminEmail("randomuser@example.com"))
    }

    @Test
    fun `bogo multiple voucher codes encrypt, delimit with pipe, and decrypt cleanly`() {
        val code1 = "HUB-BOGO-CARD-001"
        val code2 = "HUB-BOGO-FREE-002"
        val enc1 = InventoryCrypto.encryptCode(code1)
        val enc2 = InventoryCrypto.encryptCode(code2)
        val joined = listOf(enc1, enc2).joinToString("|||")

        val parts = joined.split("|||")
        assertEquals(2, parts.size)
        assertEquals(code1, InventoryCrypto.decryptCode(parts[0]))
        assertEquals(code2, InventoryCrypto.decryptCode(parts[1]))
    }

    @Test
    fun `primary alert admin email check matches yaravind67889 strictly`() {
        assertTrue(AuthManager.isPrimaryAlertAdminEmail("yaravind67889@gmail.com"))
        assertTrue(AuthManager.isPrimaryAlertAdminEmail("  YARAVIND67889@GMAIL.COM "))
        assertFalse(AuthManager.isPrimaryAlertAdminEmail("redeemhub67889@gmail.com"))
        assertFalse(AuthManager.isPrimaryAlertAdminEmail("wow219084@gmail.com"))
        assertFalse(AuthManager.isPrimaryAlertAdminEmail("randomuser@example.com"))
        assertFalse(AuthManager.isPrimaryAlertAdminEmail(null))
        assertFalse(AuthManager.isPrimaryAlertAdminEmail(""))
    }

    @Test
    fun `admin alert entity defaults preserve unread status and alert constants`() {
        val alert = AdminAlertEntity(
            id = "alert_1",
            alertType = AdminAlertType.ORDER_APPROVAL,
            title = "New Order",
            message = "UTR submitted"
        )
        assertEquals(AdminAlertType.ORDER_APPROVAL, alert.alertType)
        assertEquals("APPROVALS", alert.targetTab)
        assertFalse(alert.isRead)
        assertEquals("", alert.triggeredByUid)
    }

    @Test
    fun `catalog validation sanitizes custom ids and validates product inputs`() {
        assertEquals("google_play_card", com.example.util.CatalogValidation.sanitizeFirestoreId("  google play/card! "))
        assertTrue(com.example.util.CatalogValidation.sanitizeFirestoreId("   ", "prod").startsWith("prod_"))
        assertTrue(com.example.util.CatalogValidation.isValidFirestoreId("prod_steam_100-in"))
        assertFalse(com.example.util.CatalogValidation.isValidFirestoreId("bad id with spaces"))

        val valid = com.example.util.CatalogValidation.validateNewProduct(
            title = "Steam Wallet",
            categoryId = "cat_gaming",
            brand = "",
            description = "Instant code",
            badge = "INSTANT",
            originalPriceText = "500",
            sellingPriceText = "450",
            stockCountText = "0",
            promoOffer = "NONE",
            customProductId = "steam wallet 500",
            imageUrl = ""
        )
        assertTrue(valid.isSuccess)
        val parsed = valid.getOrThrow()
        assertEquals("steam_wallet_500", parsed.productId)
        assertEquals("Steam", parsed.brand)
        assertEquals(500, parsed.denominationInr)
        assertEquals(450, parsed.sellingPriceInr)

        val blankTitle = com.example.util.CatalogValidation.validateNewProduct(
            title = "   ",
            categoryId = "cat_gaming",
            brand = "Steam",
            description = "",
            badge = "",
            originalPriceText = "500",
            sellingPriceText = "450",
            stockCountText = "0",
            promoOffer = "NONE",
            customProductId = "",
            imageUrl = ""
        )
        assertTrue(blankTitle.isFailure)

        val higherSellPrice = com.example.util.CatalogValidation.validateNewProduct(
            title = "Steam",
            categoryId = "cat_gaming",
            brand = "Steam",
            description = "",
            badge = "",
            originalPriceText = "500",
            sellingPriceText = "600",
            stockCountText = "0",
            promoOffer = "NONE",
            customProductId = "",
            imageUrl = ""
        )
        assertTrue(higherSellPrice.isFailure)

        val negativeStock = com.example.util.CatalogValidation.validateNewProduct(
            title = "Steam",
            categoryId = "cat_gaming",
            brand = "Steam",
            description = "",
            badge = "",
            originalPriceText = "500",
            sellingPriceText = "450",
            stockCountText = "-3",
            promoOffer = "NONE",
            customProductId = "",
            imageUrl = ""
        )
        assertTrue(negativeStock.isFailure)
    }

    @Test
    fun `catalog validation checks upi vpa and email formats`() {
        assertTrue(com.example.util.CatalogValidation.isValidUpiVpa("hubmerchant@hdfcbank"))
        assertFalse(com.example.util.CatalogValidation.isValidUpiVpa("not-a-upi"))
        assertFalse(com.example.util.CatalogValidation.isValidUpiVpa("bad upi@bank"))

        assertTrue(com.example.util.CatalogValidation.isValidEmail("customer@example.com"))
        assertFalse(com.example.util.CatalogValidation.isValidEmail("invalid-email"))
    }

    @Test
    fun `user push notifications only dispatch for approved orders and admin campaigns`() {
        val approvedOrder = com.example.data.model.NotificationEntity(
            id = "n1",
            userId = "user_1",
            title = "Order Approved & Delivered!",
            message = "Your gift card is in your Vault.",
            type = "ORDER"
        )
        assertTrue(com.example.notifications.UserNotificationNotifier.shouldDispatchToUser(approvedOrder))

        val campaign = com.example.data.model.NotificationEntity(
            id = "n2",
            userId = "user_1",
            title = "Weekend 20% Off Campaign",
            message = "Flash sale is live!",
            type = "PROMO"
        )
        assertTrue(com.example.notifications.UserNotificationNotifier.shouldDispatchToUser(campaign))

        val genericSystem = com.example.data.model.NotificationEntity(
            id = "n3",
            userId = "user_1",
            title = "System Update",
            message = "Maintenance complete",
            type = "SYSTEM"
        )
        assertFalse(com.example.notifications.UserNotificationNotifier.shouldDispatchToUser(genericSystem))

        val approvedTask = com.example.data.model.NotificationEntity(
            id = "n4",
            userId = "user_1",
            title = "Task Proof Approved!",
            message = "Your proof was verified.",
            type = "TASK"
        )
        assertTrue(com.example.notifications.UserNotificationNotifier.shouldDispatchToUser(approvedTask))

        val rejectedTask = com.example.data.model.NotificationEntity(
            id = "n5",
            userId = "user_1",
            title = "Task Proof Rejected",
            message = "Please resubmit proof.",
            type = "TASK"
        )
        assertFalse(com.example.notifications.UserNotificationNotifier.shouldDispatchToUser(rejectedTask))

        val initiatedOrder = com.example.data.model.NotificationEntity(
            id = "n6",
            userId = "user_1",
            title = "Order Initiated",
            message = "Complete payment within 5 mins",
            type = "ORDER"
        )
        assertFalse(com.example.notifications.UserNotificationNotifier.shouldDispatchToUser(initiatedOrder))
    }

    @Test
    fun `promo utils computes custom Buy X Get Y code counts and formats cleanly`() {
        assertEquals("BUY_1_GET_1", com.example.util.PromoUtils.formatPromoOffer(1, 1))
        assertEquals("BUY_2_GET_2", com.example.util.PromoUtils.formatPromoOffer(2, 2))
        assertEquals("BUY_3_GET_1", com.example.util.PromoUtils.formatPromoOffer(3, 1))
        assertEquals("BUY_X_GET_Y_3_2", com.example.util.PromoUtils.formatPromoOffer(3, 2))

        assertEquals(2, com.example.util.PromoUtils.getEffectiveCodesCount("BUY_1_GET_1", 1))
        assertEquals(4, com.example.util.PromoUtils.getEffectiveCodesCount("BUY_2_GET_2", 2))
        assertEquals(1, com.example.util.PromoUtils.getEffectiveCodesCount("BUY_2_GET_2", 1))
        assertEquals(5, com.example.util.PromoUtils.getEffectiveCodesCount("BUY_X_GET_Y_3_2", 3))
        assertEquals(10, com.example.util.PromoUtils.getEffectiveCodesCount("BUY_X_GET_Y_3_2", 6))

        assertEquals("BUY 3 GET 2", com.example.util.PromoUtils.getShortBadgeLabel("BUY_X_GET_Y_3_2"))
        assertEquals("3+2", com.example.util.PromoUtils.getCompactPillLabel("BUY_X_GET_Y_3_2"))
        assertEquals("Buy 3 Get 2 Free", com.example.util.PromoUtils.describePromo("BUY_X_GET_Y_3_2"))
    }

    @Test
    fun `notifications and admin alerts expire cleanly after 1 hour`() {
        val now = 10_000_000L
        val ttl = 60L * 60L * 1000L

        assertFalse(com.example.notifications.UserNotificationNotifier.isNotificationExpired(now - 30_000L, now))
        assertTrue(com.example.notifications.UserNotificationNotifier.isNotificationExpired(now - ttl, now))
        assertTrue(com.example.notifications.UserNotificationNotifier.isNotificationExpired(now - ttl - 1000L, now))

        assertFalse(com.example.notifications.AdminAlertNotifier.isAlertExpired(now - 60_000L, now))
        assertTrue(com.example.notifications.AdminAlertNotifier.isAlertExpired(now - ttl, now))
        assertTrue(com.example.notifications.AdminAlertNotifier.isAlertExpired(now - ttl - 5000L, now))
    }

    @Test
    fun `catalog validation supports custom BUY_X_GET_Y promo codes`() {
        val customBogo = com.example.util.CatalogValidation.validateNewProduct(
            title = "Steam Wallet",
            categoryId = "cat_gaming",
            brand = "Steam",
            description = "Custom promo test",
            badge = "PROMO",
            originalPriceText = "500",
            sellingPriceText = "450",
            stockCountText = "10",
            promoOffer = "BUY_X_GET_Y_2_1",
            customProductId = "",
            imageUrl = ""
        )
        assertTrue(customBogo.isSuccess)
        assertEquals("BUY_X_GET_Y_2_1", customBogo.getOrThrow().promoOffer)
    }
}


