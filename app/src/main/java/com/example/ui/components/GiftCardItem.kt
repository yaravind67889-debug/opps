package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.data.model.ProductEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.TaskEntity
import com.example.ui.theme.*
import com.example.util.GoogleDriveUtils
import com.example.util.PromoUtils

/**
 * Shared visual banner for gift card products.
 * Displays the formatted product image URL (Google Drive / web link) when provided,
 * falling back smoothly to the product's brand gradient.
 */
@Composable
fun ProductImageBanner(
    product: ProductEntity,
    modifier: Modifier = Modifier,
    height: Dp = 136.dp,
    cornerRadius: Dp = 20.dp,
    promoOffer: String = "NONE",
    discountPercent: Int = 0,
    showRating: Boolean = true,
    showProductId: Boolean = true
) {
    val startColor = remember(product.colorGradientStart) {
        try {
            Color(android.graphics.Color.parseColor(product.colorGradientStart))
        } catch (_: Exception) {
            NeuBluePrimary
        }
    }
    val endColor = remember(product.colorGradientEnd) {
        try {
            Color(android.graphics.Color.parseColor(product.colorGradientEnd))
        } catch (_: Exception) {
            Color(0xFF1565C0)
        }
    }
    val formattedUrl = remember(product.imageUrl) {
        GoogleDriveUtils.formatImageUrl(product.imageUrl)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius))
            .background(Brush.horizontalGradient(listOf(startColor, endColor)))
    ) {
        if (formattedUrl.isNotBlank()) {
            SubcomposeAsyncImage(
                model = formattedUrl,
                contentDescription = product.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.horizontalGradient(listOf(startColor, endColor)))
                    )
                },
                error = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.horizontalGradient(listOf(startColor, endColor)))
                    )
                }
            )
        }

        // Scrim for legibility over both images and bright gradients
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.22f),
                            Color(0xFF0F172A).copy(alpha = 0.78f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top badge & rating row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = NeoYellow,
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, NeoBorder)
                    ) {
                        Text(
                            text = product.badge.ifBlank { "OFFICIAL" },
                            color = NeoInk,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.White,
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, NeoBorder)
                    ) {
                        Text(
                            text = product.brand,
                            color = NeoInk,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val shortPromoBadge = PromoUtils.getShortBadgeLabel(promoOffer)
                    if (shortPromoBadge != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NeoOrange,
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, NeoBorder)
                        ) {
                            Text(
                                text = shortPromoBadge,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    } else if (discountPercent > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NeoGreen,
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, NeoBorder)
                        ) {
                            Text(
                                text = "${discountPercent}% OFF",
                                color = NeoInk,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (showRating) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White)
                                .border(1.5.dp, NeoBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Rating",
                                tint = NeoAmber,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${product.rating}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = NeoInk
                            )
                        }
                    }
                }
            }

            // Bottom title & ID
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = product.title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showProductId) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${product.brand} • ID: ${product.id}",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Single unified Gift Card UI shared by both Store (HomeScreen) and Vault Catalog (VaultScreen).
 */
@Composable
fun GiftCardItem(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    stockCounts: Map<String, Int>,
    onProductClick: (ProductEntity) -> Unit,
    onAddToCart: (ProductEntity, ProductVariantEntity) -> Unit,
    tasks: List<TaskEntity> = emptyList(),
    approvedTaskIds: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val sortedVariants = remember(variants) {
        variants.sortedBy { it.denominationInr }
    }
    var selectedVariant by remember(sortedVariants) {
        mutableStateOf(sortedVariants.firstOrNull())
    }
    val activeVariant = selectedVariant ?: sortedVariants.firstOrNull()
    val highestDiscount = remember(sortedVariants) {
        sortedVariants.maxOfOrNull { it.discountPercent } ?: 0
    }
    val activeStockCount = activeVariant?.let { stockCounts[it.id] ?: it.stockCount } ?: 0
    val activePromoOffer = activeVariant?.promoOffer ?: "NONE"
    val parsedPromo = remember(activePromoOffer) { PromoUtils.parsePromoOffer(activePromoOffer) }
    val minRequired = PromoUtils.getMinimumStockForOneOrder(activePromoOffer, quantity = 1)
    val isAvailable = activeStockCount >= minRequired

    val activeTaskIdsSet = remember(tasks) { tasks.map { it.id }.toSet() }
    val unapprovedTaskCount = remember(product.requiredTaskIds, activeTaskIdsSet, approvedTaskIds) {
        val relevant = if (activeTaskIdsSet.isNotEmpty()) {
            product.requiredTaskIds.filter { it in activeTaskIdsSet }
        } else {
            product.requiredTaskIds
        }
        relevant.count { it !in approvedTaskIds }
    }
    val isTaskLocked = unapprovedTaskCount > 0

    NeuSurface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onProductClick(product) }
            .testTag("product_card_${product.id}"),
        cornerRadius = 14.dp,
        shape = RoundedCornerShape(14.dp),
        elevation = 4.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ProductImageBanner(
                product = product,
                height = 136.dp,
                cornerRadius = 14.dp,
                promoOffer = activeVariant?.promoOffer ?: "NONE",
                discountPercent = activeVariant?.discountPercent ?: highestDiscount,
                showRating = true,
                showProductId = true
            )

            // Divider separating banner from card body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(NeoBorder)
            )

            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = product.description.ifBlank { "Verified digital gift card • Delivery under 15 mins" },
                    fontSize = 12.sp,
                    color = NeoTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Medium
                )

                if (sortedVariants.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "SELECT DENOMINATION",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                        color = NeoInk
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sortedVariants, key = { it.id }) { variant ->
                            val isSelected = activeVariant?.id == variant.id
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) NeoYellow else NeoSurfaceCream)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.5.dp,
                                        color = NeoBorder,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedVariant = variant }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (variant.denominationInr > variant.priceInr) {
                                        Text(
                                            text = "₹${variant.denominationInr}",
                                            fontSize = 10.sp,
                                            textDecoration = TextDecoration.LineThrough,
                                            color = Color(0xFF6B7280)
                                        )
                                    }
                                    Text(
                                        text = "₹${variant.priceInr}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isSelected) NeoOrange else NeoInk
                                    )
                                    val compactPill = PromoUtils.getCompactPillLabel(variant.promoOffer)
                                    if (compactPill != null) {
                                        Text(
                                            text = compactPill,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Black,
                                            color = NeoOrange
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isTaskLocked) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(NeoAmberLight)
                            .border(1.5.dp, NeoBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("product_locked_banner_${product.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Purchase Locked",
                            tint = NeoRed,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "LOCKED • Complete $unapprovedTaskCount linked task(s) & wait for admin approval",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = NeoInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (activeVariant != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "₹${activeVariant.priceInr}",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    color = NeoOrange
                                )
                                if (activeVariant.denominationInr > activeVariant.priceInr) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "₹${activeVariant.denominationInr}",
                                        fontSize = 12.sp,
                                        textDecoration = TextDecoration.LineThrough,
                                        color = NeoTextSecondary
                                    )
                                }
                                if (parsedPromo != null) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = NeoYellow,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, NeoBorder)
                                    ) {
                                        val promoPillText = if (parsedPromo.buyCount == 1) {
                                            "₹${activeVariant.priceInr / (1 + parsedPromo.freeCount)}/card"
                                        } else {
                                            "Buy ${parsedPromo.buyCount} Get ${parsedPromo.freeCount} Free"
                                        }
                                        Text(
                                            text = promoPillText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            color = NeoInk,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isAvailable) NeoGreen else NeoRed)
                                        .border(1.dp, NeoBorder, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                val stockLabel = when {
                                    !isAvailable && minRequired > 1 && activeStockCount in 1 until minRequired ->
                                        "Out of stock (Needs $minRequired)"
                                    !isAvailable -> "Out of stock"
                                    parsedPromo != null && parsedPromo.buyCount == 1 -> {
                                        val bundleSize = 1 + parsedPromo.freeCount
                                        "${activeStockCount / bundleSize} deals ($activeStockCount cards)"
                                    }
                                    parsedPromo != null -> {
                                        val bundleSize = parsedPromo.buyCount + parsedPromo.freeCount
                                        val deals = activeStockCount / bundleSize
                                        if (deals > 0) "$activeStockCount in stock ($deals ${parsedPromo.buyCount}+${parsedPromo.freeCount})" else "$activeStockCount in stock"
                                    }
                                    else -> "$activeStockCount in stock"
                                }
                                Text(
                                    text = stockLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAvailable) NeoGreen else NeoRed
                                )
                            }
                        } else {
                            Text(
                                text = "No denominations",
                                fontSize = 12.sp,
                                color = NeoTextSecondary
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeVariant != null) {
                            val canQuickAdd = isAvailable && !isTaskLocked
                            NeuButton(
                                onClick = { onAddToCart(product, activeVariant) },
                                enabled = canQuickAdd,
                                shape = RoundedCornerShape(10.dp),
                                cornerRadius = 10.dp,
                                modifier = Modifier.testTag("card_add_cart_${product.id}")
                            ) {
                                Icon(
                                    imageVector = if (isTaskLocked) Icons.Default.Lock else Icons.Default.AddShoppingCart,
                                    contentDescription = if (isTaskLocked) "Purchase Locked" else "Add to Cart",
                                    tint = if (canQuickAdd) NeoInk else Color(0xFF9CA3AF),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        NeuButton(
                            onClick = { onProductClick(product) },
                            isVibrantBlue = !isTaskLocked,
                            containerColor = if (isTaskLocked) NeoYellow else null,
                            shape = RoundedCornerShape(10.dp),
                            cornerRadius = 10.dp,
                            modifier = Modifier.testTag("card_redeem_${product.id}")
                        ) {
                            if (isTaskLocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Unlock Task",
                                    tint = NeoInk,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = if (isTaskLocked) "Unlock ($unapprovedTaskCount)" else "Redeem",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isTaskLocked) NeoInk else Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (!isTaskLocked) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Redeem",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
