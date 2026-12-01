package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentCheckoutMode
import com.example.data.model.UserEntity
import com.example.data.repository.CartItem
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.PromoUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    cartItems: List<CartItem>,
    totalAmount: Int,
    user: UserEntity? = null,
    adminMaxDiscountPercent: Int = 20,
    onDismiss: () -> Unit,
    onUpdateQuantity: (variantId: String, delta: Int) -> Unit,
    onCheckout: (List<CartItem>, paymentMode: String, recipientEmail: String?) -> Unit,
    onClearCart: () -> Unit,
    onTopUpWallet: (Int) -> Unit = {}
) {
    BackHandler { onDismiss() }

    val userSparks = user?.sparks ?: 0
    val userWallet = user?.walletBalanceInr ?: 0

    var paymentMode by remember {
        mutableStateOf(
            when {
                userWallet >= totalAmount && totalAmount > 0 -> PaymentCheckoutMode.WALLET_ONLY
                userWallet in 1 until totalAmount -> PaymentCheckoutMode.UPI_PLUS_WALLET
                else -> PaymentCheckoutMode.ONLY_UPI
            }
        )
    }
    var isGift by remember { mutableStateOf(false) }
    var recipientEmail by remember { mutableStateOf("") }
    var giftEmailError by remember { mutableStateOf<String?>(null) }

    val isUpiMode = paymentMode == PaymentCheckoutMode.ONLY_UPI ||
        paymentMode == PaymentCheckoutMode.UPI_PLUS_SPARKS ||
        paymentMode == PaymentCheckoutMode.UPI_PLUS_WALLET
    val firstItemTotal = cartItems.firstOrNull()?.let { it.variant.priceInr * it.quantity } ?: 0
    val checkoutBaseTotal = if (isUpiMode && cartItems.size > 1) firstItemTotal else totalAmount

    val pricing = remember(checkoutBaseTotal, userWallet, userSparks, adminMaxDiscountPercent, paymentMode) {
        calculateCheckoutPricing(
            basePrice = checkoutBaseTotal,
            userWallet = userWallet,
            userSparks = userSparks,
            adminMaxDiscountPercent = adminMaxDiscountPercent,
            selectedMode = paymentMode
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = NeuBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Shopping Cart (${cartItems.sumOf { it.quantity }})",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeuTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = NeuTextPrimary
                        )
                    }
                },
                actions = {
                    if (cartItems.isNotEmpty()) {
                        TextButton(onClick = onClearCart) {
                            Text("Clear All", color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NeuBackground)
            )
        }
    ) { innerPadding ->
        if (cartItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NeuSurface(
                        modifier = Modifier.size(72.dp),
                        cornerRadius = 36.dp,
                        shape = CircleShape
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.ShoppingCart,
                                contentDescription = "Empty",
                                tint = NeuTextSecondary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Your cart is empty",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeuTextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Browse gift cards on the store to add items here.",
                        fontSize = 13.sp,
                        color = NeuTextSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(modifier = Modifier.height(2.dp)) }

                items(cartItems, key = { it.variant.id }) { item ->
                    NeuSurface(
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
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.product.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeuTextPrimary,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    PromoUtils.getShortBadgeLabel(item.variant.promoOffer)?.let { promoBadge ->
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = NeoYellow
                                        ) {
                                            Text(
                                                text = promoBadge,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                color = NeoOrange,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "Denomination: ₹${item.variant.denominationInr}",
                                    fontSize = 12.sp,
                                    color = NeuTextSecondary
                                )
                                val effectiveCodes = PromoUtils.getEffectiveCodesCount(item.variant.promoOffer, item.quantity)
                                val bonusCodes = (effectiveCodes - item.quantity).coerceAtLeast(0)
                                val parsedPromo = PromoUtils.parsePromoOffer(item.variant.promoOffer)
                                if (bonusCodes > 0) {
                                    Text(
                                        text = "🎁 $effectiveCodes codes delivered (+$bonusCodes FREE)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldGreen
                                    )
                                } else if (parsedPromo != null && item.quantity < parsedPromo.buyCount) {
                                    val needed = parsedPromo.buyCount - item.quantity
                                    Text(
                                        text = "Add $needed more to get ${parsedPromo.freeCount} FREE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NeoOrange
                                    )
                                }
                                Text(
                                    text = "₹${item.variant.priceInr * item.quantity}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = NeuBluePrimary
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onUpdateQuantity(item.variant.id, -1) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RemoveCircleOutline,
                                        contentDescription = "Minus",
                                        tint = NeuTextSecondary
                                    )
                                }
                                Text(
                                    text = "${item.quantity}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuTextPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                                IconButton(
                                    onClick = { onUpdateQuantity(item.variant.id, 1) },
                                    modifier = Modifier.size(40.dp)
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

                // Gift Toggle Section
                item {
                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isGift = !isGift },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFE3F2FD)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CardGiftcard,
                                            contentDescription = null,
                                            tint = NeuBluePrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Is it a gift for someone else?",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuTextPrimary
                                        )
                                        Text(
                                            text = "Deliver code directly to recipient's in-app vault",
                                            fontSize = 11.sp,
                                            color = NeuTextSecondary
                                        )
                                    }
                                }
                                Switch(
                                    checked = isGift,
                                    onCheckedChange = {
                                        isGift = it
                                        if (!it) giftEmailError = null
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = NeuBluePrimary
                                    )
                                )
                            }

                            if (isGift) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = recipientEmail,
                                    onValueChange = {
                                        recipientEmail = it
                                        giftEmailError = null
                                    },
                                    label = { Text("Recipient Email Address") },
                                    placeholder = { Text("friend@example.com") },
                                    isError = giftEmailError != null,
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("recipient_email_input")
                                )
                                if (giftEmailError != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = giftEmailError!!,
                                        color = DangerRed,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                if (isUpiMode && cartItems.size > 1) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFE3F2FD))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = NeuBluePrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "UPI checkout processes the first item (${cartItems.first().product.title} x${cartItems.first().quantity}). Use Wallet for multi-item checkout (delivery under 15 mins).",
                                fontSize = 11.sp,
                                color = NeuBluePrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // 5-Mode Payment Selector & Dynamic Summary
                item {
                    PaymentModeSelectorSection(
                        pricing = pricing,
                        adminMaxDiscountPercent = adminMaxDiscountPercent,
                        onSelectMode = { paymentMode = it },
                        onTopUpWallet = onTopUpWallet
                    )
                }

                // Checkout Primary CTA
                item {
                    val isWalletShortTopUp = (paymentMode == PaymentCheckoutMode.WALLET_ONLY && !pricing.canUseWalletOnly) ||
                        (paymentMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS && pricing.sparksDiscountInr > 0 && !pricing.canUseWalletSparks)
                    val topUpSuggest = (pricing.effectivePayableNow - userWallet).coerceIn(10, 100)
                    val ctaEnabled = pricing.canProceedCheckout || isWalletShortTopUp

                    NeuButton(
                        onClick = {
                            if (isWalletShortTopUp) {
                                onTopUpWallet(topUpSuggest)
                                return@NeuButton
                            }
                            if (!pricing.canProceedCheckout) return@NeuButton
                            if (isGift) {
                                val cleanEmail = recipientEmail.trim()
                                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                                    giftEmailError = "Please enter a valid recipient email address"
                                    return@NeuButton
                                }
                            }
                            onCheckout(cartItems, paymentMode, if (isGift) recipientEmail.trim() else null)
                        },
                        isVibrantBlue = ctaEnabled,
                        enabled = ctaEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("cart_checkout_button"),
                        shape = RoundedCornerShape(16.dp),
                        cornerRadius = 16.dp
                    ) {
                        Icon(
                            imageVector = when {
                                isWalletShortTopUp -> Icons.Default.AddCircleOutline
                                pricing.isInstantDelivery -> Icons.Default.Schedule
                                else -> Icons.Default.QrCode
                            },
                            contentDescription = "Checkout",
                            tint = if (ctaEnabled) Color.White else NeuTextSecondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isWalletShortTopUp -> "Top Up ₹$topUpSuggest via QR"
                                paymentMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS -> "Pay ₹${pricing.effectivePayableNow} (Wallet + Sparks)"
                                paymentMode == PaymentCheckoutMode.WALLET_ONLY -> "Pay ₹${pricing.effectivePayableNow} (Wallet)"
                                paymentMode == PaymentCheckoutMode.UPI_PLUS_SPARKS -> "Pay ₹${pricing.effectivePayableNow} (UPI + Sparks)"
                                paymentMode == PaymentCheckoutMode.UPI_PLUS_WALLET -> "Pay Remaining ₹${pricing.effectivePayableNow} via UPI"
                                else -> "Pay ₹${pricing.effectivePayableNow} via UPI"
                            },
                            fontWeight = FontWeight.Bold,
                            color = if (ctaEnabled) Color.White else NeuTextSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
