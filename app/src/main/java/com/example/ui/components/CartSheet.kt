package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import com.example.data.model.UserEntity
import com.example.data.repository.CartItem
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartSheet(
    cartItems: List<CartItem>,
    totalAmount: Int,
    user: UserEntity? = null,
    adminMaxDiscountPercent: Int = 20,
    onDismiss: () -> Unit,
    onUpdateQuantity: (variantId: String, delta: Int) -> Unit,
    onCheckout: (CartItem, paymentMethod: String, applySparks: Boolean) -> Unit,
    onClearCart: () -> Unit
) {
    var paymentMethod by remember { mutableStateOf("WALLET") }
    var applySparks by remember { mutableStateOf(false) }

    val userSparks = user?.sparks ?: 0
    val userWallet = user?.walletBalanceInr ?: 0

    val maxDiscountInr = (totalAmount * adminMaxDiscountPercent) / 100
    val maxSparksApplicable = maxDiscountInr * 100
    val sparksToUse = minOf(userSparks, maxSparksApplicable)
    val sparksDiscountInr = sparksToUse / 100
    val effectiveTotal = if (applySparks) maxOf(0, totalAmount - sparksDiscountInr) else totalAmount
    val canPayWithWallet = userWallet >= effectiveTotal

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = NeuSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = NeuBorderLight) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "My Shopping Cart (${cartItems.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = NeuTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                if (cartItems.isNotEmpty()) {
                    TextButton(onClick = onClearCart) {
                        Text("Clear All", color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (cartItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.ShoppingCart,
                            contentDescription = "Empty",
                            tint = NeuTextSecondary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Your cart is empty",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NeuTextPrimary
                        )
                        Text(
                            text = "Select gift cards from the catalog to checkout.",
                            fontSize = 12.sp,
                            color = NeuTextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(cartItems) { item ->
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.product.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeuTextPrimary
                                    )
                                    Text(
                                        text = "Denomination: ₹${item.variant.denominationInr}",
                                        fontSize = 12.sp,
                                        color = NeuTextSecondary
                                    )
                                    Text(
                                        text = "₹${item.variant.priceInr * item.quantity}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = NeuBluePrimary
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onUpdateQuantity(item.variant.id, -1) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.RemoveCircleOutline,
                                            contentDescription = "Minus",
                                            tint = NeuTextSecondary
                                        )
                                    }
                                    Text(
                                        text = "${item.quantity}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeuTextPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                    IconButton(
                                        onClick = { onUpdateQuantity(item.variant.id, 1) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AddCircleOutline,
                                            contentDescription = "Plus",
                                            tint = NeuBluePrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Sparks Discount Toggle
                if (adminMaxDiscountPercent > 0 && userSparks >= 100 && sparksDiscountInr > 0) {
                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 14.dp,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFFF3E0)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = AmberGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Use Sparks Discount",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeuTextPrimary
                                    )
                                    Text(
                                        text = "Save ₹$sparksDiscountInr ($sparksToUse Sparks)",
                                        fontSize = 10.sp,
                                        color = EmeraldGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Switch(
                                checked = applySparks,
                                onCheckedChange = { applySparks = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = NeuBluePrimary
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Payment Method Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeuPillButton(
                        onClick = { paymentMethod = "WALLET" },
                        label = "Wallet (₹$userWallet)",
                        isSelected = paymentMethod == "WALLET",
                        modifier = Modifier.weight(1f)
                    )
                    NeuPillButton(
                        onClick = { paymentMethod = "UPI" },
                        label = "Direct UPI",
                        isSelected = paymentMethod == "UPI",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Total Summary in Inset Surface
                NeuInsetSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    cornerRadius = 16.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (applySparks && sparksDiscountInr > 0) "Grand Total (Sparks Applied)" else "Grand Total",
                                fontSize = 11.sp,
                                color = NeuTextSecondary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "₹$effectiveTotal",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = NeuBluePrimary
                                )
                                if (applySparks && sparksDiscountInr > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "₹$totalAmount",
                                        fontSize = 13.sp,
                                        color = NeuTextSecondary,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                                        )
                                    )
                                }
                            }
                        }
                        NeuButton(
                            onClick = {
                                cartItems.firstOrNull()?.let { onCheckout(it, paymentMethod, applySparks) }
                            },
                            isVibrantBlue = true,
                            modifier = Modifier.testTag("cart_checkout_button")
                        ) {
                            Icon(
                                imageVector = if (paymentMethod == "WALLET") Icons.Default.AccountBalanceWallet else Icons.Default.Payment,
                                contentDescription = "Checkout",
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (paymentMethod == "WALLET") "Pay with Wallet" else "Instant UPI Pay",
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
