package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OrderEntity
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OrdersScreen(
    orders: List<OrderEntity>,
    currentTime: Long,
    currentUserEmail: String = "",
    onOpenCheckout: (OrderEntity) -> Unit,
    onOpenVault: (OrderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf("ALL") }

    val filteredOrders = remember(orders, selectedFilter) {
        when (selectedFilter) {
            "PENDING" -> orders.filter { it.status == "PENDING" || it.status == "PROCESSING" }
            "COMPLETED" -> orders.filter { it.status == "COMPLETED" }
            else -> orders
        }
    }

    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Order History & Tracking",
                style = MaterialTheme.typography.headlineMedium,
                color = NeuTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Track payment status, UTR submissions, and voucher delivery (under 15 mins).",
                style = MaterialTheme.typography.bodyMedium,
                color = NeuTextSecondary
            )
        }

        // Filter Tabs (Neumorphic Pills)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("ALL" to "All Orders", "PENDING" to "Active / Pending", "COMPLETED" to "Delivered").forEach { (key, label) ->
                    val isSelected = selectedFilter == key
                    NeuPillButton(
                        onClick = { selectedFilter = key },
                        label = label,
                        isSelected = isSelected,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (filteredOrders.isEmpty()) {
            item {
                NeuSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    cornerRadius = 24.dp,
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ReceiptLong,
                            contentDescription = "No Orders",
                            tint = NeuTextSecondary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No orders found in this filter",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Browse the catalog to purchase your first digital voucher.",
                            fontSize = 12.sp,
                            color = NeuTextSecondary
                        )
                    }
                }
            }
        } else {
            items(filteredOrders) { order ->
                NeuSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_item_${order.id}"),
                    cornerRadius = 22.dp,
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Header row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "#${order.id}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuTextPrimary
                                )
                                Text(
                                    text = dateFormat.format(Date(order.createdAt)),
                                    fontSize = 11.sp,
                                    color = NeuTextSecondary
                                )
                            }
                            StatusBadge(status = order.status)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Product & Amount details in Inset Surface
                        NeuInsetSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 14.dp,
                            shape = RoundedCornerShape(14.dp)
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
                                        text = order.productTitle,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeuTextPrimary
                                    )
                                    if (!order.recipientEmail.isNullOrBlank()) {
                                        val isRecipient = order.recipientEmail.equals(currentUserEmail, ignoreCase = true)
                                        Text(
                                            text = if (isRecipient) "🎁 Gift received from ${order.customerEmail}" else "🎁 Gift for ${order.recipientEmail}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuBluePrimary
                                        )
                                    }
                                    Text(
                                        text = if (order.variantId == "WALLET_TOPUP") {
                                            "Wallet Deposit: ₹${order.totalAmountInr}"
                                        } else {
                                            "Denomination: ₹${order.denomination} (Qty: ${order.quantity})"
                                        },
                                        fontSize = 12.sp,
                                        color = NeuTextSecondary
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val methodText = when {
                                            order.paymentMethod == "WALLET" && order.sparksUsed > 0 -> "Wallet + Sparks"
                                            order.paymentMethod == "WALLET" -> "Wallet"
                                            order.walletPaidInr > 0 -> "UPI + Wallet (₹${order.walletPaidInr} Wallet)"
                                            order.sparksUsed > 0 -> "UPI + Sparks (${order.assignedUpiVpa})"
                                            else -> "Only UPI (${order.assignedUpiVpa})"
                                        }
                                        val deliveryLabel = if (order.status == "PENDING" || order.status == "PROCESSING") {
                                            " • Under 15 mins"
                                        } else {
                                            ""
                                        }
                                        Text(
                                            text = "$methodText$deliveryLabel",
                                            fontSize = 11.sp,
                                            color = NeuBluePrimary
                                        )
                                        order.codeExpirationDate?.let { exp ->
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "• Exp: $exp",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldGreen
                                            )
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "₹${order.totalAmountInr}",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = NeuBluePrimary
                                    )
                                    if (order.walletPaidInr > 0 && order.paymentMethod == "UPI") {
                                        Text(
                                            text = "+₹${order.walletPaidInr} Wallet",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldGreen
                                        )
                                    }
                                    if (order.sparksDiscountInr > 0) {
                                        Text(
                                            text = "-₹${order.sparksDiscountInr} Sparks",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldGreen
                                        )
                                    }
                                }
                            }
                        }

                        // Order Status Actions
                        when (order.status) {
                            "PENDING" -> {
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CountdownTimerPill(expiresAt = order.expiresAt, currentTime = currentTime)

                                    NeuButton(
                                        onClick = { onOpenCheckout(order) },
                                        isVibrantBlue = true,
                                        shape = RoundedCornerShape(14.dp),
                                        cornerRadius = 14.dp
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.QrCode,
                                            contentDescription = "Pay",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Pay & Submit UTR",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            "PROCESSING" -> {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFE0F7FA))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.HourglassTop,
                                        contentDescription = "Verifying",
                                        tint = Color(0xFF00838F),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "UTR: ${order.utrNumber ?: "Submitted"} • Awaiting admin bank confirmation",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF00838F)
                                    )
                                }
                            }
                            "COMPLETED" -> {
                                Spacer(modifier = Modifier.height(12.dp))
                                if (order.variantId == "WALLET_TOPUP") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFFE8F5E9))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Verified,
                                            contentDescription = "Credited",
                                            tint = EmeraldGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Verified & Credited +₹${order.totalAmountInr} to Wallet",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldGreen
                                        )
                                    }
                                } else if (!order.recipientEmail.isNullOrBlank() && !order.recipientEmail.equals(currentUserEmail, ignoreCase = true)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFFE8F5E9))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CardGiftcard,
                                            contentDescription = "Gifted",
                                            tint = EmeraldGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Gift delivered in-app to ${order.recipientEmail}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldGreen
                                        )
                                    }
                                } else {
                                    NeuButton(
                                        onClick = { onOpenVault(order) },
                                        isVibrantBlue = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("reveal_code_button_${order.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LockOpen,
                                            contentDescription = "Reveal",
                                            tint = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Decrypt & Reveal Voucher Code",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            "EXPIRED" -> {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Reservation timed out. Reserved voucher was returned to store inventory.",
                                    fontSize = 11.sp,
                                    color = DangerRed
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(60.dp))
        }
    }
}
