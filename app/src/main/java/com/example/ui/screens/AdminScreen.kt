package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.firebase.AuthManager
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.CatalogValidation
import com.example.util.GoogleDriveUtils
import com.example.util.PromoUtils
import com.example.util.ProofImageUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AdminScreen(
    orders: List<OrderEntity>,
    inventoryCodes: List<InventoryCodeEntity>,
    upiAccounts: List<UpiAccountEntity>,
    variants: List<ProductVariantEntity>,
    users: List<UserEntity> = emptyList(),
    products: List<ProductEntity> = emptyList(),
    categories: List<CategoryEntity> = emptyList(),
    banners: List<HeroBannerEntity> = emptyList(),
    stockCounts: Map<String, Int> = emptyMap(),
    carouselIntervalSeconds: Int = 4,
    sparksMaxDiscountPercent: Int = 20,
    onSetCarouselInterval: (Int) -> Unit = {},
    onAddBanner: (title: String, subtitle: String, badge: String, imageUrl: String, onDone: (Boolean) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onToggleBannerActive: (HeroBannerEntity) -> Unit = {},
    onDeleteBanner: (String) -> Unit = {},
    onSetSparksMaxDiscountPercent: (Int) -> Unit = {},
    onApproveOrder: (String) -> Unit,
    onCancelOrder: (String, String) -> Unit,
    onTriggerCron: () -> Unit,
    onImportCodes: (String, String, String, () -> Unit) -> Unit,
    onAddCodesByProductId: (productId: String, variantId: String?, rawCodes: String, expiry: String, onDone: (Boolean) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onGenerateStock: (String, Int, String, String) -> Unit,
    onAddUpiAccount: (String, String, String, onDone: (Boolean) -> Unit) -> Unit,
    onToggleUpiStatus: (UpiAccountEntity) -> Unit,
    onExportJson: () -> String,
    onAddNewProduct: (
        title: String,
        categoryId: String,
        brand: String,
        description: String,
        badge: String,
        rating: Float,
        startColor: String,
        endColor: String,
        denominationInr: Int,
        sellingPriceInr: Int,
        stockCount: Int,
        promoOffer: String,
        customProductId: String,
        imageUrl: String,
        requiredTaskIds: List<String>,
        onDone: (Boolean) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onUpdateProduct: (ProductEntity, Map<String, String>, onDone: (Boolean) -> Unit) -> Unit = { _, _, _ -> },
    onDeleteUser: (String) -> Unit = {},
    onDeleteAllNonAdminUsers: () -> Unit = {},
    onDeleteProduct: (String) -> Unit = {},
    onDeleteVariant: (String) -> Unit = {},
    onDeleteAllProducts: () -> Unit = {},
    onDeleteCode: (String) -> Unit = {},
    onDeleteCodesByStatus: (String) -> Unit = {},
    onDeleteAllCodes: () -> Unit = {},
    onDeleteOrder: (String) -> Unit = {},
    onDeleteOrdersByStatus: (String) -> Unit = {},
    onDeleteAllOrders: () -> Unit = {},
    onDeleteUpiAccount: (String) -> Unit = {},
    onDeleteAllUpiAccounts: () -> Unit = {},
    onDeleteAllTasks: () -> Unit = {},
    onDeleteAllTournaments: () -> Unit = {},
    onDeleteAllHeroBanners: () -> Unit = {},
    onPurgeAllDatabase: () -> Unit = {},
    onSendCampaign: (String, String, String?, (Boolean) -> Unit) -> Unit = { _, _, _, _ -> },
    tournaments: List<TournamentEntity> = emptyList(),
    tasks: List<TaskEntity> = emptyList(),
    taskSubmissions: List<TaskSubmissionEntity> = emptyList(),
    isSpeedArenaPaused: Boolean = false,
    isReactionGamePaused: Boolean = false,
    isMathGamePaused: Boolean = false,
    onSetGamePaused: (gameKey: String, paused: Boolean) -> Unit = { _, _ -> },
    onCreateTournament: (title: String, gameType: String, mode: String, prizePool: Int, roomCode: String, inviteLink: String, slots: Int, onDone: (Boolean) -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onToggleTournamentActive: (id: String, isActive: Boolean) -> Unit = { _, _ -> },
    onDeleteTournament: (id: String) -> Unit = {},
    onCreateTask: (title: String, description: String, rewardType: String, rewardAmount: Int, category: String, proofType: String, extractorHint: String, onDone: (Boolean) -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteTask: (id: String) -> Unit = {},
    onReviewTaskSubmission: (submissionId: String, approved: Boolean, userId: String, rewardType: String, rewardAmount: Int, taskTitle: String) -> Unit = { _, _, _, _, _, _ -> },
    requestedAdminTab: String? = null,
    onConsumeRequestedTab: () -> Unit = {},
    isPrimaryAlertAdmin: Boolean = false,
    hasNotificationPermission: Boolean = true,
    onRequestNotificationPermission: () -> Unit = {},
    adminAlerts: List<AdminAlertEntity> = emptyList(),
    onMarkAdminAlertsRead: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var adminTab by remember { mutableStateOf("APPROVALS") } // "APPROVALS", "GAMES", "TASKS", "USERS", "CARDS", "INVENTORY", "UPI", "BANNERS", "SETTINGS"

    LaunchedEffect(requestedAdminTab) {
        if (!requestedAdminTab.isNullOrBlank()) {
            adminTab = requestedAdminTab
            onConsumeRequestedTab()
        }
    }

    // Search filters
    var userSearchQuery by remember { mutableStateOf("") }
    var cardSearchQuery by remember { mutableStateOf("") }

    // Dialog states for creation
    var showAddBannerDialog by remember { mutableStateOf(false) }
    var bannerTitleInput by remember { mutableStateOf("") }
    var bannerSubtitleInput by remember { mutableStateOf("") }
    var bannerBadgeInput by remember { mutableStateOf("FEATURED") }
    var bannerImageUrlInput by remember { mutableStateOf("") }

    var showAddUpiDialog by remember { mutableStateOf(false) }
    var upiNameInput by remember { mutableStateOf("") }
    var upiVpaInput by remember { mutableStateOf("") }
    var upiBankInput by remember { mutableStateOf("") }

    var addCodesInitialProductId by remember { mutableStateOf<String?>(null) }

    var showExportDialog by remember { mutableStateOf(false) }
    var exportedJsonText by remember { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current
    var copiedJson by remember { mutableStateOf(false) }

    // Tournament creation dialog states
    var showCreateTournamentDialog by remember { mutableStateOf(false) }
    var tournTitleInput by remember { mutableStateOf("") }
    var tournGameTypeInput by remember { mutableStateOf("SPEED_ARENA") }
    var tournModeInput by remember { mutableStateOf("SOLO") }
    var tournPrizePoolInput by remember { mutableStateOf("1000") }
    var tournRoomCodeInput by remember { mutableStateOf("") }
    var tournInviteLinkInput by remember { mutableStateOf("") }
    var tournSlotsInput by remember { mutableStateOf("50") }

    // Task creation dialog states
    var showCreateTaskDialog by remember { mutableStateOf(false) }
    var taskTitleInput by remember { mutableStateOf("") }
    var taskDescInput by remember { mutableStateOf("") }
    var taskCategoryInput by remember { mutableStateOf("REFERRAL") }
    var taskProofTypeInput by remember { mutableStateOf("TEXT") }
    var taskRewardTypeInput by remember { mutableStateOf("WALLET") }
    var taskRewardAmountInput by remember { mutableStateOf("50") }
    var taskExtractorHintInput by remember { mutableStateOf("") }

    // Deletion & product edit/add states
    var userToDelete by remember { mutableStateOf<UserEntity?>(null) }
    var showPurgeUsersDialog by remember { mutableStateOf(false) }
    var showAddProductDialog by remember { mutableStateOf(false) }
    var productToEdit by remember { mutableStateOf<ProductEntity?>(null) }
    var productToDelete by remember { mutableStateOf<ProductEntity?>(null) }
    var variantToDelete by remember { mutableStateOf<ProductVariantEntity?>(null) }
    var showPurgeProductsDialog by remember { mutableStateOf(false) }
    var codeToDelete by remember { mutableStateOf<InventoryCodeEntity?>(null) }
    var showPurgeCodesDialog by remember { mutableStateOf(false) }
    var orderToDelete by remember { mutableStateOf<OrderEntity?>(null) }
    var showPurgeOrdersDialog by remember { mutableStateOf(false) }
    var upiToDelete by remember { mutableStateOf<UpiAccountEntity?>(null) }
    var showPurgeUpiDialog by remember { mutableStateOf(false) }
    var showPurgeTasksDialog by remember { mutableStateOf(false) }
    var showPurgeTournamentsDialog by remember { mutableStateOf(false) }
    var showPurgeBannersDialog by remember { mutableStateOf(false) }
    var showPurgeAllDatabaseDialog by remember { mutableStateOf(false) }
    var selectedQuickStockVariantId by remember(variants) { mutableStateOf(variants.firstOrNull()?.id) }

    val pendingOrders = remember(orders) {
        orders.filter { it.status == "PENDING" || it.status == "PROCESSING" }
    }

    val totalRevenue = remember(orders) {
        orders.filter { it.status == "COMPLETED" }.sumOf { it.totalAmountInr }
    }

    val variantsByProduct = remember(variants) {
        variants.groupBy { it.productId }
    }

    val filteredUsers = remember(users, userSearchQuery) {
        if (userSearchQuery.isBlank()) users
        else users.filter {
            it.name.contains(userSearchQuery, ignoreCase = true) ||
                    it.email.contains(userSearchQuery, ignoreCase = true) ||
                    it.id.contains(userSearchQuery, ignoreCase = true)
        }
    }

    val filteredProducts = remember(products, cardSearchQuery) {
        if (cardSearchQuery.isBlank()) products
        else products.filter {
            it.title.contains(cardSearchQuery, ignoreCase = true) ||
                    it.brand.contains(cardSearchQuery, ignoreCase = true) ||
                    it.id.contains(cardSearchQuery, ignoreCase = true) ||
                    it.description.contains(cardSearchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Store Operations & Admin",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeuTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Data management, users, cards, vault & settings",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NeuTextSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = NeuBluePrimary
                ) {
                    Text(
                        text = "ADMIN PORTAL",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Summary Analytics Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NeuSurface(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 16.dp,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(text = "Revenue", fontSize = 11.sp, color = NeuTextSecondary)
                        Text(text = "₹$totalRevenue", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
                    }
                }

                NeuSurface(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 16.dp,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(text = "Pending UTRs", fontSize = 11.sp, color = NeuTextSecondary)
                        Text(text = "${pendingOrders.size}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = AmberGold)
                    }
                }

                NeuSurface(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 16.dp,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(text = "Users", fontSize = 11.sp, color = NeuTextSecondary)
                        Text(text = "${users.size}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = EmeraldGreen)
                    }
                }

                NeuSurface(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 16.dp,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(text = "Codes", fontSize = 11.sp, color = NeuTextSecondary)
                        Text(text = "${inventoryCodes.size}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF8E24AA))
                    }
                }
            }
        }

        if (isPrimaryAlertAdmin && !hasNotificationPermission) {
            item {
                NeuSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_enable_push_banner"),
                    cornerRadius = 16.dp,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = "Push Alerts",
                                tint = AmberGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Enable Admin Push Notifications",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuTextPrimary
                                )
                                Text(
                                    text = "Receive instant phone alerts on ${AuthManager.PRIMARY_ADMIN_NOTIFICATION_EMAIL} for approvals, proofs & UPI limits.",
                                    fontSize = 11.sp,
                                    color = NeuTextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        NeuButton(
                            onClick = onRequestNotificationPermission,
                            isVibrantBlue = true,
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp
                        ) {
                            Text("Enable", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        // Admin Tab Bar (Neumorphic Pills)
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    listOf(
                        "APPROVALS" to "Approvals (${pendingOrders.size})",
                        "GAMES" to "Games & Tourneys (${tournaments.size})",
                        "TASKS" to "Tasks & Proofs (${taskSubmissions.count { it.status == "PENDING" }})",
                        "USERS" to "Users (${users.size})",
                        "CARDS" to "Cards (${products.size})",
                        "INVENTORY" to "Codes (${inventoryCodes.size})",
                        "UPI" to "UPI (${upiAccounts.size})",
                        "BANNERS" to "Banners (${banners.size})",
                        "SETTINGS" to "Settings & Purge"
                    )
                ) { (key, label) ->
                    val isSelected = adminTab == key
                    NeuPillButton(
                        onClick = { adminTab = key },
                        label = label,
                        isSelected = isSelected
                    )
                }
            }
        }

        when (adminTab) {
            // ==========================================
            // TAB 1: APPROVALS
            // ==========================================
            "APPROVALS" -> {
                item {
                    Text(
                        text = "Incoming Credit Verification Queue",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeuTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (pendingOrders.isEmpty()) {
                    item {
                        NeuSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "All incoming credit verified! No pending orders in queue.",
                                    fontSize = 13.sp,
                                    color = EmeraldGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                } else {
                    items(pendingOrders, key = { it.id }) { order ->
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                val isWalletTopUp = order.variantId == "WALLET_TOPUP"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        if (isWalletTopUp) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = EmeraldGreen.copy(alpha = 0.15f)
                                            ) {
                                                Text(
                                                    text = "WALLET TOP-UP",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = EmeraldGreen,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                        }
                                        Text(
                                            text = "#${order.id} • ${order.productTitle}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuTextPrimary
                                        )
                                        Text(
                                            text = "Customer: ${order.customerEmail}",
                                            fontSize = 11.sp,
                                            color = NeuTextSecondary
                                        )
                                    }
                                    StatusBadge(status = order.status)
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                NeuInsetSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 12.dp,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (order.walletPaidInr > 0 && !isWalletTopUp) {
                                                    "UPI: ₹${order.totalAmountInr} (+₹${order.walletPaidInr} Wallet)"
                                                } else {
                                                    "Amount: ₹${order.totalAmountInr}"
                                                },
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = NeuBluePrimary
                                            )
                                            Text(text = "Payee: ${order.assignedUpiVpa}", fontSize = 11.sp, color = NeuTextSecondary)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Submitted UTR: ${order.utrNumber ?: "Awaiting submission"}",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (order.utrNumber != null) EmeraldGreen else AmberGold
                                        )
                                        if (order.screenshotAttached) {
                                            Text(
                                                text = "📷 Payment Screenshot Attached",
                                                fontSize = 10.sp,
                                                color = EmeraldGreen
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NeuButton(
                                        onClick = { onApproveOrder(order.id) },
                                        isVibrantBlue = true,
                                        modifier = Modifier.weight(1f).height(42.dp),
                                        shape = RoundedCornerShape(21.dp),
                                        cornerRadius = 21.dp
                                    ) {
                                        Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isWalletTopUp) "Verify & Credit ₹${order.totalAmountInr}" else "Approve & Dispatch",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { onCancelOrder(order.id, "Rejected by Admin") },
                                        modifier = Modifier.height(42.dp),
                                        shape = RoundedCornerShape(21.dp)
                                    ) {
                                        Text("Reject", fontSize = 11.sp, color = DangerRed)
                                    }

                                    IconButton(
                                        onClick = { orderToDelete = order },
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Order", tint = DangerRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================
            // TAB: GAMES & TOURNAMENTS
            // ==========================================
            "GAMES" -> {
                item {
                    Text(
                        text = "Mini-Games & Reflex Arena Control",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeuTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                // 3 Game Pause Toggles
                item {
                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "Emergency & Maintenance Controls",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeuTextPrimary
                            )
                            Text(
                                text = "Instantly pause or resume individual mini-games across all active user devices in real-time.",
                                fontSize = 12.sp,
                                color = NeuTextSecondary
                            )

                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NeuBorderLight))

                            // Game 1: Speed Arena
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Speed Arena (Reflex Sprint)",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuTextPrimary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isSpeedArenaPaused) Color(0xFFFFEBEE) else Color(0xFFE8F5E9)
                                        ) {
                                            Text(
                                                text = if (isSpeedArenaPaused) "PAUSED" else "ACTIVE",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSpeedArenaPaused) DangerRed else EmeraldGreen,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Anti-cheat randomized reaction game with millisecond precision",
                                        fontSize = 11.sp,
                                        color = NeuTextSecondary
                                    )
                                }
                                Switch(
                                    checked = !isSpeedArenaPaused,
                                    onCheckedChange = { onSetGamePaused("SPEED_ARENA", !it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = NeuBluePrimary,
                                        uncheckedThumbColor = Color.White,
                                        uncheckedTrackColor = Color.LightGray
                                    )
                                )
                            }

                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NeuBorderLight))

                            // Game 2: Reaction Timing
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Reaction Speed Test",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuTextPrimary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isReactionGamePaused) Color(0xFFFFEBEE) else Color(0xFFE8F5E9)
                                        ) {
                                            Text(
                                                text = if (isReactionGamePaused) "PAUSED" else "ACTIVE",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isReactionGamePaused) DangerRed else EmeraldGreen,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Color changing reflex trigger test",
                                        fontSize = 11.sp,
                                        color = NeuTextSecondary
                                    )
                                }
                                Switch(
                                    checked = !isReactionGamePaused,
                                    onCheckedChange = { onSetGamePaused("REACTION", !it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = NeuBluePrimary,
                                        uncheckedThumbColor = Color.White,
                                        uncheckedTrackColor = Color.LightGray
                                    )
                                )
                            }

                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NeuBorderLight))

                            // Game 3: Math Speed Rush
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Math Speed Rush (30s)",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuTextPrimary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isMathGamePaused) Color(0xFFFFEBEE) else Color(0xFFE8F5E9)
                                        ) {
                                            Text(
                                                text = if (isMathGamePaused) "PAUSED" else "ACTIVE",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isMathGamePaused) DangerRed else EmeraldGreen,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "30-second rapid mental arithmetic problem solver",
                                        fontSize = 11.sp,
                                        color = NeuTextSecondary
                                    )
                                }
                                Switch(
                                    checked = !isMathGamePaused,
                                    onCheckedChange = { onSetGamePaused("MATH", !it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = NeuBluePrimary,
                                        uncheckedThumbColor = Color.White,
                                        uncheckedTrackColor = Color.LightGray
                                    )
                                )
                            }
                        }
                    }
                }

                // Tournaments Section Header
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Community Tournaments",
                                style = MaterialTheme.typography.titleMedium,
                                color = NeuTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Single or group room tournaments with custom rewards",
                                fontSize = 11.sp,
                                color = NeuTextSecondary
                            )
                        }
                        NeuButton(
                            onClick = {
                                tournTitleInput = ""
                                tournGameTypeInput = "SPEED_ARENA"
                                tournModeInput = "SOLO"
                                tournPrizePoolInput = "1000"
                                tournRoomCodeInput = "ROOM-${(100..999).random()}"
                                tournInviteLinkInput = "https://redeemhub.app/join/room"
                                tournSlotsInput = "50"
                                showCreateTournamentDialog = true
                            },
                            isVibrantBlue = true,
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New Tournament", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                if (tournaments.isEmpty()) {
                    item {
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = NeuTextSecondary, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No tournaments created yet", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                Text("Tap 'New Tournament' to launch solo or group competitive tournaments.", fontSize = 11.sp, color = NeuTextSecondary)
                            }
                        }
                    }
                } else {
                    items(tournaments) { tourn ->
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = tourn.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (tourn.mode == "GROUP") Color(0xFFE3F2FD) else Color(0xFFF3E5F5)
                                            ) {
                                                Text(
                                                    text = if (tourn.mode == "GROUP") "GROUP (Room Code)" else "SOLO ENTRY",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (tourn.mode == "GROUP") NeuBluePrimary else Color(0xFF7B1FA2),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color(0xFFFFF8E1)
                                            ) {
                                                Text(
                                                    text = tourn.gameType.replace("_", " "),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFF57F17),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Toggle Active + Delete
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = tourn.isActive,
                                            onCheckedChange = { onToggleTournamentActive(tourn.id, it) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = EmeraldGreen,
                                                uncheckedThumbColor = Color.White,
                                                uncheckedTrackColor = Color.LightGray
                                            )
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = { onDeleteTournament(tourn.id) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = DangerRed, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = "Prize: 🏆 ${tourn.prizePoolSparks} Sparks", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AmberGold)
                                    Text(text = "Enrolled: ${tourn.enrolledCount}/${tourn.maxSlots}", fontSize = 12.sp, color = NeuTextSecondary)
                                }

                                if (tourn.mode == "GROUP" && (tourn.roomCode.isNotBlank() || tourn.inviteLink.isNotBlank())) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    NeuInsetSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        cornerRadius = 10.dp,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            if (tourn.roomCode.isNotBlank()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(text = "Room Code: ${tourn.roomCode}", fontSize = 11.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                                    IconButton(
                                                        onClick = {
                                                            clipboardManager.setText(AnnotatedString(tourn.roomCode))
                                                        },
                                                        modifier = Modifier.size(24.dp)
                                                    ) {
                                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = NeuBluePrimary, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                            }
                                            if (tourn.inviteLink.isNotBlank()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(text = "Invite: ${tourn.inviteLink}", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = NeuBluePrimary, modifier = Modifier.weight(1f))
                                                    IconButton(
                                                        onClick = {
                                                            clipboardManager.setText(AnnotatedString(tourn.inviteLink))
                                                        },
                                                        modifier = Modifier.size(24.dp)
                                                    ) {
                                                        Icon(Icons.Default.Share, contentDescription = "Copy link", tint = NeuBluePrimary, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================
            // TAB: TASKS & PROOF SUBMISSIONS
            // ==========================================
            "TASKS" -> {
                val pendingProofs = taskSubmissions.filter { it.status == "PENDING" }

                item {
                    Text(
                        text = "Task Proof Review Queue (${pendingProofs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeuTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (pendingProofs.isEmpty()) {
                    item {
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Outlined.CheckCircleOutline, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(32.dp))
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("No pending proofs awaiting review", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                Text("User submitted task proofs (text, referral codes, or screenshots) will appear here.", fontSize = 11.sp, color = NeuTextSecondary)
                            }
                        }
                    }
                } else {
                    items(pendingProofs) { sub ->
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = sub.taskTitle, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                        Text(text = "User: ${sub.userEmail}", fontSize = 11.sp, color = NeuTextSecondary)
                                    }
                                    // Reward Badge
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (sub.rewardType == "WALLET") Color(0xFFE8F5E9) else Color(0xFFFFF8E1)
                                    ) {
                                        Text(
                                            text = if (sub.rewardType == "WALLET") "+₹${sub.rewardAmount} Wallet" else "+${sub.rewardAmount} Sparks",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (sub.rewardType == "WALLET") EmeraldGreen else Color(0xFFFFA000),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Proof Content & Extractor Requirement
                                if (sub.extractorHint.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFE3F2FD),
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                                    ) {
                                        Text(
                                            text = "Extractor Prompt: ${sub.extractorHint}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NeuBluePrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "Proof Type: ${sub.proofType}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuBluePrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                NeuInsetSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 12.dp,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    val imageModel = remember(sub.proofContent) {
                                        ProofImageUtils.resolveProofImageModel(sub.proofContent)
                                    }
                                    val isDataUri = remember(sub.proofContent) {
                                        ProofImageUtils.isImageDataUri(sub.proofContent)
                                    }
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        if (isDataUri) {
                                            Text(
                                                text = "Device Gallery Screenshot Attached",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = EmeraldGreen
                                            )
                                        } else {
                                            Text(
                                                text = sub.proofContent,
                                                fontSize = 12.sp,
                                                color = NeuTextPrimary
                                            )
                                        }
                                        if (imageModel != null) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            AsyncImage(
                                                model = imageModel,
                                                contentDescription = "Proof Screenshot",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(160.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Action Buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            onReviewTaskSubmission(sub.id, false, sub.userId, sub.rewardType, sub.rewardAmount, sub.taskTitle)
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                                        modifier = Modifier.weight(1f).height(42.dp),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reject", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }

                                    Button(
                                        onClick = {
                                            onReviewTaskSubmission(sub.id, true, sub.userId, sub.rewardType, sub.rewardAmount, sub.taskTitle)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                                        modifier = Modifier.weight(1f).height(42.dp),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Approve & Disburse", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                // Section 2: Manage Tasks
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Tasks & Referral Missions (${tasks.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = NeuTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Define tasks with Coins or custom Wallet balance rewards",
                                fontSize = 11.sp,
                                color = NeuTextSecondary
                            )
                        }
                        NeuButton(
                            onClick = {
                                taskTitleInput = ""
                                taskDescInput = ""
                                taskCategoryInput = "REFERRAL"
                                taskProofTypeInput = "TEXT"
                                taskRewardTypeInput = "WALLET"
                                taskRewardAmountInput = "50"
                                taskExtractorHintInput = ""
                                showCreateTaskDialog = true
                            },
                            isVibrantBlue = true,
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New Task", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                if (tasks.isEmpty()) {
                    item {
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Outlined.TaskAlt, contentDescription = null, tint = NeuTextSecondary, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No tasks configured", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                Text("Tap 'New Task' to create tasks with proof requirements and custom wallet/coin rewards.", fontSize = 11.sp, color = NeuTextSecondary)
                            }
                        }
                    }
                } else {
                    items(tasks) { task ->
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(text = task.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        // Reward Badge
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (task.rewardType == "WALLET") Color(0xFFE8F5E9) else Color(0xFFFFF8E1)
                                        ) {
                                            Text(
                                                text = if (task.rewardType == "WALLET") "+₹${task.rewardAmount} Wallet" else "+${task.rewardAmount} Sparks",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (task.rewardType == "WALLET") EmeraldGreen else Color(0xFFFFA000),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = task.description, fontSize = 11.sp, color = NeuTextSecondary)
                                    if (task.extractorHint.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Extractor: ${task.extractorHint}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NeuBluePrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = NeuBackground
                                        ) {
                                            Text(
                                                text = "Proof: ${task.proofType}",
                                                fontSize = 9.sp,
                                                color = NeuTextSecondary,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = NeuBackground
                                        ) {
                                            Text(
                                                text = task.category,
                                                fontSize = 9.sp,
                                                color = NeuTextSecondary,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                IconButton(onClick = { onDeleteTask(task.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = DangerRed)
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================
            // TAB 2: USERS MANAGEMENT & DELETION
            // ==========================================
            "USERS" -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "User Accounts Management (${users.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = NeuTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = { showPurgeUsersDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Purge Non-Admins", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    NeuTextField(
                        value = userSearchQuery,
                        onValueChange = { userSearchQuery = it },
                        placeholder = "Search users by name, email, or ID...",
                        leadingIcon = Icons.Default.Search,
                        trailingIcon = {
                            if (userSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { userSearchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = NeuTextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    )
                }

                if (filteredUsers.isEmpty()) {
                    item {
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth().height(140.dp),
                            cornerRadius = 16.dp,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No user accounts found.", fontSize = 13.sp, color = NeuTextSecondary)
                            }
                        }
                    }
                } else {
                    items(filteredUsers, key = { it.id }) { u ->
                        val isUserAdmin = u.role == "ADMIN" || AuthManager.isAdminEmail(u.email)
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(if (isUserAdmin) NeuBluePrimary.copy(alpha = 0.15f) else Color(0xFFE2E8F0)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = u.name.take(1).uppercase().ifBlank { "U" },
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isUserAdmin) NeuBluePrimary else NeuTextPrimary
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = u.name,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = NeuTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(if (isUserAdmin) NeuBluePrimary.copy(alpha = 0.15f) else Color(0xFFE8F5E9))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = if (isUserAdmin) "ADMIN" else "USER",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isUserAdmin) NeuBluePrimary else EmeraldGreen
                                                )
                                            }
                                        }
                                        Text(
                                            text = u.email,
                                            fontSize = 11.sp,
                                            color = NeuTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Wallet: ₹${u.walletBalanceInr} • Sparks: ⚡${u.sparks} • ID: ${u.id.takeLast(6)}",
                                            fontSize = 10.sp,
                                            color = NeuBluePrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                // Delete user button
                                IconButton(
                                    onClick = { userToDelete = u },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete User",
                                        tint = DangerRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================
            // TAB 3: CARDS & CATALOG MANAGEMENT
            // ==========================================
            "CARDS" -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Catalog (${products.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = NeuTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showAddProductDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = NeuBluePrimary),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Card", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { showPurgeProductsDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Wipe All", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                item {
                    NeuTextField(
                        value = cardSearchQuery,
                        onValueChange = { cardSearchQuery = it },
                        placeholder = "Search cards by title, brand...",
                        leadingIcon = Icons.Default.Search,
                        trailingIcon = {
                            if (cardSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { cardSearchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = NeuTextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    )
                }

                if (filteredProducts.isEmpty()) {
                    item {
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth().height(140.dp),
                            cornerRadius = 16.dp,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No cards found in catalog.", fontSize = 13.sp, color = NeuTextSecondary)
                            }
                        }
                    }
                } else {
                    items(filteredProducts, key = { it.id }) { product ->
                        val prodVariants = variantsByProduct[product.id] ?: emptyList()
                        val totalLiveCards = prodVariants.sumOf { stockCounts[it.id] ?: it.stockCount }
                        var copiedProdId by remember { mutableStateOf(false) }

                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = product.title,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = NeuTextPrimary
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (product.isActive) EmeraldGreen.copy(alpha = 0.15f) else DangerRed.copy(alpha = 0.15f)
                                            ) {
                                                Text(
                                                    text = if (product.isActive) "ACTIVE" else "HIDDEN",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (product.isActive) EmeraldGreen else DangerRed,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (product.requiredTaskIds.isNotEmpty()) {
                                                "${product.brand} • $totalLiveCards cards in stock • ${prodVariants.size} Variants • 🔒 ${product.requiredTaskIds.size} Task(s)"
                                            } else {
                                                "${product.brand} • $totalLiveCards cards in stock • ${prodVariants.size} Variants"
                                            },
                                            fontSize = 11.sp,
                                            color = NeuTextSecondary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(NeuBluePrimary.copy(alpha = 0.1f))
                                                .clickable {
                                                    clipboardManager.setText(AnnotatedString(product.id))
                                                    copiedProdId = true
                                                }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "Product ID: ${product.id}",
                                                fontSize = 10.sp,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = NeuBluePrimary
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = if (copiedProdId) Icons.Default.Check else Icons.Default.ContentCopy,
                                                contentDescription = "Copy Product ID",
                                                tint = if (copiedProdId) EmeraldGreen else NeuBluePrimary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { productToEdit = product },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit Product",
                                                tint = NeuBluePrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { productToDelete = product },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete Product",
                                                tint = DangerRed,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                // Show Variants with live stock count & individual deletion option
                                if (prodVariants.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(text = "Variants (Live Stock):", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = NeuTextPrimary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(prodVariants) { v ->
                                            val liveVarStock = stockCounts[v.id] ?: v.stockCount
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0xFFE2E8F0))
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    val promoTag = PromoUtils.getShortBadgeLabel(v.promoOffer)?.let { " • $it" } ?: ""
                                                    Text(
                                                        text = "₹${v.denominationInr} (Pay ₹${v.priceInr}) • $liveVarStock cards$promoTag",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (liveVarStock > 0) NeuTextPrimary else DangerRed
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Delete Variant",
                                                        tint = DangerRed,
                                                        modifier = Modifier
                                                            .size(14.dp)
                                                            .clickable { variantToDelete = v }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { addCodesInitialProductId = product.id },
                                    modifier = Modifier.fillMaxWidth().height(34.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = NeuBluePrimary, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Codes directly (${product.id})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================
            // TAB 4: INVENTORY & STOCK VOUCHER CODES
            // ==========================================
            "INVENTORY" -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Stock Codes & Product Importer",
                            style = MaterialTheme.typography.titleMedium,
                            color = NeuTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NeuButton(
                                onClick = { addCodesInitialProductId = products.firstOrNull()?.id ?: "" },
                                isVibrantBlue = true,
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp
                            ) {
                                Icon(imageVector = Icons.Default.AddCircleOutline, contentDescription = "Add Codes", tint = Color.White, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add by ID", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Button(
                                onClick = { showPurgeCodesDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text("Wipe Codes", fontSize = 10.sp, color = Color.White)
                            }
                        }
                    }
                }

                // Quick stock generation card (uses actual catalog variants; zero sample IDs)
                item {
                    val productById = remember(products) { products.associateBy { it.id } }
                    val selectedVariant = variants.find { it.id == selectedQuickStockVariantId } ?: variants.firstOrNull()
                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        cornerRadius = 18.dp
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(text = "Quick Stock Generator (Auto AES-256)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = "Generates encrypted codes with expiration (31 Dec 2027) & HMAC fingerprints.", fontSize = 11.sp, color = NeuTextSecondary)
                            Spacer(modifier = Modifier.height(10.dp))
                            if (variants.isEmpty()) {
                                Text(
                                    text = "Add a product in the Cards tab first to generate encrypted stock codes.",
                                    fontSize = 11.sp,
                                    color = NeuTextSecondary
                                )
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(variants, key = { it.id }) { v ->
                                        val prodTitle = productById[v.productId]?.title ?: v.productId
                                        val isSel = selectedVariant?.id == v.id
                                        NeuPillButton(
                                            onClick = { selectedQuickStockVariantId = v.id },
                                            label = "$prodTitle ₹${v.denominationInr}",
                                            isSelected = isSel
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NeuButton(
                                        onClick = {
                                            selectedVariant?.let { v ->
                                                val brandPrefix = productById[v.productId]?.brand
                                                    ?.uppercase()
                                                    ?.replace(Regex("[^A-Z0-9]"), "")
                                                    ?.take(4)
                                                    ?.ifBlank { "HUB" } ?: "HUB"
                                                onGenerateStock(v.id, 10, brandPrefix, "31 Dec 2027")
                                            }
                                        },
                                        enabled = selectedVariant != null,
                                        isVibrantBlue = true,
                                        modifier = Modifier.weight(1.4f)
                                    ) {
                                        Text("+10 Codes (${selectedVariant?.denominationInr?.let { "₹$it" } ?: "Select"})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                    Button(
                                        onClick = { onDeleteCodesByStatus("REDEEMED") },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF78909C)),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Clear Used", fontSize = 10.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Encrypted Inventory Vault (${inventoryCodes.size} total items)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NeuTextPrimary
                    )
                }

                items(inventoryCodes.take(30), key = { it.id }) { code ->
                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        cornerRadius = 12.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "FP: #${code.hmacFingerprint}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeuTextPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color(0xFFE8F5E9)
                                    ) {
                                        Text(
                                            text = "Exp: ${code.expirationDate}",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldGreen,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Status: ${code.status} • Payload: ${code.encryptedCode.take(18)}...",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    color = NeuTextSecondary
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusBadge(status = code.status)
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = { codeToDelete = code },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete Code",
                                        tint = DangerRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================
            // TAB 5: UPI ACCOUNTS
            // ==========================================
            "UPI" -> {
                val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                fun effectiveDailyCount(acc: UpiAccountEntity): Int =
                    if (acc.lastUsedDate != todayKey) 0 else acc.dailyOrderCount

                val eligibleAccounts = upiAccounts
                    .filter { it.isActive && !it.isPausedByLimit && effectiveDailyCount(it) < it.dailyLimit }
                    .sortedWith(
                        compareBy<UpiAccountEntity> { it.lastAssignedAt }
                            .thenBy { effectiveDailyCount(it) }
                            .thenBy { it.priorityOrder }
                    )
                val nextInRotationId = eligibleAccounts.firstOrNull()?.id
                val activeUpiCount = eligibleAccounts.size
                val limitPausedCount = upiAccounts.count {
                    (it.isPausedByLimit && it.lastUsedDate == todayKey) ||
                        (!it.isActive && it.isPausedByLimit) ||
                        (it.lastUsedDate == todayKey && effectiveDailyCount(it) >= it.dailyLimit)
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Configured Receiving Accounts (${upiAccounts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = NeuTextPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NeuButton(
                                onClick = { showAddUpiDialog = true },
                                isVibrantBlue = true,
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = "Add", tint = Color.White, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add VPA", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, softWrap = false)
                            }
                            if (upiAccounts.isNotEmpty()) {
                                Button(
                                    onClick = { showPurgeUpiDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(34.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Text("Wipe VPAs", fontSize = 10.sp, color = Color.White, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }

                item {
                    NeuInsetSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Autorenew,
                                        contentDescription = "UPI Rotation",
                                        tint = NeuBluePrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Daily UPI Rotation (10 orders/day)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeuTextPrimary
                                    )
                                }
                                Text(
                                    text = "$activeUpiCount active" + if (limitPausedCount > 0) " • $limitPausedCount limit-paused" else "",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (activeUpiCount > 0) EmeraldGreen else DangerRed
                                )
                            }
                            Text(
                                text = eligibleAccounts.firstOrNull()?.let {
                                    "Next in queue: ${it.upiVpa} (${effectiveDailyCount(it)}/${it.dailyLimit} today)"
                                } ?: "All UPI IDs paused or at daily limit. Unpause an account below to resume UPI payments.",
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMonoFamily,
                                color = if (eligibleAccounts.isNotEmpty()) NeuBluePrimary else DangerRed
                            )
                        }
                    }
                }

                if (upiAccounts.isEmpty()) {
                    item {
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Outlined.AccountBalance, contentDescription = null, tint = NeuTextSecondary, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No receiving UPI accounts configured", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                Text("Tap 'Add VPA' above to register your real UPI receiver ID.", fontSize = 11.sp, color = NeuTextSecondary)
                            }
                        }
                    }
                } else {
                items(upiAccounts, key = { it.id }) { account ->
                    val dailyCount = effectiveDailyCount(account)
                    val isLimitPausedToday = (account.isPausedByLimit && account.lastUsedDate == todayKey) ||
                        (!account.isActive && account.isPausedByLimit) ||
                        (account.lastUsedDate == todayKey && dailyCount >= account.dailyLimit)
                    val isNextInQueue = account.id == nextInRotationId
                    val progress = (dailyCount.toFloat() / account.dailyLimit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    val statusLabel = when {
                        isLimitPausedToday -> "PAUSED • $dailyCount/${account.dailyLimit} LIMIT"
                        isNextInQueue -> "NEXT IN QUEUE"
                        account.isActive -> "ACTIVE"
                        else -> "PAUSED"
                    }
                    val statusColor = when {
                        isLimitPausedToday -> DangerRed
                        isNextInQueue -> EmeraldGreen
                        account.isActive -> NeuBluePrimary
                        else -> AmberGold
                    }

                    NeuSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upi_account_card_${account.id}"),
                        cornerRadius = 18.dp,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = account.accountName,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(statusColor.copy(alpha = 0.14f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = statusLabel,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = statusColor,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${account.upiVpa} (${account.bankName})",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        color = NeuBluePrimary
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NeuSwitch(
                                        checked = account.isActive,
                                        onCheckedChange = { onToggleUpiStatus(account) }
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { upiToDelete = account },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete UPI",
                                            tint = DangerRed,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Today: $dailyCount / ${account.dailyLimit} orders",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (account.isPausedByLimit) DangerRed else NeuTextPrimary
                                    )
                                    Text(
                                        text = "Lifetime: ${account.receivedOrderCount} orders",
                                        fontSize = 11.sp,
                                        color = NeuTextSecondary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = when {
                                        account.isPausedByLimit -> DangerRed
                                        dailyCount >= account.dailyLimit - 2 -> AmberGold
                                        else -> NeuBluePrimary
                                    },
                                    trackColor = NeuTextSecondary.copy(alpha = 0.16f)
                                )
                            }

                            if (!account.isActive || isLimitPausedToday) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isLimitPausedToday) {
                                            "Auto-paused after reaching ${account.dailyLimit} daily orders."
                                        } else {
                                            "Manually paused by Admin."
                                        },
                                        fontSize = 11.sp,
                                        color = if (isLimitPausedToday) DangerRed else NeuTextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    NeuButton(
                                        onClick = { onToggleUpiStatus(account) },
                                        isVibrantBlue = true,
                                        shape = RoundedCornerShape(12.dp),
                                        cornerRadius = 12.dp,
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .testTag("unpause_upi_${account.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Unpause UPI",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Unpause",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }

            // ==========================================
            // TAB 6: HERO BANNERS
            // ==========================================
            "BANNERS" -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hero Carousel Banners (${banners.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = NeuTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        NeuButton(
                            onClick = { showAddBannerDialog = true },
                            isVibrantBlue = true,
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Add", tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Banner", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                if (banners.isEmpty()) {
                    item {
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Outlined.Image, contentDescription = null, tint = NeuTextSecondary, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No hero banners configured", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                Text("Tap 'Add Banner' above to feature promotions on the store home screen.", fontSize = 11.sp, color = NeuTextSecondary)
                            }
                        }
                    }
                } else {
                items(banners, key = { it.id }) { banner ->
                    val formattedUrl = remember(banner.imageUrl) {
                        GoogleDriveUtils.formatImageUrl(banner.imageUrl)
                    }

                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (formattedUrl.isNotBlank()) {
                                AsyncImage(
                                    model = formattedUrl,
                                    contentDescription = banner.title,
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFE2E8F0)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(imageVector = Icons.Default.Image, contentDescription = null, tint = NeuTextSecondary)
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = banner.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuTextPrimary
                                )
                                Text(
                                    text = banner.subtitle,
                                    fontSize = 11.sp,
                                    color = NeuTextSecondary
                                )
                                Text(
                                    text = if (banner.imageUrl.contains("drive.google.com")) "Google Drive Linked" else "Web Image",
                                    fontSize = 10.sp,
                                    color = EmeraldGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(horizontalAlignment = Alignment.End) {
                                NeuSwitch(
                                    checked = banner.isActive,
                                    onCheckedChange = { onToggleBannerActive(banner) }
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                IconButton(
                                    onClick = { onDeleteBanner(banner.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = DangerRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }

            // ==========================================
            // TAB 7: SETTINGS & MASTER DATA PURGE
            // ==========================================
            "SETTINGS" -> {
                item {
                    Text(
                        text = "Admin Settings & Data Purge Center",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeuTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Exclusive Admin Push Notifications Card (yaravind67889@gmail.com only)
                item {
                    val unreadAlertCount = remember(adminAlerts) { adminAlerts.count { !it.isRead } }
                    NeuSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_push_alerts_card"),
                        cornerRadius = 20.dp,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(if (isPrimaryAlertAdmin && hasNotificationPermission) EmeraldGreen.copy(alpha = 0.14f) else AmberGold.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = "Admin Push Alerts",
                                            tint = if (isPrimaryAlertAdmin && hasNotificationPermission) EmeraldGreen else AmberGold,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Admin Push Notifications",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuTextPrimary
                                        )
                                        Text(
                                            text = "Exclusive device target: ${AuthManager.PRIMARY_ADMIN_NOTIFICATION_EMAIL}",
                                            fontSize = 11.sp,
                                            color = NeuTextSecondary
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        !isPrimaryAlertAdmin -> Color(0xFFECEFF1)
                                        hasNotificationPermission -> EmeraldGreen.copy(alpha = 0.14f)
                                        else -> DangerRed.copy(alpha = 0.14f)
                                    }
                                ) {
                                    Text(
                                        text = when {
                                            !isPrimaryAlertAdmin -> "LOCKED"
                                            hasNotificationPermission -> "ACTIVE"
                                            else -> "OFF"
                                        },
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = when {
                                            !isPrimaryAlertAdmin -> NeuTextSecondary
                                            hasNotificationPermission -> EmeraldGreen
                                            else -> DangerRed
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            if (!isPrimaryAlertAdmin) {
                                NeuInsetSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 12.dp,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = "Push notifications for approvals, task proofs, UPI limits & stock warnings are strictly delivered only when signed in as ${AuthManager.PRIMARY_ADMIN_NOTIFICATION_EMAIL}.",
                                        fontSize = 11.sp,
                                        color = NeuTextSecondary,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                if (!hasNotificationPermission) {
                                    NeuButton(
                                        onClick = onRequestNotificationPermission,
                                        isVibrantBlue = true,
                                        modifier = Modifier.fillMaxWidth().height(44.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        cornerRadius = 14.dp
                                    ) {
                                        Icon(Icons.Default.Notifications, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Allow Push Notifications", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }

                                if (unreadAlertCount > 0) {
                                    OutlinedButton(
                                        onClick = onMarkAdminAlertsRead,
                                        modifier = Modifier.fillMaxWidth().height(42.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Mark Read ($unreadAlertCount)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
                                    }
                                }

                                if (adminAlerts.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "Recent Admin Attention Alerts ($unreadAlertCount unread)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuTextPrimary
                                        )
                                        adminAlerts.take(5).forEach { alert ->
                                            NeuInsetSurface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { adminTab = alert.targetTab },
                                                cornerRadius = 10.dp,
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = alert.title,
                                                            fontSize = 12.sp,
                                                            fontWeight = if (alert.isRead) FontWeight.Medium else FontWeight.Bold,
                                                            color = if (alert.isRead) NeuTextSecondary else NeuTextPrimary
                                                        )
                                                        Text(
                                                            text = alert.message,
                                                            fontSize = 10.sp,
                                                            color = NeuTextSecondary,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = alert.targetTab,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = NeuBluePrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // DANGER ZONE: Master Data Purge Tools
                item {
                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFFEBEE)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = DangerRed, modifier = Modifier.size(20.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Master Data Purge (Permanent Deletions)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DangerRed)
                                    Text("Admin tools to purge collections or wipe test records", fontSize = 11.sp, color = NeuTextSecondary)
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Grid of wipe actions
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                PurgeActionRow(
                                    title = "PURGE & REFRESH ENTIRE DATABASE",
                                    subtitle = "Wipes all collections & resets database with clean defaults",
                                    icon = Icons.Default.DeleteForever,
                                    onClick = { showPurgeAllDatabaseDialog = true }
                                )

                                PurgeActionRow(
                                    title = "Delete All Non-Admin Users",
                                    subtitle = "Wipes customer user records, balances, & orders",
                                    icon = Icons.Default.GroupRemove,
                                    onClick = { showPurgeUsersDialog = true }
                                )

                                PurgeActionRow(
                                    title = "Delete All Cards & Products",
                                    subtitle = "Deletes all gift cards, catalog items & variants",
                                    icon = Icons.Default.CreditCardOff,
                                    onClick = { showPurgeProductsDialog = true }
                                )

                                PurgeActionRow(
                                    title = "Delete All Voucher Inventory Codes",
                                    subtitle = "Purges all encrypted digital codes from database",
                                    icon = Icons.Default.KeyOff,
                                    onClick = { showPurgeCodesDialog = true }
                                )

                                PurgeActionRow(
                                    title = "Delete All Historical Orders",
                                    subtitle = "Wipes all order logs and payment references",
                                    icon = Icons.Default.RemoveShoppingCart,
                                    onClick = { showPurgeOrdersDialog = true }
                                )

                                PurgeActionRow(
                                    title = "Delete All Receiving UPI VPAs",
                                    subtitle = "Clears all registered receiver accounts",
                                    icon = Icons.Default.AccountBalance,
                                    onClick = { showPurgeUpiDialog = true }
                                )

                                PurgeActionRow(
                                    title = "Delete All Tasks & Proofs",
                                    subtitle = "Removes all community tasks and proof submissions",
                                    icon = Icons.Default.AssignmentTurnedIn,
                                    onClick = { showPurgeTasksDialog = true }
                                )

                                PurgeActionRow(
                                    title = "Delete All Tournaments",
                                    subtitle = "Removes all arena tournaments and lobbies",
                                    icon = Icons.Default.EmojiEvents,
                                    onClick = { showPurgeTournamentsDialog = true }
                                )

                                PurgeActionRow(
                                    title = "Delete All Hero Banners",
                                    subtitle = "Clears all storefront carousel banners",
                                    icon = Icons.Default.Collections,
                                    onClick = { showPurgeBannersDialog = true }
                                )
                            }
                        }
                    }
                }

                // Admin Campaign & User Push Notification Card
                item {
                    var campaignTitle by remember { mutableStateOf("") }
                    var campaignMessage by remember { mutableStateOf("") }
                    var targetEmailInput by remember { mutableStateOf("") }
                    var isSendingCampaign by remember { mutableStateOf(false) }

                    NeuSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_campaign_card"),
                        cornerRadius = 20.dp,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(NeuBluePrimary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Campaign, contentDescription = null, tint = NeuBluePrimary, modifier = Modifier.size(20.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Send User Push Notifications & Campaigns", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                    Text("Broadcast to all users or target a specific user by email", fontSize = 11.sp, color = NeuTextSecondary)
                                }
                            }

                            OutlinedTextField(
                                value = campaignTitle,
                                onValueChange = { campaignTitle = it },
                                label = { Text("Notification Title") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = campaignMessage,
                                onValueChange = { campaignMessage = it },
                                label = { Text("Message Body") },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 3
                            )

                            OutlinedTextField(
                                value = targetEmailInput,
                                onValueChange = { targetEmailInput = it },
                                label = { Text("Target User Email (Optional - Leave blank for Broadcast)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            Button(
                                onClick = {
                                    if (campaignTitle.isBlank() || campaignMessage.isBlank()) {
                                        return@Button
                                    }
                                    isSendingCampaign = true
                                    onSendCampaign(campaignTitle, campaignMessage, targetEmailInput.ifBlank { null }) { success ->
                                        isSendingCampaign = false
                                        if (success) {
                                            campaignTitle = ""
                                            campaignMessage = ""
                                            targetEmailInput = ""
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("send_campaign_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = NeuBluePrimary),
                                shape = RoundedCornerShape(12.dp),
                                enabled = !isSendingCampaign
                            ) {
                                Text(if (isSendingCampaign) "Sending..." else "Send Push Campaign", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }

                // Sparks Economics Setting Card (Custom Cap + Disable Control)
                item {
                    val isSparksDiscountActive = sparksMaxDiscountPercent > 0
                    var lastCustomCap by remember { mutableIntStateOf(if (sparksMaxDiscountPercent > 0) sparksMaxDiscountPercent else 20) }
                    LaunchedEffect(sparksMaxDiscountPercent) {
                        if (sparksMaxDiscountPercent > 0) {
                            lastCustomCap = sparksMaxDiscountPercent
                        }
                    }
                    var customCapInput by remember(sparksMaxDiscountPercent) {
                        mutableStateOf((if (sparksMaxDiscountPercent > 0) sparksMaxDiscountPercent else lastCustomCap).toString())
                    }

                    NeuSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_sparks_cap_card"),
                        cornerRadius = 20.dp,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.Bolt,
                                        contentDescription = "Sparks Discount Cap",
                                        tint = if (isSparksDiscountActive) AmberGold else DangerRed
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Sparks Discount Cap",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = NeuTextPrimary
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (isSparksDiscountActive) EmeraldGreen.copy(alpha = 0.14f) else DangerRed.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = if (isSparksDiscountActive) "MAX $sparksMaxDiscountPercent%" else "DISABLED",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isSparksDiscountActive) EmeraldGreen else DangerRed,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (isSparksDiscountActive) {
                                                "Set any custom max % discount or toggle off to disable"
                                            } else {
                                                "Sparks redemption is turned off across checkout"
                                            },
                                            fontSize = 11.sp,
                                            color = NeuTextSecondary
                                        )
                                    }
                                }

                                Switch(
                                    checked = isSparksDiscountActive,
                                    onCheckedChange = { enabled ->
                                        if (enabled) {
                                            val restore = customCapInput.toIntOrNull()?.coerceIn(1, 100) ?: lastCustomCap.coerceIn(1, 100)
                                            onSetSparksMaxDiscountPercent(restore)
                                        } else {
                                            if (sparksMaxDiscountPercent > 0) {
                                                lastCustomCap = sparksMaxDiscountPercent
                                            }
                                            onSetSparksMaxDiscountPercent(0)
                                        }
                                    },
                                    modifier = Modifier.testTag("sparks_discount_enabled_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = NeuBluePrimary,
                                        uncheckedThumbColor = Color.White,
                                        uncheckedTrackColor = DangerRed.copy(alpha = 0.45f)
                                    )
                                )
                            }

                            if (isSparksDiscountActive) {
                                val sliderVal = (customCapInput.toIntOrNull() ?: sparksMaxDiscountPercent).coerceIn(1, 100).toFloat()
                                Slider(
                                    value = sliderVal,
                                    onValueChange = { value ->
                                        customCapInput = value.roundToInt().coerceIn(1, 100).toString()
                                    },
                                    valueRange = 1f..100f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = NeuBluePrimary,
                                        activeTrackColor = NeuBluePrimary,
                                        inactiveTrackColor = NeuBorderLight
                                    )
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NeuTextField(
                                        value = customCapInput,
                                        onValueChange = { raw ->
                                            val digits = raw.filter { it.isDigit() }.take(3)
                                            val parsed = digits.toIntOrNull()
                                            customCapInput = when {
                                                digits.isEmpty() -> ""
                                                parsed != null && parsed > 100 -> "100"
                                                else -> digits
                                            }
                                        },
                                        placeholder = "Custom % (1-100)",
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("custom_sparks_cap_input")
                                    )

                                    NeuButton(
                                        onClick = {
                                            val target = customCapInput.toIntOrNull()?.coerceIn(0, 100) ?: sparksMaxDiscountPercent
                                            if (target > 0) lastCustomCap = target
                                            onSetSparksMaxDiscountPercent(target)
                                        },
                                        isVibrantBlue = true,
                                        shape = RoundedCornerShape(14.dp),
                                        cornerRadius = 14.dp,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("apply_sparks_cap_button")
                                    ) {
                                        Text("Apply %", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            } else {
                                NeuInsetSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 12.dp,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = "Sparks discount is disabled (0%). Turn the switch ON above to restore or enter a custom cap.",
                                        fontSize = 11.sp,
                                        color = DangerRed,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Carousel Speed Setting Card
                item {
                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Timer, contentDescription = null, tint = NeuBluePrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Hero Carousel Interval: ${carouselIntervalSeconds}s", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 4, 6, 8).forEach { sec ->
                                    val isSelected = carouselIntervalSeconds == sec
                                    NeuPillButton(
                                        onClick = { onSetCarouselInterval(sec) },
                                        label = "${sec}s",
                                        isSelected = isSelected,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Export & Cron execution row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeuButton(
                            onClick = {
                                exportedJsonText = onExportJson()
                                showExportDialog = true
                            },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(23.dp),
                            cornerRadius = 23.dp
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = NeuBluePrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export Backup JSON", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
                        }

                        NeuButton(
                            onClick = onTriggerCron,
                            isVibrantBlue = true,
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(23.dp),
                            cornerRadius = 23.dp
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Run Expiry Cron", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(60.dp))
        }
    }

    // ==========================================
    // CONFIRMATION DIALOGS FOR DELETIONS
    // ==========================================

    // Delete single user confirmation
    if (userToDelete != null) {
        val u = userToDelete!!
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            containerColor = NeuBackground,
            title = { Text("Delete User Account?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = {
                Text("Are you sure you want to permanently delete user '${u.name}' (${u.email})? All associated orders, ledger transactions, and notifications will also be deleted.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUser(u.id)
                        userToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Delete User", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { userToDelete = null }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Purge & refresh entire database confirmation
    if (showPurgeAllDatabaseDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeAllDatabaseDialog = false },
            containerColor = NeuBackground,
            title = { Text("Purge & Refresh Entire Database?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = {
                Text("This will permanently delete all collections (orders, products, codes, customer users, tournaments, tasks, banners, UPI) and refresh the database with clean structural defaults.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPurgeAllDatabase()
                        showPurgeAllDatabaseDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Purge & Refresh", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeAllDatabaseDialog = false }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Purge non-admin users confirmation
    if (showPurgeUsersDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeUsersDialog = false },
            containerColor = NeuBackground,
            title = { Text("Purge All Customer Users?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = {
                Text("This will permanently delete all registered customer accounts and their associated order history. Admin accounts will be preserved.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllNonAdminUsers()
                        showPurgeUsersDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Purge Users", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeUsersDialog = false }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    if (showAddProductDialog) {
        AddProductDialog(
            categories = categories,
            tasks = tasks,
            onDismiss = { showAddProductDialog = false },
            onConfirm = { title, catId, brand, desc, badge, rating, startC, endC, denom, sell, stock, promo, customId, imageUrl, requiredTaskIds, onDone ->
                onAddNewProduct(title, catId, brand, desc, badge, rating, startC, endC, denom, sell, stock, promo, customId, imageUrl, requiredTaskIds) { success ->
                    onDone(success)
                    if (success) showAddProductDialog = false
                }
            }
        )
    }

    if (productToEdit != null) {
        val prod = productToEdit!!
        EditProductDialog(
            product = prod,
            variants = variants,
            tasks = tasks,
            onDismiss = { productToEdit = null },
            onConfirm = { updated, promoUpdates, onDone ->
                onUpdateProduct(updated, promoUpdates) { success ->
                    onDone(success)
                    if (success) productToEdit = null
                }
            }
        )
    }

    // Delete single product confirmation
    if (productToDelete != null) {
        val p = productToDelete!!
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            containerColor = NeuBackground,
            title = { Text("Delete Gift Card?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = {
                Text("Permanently remove '${p.title}' (${p.brand}) and all its denomination variants from the catalog?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(p.id)
                        productToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Delete Card", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { productToDelete = null }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Delete variant confirmation
    if (variantToDelete != null) {
        val v = variantToDelete!!
        AlertDialog(
            onDismissRequest = { variantToDelete = null },
            containerColor = NeuBackground,
            title = { Text("Delete Denomination Variant?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = {
                Text("Remove the ₹${v.denominationInr} variant and any associated codes?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteVariant(v.id)
                        variantToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Delete Variant", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { variantToDelete = null }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Purge products confirmation
    if (showPurgeProductsDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeProductsDialog = false },
            containerColor = NeuBackground,
            title = { Text("Wipe All Gift Cards & Products?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = {
                Text("Permanently remove all gift card products and variants from the store catalog?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllProducts()
                        showPurgeProductsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Wipe Catalog", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeProductsDialog = false }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Delete single code confirmation
    if (codeToDelete != null) {
        val c = codeToDelete!!
        AlertDialog(
            onDismissRequest = { codeToDelete = null },
            containerColor = NeuBackground,
            title = { Text("Delete Voucher Code?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = {
                Text("Permanently delete code #${c.hmacFingerprint} from the encrypted inventory?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCode(c.id)
                        codeToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { codeToDelete = null }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Purge codes confirmation
    if (showPurgeCodesDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeCodesDialog = false },
            containerColor = NeuBackground,
            title = { Text("Wipe All Inventory Codes?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = {
                Text("Permanently delete ALL codes from inventory? Customers will not receive codes until new ones are generated or imported.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllCodes()
                        showPurgeCodesDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Wipe All Codes", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeCodesDialog = false }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Delete single order confirmation
    if (orderToDelete != null) {
        val o = orderToDelete!!
        AlertDialog(
            onDismissRequest = { orderToDelete = null },
            containerColor = NeuBackground,
            title = { Text("Delete Order Record?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = {
                Text("Permanently delete order #${o.id} (${o.productTitle}, ₹${o.totalAmountInr})? Reserved inventory codes will be released.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteOrder(o.id)
                        orderToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Delete Order", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { orderToDelete = null }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Purge orders confirmation
    if (showPurgeOrdersDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeOrdersDialog = false },
            containerColor = NeuBackground,
            title = { Text("Wipe All Historical Orders?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = { Text("Permanently delete all order records and transaction logs?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllOrders()
                        showPurgeOrdersDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Wipe Orders", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeOrdersDialog = false }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Delete UPI confirmation
    if (upiToDelete != null) {
        val u = upiToDelete!!
        AlertDialog(
            onDismissRequest = { upiToDelete = null },
            containerColor = NeuBackground,
            title = { Text("Delete Receiving UPI Account?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = { Text("Remove '${u.accountName}' (${u.upiVpa}) from active rotation?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUpiAccount(u.id)
                        upiToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Delete Account", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { upiToDelete = null }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Purge all UPI accounts confirmation
    if (showPurgeUpiDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeUpiDialog = false },
            containerColor = NeuBackground,
            title = { Text("Wipe All Receiving UPI Accounts?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = { Text("Remove all receiving UPI accounts? Customers will not be able to checkout until at least one account is configured.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllUpiAccounts()
                        showPurgeUpiDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Wipe VPAs", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeUpiDialog = false }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Purge all tasks & submissions confirmation
    if (showPurgeTasksDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeTasksDialog = false },
            containerColor = NeuBackground,
            title = { Text("Delete All Tasks & Proofs?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = { Text("Permanently remove all community tasks and proof submissions from Cloud Firestore?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllTasks()
                        showPurgeTasksDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Delete Tasks", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeTasksDialog = false }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Purge all tournaments confirmation
    if (showPurgeTournamentsDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeTournamentsDialog = false },
            containerColor = NeuBackground,
            title = { Text("Delete All Tournaments?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = { Text("Permanently remove all tournaments and lobbies from Cloud Firestore?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllTournaments()
                        showPurgeTournamentsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Delete Tournaments", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeTournamentsDialog = false }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Purge all hero banners confirmation
    if (showPurgeBannersDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeBannersDialog = false },
            containerColor = NeuBackground,
            title = { Text("Delete All Hero Banners?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = { Text("Permanently remove all storefront hero carousel banners?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllHeroBanners()
                        showPurgeBannersDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Delete Banners", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeBannersDialog = false }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

    // Add UPI Account Dialog
    if (showAddUpiDialog) {
        var upiDialogError by remember { mutableStateOf<String?>(null) }
        var upiSubmitting by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!upiSubmitting) showAddUpiDialog = false },
            containerColor = NeuBackground,
            title = { Text("Add Receiving UPI Account", color = NeuTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (upiDialogError != null) {
                        Text(upiDialogError!!, color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    NeuTextField(
                        value = upiNameInput,
                        onValueChange = { upiNameInput = it; upiDialogError = null },
                        placeholder = "Account Holder Name"
                    )
                    NeuTextField(
                        value = upiVpaInput,
                        onValueChange = { upiVpaInput = it; upiDialogError = null },
                        placeholder = "UPI VPA (e.g. yourname@bank)"
                    )
                    NeuTextField(
                        value = upiBankInput,
                        onValueChange = { upiBankInput = it; upiDialogError = null },
                        placeholder = "Bank Name (e.g. HDFC Bank)"
                    )
                }
            },
            confirmButton = {
                NeuButton(
                    enabled = !upiSubmitting,
                    onClick = {
                        when {
                            upiNameInput.isBlank() -> upiDialogError = "Please enter the account holder name."
                            !CatalogValidation.isValidUpiVpa(upiVpaInput) -> upiDialogError = "Enter a valid UPI VPA (e.g. name@bank)."
                            else -> {
                                upiDialogError = null
                                upiSubmitting = true
                                onAddUpiAccount(upiNameInput.trim(), upiVpaInput.trim(), upiBankInput.trim()) { success ->
                                    upiSubmitting = false
                                    if (success) {
                                        showAddUpiDialog = false
                                        upiNameInput = ""
                                        upiVpaInput = ""
                                        upiBankInput = ""
                                    } else {
                                        upiDialogError = "Could not save UPI account. Check admin sign-in."
                                    }
                                }
                            }
                        }
                    },
                    isVibrantBlue = true
                ) {
                    Text(if (upiSubmitting) "Saving..." else "Save VPA", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !upiSubmitting, onClick = { showAddUpiDialog = false }) {
                    Text("Cancel", color = NeuTextSecondary)
                }
            }
        )
    }

    // Add Codes by Product ID Dialog
    if (addCodesInitialProductId != null) {
        AddCodesByProductIdDialog(
            initialProductId = addCodesInitialProductId ?: "",
            products = products,
            variants = variants,
            stockCounts = stockCounts,
            onDismiss = { addCodesInitialProductId = null },
            onConfirm = { prodId, varId, rawCodes, exp ->
                onAddCodesByProductId(prodId, varId, rawCodes, exp) { success ->
                    if (success) {
                        addCodesInitialProductId = null
                    }
                }
            }
        )
    }

    // Add Banner Dialog
    if (showAddBannerDialog) {
        var bannerDialogError by remember { mutableStateOf<String?>(null) }
        var bannerSubmitting by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!bannerSubmitting) showAddBannerDialog = false },
            containerColor = NeuBackground,
            title = { Text("Add Homepage Hero Banner", color = NeuTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Paste a Google Drive sharing URL or direct image link. Links are automatically formatted for instant display.",
                        fontSize = 11.sp,
                        color = NeuTextSecondary
                    )
                    if (bannerDialogError != null) {
                        Text(bannerDialogError!!, color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    NeuTextField(
                        value = bannerTitleInput,
                        onValueChange = { bannerTitleInput = it; bannerDialogError = null },
                        placeholder = "Banner Title (e.g. Mega Gaming Sale)"
                    )
                    NeuTextField(
                        value = bannerSubtitleInput,
                        onValueChange = { bannerSubtitleInput = it; bannerDialogError = null },
                        placeholder = "Subtitle (e.g. Up to 15% instant cashback)"
                    )
                    NeuTextField(
                        value = bannerBadgeInput,
                        onValueChange = { bannerBadgeInput = it; bannerDialogError = null },
                        placeholder = "Badge (e.g. HOT DEAL, 10% OFF)"
                    )
                    NeuTextField(
                        value = bannerImageUrlInput,
                        onValueChange = { bannerImageUrlInput = it; bannerDialogError = null },
                        placeholder = "Google Drive URL / Image URL"
                    )
                }
            },
            confirmButton = {
                NeuButton(
                    enabled = !bannerSubmitting,
                    onClick = {
                        when {
                            bannerTitleInput.isBlank() -> bannerDialogError = "Please enter a banner title."
                            bannerImageUrlInput.isBlank() -> bannerDialogError = "Please enter an image URL."
                            else -> {
                                bannerDialogError = null
                                bannerSubmitting = true
                                onAddBanner(
                                    bannerTitleInput.trim(),
                                    bannerSubtitleInput.ifBlank { "Instant digital delivery" }.trim(),
                                    bannerBadgeInput.ifBlank { "FEATURED" }.trim(),
                                    bannerImageUrlInput.trim()
                                ) { success ->
                                    bannerSubmitting = false
                                    if (success) {
                                        showAddBannerDialog = false
                                        bannerTitleInput = ""
                                        bannerSubtitleInput = ""
                                        bannerImageUrlInput = ""
                                    } else {
                                        bannerDialogError = "Could not save banner. Check admin sign-in."
                                    }
                                }
                            }
                        }
                    },
                    isVibrantBlue = true
                ) {
                    Text(if (bannerSubmitting) "Saving..." else "Save Banner", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !bannerSubmitting, onClick = { showAddBannerDialog = false }) {
                    Text("Cancel", color = NeuTextSecondary)
                }
            }
        )
    }

    // Export JSON Dialog
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = NeuBackground,
            title = { Text("Database JSON Snapshot", color = NeuTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Complete orders & inventory summary for auditing and backup.",
                        fontSize = 11.sp,
                        color = NeuTextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    NeuInsetSurface(
                        modifier = Modifier.fillMaxWidth().height(180.dp),
                        shape = RoundedCornerShape(12.dp),
                        cornerRadius = 12.dp
                    ) {
                        Text(
                            text = exportedJsonText,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = NeuTextPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                NeuButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(exportedJsonText))
                        copiedJson = true
                    },
                    isVibrantBlue = true
                ) {
                    Text(if (copiedJson) "Copied!" else "Copy JSON", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("Close", color = NeuTextSecondary)
                }
            }
        )
    }

    // Create Tournament Dialog
    if (showCreateTournamentDialog) {
        var tournDialogError by remember { mutableStateOf<String?>(null) }
        var tournSubmitting by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!tournSubmitting) showCreateTournamentDialog = false },
            containerColor = NeuBackground,
            title = { Text("Create Community Tournament", color = NeuTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (tournDialogError != null) {
                        Text(tournDialogError!!, color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    NeuTextField(
                        value = tournTitleInput,
                        onValueChange = { tournTitleInput = it; tournDialogError = null },
                        placeholder = "Tournament Title (e.g. Speed Rush Cup)"
                    )

                    Text("Game Challenge:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("SPEED_ARENA" to "Speed Arena", "REACTION" to "Reaction", "MATH" to "Math Rush").forEach { (type, label) ->
                            val sel = tournGameTypeInput == type
                            NeuPillButton(
                                onClick = { tournGameTypeInput = type },
                                label = label,
                                isSelected = sel,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text("Participation Mode:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("SOLO" to "Single / Solo", "GROUP" to "Group / Room").forEach { (mode, label) ->
                            val sel = tournModeInput == mode
                            NeuPillButton(
                                onClick = { tournModeInput = mode },
                                label = label,
                                isSelected = sel,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NeuTextField(
                            value = tournPrizePoolInput,
                            onValueChange = { tournPrizePoolInput = it.filter { ch -> ch.isDigit() }; tournDialogError = null },
                            placeholder = "Prize Sparks (1000)",
                            modifier = Modifier.weight(1f)
                        )
                        NeuTextField(
                            value = tournSlotsInput,
                            onValueChange = { tournSlotsInput = it.filter { ch -> ch.isDigit() }; tournDialogError = null },
                            placeholder = "Max Slots (50)",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (tournModeInput == "GROUP") {
                        NeuTextField(
                            value = tournRoomCodeInput,
                            onValueChange = { tournRoomCodeInput = it.uppercase() },
                            placeholder = "Room Code (e.g. ROOM-782)"
                        )
                        NeuTextField(
                            value = tournInviteLinkInput,
                            onValueChange = { tournInviteLinkInput = it },
                            placeholder = "Invite Link (e.g. https://...)"
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !tournSubmitting,
                    onClick = {
                        val title = tournTitleInput.trim()
                        val prize = tournPrizePoolInput.toIntOrNull() ?: 0
                        val slots = tournSlotsInput.toIntOrNull() ?: 0
                        when {
                            title.isEmpty() -> tournDialogError = "Please enter a tournament title."
                            slots < 1 -> tournDialogError = "Max slots must be at least 1."
                            else -> {
                                tournDialogError = null
                                tournSubmitting = true
                                onCreateTournament(
                                    title,
                                    tournGameTypeInput,
                                    tournModeInput,
                                    prize,
                                    tournRoomCodeInput.trim(),
                                    tournInviteLinkInput.trim(),
                                    slots
                                ) { success ->
                                    tournSubmitting = false
                                    if (success) {
                                        showCreateTournamentDialog = false
                                    } else {
                                        tournDialogError = "Could not create tournament. Check admin sign-in."
                                    }
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeuBluePrimary)
                ) {
                    Text(if (tournSubmitting) "Saving..." else "Create", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !tournSubmitting, onClick = { showCreateTournamentDialog = false }) {
                    Text("Cancel", color = NeuTextSecondary)
                }
            }
        )
    }

    // Create Task Dialog
    if (showCreateTaskDialog) {
        var taskDialogError by remember { mutableStateOf<String?>(null) }
        var taskSubmitting by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!taskSubmitting) showCreateTaskDialog = false },
            containerColor = NeuBackground,
            title = { Text("Create Community Task", color = NeuTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (taskDialogError != null) {
                        Text(taskDialogError!!, color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    NeuTextField(
                        value = taskTitleInput,
                        onValueChange = { taskTitleInput = it; taskDialogError = null },
                        placeholder = "Task Title (e.g. Refer 3 Friends)"
                    )
                    NeuTextField(
                        value = taskDescInput,
                        onValueChange = { taskDescInput = it; taskDialogError = null },
                        placeholder = "Description & submission instructions"
                    )

                    Text("Reward Type:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NeuPillButton(
                            onClick = { taskRewardTypeInput = "WALLET" },
                            label = "₹ Wallet Balance",
                            isSelected = taskRewardTypeInput == "WALLET",
                            modifier = Modifier.weight(1f)
                        )
                        NeuPillButton(
                            onClick = { taskRewardTypeInput = "COINS" },
                            label = "Sparks / Coins",
                            isSelected = taskRewardTypeInput == "COINS",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    NeuTextField(
                        value = taskRewardAmountInput,
                        onValueChange = { taskRewardAmountInput = it.filter { ch -> ch.isDigit() }; taskDialogError = null },
                        placeholder = if (taskRewardTypeInput == "WALLET") "Custom Wallet Reward in ₹ (e.g. 50)" else "Custom Coins / Sparks (e.g. 500)"
                    )

                    Text("Proof Required:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("TEXT" to "Text Proof", "IMAGE" to "Image / Link", "NONE" to "Direct Claim").forEach { (pType, label) ->
                            val sel = taskProofTypeInput == pType
                            NeuPillButton(
                                onClick = { taskProofTypeInput = pType },
                                label = label,
                                isSelected = sel,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (taskProofTypeInput != "NONE") {
                        Text(
                            text = "Extractor Prompt (What specific proof detail should user submit / admin extract?):",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuBluePrimary
                        )
                        NeuTextField(
                            value = taskExtractorHintInput,
                            onValueChange = { taskExtractorHintInput = it },
                            placeholder = if (taskProofTypeInput == "IMAGE") {
                                "e.g. Screenshot showing referral username & Verified badge"
                            } else {
                                "e.g. Paste referred user email & invite code"
                            },
                            modifier = Modifier.testTag("task_extractor_hint_input")
                        )
                    }

                    Text("Category:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("REFERRAL", "SOCIAL", "DAILY", "GENERAL").forEach { cat ->
                            val sel = taskCategoryInput == cat
                            NeuPillButton(
                                onClick = { taskCategoryInput = cat },
                                label = cat,
                                isSelected = sel,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !taskSubmitting,
                    onClick = {
                        val title = taskTitleInput.trim()
                        val desc = taskDescInput.trim().ifBlank { "Complete required mission and submit proof." }
                        val amount = taskRewardAmountInput.toIntOrNull() ?: 0
                        val hint = if (taskProofTypeInput == "NONE") "" else taskExtractorHintInput.trim()
                        when {
                            title.isEmpty() -> taskDialogError = "Please enter a task title."
                            amount < 1 -> taskDialogError = "Reward amount must be at least 1."
                            else -> {
                                taskDialogError = null
                                taskSubmitting = true
                                onCreateTask(title, desc, taskRewardTypeInput, amount, taskCategoryInput, taskProofTypeInput, hint) { success ->
                                    taskSubmitting = false
                                    if (success) {
                                        showCreateTaskDialog = false
                                    } else {
                                        taskDialogError = "Could not create task. Check admin sign-in."
                                    }
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeuBluePrimary),
                    modifier = Modifier.testTag("confirm_create_task_button")
                ) {
                    Text(if (taskSubmitting) "Saving..." else "Create Task", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !taskSubmitting, onClick = { showCreateTaskDialog = false }) {
                    Text("Cancel", color = NeuTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PurgeActionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    NeuInsetSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(DangerRed.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = DangerRed, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                    Text(subtitle, fontSize = 10.sp, color = NeuTextSecondary)
                }
            }
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Text("Delete", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
