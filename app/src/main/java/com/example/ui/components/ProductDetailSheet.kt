package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProductEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.UserEntity
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailSheet(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    user: UserEntity?,
    adminMaxDiscountPercent: Int = 20,
    onDismiss: () -> Unit,
    onAddToCart: (ProductEntity, ProductVariantEntity) -> Unit,
    onBuyNow: (ProductEntity, ProductVariantEntity, paymentMethod: String, applySparks: Boolean) -> Unit,
    onTopUpWallet: (Int) -> Unit = {}
) {
    val productVariants = remember(product, variants) {
        variants.filter { it.productId == product.id }.sortedBy { it.denominationInr }
    }

    var selectedVariant by remember(productVariants) {
        mutableStateOf(productVariants.firstOrNull())
    }

    // Payment method state: "WALLET" or "UPI"
    var paymentMethod by remember { mutableStateOf("WALLET") }
    var applySparks by remember { mutableStateOf(false) }

    val userSparks = user?.sparks ?: 0
    val userWallet = user?.walletBalanceInr ?: 0
    val basePrice = selectedVariant?.priceInr ?: 0

    // Sparks discount logic (100 sparks = ₹1, capped at admin percentage)
    val maxDiscountInr = (basePrice * adminMaxDiscountPercent) / 100
    val maxSparksApplicable = maxDiscountInr * 100
    val sparksToUse = minOf(userSparks, maxSparksApplicable)
    val sparksDiscountInr = sparksToUse / 100
    val effectivePrice = if (applySparks) maxOf(0, basePrice - sparksDiscountInr) else basePrice
    val canPayWithWallet = userWallet >= effectivePrice

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = NeuSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = NeuBorderLight) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Gradient Brand Banner in Neumorphic frame
            NeuSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                cornerRadius = 20.dp,
                shape = RoundedCornerShape(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    try { Color(android.graphics.Color.parseColor(product.colorGradientStart)) } catch (e: Exception) { NeuBluePrimary },
                                    try { Color(android.graphics.Color.parseColor(product.colorGradientEnd)) } catch (e: Exception) { Color(0xFF1565C0) }
                                )
                            )
                        )
                        .padding(16.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.35f)
                        ) {
                            Text(
                                text = product.badge,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = product.title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Rating & Brand Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Brand: ${product.brand}",
                    fontSize = 13.sp,
                    color = NeuBluePrimary,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFFFF8E1))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Rating",
                        tint = Color(0xFFFFA000),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${product.rating} / 5.0",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF6F00)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = product.description,
                fontSize = 13.sp,
                color = NeuTextSecondary,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Select Denomination
            Text(
                text = "Select Denomination (₹)",
                style = MaterialTheme.typography.titleMedium,
                color = NeuTextPrimary,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                productVariants.forEach { variant ->
                    val isSelected = selectedVariant?.id == variant.id
                    NeuSurface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedVariant = variant },
                        cornerRadius = 16.dp,
                        shape = RoundedCornerShape(16.dp),
                        isPressed = isSelected
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp, horizontal = 4.dp)
                        ) {
                            Text(
                                text = "₹${variant.denominationInr}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) NeuBluePrimary else NeuTextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${variant.discountPercent}% OFF",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldGreen
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Sparks Coin System Discount Card
            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFFF3E0)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = "Sparks",
                                    tint = AmberGold,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (adminMaxDiscountPercent <= 0) "Sparks Discount Disabled" else "Redeem Sparks Coins",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuTextPrimary
                                )
                                Text(
                                    text = if (adminMaxDiscountPercent <= 0) "Currently disabled by Admin" else "$userSparks Sparks available (100 Sparks = ₹1)",
                                    fontSize = 11.sp,
                                    color = if (adminMaxDiscountPercent <= 0) DangerRed else NeuTextSecondary
                                )
                            }
                        }

                        // Toggle switch for Sparks
                        Switch(
                            checked = applySparks,
                            onCheckedChange = { applySparks = it },
                            enabled = userSparks >= 100 && sparksDiscountInr > 0,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = NeuBluePrimary
                            )
                        )
                    }

                    if (applySparks && sparksDiscountInr > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFE8F5E9))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Using $sparksToUse Sparks (Admin Max $adminMaxDiscountPercent%)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldGreen
                            )
                            Text(
                                text = "-₹$sparksDiscountInr Discount",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = EmeraldGreen
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Payment Method Selector (Wallet Balance vs UPI)
            Text(
                text = "Select Payment Method",
                style = MaterialTheme.typography.titleMedium,
                color = NeuTextPrimary,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Wallet option
                NeuSurface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { paymentMethod = "WALLET" },
                    cornerRadius = 16.dp,
                    shape = RoundedCornerShape(16.dp),
                    isPressed = paymentMethod == "WALLET"
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = "Wallet",
                                tint = if (paymentMethod == "WALLET") NeuBluePrimary else NeuTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (canPayWithWallet) EmeraldGreen.copy(alpha = 0.15f) else DangerRed.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = if (canPayWithWallet) "INSTANT" else "LOW BAL",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (canPayWithWallet) EmeraldGreen else DangerRed,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "RedeemHub Wallet",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuTextPrimary
                        )
                        Text(
                            text = "Balance: ₹$userWallet",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (canPayWithWallet) EmeraldGreen else NeuTextSecondary
                        )
                    }
                }

                // UPI option
                NeuSurface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { paymentMethod = "UPI" },
                    cornerRadius = 16.dp,
                    shape = RoundedCornerShape(16.dp),
                    isPressed = paymentMethod == "UPI"
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode,
                                contentDescription = "UPI",
                                tint = if (paymentMethod == "UPI") NeuBluePrimary else NeuTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = NeuBluePrimary.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "MANUAL",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuBluePrimary,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Direct UPI Transfer",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuTextPrimary
                        )
                        Text(
                            text = "Submit UTR verification",
                            fontSize = 11.sp,
                            color = NeuTextSecondary
                        )
                    }
                }
            }

            if (paymentMethod == "WALLET" && !canPayWithWallet) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFFF3E0))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Need ₹${effectivePrice - userWallet} more to pay via wallet",
                        fontSize = 11.sp,
                        color = Color(0xFFE65100),
                        fontWeight = FontWeight.Medium
                    )
                    TextButton(
                        onClick = { onTopUpWallet(maxOf(100, effectivePrice - userWallet)) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Top Up via QR", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Pricing summary in Inset Surface
            selectedVariant?.let { v ->
                NeuInsetSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    shape = RoundedCornerShape(16.dp)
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
                                text = if (applySparks && sparksDiscountInr > 0) "Discounted Final Price" else "Payable Amount",
                                fontSize = 11.sp,
                                color = NeuTextSecondary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "₹$effectivePrice",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = NeuBluePrimary
                                )
                                if (applySparks && sparksDiscountInr > 0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "₹${v.priceInr}",
                                        fontSize = 14.sp,
                                        color = NeuTextSecondary,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                                        )
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (paymentMethod == "WALLET") Icons.Default.Bolt else Icons.Default.CheckCircle,
                                contentDescription = "Mode",
                                tint = EmeraldGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (paymentMethod == "WALLET") "Instant Vault Dispatch" else "Verified UPI Dispatch",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldGreen
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NeuButton(
                    onClick = {
                        selectedVariant?.let { v -> onAddToCart(product, v) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_to_cart_button")
                ) {
                    Icon(imageVector = Icons.Outlined.ShoppingCart, contentDescription = "Add Cart", tint = NeuTextPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add to Cart", fontWeight = FontWeight.SemiBold, color = NeuTextPrimary)
                }

                NeuButton(
                    onClick = {
                        selectedVariant?.let { v ->
                            if (paymentMethod == "WALLET" && !canPayWithWallet) {
                                onTopUpWallet(maxOf(100, effectivePrice - userWallet))
                            } else {
                                onBuyNow(product, v, paymentMethod, applySparks)
                            }
                        }
                    },
                    isVibrantBlue = true,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("buy_now_button")
                ) {
                    Icon(
                        imageVector = if (paymentMethod == "WALLET") Icons.Default.AccountBalanceWallet else Icons.Default.FlashOn,
                        contentDescription = "Buy",
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (paymentMethod == "WALLET") {
                            if (canPayWithWallet) "Pay with Wallet" else "Top Up via QR"
                        } else {
                            "Buy with UPI"
                        },
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))
        }
    }
}
