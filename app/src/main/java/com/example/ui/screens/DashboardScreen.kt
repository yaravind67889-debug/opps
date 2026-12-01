package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OrderEntity
import com.example.data.model.UserEntity
import com.example.data.model.WalletTransactionEntity
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    user: UserEntity?,
    transactions: List<WalletTransactionEntity>,
    orders: List<OrderEntity> = emptyList(),
    firebaseUser: com.google.firebase.auth.FirebaseUser? = null,
    isAdminUnlocked: Boolean = false,
    onToggleRole: () -> Unit,
    onTopUp: (Int) -> Unit,
    onOpenCheckout: (OrderEntity) -> Unit = {},
    onGoogleSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var showTopUpDialog by remember { mutableStateOf(false) }
    var customTopUpAmount by remember { mutableStateOf("50") }
    var topUpError by remember { mutableStateOf<String?>(null) }
    var showReceiptsDialog by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    val pendingTopUps = remember(orders) {
        orders.filter { it.variantId == "WALLET_TOPUP" && (it.status == "PENDING" || it.status == "PROCESSING") }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            // Profile Card (Soft Extruded 3D Surface)
            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(NeuBluePrimary, Color(0xFF1565C0)))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = user?.name?.take(1) ?: "U",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = user?.name ?: "Customer",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeuTextPrimary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = "Verified",
                                        tint = EmeraldGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = user?.email ?: "user@redeemhub.com",
                                    fontSize = 12.sp,
                                    color = NeuTextSecondary
                                )
                            }
                        }

                        if (isAdminUnlocked && com.example.data.firebase.AuthManager.isAdminEmail(user?.email)) {
                            RoleSwitchPill(
                                role = user?.role ?: "USER",
                                onToggle = onToggleRole
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    NeuInsetSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 14.dp,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "Account Status", fontSize = 10.sp, color = NeuTextSecondary)
                                Text(text = user?.status ?: "ACTIVE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EmeraldGreen)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "Sparks Coins", fontSize = 10.sp, color = NeuTextSecondary)
                                Text(text = "${user?.sparks ?: 0} ⚡", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AmberGold)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "Security Key", fontSize = 10.sp, color = NeuTextSecondary)
                                Text(text = "AES-256 Active", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
                            }
                        }
                    }
                }
            }
        }

        // Circular Gauge Card (Wallet & Sparks Balance)
        item {
            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "WALLET & SPARKS LIQUIDITY",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuTextSecondary,
                            letterSpacing = 1.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFFFF3E0)
                        ) {
                            Text(
                                text = "100 ⚡ = ₹1.00",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberGold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "₹${user?.walletBalanceInr ?: 0}.00",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = NeuTextPrimary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = "Sparks",
                                    tint = AmberGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${user?.sparks ?: 0} Sparks (₹${(user?.sparks ?: 0) / 100} discount)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberGold
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Color Legend Dots matching screenshot
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFBAC7D5)))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "Earned in Arena Tasks", fontSize = 11.sp, color = NeuTextSecondary)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(NeuBluePrimary))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "Available Wallet Balance", fontSize = 11.sp, color = NeuTextSecondary)
                            }
                        }

                        // Circular Gauge Dial Component
                        val walletBal = user?.walletBalanceInr ?: 0
                        val userSparks = user?.sparks ?: 0
                        val gaugePct = when {
                            walletBal > 0 -> (walletBal.toFloat() / 2000f).coerceIn(0.12f, 1f)
                            userSparks > 0 -> (userSparks.toFloat() / 5000f).coerceIn(0.08f, 0.5f)
                            else -> 0f
                        }
                        NeuCircularGauge(
                            percentage = gaugePct,
                            centerTitle = "BALANCE",
                            centerValue = "₹$walletBal",
                            size = 140.dp
                        )
                    }
                }
            }
        }

        // Active Pending / Under-Verification QR Wallet Top-Up Requests
        if (pendingTopUps.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PENDING WALLET TOP-UPS (${pendingTopUps.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeuTextSecondary,
                        letterSpacing = 1.sp
                    )
                    pendingTopUps.forEach { topUpOrder ->
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Add ₹${topUpOrder.totalAmountInr} • #${topUpOrder.id}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeuTextPrimary
                                    )
                                    Text(
                                        text = if (topUpOrder.status == "PENDING") {
                                            "Scan UPI QR & submit UTR to verify"
                                        } else {
                                            "UTR ${topUpOrder.utrNumber ?: ""} awaiting verification"
                                        },
                                        fontSize = 11.sp,
                                        color = if (topUpOrder.status == "PENDING") NeuBluePrimary else AmberGold,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                if (topUpOrder.status == "PENDING") {
                                    NeuButton(
                                        onClick = { onOpenCheckout(topUpOrder) },
                                        isVibrantBlue = true,
                                        shape = RoundedCornerShape(12.dp),
                                        cornerRadius = 12.dp
                                    ) {
                                        Icon(Icons.Default.QrCode, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Pay QR", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                } else {
                                    StatusBadge(status = topUpOrder.status)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tactile Quick Action Pill Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NeuPillButton(
                    onClick = {
                        topUpError = null
                        showTopUpDialog = true
                    },
                    label = "Top Up",
                    icon = Icons.Default.Add,
                    iconContainerColor = NeuBluePrimary,
                    modifier = Modifier.weight(1f).testTag("wallet_topup_button")
                )

                NeuPillButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Join RedeemHub for digital gift cards delivered in under 15 mins, encrypted voucher storage, and Sparks rewards!"
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share RedeemHub"))
                    },
                    label = "Share",
                    icon = Icons.Default.Share,
                    modifier = Modifier.weight(1f).testTag("wallet_share_button")
                )

                NeuPillButton(
                    onClick = { showReceiptsDialog = true },
                    label = "Receipts",
                    icon = Icons.Default.ReceiptLong,
                    iconContainerColor = NeuBluePrimary,
                    modifier = Modifier.weight(1f).testTag("wallet_receipts_button")
                )
            }
        }

        // Firebase Email Account Session Card
        item {
            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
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
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE8F5E9)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = "Auth",
                                    tint = EmeraldGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Google Account",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuTextPrimary
                                )
                                Text(
                                    text = firebaseUser?.email ?: user?.email ?: "Signed In",
                                    fontSize = 11.sp,
                                    color = NeuTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        NeuButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(10.dp),
                            cornerRadius = 10.dp
                        ) {
                            Text(
                                text = "Sign Out",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = DangerRed,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Timeline Stepper (Matching the bottom 2019-2022 timeline in screenshot)
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "VOUCHER SAFE MILESTONES",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeuTextSecondary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                NeuTimelineStepper(
                    steps = listOf("2023", "2024", "2025", "2026"),
                    activeStepIndex = 3
                )
            }
        }

        // Wallet Transactions History
        item {
            Text(
                text = "Recent Transactions",
                style = MaterialTheme.typography.titleMedium,
                color = NeuTextPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        if (transactions.isEmpty()) {
            item {
                Text(
                    text = "No transactions recorded yet.",
                    fontSize = 12.sp,
                    color = NeuTextSecondary
                )
            }
        } else {
            items(transactions) { tx ->
                NeuSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    cornerRadius = 14.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = tx.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeuTextPrimary
                            )
                            Text(
                                text = "${dateFormat.format(Date(tx.timestamp))} • ${tx.type}",
                                fontSize = 11.sp,
                                color = NeuTextSecondary
                            )
                        }
                        Text(
                            text = if (tx.amount >= 0) "+₹${tx.amount}" else "-₹${-tx.amount}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (tx.amount >= 0) EmeraldGreen else DangerRed
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(60.dp))
        }
    }

    // Top-up Dialog (custom amount between ₹10 and ₹100)
    if (showTopUpDialog) {
        val parsedAmount = customTopUpAmount.toIntOrNull()
        val isValidAmount = parsedAmount != null && parsedAmount in 10..100
        AlertDialog(
            onDismissRequest = { showTopUpDialog = false },
            title = { Text("Top Up Wallet via UPI QR", color = NeuTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Enter a custom amount between ₹10 and ₹100. A UPI QR code will be displayed, and balance will be credited once payment proof is verified.",
                        fontSize = 12.sp,
                        color = NeuTextSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    NeuTextField(
                        value = customTopUpAmount,
                        onValueChange = { input ->
                            if (input.all { c -> c.isDigit() } && input.length <= 3) {
                                customTopUpAmount = input
                                val v = input.toIntOrNull()
                                topUpError = if (input.isNotEmpty() && (v == null || v !in 10..100)) {
                                    "Amount must be between ₹10 and ₹100"
                                } else {
                                    null
                                }
                            }
                        },
                        placeholder = "Enter amount (₹10 - ₹100)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("custom_topup_input")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = topUpError ?: "Min ₹10 • Max ₹100 per top-up",
                        fontSize = 11.sp,
                        color = if (topUpError != null) DangerRed else NeuTextSecondary,
                        fontWeight = if (topUpError != null) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            },
            confirmButton = {
                NeuButton(
                    onClick = {
                        if (isValidAmount) {
                            onTopUp(parsedAmount!!)
                            showTopUpDialog = false
                            topUpError = null
                        } else {
                            topUpError = "Please enter an amount between ₹10 and ₹100"
                        }
                    },
                    isVibrantBlue = true,
                    modifier = Modifier.testTag("confirm_topup_button")
                ) {
                    Text("Pay via QR Code", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTopUpDialog = false }) {
                    Text("Cancel", color = NeuTextSecondary)
                }
            },
            containerColor = NeuSurface
        )
    }

    // Receipts Summary Dialog
    if (showReceiptsDialog) {
        val completedOrders = orders.filter { it.status == "COMPLETED" }
        val receiptSummary = buildString {
            appendLine("RedeemHub Receipts (${user?.email ?: ""})")
            appendLine("Wallet Balance: ₹${user?.walletBalanceInr ?: 0}")
            appendLine("---")
            if (completedOrders.isEmpty() && transactions.isEmpty()) {
                appendLine("No completed orders or transactions yet.")
            } else {
                completedOrders.take(5).forEach { o ->
                    appendLine("Order #${o.id}: ${o.productTitle} - ₹${o.totalAmountInr} (${o.paymentMethod})")
                }
                transactions.take(5).forEach { tx ->
                    val sign = if (tx.amount >= 0) "+" else "-"
                    appendLine("${tx.title}: ${sign}₹${kotlin.math.abs(tx.amount)}")
                }
            }
        }
        AlertDialog(
            onDismissRequest = { showReceiptsDialog = false },
            containerColor = NeuBackground,
            title = { Text("Transaction Receipts", color = NeuTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Recent wallet ledger and completed order receipts:",
                        fontSize = 12.sp,
                        color = NeuTextSecondary
                    )
                    NeuInsetSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 12.dp,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = receiptSummary.trim(),
                            fontSize = 11.sp,
                            color = NeuTextPrimary,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                NeuButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(receiptSummary.trim()))
                        showReceiptsDialog = false
                    },
                    isVibrantBlue = true
                ) {
                    Text("Copy Summary", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReceiptsDialog = false }) {
                    Text("Close", color = NeuTextSecondary)
                }
            }
        )
    }
}
