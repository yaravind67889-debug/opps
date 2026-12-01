package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.crypto.InventoryCrypto
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.CodeAnalytics
import com.example.util.PromoUtils

enum class VaultTab {
    MY_VAULT,
    CATALOG_DISCOVERY,
    ADMIN_HUB
}

@Composable
fun VaultScreen(
    orders: List<OrderEntity>,
    currentUserEmail: String = "",
    inventoryCodes: List<InventoryCodeEntity>,
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    variants: List<ProductVariantEntity>,
    stockCounts: Map<String, Int>,
    analytics: CodeAnalytics,
    isAdmin: Boolean,
    tasks: List<TaskEntity> = emptyList(),
    approvedTaskIds: Set<String> = emptySet(),
    onOpenRevealOrder: (OrderEntity) -> Unit,
    onProductClick: (ProductEntity) -> Unit = {},
    onAddToCart: (ProductEntity, ProductVariantEntity) -> Unit,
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
    ) -> Unit,
    onUpdateProduct: (ProductEntity, Map<String, String>, onDone: (Boolean) -> Unit) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onToggleProductStatus: (String) -> Unit,
    onAddCodesByProductId: (productId: String, variantId: String?, rawCodes: String, expiry: String, onDone: (Boolean) -> Unit) -> Unit,
    onRevokeCode: (String) -> Unit,
    onBulkRevokeCodes: (List<String>) -> Unit,
    onBulkUpdateExpiry: (List<String>, String) -> Unit,
    onDeleteCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(VaultTab.MY_VAULT) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NeuBackground)
    ) {
        // Top Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Cardify & Inventory",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = NeuTextPrimary
                    )
                    Text(
                        text = "Gift cards, pricing, promo offers & stock management",
                        fontSize = 12.sp,
                        color = NeuTextSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE8F5E9)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = "Verified Vault",
                        tint = EmeraldGreen,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Navigation Tabs
            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TabPill(
                        label = "Digital Vault",
                        icon = Icons.Default.CardGiftcard,
                        isSelected = selectedTab == VaultTab.MY_VAULT,
                        onClick = { selectedTab = VaultTab.MY_VAULT },
                        modifier = Modifier.weight(1f)
                    )
                    TabPill(
                        label = "Catalog",
                        icon = Icons.Default.ShoppingBag,
                        isSelected = selectedTab == VaultTab.CATALOG_DISCOVERY,
                        onClick = { selectedTab = VaultTab.CATALOG_DISCOVERY },
                        modifier = Modifier.weight(1f)
                    )
                    if (isAdmin) {
                        TabPill(
                            label = "Admin Hub",
                            icon = Icons.Default.AdminPanelSettings,
                            isSelected = selectedTab == VaultTab.ADMIN_HUB,
                            onClick = { selectedTab = VaultTab.ADMIN_HUB },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Tab Content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            when (selectedTab) {
                VaultTab.MY_VAULT -> MyVaultCodesSection(
                    orders = orders,
                    currentUserEmail = currentUserEmail,
                    onOpenRevealOrder = onOpenRevealOrder
                )
                VaultTab.CATALOG_DISCOVERY -> ProductCatalogSection(
                    products = products,
                    categories = categories,
                    variants = variants,
                    stockCounts = stockCounts,
                    tasks = tasks,
                    approvedTaskIds = approvedTaskIds,
                    onProductClick = onProductClick,
                    onAddToCart = onAddToCart
                )
                VaultTab.ADMIN_HUB -> AdminCardifyHubSection(
                    products = products,
                    categories = categories,
                    variants = variants,
                    tasks = tasks,
                    inventoryCodes = inventoryCodes,
                    stockCounts = stockCounts,
                    analytics = analytics,
                    onAddNewProduct = onAddNewProduct,
                    onUpdateProduct = onUpdateProduct,
                    onDeleteProduct = onDeleteProduct,
                    onToggleProductStatus = onToggleProductStatus,
                    onAddCodesByProductId = onAddCodesByProductId,
                    onRevokeCode = onRevokeCode,
                    onBulkRevokeCodes = onBulkRevokeCodes,
                    onBulkUpdateExpiry = onBulkUpdateExpiry,
                    onDeleteCode = onDeleteCode
                )
            }
        }
    }
}

@Composable
private fun TabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) NeoYellow else Color.Transparent)
            .then(
                if (isSelected) Modifier.border(2.dp, NeoBorder, RoundedCornerShape(12.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) NeoInk else NeoTextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                color = if (isSelected) NeoInk else NeoTextSecondary,
                maxLines = 1
            )
        }
    }
}

// ======================================================================
// TAB 1: CODES & REDEEM (CUSTOMER CODE EXPERIENCE & REDEMPTION FLOW)
// ======================================================================

@Composable
private fun MyVaultCodesSection(
    orders: List<OrderEntity>,
    currentUserEmail: String,
    onOpenRevealOrder: (OrderEntity) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var selectedFilter by remember { mutableStateOf("ALL") }

    val completedOrders = remember(orders, currentUserEmail) {
        orders.filter { order ->
            order.status == "COMPLETED" &&
                !order.revealedCode.isNullOrBlank() &&
                (order.recipientEmail.isNullOrBlank() ||
                    order.recipientEmail.equals(currentUserEmail, ignoreCase = true))
        }
    }

    val filteredOrders = remember(completedOrders, selectedFilter) {
        when (selectedFilter) {
            "ACTIVE" -> completedOrders.filter { it.codeExpirationDate == null || !it.codeExpirationDate.contains("Expired") }
            "EXPIRED" -> completedOrders.filter { it.codeExpirationDate != null && it.codeExpirationDate.contains("Expired") }
            else -> completedOrders
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Stats Banner
        item {
            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    MetricMini("My Codes", "${completedOrders.size}", NeuBluePrimary)
                    MetricMini("Active Ready", "${completedOrders.size}", EmeraldGreen)
                    val totalFaceValue = completedOrders.sumOf { it.denomination }
                    MetricMini("Total Value", "₹$totalFaceValue", Color(0xFFF57C00))
                }
            }
        }

        // Filter chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL" to "All Codes", "ACTIVE" to "Active Ready", "EXPIRED" to "Expired").forEach { (key, label) ->
                    val isSel = selectedFilter == key
                    NeuPillButton(
                        label = label,
                        isSelected = isSel,
                        onClick = { selectedFilter = key },
                        modifier = Modifier.height(36.dp)
                    )
                }
            }
        }

        if (filteredOrders.isEmpty()) {
            item {
                NeuSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    cornerRadius = 20.dp,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CardGiftcard,
                            contentDescription = null,
                            tint = NeuTextSecondary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No codes found in this filter",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuTextPrimary
                        )
                    }
                }
            }
        } else {
            items(filteredOrders, key = { it.id }) { order ->
                CustomerCodeCard(
                    order = order,
                    currentUserEmail = currentUserEmail,
                    onOpenReveal = { onOpenRevealOrder(order) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(30.dp)) }
    }
}

@Composable
private fun CustomerCodeCard(
    order: OrderEntity,
    currentUserEmail: String,
    onOpenReveal: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var isCodeRevealed by remember { mutableStateOf(false) }
    var copiedCodeIndex by remember { mutableStateOf<Int?>(null) }

    val rawEncrypted = order.revealedCode ?: ""
    val rawCodeList = remember(rawEncrypted) {
        if (rawEncrypted.contains("|||")) {
            rawEncrypted.split("|||").map { it.trim() }.filter { it.isNotBlank() }
        } else if (rawEncrypted.isNotBlank()) {
            listOf(rawEncrypted)
        } else {
            emptyList()
        }
    }

    val plainCodes = remember(rawCodeList) {
        rawCodeList.map { InventoryCrypto.decryptCode(it) }
    }

    NeuSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.productTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeuTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Order #${order.id.takeLast(6)} • ₹${order.denomination}",
                            fontSize = 11.sp,
                            color = NeuTextSecondary
                        )
                        if (plainCodes.size > 1) {
                            val paidQty = order.quantity.coerceAtLeast(1)
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFFFFF3E0)
                            ) {
                                Text(
                                    text = if (plainCodes.size > paidQty) "PROMO (${plainCodes.size} CODES)" else "${plainCodes.size} CODES",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberGold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    if (!order.recipientEmail.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        val isReceivedGift = order.recipientEmail.equals(currentUserEmail, ignoreCase = true)
                        Text(
                            text = if (isReceivedGift) "🎁 Gift from: ${order.customerEmail}" else "🎁 Gift for: ${order.recipientEmail}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuBluePrimary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFE8F5E9))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(EmeraldGreen))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ACTIVE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = EmeraldGreen)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (plainCodes.isEmpty()) {
                NeuInsetSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 12.dp,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Voucher code processing...",
                        fontSize = 12.sp,
                        color = NeuTextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                val paidCount = order.quantity.coerceAtLeast(1)
                plainCodes.forEachIndexed { index, code ->
                    val isBonus = index >= paidCount
                    NeuInsetSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (index < plainCodes.size - 1) 8.dp else 0.dp),
                        cornerRadius = 12.dp,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (plainCodes.size > 1) {
                                        Text(
                                            text = if (isBonus) "Card ${index + 1} (Free Bonus): " else "Card ${index + 1}: ",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isBonus) EmeraldGreen else NeuBluePrimary
                                        )
                                    }
                                    Text(
                                        text = if (isCodeRevealed) code else "•••• •••• •••• ${code.takeLast(4)}",
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCodeRevealed) NeuBluePrimary else NeuTextPrimary,
                                        letterSpacing = 1.sp
                                    )
                                }
                                Text(
                                    text = "Expires: ${order.codeExpirationDate ?: "31 Dec 2027"}",
                                    fontSize = 10.sp,
                                    color = NeuTextSecondary
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { isCodeRevealed = !isCodeRevealed }, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        imageVector = if (isCodeRevealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = null,
                                        tint = NeuTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(code))
                                        copiedCodeIndex = index
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (copiedCodeIndex == index) Icons.Default.Check else Icons.Default.ContentCopy,
                                        contentDescription = null,
                                        tint = if (copiedCodeIndex == index) EmeraldGreen else NeuTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onOpenReveal,
                colors = ButtonDefaults.buttonColors(containerColor = NeuBluePrimary),
                modifier = Modifier.fillMaxWidth().height(38.dp),
                shape = RoundedCornerShape(19.dp)
            ) {
                Icon(imageVector = Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (plainCodes.size > 1) "Reveal All ${plainCodes.size} Codes & QR" else "View Barcode & Recovery QR",
                    fontSize = 11.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// ======================================================================
// TAB 2: PRODUCT CATALOG & DISCOVERY (ORIGINAL PRICE, SELLING PRICE, STOCK, BOGO)
// ======================================================================

@Composable
private fun ProductCatalogSection(
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    variants: List<ProductVariantEntity>,
    stockCounts: Map<String, Int>,
    tasks: List<TaskEntity> = emptyList(),
    approvedTaskIds: Set<String> = emptySet(),
    onProductClick: (ProductEntity) -> Unit,
    onAddToCart: (ProductEntity, ProductVariantEntity) -> Unit
) {
    var searchKeyword by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }

    val variantsByProduct = remember(variants) {
        variants.groupBy { it.productId }
    }

    val filteredProducts = remember(products, searchKeyword, selectedCategoryFilter, variantsByProduct) {
        var list = products.filter { it.isActive }
        if (selectedCategoryFilter != null) {
            list = list.filter { it.categoryId == selectedCategoryFilter }
        }
        if (searchKeyword.isNotBlank()) {
            list = list.filter {
                it.title.contains(searchKeyword, ignoreCase = true) ||
                    it.brand.contains(searchKeyword, ignoreCase = true) ||
                    it.id.contains(searchKeyword, ignoreCase = true) ||
                    it.description.contains(searchKeyword, ignoreCase = true)
            }
        }
        list
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            NeuTextField(
                value = searchKeyword,
                onValueChange = { searchKeyword = it },
                placeholder = "Search gift cards, brands, or IDs...",
                leadingIcon = Icons.Default.Search,
                trailingIcon = {
                    if (searchKeyword.isNotEmpty()) {
                        IconButton(onClick = { searchKeyword = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear Search",
                                tint = NeuTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("vault_catalog_search_input")
            )
        }

        // Category Filter Chips
        if (products.isNotEmpty() || selectedCategoryFilter != null || searchKeyword.isNotBlank()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        NeuPillButton(
                            label = "All Brands",
                            isSelected = selectedCategoryFilter == null,
                            onClick = { selectedCategoryFilter = null },
                            icon = Icons.Default.Category
                        )
                    }
                    items(categories) { cat ->
                        val isSelected = selectedCategoryFilter == cat.id
                        NeuPillButton(
                            label = cat.name,
                            isSelected = isSelected,
                            onClick = { selectedCategoryFilter = cat.id },
                            icon = if (isSelected) Icons.Default.CheckCircle else null
                        )
                    }
                }
            }
        }

        if (filteredProducts.isEmpty()) {
            val isFiltered = searchKeyword.isNotBlank() || selectedCategoryFilter != null
            item {
                NeuSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    cornerRadius = 24.dp,
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isFiltered) Icons.Outlined.SearchOff else Icons.Outlined.CardGiftcard,
                            contentDescription = "No Products",
                            tint = NeuTextSecondary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isFiltered) "No gift cards match your filter" else "No gift cards available yet",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isFiltered) {
                                "Try clearing your search query or picking another category."
                            } else {
                                "New gift cards added by Admin will appear here."
                            },
                            fontSize = 12.sp,
                            color = NeuTextSecondary
                        )
                    }
                }
            }
        } else {
            items(filteredProducts, key = { it.id }) { product ->
                val productVariants = variantsByProduct[product.id] ?: emptyList()
                GiftCardItem(
                    product = product,
                    variants = productVariants,
                    stockCounts = stockCounts,
                    onProductClick = onProductClick,
                    onAddToCart = onAddToCart,
                    tasks = tasks,
                    approvedTaskIds = approvedTaskIds
                )
            }
        }

        item { Spacer(modifier = Modifier.height(30.dp)) }
    }
}

// ======================================================================
// TAB 3: ADMIN CARDIFY HUB (ORIGINAL PRICE, SELLING PRICE, STOCK MANAGEMENT)
// ======================================================================

@Composable
private fun AdminCardifyHubSection(
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    variants: List<ProductVariantEntity>,
    tasks: List<TaskEntity> = emptyList(),
    inventoryCodes: List<InventoryCodeEntity>,
    stockCounts: Map<String, Int>,
    analytics: CodeAnalytics,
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
    ) -> Unit,
    onUpdateProduct: (ProductEntity, Map<String, String>, (Boolean) -> Unit) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onToggleProductStatus: (String) -> Unit,
    onAddCodesByProductId: (productId: String, variantId: String?, rawCodes: String, expiry: String, onDone: (Boolean) -> Unit) -> Unit,
    onRevokeCode: (String) -> Unit,
    onBulkRevokeCodes: (List<String>) -> Unit,
    onBulkUpdateExpiry: (List<String>, String) -> Unit,
    onDeleteCode: (String) -> Unit
) {
    var showAddProductDialog by remember { mutableStateOf(false) }
    var addCodesInitialProductId by remember { mutableStateOf<String?>(null) }
    var productToDelete by remember { mutableStateOf<ProductEntity?>(null) }
    var productToEdit by remember { mutableStateOf<ProductEntity?>(null) }

    val selectedCodeIds = remember { mutableStateListOf<String>() }
    val variantsByProduct = remember(variants) { variants.groupBy { it.productId } }
    val availableTotalStock = remember(inventoryCodes) {
        inventoryCodes.count { it.status == "AVAILABLE" }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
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
                        Text(
                            text = "Admin Product & Pricing Hub",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuTextPrimary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFE3F2FD))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("AUTO STOCK SYNC", fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = NeuBluePrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        MetricMini("Products", "${products.size}", NeuBluePrimary)
                        MetricMini("Available", "$availableTotalStock", EmeraldGreen)
                        MetricMini("Redeemed", "${analytics.redeemedCount}", Color(0xFF8E24AA))
                        MetricMini("Volume", "₹${analytics.totalRedeemedVolumeInr}", Color(0xFFF57C00))
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NeuButton(
                    onClick = { showAddProductDialog = true },
                    isVibrantBlue = true,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(22.dp),
                    cornerRadius = 22.dp
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Product", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                NeuButton(
                    onClick = { addCodesInitialProductId = products.firstOrNull()?.id ?: "" },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(22.dp),
                    cornerRadius = 22.dp
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = NeuBluePrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Codes by ID", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
                }
            }
        }

        item {
            Text(
                text = "Product Catalog & Live Card Stock (${products.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = NeuTextPrimary
            )
        }

        items(products, key = { it.id }) { prod ->
            val pVars = variantsByProduct[prod.id] ?: emptyList()
            AdminProductItem(
                product = prod,
                variants = pVars,
                stockCounts = stockCounts,
                onToggleActive = { onToggleProductStatus(prod.id) },
                onAddCodes = { addCodesInitialProductId = prod.id },
                onEdit = { productToEdit = prod },
                onDelete = { productToDelete = prod }
            )
        }

        item {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Code Inventory Management (${inventoryCodes.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = NeuTextPrimary
            )
        }

        items(inventoryCodes.take(40), key = { it.id }) { code ->
            val isChecked = selectedCodeIds.contains(code.id)
            AdminCodeItem(
                code = code,
                isChecked = isChecked,
                onCheckedChange = { checked ->
                    if (checked) selectedCodeIds.add(code.id)
                    else selectedCodeIds.remove(code.id)
                },
                onRevoke = { onRevokeCode(code.id) },
                onDelete = { onDeleteCode(code.id) }
            )
        }

        item { Spacer(modifier = Modifier.height(30.dp)) }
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

    if (productToDelete != null) {
        val prod = productToDelete!!
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            containerColor = NeuBackground,
            title = { Text("Delete Product?", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = { Text("Are you sure you want to remove '${prod.title}' from the catalog?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(prod.id)
                        productToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { productToDelete = null }) { Text("Cancel", color = NeuTextSecondary) }
            }
        )
    }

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
}

@Composable
private fun AdminProductItem(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    stockCounts: Map<String, Int>,
    onToggleActive: () -> Unit,
    onAddCodes: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var copiedId by remember { mutableStateOf(false) }
    val totalLiveCards = variants.sumOf { stockCounts[it.id] ?: it.stockCount }

    NeuSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (product.isActive) Color(0xFFE8F5E9) else Color(0xFFFFEBEE))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (product.isActive) "ACTIVE" else "HIDDEN",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (product.isActive) EmeraldGreen else DangerRed
                            )
                        }
                    }
                        Text(
                            text = if (product.requiredTaskIds.isNotEmpty()) {
                                "${product.brand} • $totalLiveCards cards available • 🔒 ${product.requiredTaskIds.size} Task(s)"
                            } else {
                                "${product.brand} • $totalLiveCards cards available"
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
                                    copiedId = true
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Product ID: ${product.id}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = NeuBluePrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = if (copiedId) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = "Copy Product ID",
                                tint = if (copiedId) EmeraldGreen else NeuBluePrimary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = product.isActive,
                            onCheckedChange = { onToggleActive() },
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = NeuBluePrimary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (variants.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Divider(color = Color(0xFFE2E8F0), thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(variants) { v ->
                            val liveStock = stockCounts[v.id] ?: v.stockCount
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(NeuSurface)
                                    .padding(8.dp)
                            ) {
                                Text("Original: ₹${v.denominationInr}", fontSize = 10.sp, textDecoration = TextDecoration.LineThrough, color = NeuTextSecondary)
                                Text("Selling: ₹${v.priceInr}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EmeraldGreen)
                                Text("Stock: $liveStock cards", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (liveStock > 0) NeuBluePrimary else DangerRed)
                                if (v.promoOffer != "NONE") {
                                    Text("Offer: ${PromoUtils.describePromo(v.promoOffer)}", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AmberGold)
                                }
                            }
                        }
                    }
                }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onAddCodes,
                modifier = Modifier.fillMaxWidth().height(36.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = NeuBluePrimary, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Codes using ID (${product.id})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeuBluePrimary)
            }
        }
    }
}

@Composable
private fun AdminCodeItem(
    code: InventoryCodeEntity,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onRevoke: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (code.status) {
        "AVAILABLE" -> EmeraldGreen
        "DELIVERED" -> NeuBluePrimary
        "REDEEMED" -> Color(0xFF8E24AA)
        "REVOKED" -> DangerRed
        else -> NeuTextSecondary
    }

    NeuSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 12.dp,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = isChecked, onCheckedChange = onCheckedChange, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "ID: ${code.id.takeLast(8)}",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = NeuTextPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(statusColor.copy(alpha = 0.15f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(code.status, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = statusColor)
                    }
                }
                Text("Expiry: ${code.expirationDate}", fontSize = 10.sp, color = NeuTextSecondary)
            }

            if (code.status == "AVAILABLE" || code.status == "DELIVERED") {
                IconButton(onClick = onRevoke, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Block, contentDescription = null, tint = DangerRed, modifier = Modifier.size(16.dp))
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = NeuTextSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

// Shared AddProductDialog and EditProductDialog moved to ProductAdminDialogs.kt

@Composable
internal fun AddCodesByProductIdDialog(
    initialProductId: String,
    products: List<ProductEntity>,
    variants: List<ProductVariantEntity>,
    stockCounts: Map<String, Int>,
    onDismiss: () -> Unit,
    onConfirm: (productId: String, variantId: String?, rawCodesText: String, expirationDate: String) -> Unit
) {
    var productIdInput by remember { mutableStateOf(initialProductId) }
    val matchedProduct = remember(productIdInput, products) {
        products.find { it.id.equals(productIdInput.trim(), ignoreCase = true) }
    }
    val productVariants = remember(matchedProduct, variants) {
        if (matchedProduct != null) variants.filter { it.productId == matchedProduct.id } else emptyList()
    }
    var selectedVariantId by remember(matchedProduct?.id, productVariants) {
        mutableStateOf(productVariants.firstOrNull()?.id)
    }
    var rawCodesInput by remember { mutableStateOf("") }
    var expiryDateInput by remember { mutableStateOf("31 Dec 2027") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeuBackground,
        title = { Text("Add Codes by Product ID", fontWeight = FontWeight.Bold, color = NeuTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter a Product ID to add voucher codes directly to that product. Available card count updates automatically.",
                    fontSize = 11.sp,
                    color = NeuTextSecondary
                )

                OutlinedTextField(
                    value = productIdInput,
                    onValueChange = { productIdInput = it },
                    label = { Text("Product ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_id_code_input")
                )

                if (products.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(products) { prod ->
                            val isSel = matchedProduct?.id == prod.id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel) NeuBluePrimary else NeuSurface)
                                    .clickable { productIdInput = prod.id }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "${prod.brand} (${prod.id})",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) Color.White else NeuTextPrimary
                                )
                            }
                        }
                    }
                }

                if (matchedProduct != null) {
                    val totalLive = productVariants.sumOf { stockCounts[it.id] ?: it.stockCount }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE8F5E9))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "✓ ${matchedProduct.title} • Current stock: $totalLive cards",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldGreen
                        )
                    }

                    if (productVariants.size > 1) {
                        Text("Select Denomination:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = NeuTextPrimary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(productVariants) { v ->
                                val isSel = selectedVariantId == v.id
                                val vStock = stockCounts[v.id] ?: v.stockCount
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSel) NeuBluePrimary else NeuSurface)
                                        .clickable { selectedVariantId = v.id }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "₹${v.denominationInr} ($vStock)",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSel) Color.White else NeuTextPrimary
                                    )
                                }
                            }
                        }
                    }
                } else if (productIdInput.isNotBlank()) {
                    Text(
                        text = "No product matches ID '${productIdInput.trim()}'",
                        fontSize = 11.sp,
                        color = DangerRed,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedTextField(
                    value = rawCodesInput,
                    onValueChange = { rawCodesInput = it },
                    label = { Text("Codes (one per line or comma separated)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("direct_codes_multiline_input")
                )

                OutlinedTextField(
                    value = expiryDateInput,
                    onValueChange = { expiryDateInput = it },
                    label = { Text("Expiration Date") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolvedId = matchedProduct?.id ?: productIdInput.trim()
                    if (resolvedId.isNotBlank() && rawCodesInput.isNotBlank()) {
                        onConfirm(
                            resolvedId,
                            selectedVariantId,
                            rawCodesInput,
                            expiryDateInput.trim().ifBlank { "31 Dec 2027" }
                        )
                    }
                },
                enabled = matchedProduct != null && rawCodesInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = NeuBluePrimary),
                modifier = Modifier.testTag("confirm_add_codes_by_id")
            ) {
                Text("Add Codes & Sync Stock", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = NeuTextSecondary) }
        }
    )
}

@Composable
private fun MetricMini(
    label: String,
    value: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = color)
        Text(text = label, fontSize = 10.sp, color = NeuTextSecondary)
    }
}
