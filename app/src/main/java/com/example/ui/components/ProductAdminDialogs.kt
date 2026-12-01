package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.data.model.CategoryEntity
import com.example.data.model.ProductEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.TaskEntity
import com.example.ui.theme.*
import com.example.util.CatalogValidation
import com.example.util.GoogleDriveUtils
import com.example.util.PromoUtils

@Composable
fun PromoOfferSelectorSection(
    promoOffer: String,
    onPromoOfferChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val parsed = remember(promoOffer) { PromoUtils.parsePromoOffer(promoOffer) }
    val isPreset = promoOffer in listOf("NONE", "BUY_1_GET_1", "BUY_2_GET_2", "BUY_3_GET_1")
    var customMode by remember(promoOffer) {
        mutableStateOf(promoOffer != "NONE" && !isPreset)
    }
    var customBuyText by remember(promoOffer) {
        mutableStateOf((parsed?.buyCount ?: 2).toString())
    }
    var customFreeText by remember(promoOffer) {
        mutableStateOf((parsed?.freeCount ?: 1).toString())
    }

    NeuSurface(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 12.dp,
        shape = RoundedCornerShape(12.dp),
        elevation = 2.dp,
        containerColor = NeoSurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocalOffer,
                    contentDescription = null,
                    tint = NeoOrange,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "BOGO / BONUS OFFER CONFIG",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = NeoInk
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "NONE" to "No Promo",
                        "BUY_1_GET_1" to "Buy 1 Get 1"
                    ).forEach { (key, label) ->
                        val selected = !customMode && promoOffer == key
                        PromoPresetChip(
                            label = label,
                            selected = selected,
                            onClick = {
                                customMode = false
                                onPromoOfferChange(key)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "BUY_2_GET_2" to "Buy 2 Get 2",
                        "BUY_3_GET_1" to "Buy 3 Get 1",
                        "CUSTOM" to "Custom X+Y"
                    ).forEach { (key, label) ->
                        val selected = if (key == "CUSTOM") customMode else (!customMode && promoOffer == key)
                        PromoPresetChip(
                            label = label,
                            selected = selected,
                            onClick = {
                                if (key == "CUSTOM") {
                                    customMode = true
                                    val x = customBuyText.toIntOrNull()?.coerceIn(1, 99) ?: 2
                                    val y = customFreeText.toIntOrNull()?.coerceIn(1, 99) ?: 1
                                    onPromoOfferChange(PromoUtils.formatPromoOffer(x, y))
                                } else {
                                    customMode = false
                                    onPromoOfferChange(key)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (customMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customBuyText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(2)
                            customBuyText = digits
                            val x = digits.toIntOrNull()?.coerceIn(1, 99) ?: 1
                            val y = customFreeText.toIntOrNull()?.coerceIn(1, 99) ?: 1
                            onPromoOfferChange(PromoUtils.formatPromoOffer(x, y))
                        },
                        label = { Text("Buy (X)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("custom_promo_buy_input")
                    )
                    OutlinedTextField(
                        value = customFreeText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(2)
                            customFreeText = digits
                            val x = customBuyText.toIntOrNull()?.coerceIn(1, 99) ?: 1
                            val y = digits.toIntOrNull()?.coerceIn(1, 99) ?: 1
                            onPromoOfferChange(PromoUtils.formatPromoOffer(x, y))
                        },
                        label = { Text("Get Free (Y)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("custom_promo_free_input")
                    )
                }
            }

            val activePromo = PromoUtils.parsePromoOffer(promoOffer)
            if (activePromo != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(NeoAmberLight)
                        .border(1.5.dp, NeoBorder, RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Active Offer: Buy ${activePromo.buyCount} Get ${activePromo.freeCount} Free — When a customer buys ${activePromo.buyCount} card(s), they receive ${activePromo.buyCount + activePromo.freeCount} codes total.",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NeoInk,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PromoPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) NeoYellow else NeoCanvas)
            .border(if (selected) 2.dp else 1.5.dp, NeoBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            color = if (selected) NeoOrange else NeoInk,
            maxLines = 1
        )
    }
}

@Composable
fun RequiredTasksLinkSection(
    tasks: List<TaskEntity>,
    selectedTaskIds: List<String>,
    onSelectionChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    NeuSurface(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 12.dp,
        shape = RoundedCornerShape(12.dp),
        elevation = 2.dp,
        containerColor = NeoSurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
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
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = NeoOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "LINK TASKS TO UNLOCK PURCHASE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = NeoInk
                    )
                }
                if (selectedTaskIds.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = NeoYellow,
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeoBorder)
                    ) {
                        Text(
                            text = "${selectedTaskIds.size} LINKED",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = NeoInk,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Text(
                text = "Select 1 or more tasks. Purchase stays locked until user completes all selected tasks AND admin approves their proofs.",
                fontSize = 10.sp,
                color = NeoTextSecondary,
                lineHeight = 14.sp
            )

            if (tasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(NeoCanvas)
                        .border(1.dp, NeoBorder, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "No tasks created yet. Add tasks in Admin → Tasks tab first to link them here.",
                        fontSize = 11.sp,
                        color = NeoTextSecondary
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tasks.forEach { task ->
                        val isChecked = selectedTaskIds.contains(task.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isChecked) NeoGreenLight else NeoCanvas)
                                .border(1.5.dp, NeoBorder, RoundedCornerShape(8.dp))
                                .clickable {
                                    val updated = if (isChecked) {
                                        selectedTaskIds.filterNot { it == task.id }
                                    } else {
                                        (selectedTaskIds + task.id).distinct()
                                    }
                                    onSelectionChange(updated)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("link_task_row_${task.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = if (isChecked) "Linked" else "Not linked",
                                tint = if (isChecked) EmeraldGreen else NeoInk,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeoInk
                                )
                                val rewardDesc = when {
                                    task.rewardAmount <= 0 -> "Unlock Gate Task"
                                    task.rewardType == "WALLET" -> "+₹${task.rewardAmount} Wallet"
                                    else -> "+${task.rewardAmount} Sparks"
                                }
                                val proofDesc = if (task.proofType == "NONE") "Instant" else "${task.proofType} Proof"
                                Text(
                                    text = "$rewardDesc • $proofDesc",
                                    fontSize = 10.sp,
                                    color = NeoTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddProductDialog(
    categories: List<CategoryEntity>,
    tasks: List<TaskEntity> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (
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
    ) -> Unit
) {
    var customProductId by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var badge by remember { mutableStateOf("HOT") }
    var imageUrl by remember { mutableStateOf("") }
    var selectedCatId by remember { mutableStateOf(categories.firstOrNull()?.id ?: "cat_gaming") }
    var originalPriceText by remember { mutableStateOf("500") }
    var sellingPriceText by remember { mutableStateOf("450") }
    var stockCountText by remember { mutableStateOf("0") }
    var promoOfferSelection by remember { mutableStateOf("NONE") }
    var selectedRequiredTaskIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val formattedPreviewUrl = remember(imageUrl) {
        GoogleDriveUtils.formatImageUrl(imageUrl)
    }
    val cloudIdPreview = remember(customProductId) {
        if (customProductId.isBlank()) null else CatalogValidation.sanitizeFirestoreId(customProductId, "prod")
    }
    val selectedCategoryName = categories.find { it.id == selectedCatId }?.name ?: "Gaming"

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = NeoCanvas,
        title = { Text("Add Product with Promo & Task Locks", fontWeight = FontWeight.Black, color = NeoInk) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (validationError != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DangerRed.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                            Text(
                                text = validationError!!,
                                color = DangerRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = customProductId,
                    onValueChange = { customProductId = it; validationError = null },
                    label = { Text("Product ID (optional, auto-generated if empty)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (cloudIdPreview != null) {
                    Text(
                        text = "Cloud ID preview: $cloudIdPreview",
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = NeuBluePrimary
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Product Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_product_title_input")
                )
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it; validationError = null },
                    label = { Text("Brand (e.g. Google Play, Amazon)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_product_brand_input")
                )
                if (categories.isNotEmpty()) {
                    var catExpanded by remember { mutableStateOf(false) }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { catExpanded = true },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Category: $selectedCategoryName", fontSize = 12.sp, color = NeoInk)
                        }
                        DropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = {
                                        selectedCatId = cat.id
                                        catExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; validationError = null },
                    label = { Text("Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = badge,
                    onValueChange = { badge = it; validationError = null },
                    label = { Text("Badge (e.g. HOT, NEW, SALE)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = imageUrl,
                    onValueChange = { imageUrl = it; validationError = null },
                    label = { Text("Product Image URL (Web or Google Drive)") },
                    placeholder = { Text("https://... or Google Drive share link") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_image_url_input")
                )

                if (formattedPreviewUrl.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(NeuInset),
                        contentAlignment = Alignment.Center
                    ) {
                        SubcomposeAsyncImage(
                            model = formattedPreviewUrl,
                            contentDescription = "Product image preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NeuBluePrimary)
                                }
                            },
                            error = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.BrokenImage, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                                    Text("Preview unavailable (check URL)", fontSize = 11.sp, color = DangerRed)
                                }
                            }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = originalPriceText,
                        onValueChange = { originalPriceText = it.filter { ch -> ch.isDigit() }; validationError = null },
                        label = { Text("Original MRP (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sellingPriceText,
                        onValueChange = { sellingPriceText = it.filter { ch -> ch.isDigit() }; validationError = null },
                        label = { Text("Selling Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = stockCountText,
                    onValueChange = { stockCountText = it.filter { ch -> ch.isDigit() }; validationError = null },
                    label = { Text("Initial Stock (auto-syncs when codes uploaded)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                PromoOfferSelectorSection(
                    promoOffer = promoOfferSelection,
                    onPromoOfferChange = { promoOfferSelection = it }
                )

                RequiredTasksLinkSection(
                    tasks = tasks,
                    selectedTaskIds = selectedRequiredTaskIds,
                    onSelectionChange = { selectedRequiredTaskIds = it }
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    val validated = CatalogValidation.validateNewProduct(
                        title = title,
                        categoryId = selectedCatId,
                        brand = brand,
                        description = description,
                        badge = badge,
                        originalPriceText = originalPriceText,
                        sellingPriceText = sellingPriceText,
                        stockCountText = stockCountText,
                        promoOffer = promoOfferSelection,
                        customProductId = customProductId,
                        imageUrl = imageUrl
                    )
                    validated.onFailure { err ->
                        validationError = err.message ?: "Please check product fields."
                    }.onSuccess { input ->
                        validationError = null
                        isSubmitting = true
                        onConfirm(
                            input.title,
                            input.categoryId,
                            input.brand,
                            input.description,
                            input.badge,
                            4.9f,
                            "#1E88E5",
                            "#0D47A1",
                            input.denominationInr,
                            input.sellingPriceInr,
                            input.stockCount,
                            input.promoOffer,
                            if (customProductId.isBlank()) "" else input.productId,
                            input.imageUrl,
                            selectedRequiredTaskIds
                        ) { success ->
                            isSubmitting = false
                            if (!success) {
                                validationError = "Failed to save product. Check admin Google account sign-in or duplicate ID."
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeoOrange),
                modifier = Modifier.testTag("confirm_add_product_button")
            ) {
                Text(if (isSubmitting) "Saving..." else "Add Product", color = Color.White, fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(enabled = !isSubmitting, onClick = onDismiss) { Text("Cancel", color = NeoTextSecondary) }
        }
    )
}

@Composable
fun EditProductDialog(
    product: ProductEntity,
    variants: List<ProductVariantEntity> = emptyList(),
    tasks: List<TaskEntity> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (ProductEntity, promoUpdates: Map<String, String>, onDone: (Boolean) -> Unit) -> Unit
) {
    val productVariants = remember(variants, product.id) {
        variants.filter { it.productId == product.id }.sortedBy { it.denominationInr }
    }
    var title by remember { mutableStateOf(product.title) }
    var brand by remember { mutableStateOf(product.brand) }
    var description by remember { mutableStateOf(product.description) }
    var badge by remember { mutableStateOf(product.badge) }
    var imageUrl by remember { mutableStateOf(product.imageUrl) }
    var selectedRequiredTaskIds by remember { mutableStateOf(product.requiredTaskIds) }
    val promoByVariant = remember(productVariants) {
        mutableStateMapOf<String, String>().apply {
            productVariants.forEach { put(it.id, it.promoOffer) }
        }
    }
    var selectedEditVariantId by remember(productVariants) {
        mutableStateOf(productVariants.firstOrNull()?.id)
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val formattedPreviewUrl = remember(imageUrl) {
        GoogleDriveUtils.formatImageUrl(imageUrl)
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = NeoCanvas,
        title = { Text("Edit Product (${product.id})", fontWeight = FontWeight.Black, color = NeoInk) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (validationError != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DangerRed.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                            Text(
                                text = validationError!!,
                                color = DangerRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it; validationError = null },
                    label = { Text("Brand") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; validationError = null },
                    label = { Text("Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = badge,
                    onValueChange = { badge = it; validationError = null },
                    label = { Text("Badge") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = imageUrl,
                    onValueChange = { imageUrl = it; validationError = null },
                    label = { Text("Product Image URL (Web or Google Drive)") },
                    placeholder = { Text("https://... or Google Drive share link") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_product_image_url_input")
                )
                if (formattedPreviewUrl.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(NeuInset),
                        contentAlignment = Alignment.Center
                    ) {
                        SubcomposeAsyncImage(
                            model = formattedPreviewUrl,
                            contentDescription = "Product image preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NeuBluePrimary)
                                }
                            },
                            error = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.BrokenImage, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                                    Text("Preview unavailable (check URL)", fontSize = 11.sp, color = DangerRed)
                                }
                            }
                        )
                    }
                }

                if (productVariants.isNotEmpty()) {
                    if (productVariants.size > 1) {
                        Text(
                            text = "Select Variant to Edit BOGO Offer:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeoInk
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            productVariants.forEach { v ->
                                val isSel = selectedEditVariantId == v.id
                                PromoPresetChip(
                                    label = "₹${v.denominationInr}",
                                    selected = isSel,
                                    onClick = { selectedEditVariantId = v.id },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    val targetVarId = selectedEditVariantId ?: productVariants.first().id
                    val currentPromo = promoByVariant[targetVarId] ?: "NONE"
                    PromoOfferSelectorSection(
                        promoOffer = currentPromo,
                        onPromoOfferChange = { updatedPromo ->
                            promoByVariant[targetVarId] = updatedPromo
                        }
                    )
                }

                RequiredTasksLinkSection(
                    tasks = tasks,
                    selectedTaskIds = selectedRequiredTaskIds,
                    onSelectionChange = { selectedRequiredTaskIds = it }
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    val cleanTitle = title.trim().take(120)
                    if (cleanTitle.isEmpty()) {
                        validationError = "Product title cannot be empty."
                        return@Button
                    }
                    validationError = null
                    isSubmitting = true
                    val changedPromos = productVariants.mapNotNull { v ->
                        val next = promoByVariant[v.id]
                        if (next != null && next != v.promoOffer) v.id to next else null
                    }.toMap()
                    onConfirm(
                        product.copy(
                            title = cleanTitle,
                            brand = brand.trim().ifBlank { "RedeemHub" }.take(100),
                            description = description.trim().take(1000),
                            badge = badge.trim().ifBlank { "FEATURED" }.take(60),
                            imageUrl = imageUrl.trim().take(2000),
                            requiredTaskIds = selectedRequiredTaskIds
                        ),
                        changedPromos
                    ) { success ->
                        isSubmitting = false
                        if (!success) {
                            validationError = "Could not save changes. Check admin Google account sign-in."
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeoOrange),
                modifier = Modifier.testTag("confirm_edit_product_button")
            ) {
                Text(if (isSubmitting) "Saving..." else "Save Changes", color = Color.White, fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(enabled = !isSubmitting, onClick = onDismiss) { Text("Cancel", color = NeoTextSecondary) }
        }
    )
}
