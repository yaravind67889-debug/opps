package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentCheckoutMode
import com.example.ui.theme.*

data class CheckoutPricingState(
    val basePrice: Int,
    val userWallet: Int,
    val userSparks: Int,
    val sparksUsed: Int,
    val sparksDiscountInr: Int,
    val upiSparksPayable: Int,
    val walletSparksPayable: Int,
    val splitWalletPaid: Int,
    val splitUpiRemaining: Int,
    val canUseUpiSparks: Boolean,
    val canUseWalletOnly: Boolean,
    val canUseWalletSparks: Boolean,
    val canUseUpiWalletSplit: Boolean,
    val selectedMode: String,
    val effectivePayableNow: Int,
    val isInstantDelivery: Boolean,
    val canProceedCheckout: Boolean
)

fun calculateCheckoutPricing(
    basePrice: Int,
    userWallet: Int,
    userSparks: Int,
    adminMaxDiscountPercent: Int,
    selectedMode: String
): CheckoutPricingState {
    val safeBase = basePrice.coerceAtLeast(0)
    val safeCapPercent = adminMaxDiscountPercent.coerceIn(0, 100)
    val isSparksEnabled = safeCapPercent > 0
    val maxDiscountAllowedInr = if (isSparksEnabled) (safeBase * safeCapPercent) / 100 else 0
    val cappedMaxDiscountInr = minOf(maxDiscountAllowedInr, (safeBase - 1).coerceAtLeast(0))
    val sparksDiscountInr = if (isSparksEnabled) minOf(userSparks.coerceAtLeast(0), cappedMaxDiscountInr * 100) / 100 else 0
    val sparksUsed = sparksDiscountInr * 100
    val discountedPayable = (safeBase - sparksDiscountInr).coerceAtLeast(1)

    val canUseUpiSparks = isSparksEnabled && safeBase > 0 && sparksDiscountInr > 0
    val canUseWalletOnly = safeBase > 0 && userWallet >= safeBase
    val canUseWalletSparks = isSparksEnabled && safeBase > 0 && sparksDiscountInr > 0 && userWallet >= discountedPayable
    val canUseUpiWalletSplit = safeBase > 1 && userWallet in 1 until safeBase

    val splitWalletPaid = if (canUseUpiWalletSplit) userWallet else 0
    val splitUpiRemaining = if (canUseUpiWalletSplit) (safeBase - userWallet) else safeBase

    val effectivePayableNow = when (selectedMode) {
        PaymentCheckoutMode.UPI_PLUS_SPARKS -> discountedPayable
        PaymentCheckoutMode.UPI_PLUS_WALLET -> splitUpiRemaining
        PaymentCheckoutMode.WALLET_PLUS_SPARKS -> discountedPayable
        else -> safeBase
    }

    val isInstantDelivery = selectedMode == PaymentCheckoutMode.WALLET_ONLY ||
        selectedMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS

    val canProceedCheckout = when (selectedMode) {
        PaymentCheckoutMode.ONLY_UPI -> safeBase > 0
        PaymentCheckoutMode.UPI_PLUS_SPARKS -> canUseUpiSparks
        PaymentCheckoutMode.UPI_PLUS_WALLET -> canUseUpiWalletSplit
        PaymentCheckoutMode.WALLET_PLUS_SPARKS -> canUseWalletSparks
        PaymentCheckoutMode.WALLET_ONLY -> canUseWalletOnly
        else -> false
    }

    return CheckoutPricingState(
        basePrice = safeBase,
        userWallet = userWallet,
        userSparks = userSparks,
        sparksUsed = sparksUsed,
        sparksDiscountInr = sparksDiscountInr,
        upiSparksPayable = discountedPayable,
        walletSparksPayable = discountedPayable,
        splitWalletPaid = splitWalletPaid,
        splitUpiRemaining = splitUpiRemaining,
        canUseUpiSparks = canUseUpiSparks,
        canUseWalletOnly = canUseWalletOnly,
        canUseWalletSparks = canUseWalletSparks,
        canUseUpiWalletSplit = canUseUpiWalletSplit,
        selectedMode = selectedMode,
        effectivePayableNow = effectivePayableNow,
        isInstantDelivery = isInstantDelivery,
        canProceedCheckout = canProceedCheckout
    )
}

@Composable
fun PaymentModeSelectorSection(
    pricing: CheckoutPricingState,
    adminMaxDiscountPercent: Int,
    onSelectMode: (String) -> Unit,
    onTopUpWallet: ((Int) -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Select Payment Method",
                style = MaterialTheme.typography.titleMedium,
                color = NeuTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFFFF3E0)
            ) {
                Text(
                    text = "⚡ ${pricing.userSparks} Sparks • ₹${pricing.userWallet} Wallet",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = AmberGold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Row 1: Only UPI & UPI + Sparks
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PaymentModeOptionCard(
                title = "Only UPI",
                subtitle = "Pay ₹${pricing.basePrice} via UPI QR",
                badgeText = "QR PAY",
                badgeColor = NeuBluePrimary,
                icon = Icons.Default.QrCode,
                isSelected = pricing.selectedMode == PaymentCheckoutMode.ONLY_UPI,
                onClick = { onSelectMode(PaymentCheckoutMode.ONLY_UPI) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("payment_option_upi")
            )

            val isSparksDisabled = adminMaxDiscountPercent <= 0
            val upiSparksBadge = when {
                isSparksDisabled -> "DISABLED"
                pricing.canUseUpiSparks -> "SAVE ₹${pricing.sparksDiscountInr}"
                else -> "NEED 100 ⚡"
            }
            val upiSparksBadgeColor = when {
                isSparksDisabled -> DangerRed
                pricing.canUseUpiSparks -> EmeraldGreen
                else -> AmberGold
            }
            val upiSparksSubtitle = when {
                isSparksDisabled -> "Sparks off by Admin"
                pricing.canUseUpiSparks -> "₹${pricing.upiSparksPayable} UPI + ${pricing.sparksUsed} ⚡"
                else -> "Have ${pricing.userSparks} ⚡ (100=₹1)"
            }

            PaymentModeOptionCard(
                title = "UPI + Sparks",
                subtitle = upiSparksSubtitle,
                badgeText = upiSparksBadge,
                badgeColor = upiSparksBadgeColor,
                icon = Icons.Default.QrCodeScanner,
                isSelected = pricing.selectedMode == PaymentCheckoutMode.UPI_PLUS_SPARKS,
                onClick = { onSelectMode(PaymentCheckoutMode.UPI_PLUS_SPARKS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("payment_option_upi_sparks")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Row 2: UPI + Wallet (Split payment)
        val upiWalletBadge = when {
            pricing.canUseUpiWalletSplit -> "SPLIT"
            pricing.userWallet >= pricing.basePrice && pricing.basePrice > 0 -> "FULL WALLET"
            else -> "EMPTY WALLET"
        }
        val upiWalletBadgeColor = when {
            pricing.canUseUpiWalletSplit -> NeuBluePrimary
            pricing.userWallet >= pricing.basePrice && pricing.basePrice > 0 -> EmeraldGreen
            else -> AmberGold
        }
        val upiWalletSubtitle = when {
            pricing.canUseUpiWalletSplit -> "₹${pricing.splitWalletPaid} Wallet + ₹${pricing.splitUpiRemaining} UPI QR"
            pricing.userWallet >= pricing.basePrice && pricing.basePrice > 0 -> "Wallet covers 100% of this order"
            else -> "Wallet ₹0 • Top up first or choose Only UPI / UPI + Sparks"
        }

        PaymentModeOptionCard(
            title = "UPI + Wallet",
            subtitle = upiWalletSubtitle,
            badgeText = upiWalletBadge,
            badgeColor = upiWalletBadgeColor,
            icon = Icons.Default.CallSplit,
            isSelected = pricing.selectedMode == PaymentCheckoutMode.UPI_PLUS_WALLET,
            onClick = { onSelectMode(PaymentCheckoutMode.UPI_PLUS_WALLET) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("payment_option_upi_wallet")
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Row 3: Wallet + Sparks & Wallet
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val isSparksDisabled = adminMaxDiscountPercent <= 0
            val wsBadge = when {
                isSparksDisabled -> "DISABLED"
                pricing.sparksDiscountInr <= 0 -> "NEED 100 ⚡"
                pricing.canUseWalletSparks -> "UNDER 15M"
                else -> "LOW BAL"
            }
            val wsBadgeColor = when {
                isSparksDisabled -> DangerRed
                pricing.sparksDiscountInr <= 0 -> AmberGold
                pricing.canUseWalletSparks -> EmeraldGreen
                else -> DangerRed
            }
            val wsSubtitle = when {
                isSparksDisabled -> "Sparks off by Admin"
                pricing.sparksDiscountInr <= 0 -> "Have ${pricing.userSparks} ⚡ (100=₹1)"
                pricing.canUseWalletSparks -> "₹${pricing.walletSparksPayable} + ${pricing.sparksUsed} ⚡ (-₹${pricing.sparksDiscountInr})"
                else -> "Need ₹${pricing.walletSparksPayable - pricing.userWallet} more"
            }

            PaymentModeOptionCard(
                title = "Wallet + Sparks",
                subtitle = wsSubtitle,
                badgeText = wsBadge,
                badgeColor = wsBadgeColor,
                icon = Icons.Default.Bolt,
                isSelected = pricing.selectedMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS,
                onClick = { onSelectMode(PaymentCheckoutMode.WALLET_PLUS_SPARKS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("payment_option_wallet_sparks")
            )

            val wBadge = if (pricing.canUseWalletOnly) "UNDER 15M" else "LOW BAL"
            val wBadgeColor = if (pricing.canUseWalletOnly) EmeraldGreen else DangerRed
            val wSubtitle = if (pricing.canUseWalletOnly) {
                "Pay ₹${pricing.basePrice} (Bal: ₹${pricing.userWallet})"
            } else {
                "Need ₹${(pricing.basePrice - pricing.userWallet).coerceAtLeast(0)} more"
            }

            PaymentModeOptionCard(
                title = "Wallet",
                subtitle = wSubtitle,
                badgeText = wBadge,
                badgeColor = wBadgeColor,
                icon = Icons.Default.AccountBalanceWallet,
                isSelected = pricing.selectedMode == PaymentCheckoutMode.WALLET_ONLY,
                onClick = { onSelectMode(PaymentCheckoutMode.WALLET_ONLY) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("payment_option_wallet")
            )
        }

        // Contextual guidance banners when chosen mode needs user action
        when (pricing.selectedMode) {
            PaymentCheckoutMode.UPI_PLUS_SPARKS -> {
                if (!pricing.canUseUpiSparks) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val bannerText = if (adminMaxDiscountPercent <= 0) {
                        "Sparks discount is currently disabled by Admin. Please select Only UPI or another mode."
                    } else {
                        "You need at least 100 Sparks (₹1 discount) for UPI + Sparks (Max $adminMaxDiscountPercent% off)."
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (adminMaxDiscountPercent <= 0) Color(0xFFFFEBEE) else Color(0xFFFFF3E0))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bannerText,
                            fontSize = 11.sp,
                            color = if (adminMaxDiscountPercent <= 0) DangerRed else Color(0xFFE65100),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onSelectMode(PaymentCheckoutMode.ONLY_UPI) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Only UPI", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
                        }
                    }
                }
            }
            PaymentCheckoutMode.UPI_PLUS_WALLET -> {
                if (!pricing.canUseUpiWalletSplit) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val isFullWallet = pricing.userWallet >= pricing.basePrice && pricing.basePrice > 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isFullWallet) Color(0xFFE8F5E9) else Color(0xFFFFF3E0))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isFullWallet) {
                                "Your wallet (₹${pricing.userWallet}) covers the full ₹${pricing.basePrice}!"
                            } else {
                                "Wallet is ₹0. Add ₹10–₹100 or select Only UPI / UPI + Sparks."
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isFullWallet) EmeraldGreen else Color(0xFFE65100),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        if (isFullWallet) {
                            TextButton(
                                onClick = { onSelectMode(PaymentCheckoutMode.WALLET_ONLY) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Use Wallet", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EmeraldGreen)
                            }
                        } else if (onTopUpWallet != null) {
                            TextButton(
                                onClick = { onTopUpWallet(50) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Top Up ₹50", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
                            }
                        }
                    }
                }
            }
            PaymentCheckoutMode.WALLET_PLUS_SPARKS -> {
                if (pricing.sparksDiscountInr <= 0 || adminMaxDiscountPercent <= 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val bannerText = if (adminMaxDiscountPercent <= 0) {
                        "Sparks discount is currently disabled by Admin. Please choose Wallet or UPI."
                    } else {
                        "You need at least 100 Sparks (₹1 discount) for Wallet + Sparks (Max $adminMaxDiscountPercent% off)."
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (adminMaxDiscountPercent <= 0) Color(0xFFFFEBEE) else Color(0xFFFFF3E0))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bannerText,
                            fontSize = 11.sp,
                            color = if (adminMaxDiscountPercent <= 0) DangerRed else Color(0xFFE65100),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onSelectMode(PaymentCheckoutMode.WALLET_ONLY) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Use Wallet", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
                        }
                    }
                } else if (!pricing.canUseWalletSparks) {
                    Spacer(modifier = Modifier.height(10.dp))
                    WalletShortfallBanner(
                        shortfall = (pricing.walletSparksPayable - pricing.userWallet).coerceAtLeast(1),
                        canSplitUpiWallet = pricing.canUseUpiWalletSplit,
                        onUseUpiWallet = { onSelectMode(PaymentCheckoutMode.UPI_PLUS_WALLET) },
                        onTopUpWallet = onTopUpWallet
                    )
                }
            }
            PaymentCheckoutMode.WALLET_ONLY -> {
                if (!pricing.canUseWalletOnly) {
                    Spacer(modifier = Modifier.height(10.dp))
                    WalletShortfallBanner(
                        shortfall = (pricing.basePrice - pricing.userWallet).coerceAtLeast(1),
                        canSplitUpiWallet = pricing.canUseUpiWalletSplit,
                        onUseUpiWallet = { onSelectMode(PaymentCheckoutMode.UPI_PLUS_WALLET) },
                        onTopUpWallet = onTopUpWallet
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Dynamic Pricing Summary Card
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (pricing.selectedMode) {
                            PaymentCheckoutMode.UPI_PLUS_SPARKS -> "UPI Total (Sparks Applied)"
                            PaymentCheckoutMode.UPI_PLUS_WALLET -> "Remaining UPI Payable"
                            PaymentCheckoutMode.WALLET_PLUS_SPARKS -> "Wallet Total (Sparks Applied)"
                            PaymentCheckoutMode.WALLET_ONLY -> "Wallet Payable"
                            else -> "Payable via UPI"
                        },
                        fontSize = 11.sp,
                        color = NeuTextSecondary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "₹${pricing.effectivePayableNow}",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = NeuBluePrimary
                        )
                        if ((pricing.selectedMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS ||
                                pricing.selectedMode == PaymentCheckoutMode.UPI_PLUS_SPARKS) &&
                            pricing.sparksDiscountInr > 0
                        ) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "₹${pricing.basePrice}",
                                fontSize = 14.sp,
                                color = NeuTextSecondary,
                                textDecoration = TextDecoration.LineThrough
                            )
                        } else if (pricing.selectedMode == PaymentCheckoutMode.UPI_PLUS_WALLET && pricing.canUseUpiWalletSplit) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "+ ₹${pricing.splitWalletPaid} Wallet",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldGreen
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = "Delivery Time",
                        tint = EmeraldGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Delivery under 15 mins",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletShortfallBanner(
    shortfall: Int,
    canSplitUpiWallet: Boolean,
    onUseUpiWallet: () -> Unit,
    onTopUpWallet: ((Int) -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFFFF3E0))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Need ₹$shortfall more in wallet",
            fontSize = 11.sp,
            color = Color(0xFFE65100),
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (canSplitUpiWallet) {
                TextButton(
                    onClick = onUseUpiWallet,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text("UPI + Wallet", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EmeraldGreen)
                }
            }
            if (onTopUpWallet != null) {
                val topUpSuggest = shortfall.coerceIn(10, 100)
                TextButton(
                    onClick = { onTopUpWallet(topUpSuggest) },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text("Top Up ₹$topUpSuggest", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
                }
            }
        }
    }
}

@Composable
private fun PaymentModeOptionCard(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NeuSurface(
        modifier = modifier
            .defaultMinSize(minHeight = 88.dp)
            .clickable { onClick() },
        cornerRadius = 16.dp,
        shape = RoundedCornerShape(16.dp),
        isPressed = isSelected,
        containerColor = if (isSelected) NeoYellow.copy(alpha = 0.22f) else NeoSurfaceWhite,
        borderColor = if (isSelected) NeoOrange else NeoBorder,
        borderWidth = if (isSelected) 2.5.dp else 2.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isSelected) NeuBluePrimary else NeuTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) NeuBluePrimary else NeuTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = NeuTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
