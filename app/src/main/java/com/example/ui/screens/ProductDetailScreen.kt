package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentCheckoutMode
import com.example.data.model.ProductEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.TaskEntity
import com.example.data.model.UserEntity
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.PromoUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailScreen(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    stockCounts: Map<String, Int> = emptyMap(),
    user: UserEntity?,
    adminMaxDiscountPercent: Int = 20,
    tasks: List<TaskEntity> = emptyList(),
    approvedTaskIds: Set<String> = emptySet(),
    pendingTaskIds: Set<String> = emptySet(),
    onGoToTasks: () -> Unit = {},
    onDismiss: () -> Unit,
    onAddToCart: (ProductEntity, ProductVariantEntity) -> Unit,
    onBuyNow: (ProductEntity, ProductVariantEntity, paymentMode: String, recipientEmail: String?, quantity: Int) -> Unit,
    onTopUpWallet: (Int) -> Unit = {}
) {
    BackHandler { onDismiss() }

    val productVariants = remember(product, variants) {
        variants.filter { it.productId == product.id }.sortedBy { it.denominationInr }
    }

    var selectedVariant by remember(productVariants) {
        mutableStateOf(productVariants.firstOrNull())
    }
    var quantity by remember(selectedVariant?.id) {
        mutableIntStateOf(1)
    }

    val selectedLiveStock = selectedVariant?.let { stockCounts[it.id] ?: it.stockCount } ?: 0
    val selectedPromoOffer = selectedVariant?.promoOffer ?: "NONE"
    val parsedSelectedPromo = remember(selectedPromoOffer) { PromoUtils.parsePromoOffer(selectedPromoOffer) }
    val maxSelectableQty = remember(selectedLiveStock, selectedPromoOffer) {
        (1..10).lastOrNull { q ->
            PromoUtils.getEffectiveCodesCount(selectedPromoOffer, q) <= selectedLiveStock
        } ?: 1
    }
    LaunchedEffect(maxSelectableQty, selectedVariant?.id) {
        if (quantity > maxSelectableQty) quantity = maxSelectableQty.coerceAtLeast(1)
    }
    val codesNeeded = PromoUtils.getEffectiveCodesCount(selectedPromoOffer, quantity)
    val bonusCodes = (codesNeeded - quantity).coerceAtLeast(0)

    val linkedTasks = remember(product.requiredTaskIds, tasks) {
        val taskMap = tasks.associateBy { it.id }
        product.requiredTaskIds.mapNotNull { taskId -> taskMap[taskId] }
    }
    val unapprovedLinkedCount = remember(linkedTasks, approvedTaskIds) {
        linkedTasks.count { it.id !in approvedTaskIds }
    }
    val isTaskLocked = unapprovedLinkedCount > 0

    val userSparks = user?.sparks ?: 0
    val userWallet = user?.walletBalanceInr ?: 0
    val basePrice = (selectedVariant?.priceInr ?: 0) * quantity

    var paymentMode by remember {
        mutableStateOf(
            when {
                userWallet >= basePrice && basePrice > 0 -> PaymentCheckoutMode.WALLET_ONLY
                userWallet in 1 until basePrice -> PaymentCheckoutMode.UPI_PLUS_WALLET
                else -> PaymentCheckoutMode.ONLY_UPI
            }
        )
    }
    var isGift by remember { mutableStateOf(false) }
    var recipientEmail by remember { mutableStateOf("") }
    var giftEmailError by remember { mutableStateOf<String?>(null) }

    val pricing = remember(basePrice, userWallet, userSparks, adminMaxDiscountPercent, paymentMode) {
        calculateCheckoutPricing(
            basePrice = basePrice,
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
                        text = product.title,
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
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NeuBluePrimary.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = product.brand,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuBluePrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NeuBackground)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Product Image / Gradient Brand Banner in Neumorphic frame
            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                shape = RoundedCornerShape(22.dp)
            ) {
                ProductImageBanner(
                    product = product,
                    height = 148.dp,
                    cornerRadius = 22.dp,
                    promoOffer = selectedVariant?.promoOffer ?: "NONE",
                    discountPercent = selectedVariant?.discountPercent ?: 0,
                    showRating = false,
                    showProductId = false
                )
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

            if (productVariants.isEmpty()) {
                NeuInsetSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 14.dp,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "No denominations available for this product yet.",
                        fontSize = 12.sp,
                        color = NeuTextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                productVariants.forEach { variant ->
                    val isSelected = selectedVariant?.id == variant.id
                    val varPromo = PromoUtils.parsePromoOffer(variant.promoOffer)
                    val minStockNeeded = PromoUtils.getMinimumStockForOneOrder(variant.promoOffer, quantity = 1)
                    val liveStock = stockCounts[variant.id] ?: variant.stockCount
                    val hasStock = liveStock >= minStockNeeded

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
                                .padding(vertical = 12.dp, horizontal = 4.dp)
                        ) {
                            PromoUtils.getCompactPillLabel(variant.promoOffer)?.let { badgeText ->
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = NeoYellow,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, NeoBorder),
                                    modifier = Modifier.padding(bottom = 4.dp)
                                ) {
                                    Text(
                                        text = "PROMO $badgeText",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        color = NeoOrange,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "₹${variant.denominationInr}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) NeuBluePrimary else NeuTextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            if (varPromo != null && varPromo.buyCount == 1) {
                                Text(
                                    text = "₹${variant.priceInr / (1 + varPromo.freeCount)}/card",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberGold
                                )
                            } else if (varPromo != null) {
                                Text(
                                    text = "Buy ${varPromo.buyCount} Get ${varPromo.freeCount}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeoOrange
                                )
                            } else {
                                Text(
                                    text = "${variant.discountPercent}% OFF",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldGreen
                                )
                            }
                            Text(
                                text = if (hasStock) {
                                    if (varPromo != null && varPromo.buyCount == 1) {
                                        "${liveStock / (1 + varPromo.freeCount)} deals"
                                    } else {
                                        "$liveStock cards"
                                    }
                                } else {
                                    if (minStockNeeded > 1 && liveStock in 1 until minStockNeeded) "Need $minStockNeeded codes" else "Sold out"
                                },
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (hasStock) NeuTextSecondary else DangerRed
                            )
                        }
                    }
                }
            }
            }

            if (selectedVariant != null) {
                Spacer(modifier = Modifier.height(12.dp))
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Select Quantity",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                color = NeoInk
                            )
                            Text(
                                text = if (bonusCodes > 0) {
                                    "Delivers $codesNeeded codes ($quantity paid + $bonusCodes FREE)"
                                } else {
                                    "Delivers $codesNeeded code(s)"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (bonusCodes > 0) EmeraldGreen else NeuTextSecondary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = { if (quantity > 1) quantity -= 1 },
                                enabled = quantity > 1,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NeoCanvas)
                                    .border(1.5.dp, NeoBorder, RoundedCornerShape(10.dp))
                                    .testTag("detail_qty_minus")
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease quantity", tint = NeoInk)
                            }
                            Text(
                                text = "$quantity",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = NeoInk,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = { if (quantity < maxSelectableQty) quantity += 1 },
                                enabled = quantity < maxSelectableQty,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NeoYellow)
                                    .border(1.5.dp, NeoBorder, RoundedCornerShape(10.dp))
                                    .testTag("detail_qty_plus")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase quantity", tint = NeoInk)
                            }
                        }
                    }
                }
            }

            selectedVariant?.let { v ->
                if (parsedSelectedPromo != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NeoAmberLight,
                        border = androidx.compose.foundation.BorderStroke(2.dp, NeoBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocalOffer, contentDescription = null, tint = NeoOrange, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "${PromoUtils.describePromo(v.promoOffer)} Offer!",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        color = NeoOrange
                                    )
                                    Text(
                                        text = if (bonusCodes > 0) {
                                            "Pay ₹$basePrice for $quantity & receive $codesNeeded codes total (+$bonusCodes FREE, ₹${basePrice / codesNeeded}/card)"
                                        } else {
                                            "Buy ${parsedSelectedPromo.buyCount} card(s) in one order to unlock ${parsedSelectedPromo.freeCount} FREE bonus code(s)."
                                        },
                                        fontSize = 11.sp,
                                        color = NeoInk,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            if (parsedSelectedPromo.buyCount > 1 && quantity < parsedSelectedPromo.buyCount) {
                                val requiredForPromo = parsedSelectedPromo.buyCount + parsedSelectedPromo.freeCount
                                val canApplyDeal = selectedLiveStock >= requiredForPromo && parsedSelectedPromo.buyCount <= 10
                                OutlinedButton(
                                    onClick = { quantity = parsedSelectedPromo.buyCount },
                                    enabled = canApplyDeal,
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp).testTag("apply_bogo_deal_btn")
                                ) {
                                    Text(
                                        text = if (canApplyDeal) {
                                            "Apply Buy ${parsedSelectedPromo.buyCount} Get ${parsedSelectedPromo.freeCount} Free"
                                        } else {
                                            "Needs $requiredForPromo codes in stock for deal"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (canApplyDeal) NeoOrange else NeuTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (linkedTasks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                NeuSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_unlock_requirements_card"),
                    cornerRadius = 14.dp,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = if (isTaskLocked) NeoAmberLight else NeoGreenLight
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isTaskLocked) Icons.Default.Lock else Icons.Default.TaskAlt,
                                    contentDescription = "Task Unlock Status",
                                    tint = if (isTaskLocked) NeoRed else EmeraldGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Task Unlock Requirements",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = NeoInk
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isTaskLocked) NeoRed else EmeraldGreen,
                                border = androidx.compose.foundation.BorderStroke(1.dp, NeoBorder)
                            ) {
                                Text(
                                    text = if (isTaskLocked) "$unapprovedLinkedCount LEFT" else "UNLOCKED ✓",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        linkedTasks.forEach { reqTask ->
                            val isApproved = reqTask.id in approvedTaskIds
                            val isPending = reqTask.id in pendingTaskIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(NeoSurfaceWhite)
                                    .border(1.5.dp, NeoBorder, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = reqTask.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeoInk
                                    )
                                    Text(
                                        text = if (reqTask.proofType == "NONE") "Instant Claim Task" else "Requires Admin Proof Verification",
                                        fontSize = 10.sp,
                                        color = NeoTextSecondary
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = when {
                                        isApproved -> NeoGreenLight
                                        isPending -> NeoAmberLight
                                        else -> NeoRedLight
                                    },
                                    border = androidx.compose.foundation.BorderStroke(1.dp, NeoBorder)
                                ) {
                                    Text(
                                        text = when {
                                            isApproved -> "Approved ✓"
                                            isPending -> "Pending Review"
                                            else -> "Required"
                                        },
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = when {
                                            isApproved -> EmeraldGreen
                                            isPending -> NeoOrange
                                            else -> NeoRed
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        if (isTaskLocked) {
                            NeuButton(
                                onClick = onGoToTasks,
                                isVibrantBlue = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("go_to_tasks_button")
                            ) {
                                Icon(Icons.Default.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Go to Daily Tasks to Unlock",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4-Mode Payment Selector & Dynamic Pricing Summary
            PaymentModeSelectorSection(
                pricing = pricing,
                adminMaxDiscountPercent = adminMaxDiscountPercent,
                onSelectMode = { paymentMode = it },
                onTopUpWallet = onTopUpWallet
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Is it a gift for someone else?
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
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

            Spacer(modifier = Modifier.height(20.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val minStockRequired = codesNeeded
                val isStockSufficient = selectedVariant != null && selectedLiveStock >= minStockRequired
                val canAddToCart = isStockSufficient && !isTaskLocked

                NeuButton(
                    onClick = {
                        selectedVariant?.let { v -> if (canAddToCart) onAddToCart(product, v) }
                    },
                    enabled = canAddToCart,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_to_cart_button")
                ) {
                    Icon(
                        imageVector = if (isTaskLocked) Icons.Default.Lock else Icons.Outlined.ShoppingCart,
                        contentDescription = if (isTaskLocked) "Locked" else "Add Cart",
                        tint = if (canAddToCart) NeuTextPrimary else NeuTextSecondary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isTaskLocked -> "Locked"
                            isStockSufficient -> "Add to Cart"
                            else -> "Sold Out"
                        },
                        fontWeight = FontWeight.SemiBold,
                        color = if (canAddToCart) NeuTextPrimary else NeuTextSecondary
                    )
                }

                val isWalletShortTopUp = (paymentMode == PaymentCheckoutMode.WALLET_ONLY && !pricing.canUseWalletOnly) ||
                    (paymentMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS && pricing.sparksDiscountInr > 0 && !pricing.canUseWalletSparks)
                val topUpSuggest = (pricing.effectivePayableNow - userWallet).coerceIn(10, 100)
                val ctaEnabled = selectedVariant != null && isStockSufficient && !isTaskLocked && (pricing.canProceedCheckout || isWalletShortTopUp)

                NeuButton(
                    onClick = {
                        selectedVariant?.let { v ->
                            if (!isStockSufficient || isTaskLocked) return@let
                            if (isWalletShortTopUp) {
                                onTopUpWallet(topUpSuggest)
                                return@let
                            }
                            if (!pricing.canProceedCheckout) return@let
                            if (isGift) {
                                val cleanEmail = recipientEmail.trim()
                                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                                    giftEmailError = "Please enter a valid recipient email address"
                                    return@let
                                }
                            }
                            onBuyNow(product, v, paymentMode, if (isGift) recipientEmail.trim() else null, quantity)
                        }
                    },
                    isVibrantBlue = ctaEnabled,
                    enabled = ctaEnabled,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("buy_now_button")
                ) {
                    Icon(
                        imageVector = when {
                            isTaskLocked -> Icons.Default.Lock
                            !isStockSufficient -> Icons.Default.Block
                            isWalletShortTopUp -> Icons.Default.AddCircleOutline
                            pricing.isInstantDelivery -> Icons.Default.Schedule
                            else -> Icons.Default.QrCode
                        },
                        contentDescription = "Buy",
                        tint = if (ctaEnabled) Color.White else NeuTextSecondary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isTaskLocked -> "Unlock ($unapprovedLinkedCount Task)"
                            !isStockSufficient -> "Needs $minStockRequired Codes"
                            isWalletShortTopUp -> "Top Up ₹$topUpSuggest"
                            paymentMode == PaymentCheckoutMode.WALLET_PLUS_SPARKS -> "Pay ₹${pricing.effectivePayableNow}"
                            paymentMode == PaymentCheckoutMode.WALLET_ONLY -> "Pay ₹${pricing.effectivePayableNow}"
                            paymentMode == PaymentCheckoutMode.UPI_PLUS_SPARKS -> "Pay ₹${pricing.effectivePayableNow} UPI"
                            paymentMode == PaymentCheckoutMode.UPI_PLUS_WALLET -> "Pay ₹${pricing.effectivePayableNow} UPI"
                            else -> "Buy with UPI ₹${pricing.effectivePayableNow}"
                        },
                        fontWeight = FontWeight.Bold,
                        color = if (ctaEnabled) Color.White else NeuTextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
