package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.model.CategoryEntity
import com.example.data.model.HeroBannerEntity
import com.example.data.model.LeaderboardProfile
import com.example.data.model.ProductEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.TaskEntity
import com.example.data.model.UserEntity
import com.example.data.model.calculateLeaderboardScore
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.GoogleDriveUtils
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    user: UserEntity?,
    banners: List<HeroBannerEntity>,
    carouselIntervalSeconds: Int = 4,
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    variants: List<ProductVariantEntity>,
    stockCounts: Map<String, Int> = emptyMap(),
    leaderboardProfiles: List<LeaderboardProfile> = emptyList(),
    selectedCategory: String?,
    searchQuery: String,
    onCategorySelected: (String?) -> Unit,
    onSearchChanged: (String) -> Unit,
    onProductClick: (ProductEntity) -> Unit,
    onAddToCart: (ProductEntity, ProductVariantEntity) -> Unit = { _, _ -> },
    tasks: List<TaskEntity> = emptyList(),
    approvedTaskIds: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val activeBanners = remember(banners) {
        banners.filter { it.isActive }.sortedBy { it.sortOrder }
    }

    var currentBannerIndex by remember { mutableIntStateOf(0) }

    // Auto-advance banner carousel every carouselIntervalSeconds
    LaunchedEffect(activeBanners.size, carouselIntervalSeconds) {
        if (activeBanners.size > 1) {
            while (true) {
                delay(carouselIntervalSeconds * 1000L)
                currentBannerIndex = (currentBannerIndex + 1) % activeBanners.size
            }
        }
    }

    val greetingWish = remember {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..21 -> "Good Evening"
            else -> "Good Night"
        }
    }
    val displayName = user?.name?.ifBlank { "Member" } ?: "Member"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Personalized Neo-Brutalist Greeting Header
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$greetingWish, $displayName! ✨",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        color = NeoInk
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Instant voucher codes • Delivery under 15 mins",
                        fontSize = 12.sp,
                        color = NeoTextSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = NeoYellow,
                    border = androidx.compose.foundation.BorderStroke(2.dp, NeoBorder)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Sparks",
                            tint = NeoOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${user?.sparks ?: 0} ⚡",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = NeoInk
                        )
                    }
                }
            }
        }

        // Quick Actions Dock (UX booster: 1-tap navigation to key actions)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple("Instant Codes", Icons.Default.FlashOn, NeoYellow),
                    Triple("Safe Delivery", Icons.Default.Security, NeoGreenLight),
                    Triple("Direct UPI", Icons.Default.QrCode, NeoCyanLight),
                    Triple("Sparks Perks", Icons.Default.Star, NeoPurpleLight)
                ).forEach { (label, icon, bg) ->
                    NeuSurface(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 2.dp),
                        shape = RoundedCornerShape(10.dp),
                        cornerRadius = 10.dp,
                        elevation = 2.5.dp,
                        containerColor = bg,
                        borderWidth = 1.5.dp
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = NeoInk,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = NeoInk,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Hero Promotional Carousel in Neo-Brutalist frame
        if (activeBanners.isNotEmpty()) {
            item {
                val banner = activeBanners[currentBannerIndex.coerceIn(0, activeBanners.size - 1)]
                val formattedUrl = remember(banner.imageUrl) {
                    GoogleDriveUtils.formatImageUrl(banner.imageUrl)
                }

                NeuSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp),
                    cornerRadius = 14.dp,
                    shape = RoundedCornerShape(14.dp),
                    elevation = 4.dp
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Crossfade(
                            targetState = banner,
                            label = "banner_crossfade"
                        ) { targetBanner ->
                            val targetUrl = remember(targetBanner.imageUrl) {
                                GoogleDriveUtils.formatImageUrl(targetBanner.imageUrl)
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                if (targetUrl.isNotBlank()) {
                                    SubcomposeAsyncImage(
                                        model = targetUrl,
                                        contentDescription = targetBanner.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(14.dp)),
                                        loading = {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(NeoOrange),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                                            }
                                        },
                                        error = {
                                            Image(
                                                painter = painterResource(id = R.drawable.img_hero_banner),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(14.dp))
                                            )
                                        }
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_hero_banner),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                }

                                // Dark gradient overlay for text readability
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color(0xFF0F172A).copy(alpha = 0.90f))
                                            )
                                        )
                                        .padding(16.dp),
                                    contentAlignment = Alignment.BottomStart
                                ) {
                                    Column {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = NeoYellow,
                                            border = androidx.compose.foundation.BorderStroke(1.5.dp, NeoBorder)
                                        ) {
                                            Text(
                                                text = targetBanner.badge,
                                                color = NeoInk,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = targetBanner.title,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                        Text(
                                            text = targetBanner.subtitle,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }

                        // Carousel Indicators Dots at bottom right
                        if (activeBanners.size > 1) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                activeBanners.forEachIndexed { idx, _ ->
                                    val isSelected = idx == currentBannerIndex
                                    Box(
                                        modifier = Modifier
                                            .height(6.dp)
                                            .width(if (isSelected) 18.dp else 6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (isSelected) NeoYellow else Color.White.copy(alpha = 0.5f))
                                            .clickable { currentBannerIndex = idx }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Trust Badges Strip (Neo-Brutalist Sticker Cards)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    Triple(Icons.Default.Schedule, "Under 15 Mins", NeoYellow),
                    Triple(Icons.Default.Security, "AES-256 Safe", NeoGreenLight),
                    Triple(Icons.Default.QrCode, "Direct UPI", NeoCyanLight)
                ).forEach { (icon, label, bgColor) ->
                    NeuSurface(
                        modifier = Modifier.weight(1f),
                        cornerRadius = 10.dp,
                        shape = RoundedCornerShape(10.dp),
                        elevation = 3.dp,
                        containerColor = bgColor
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = NeoInk,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = NeoInk
                            )
                        }
                    }
                }
            }
        }

        // Top Performers Leaderboard Widget (Combined Sparks + Tasks Completed)
        item {
            TopPerformersLeaderboardCard(
                profiles = leaderboardProfiles,
                currentUser = user
            )
        }

        // Search Bar (Recessed Grooved Neumorphic Input)
        item {
            NeuTextField(
                value = searchQuery,
                onValueChange = onSearchChanged,
                placeholder = "Search gift cards, games, shopping...",
                leadingIcon = Icons.Default.Search,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChanged("") }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear Search",
                                tint = NeuTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("search_input")
            )
        }

        // Category Filter Row (shown when catalog has products or a filter is active)
        if (products.isNotEmpty() || selectedCategory != null || searchQuery.isNotBlank()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        val isAllSelected = selectedCategory == null
                        NeuPillButton(
                            onClick = { onCategorySelected(null) },
                            label = "All Brands",
                            isSelected = isAllSelected,
                            icon = Icons.Default.Category
                        )
                    }

                    items(categories) { cat ->
                        val isSelected = selectedCategory == cat.id
                        NeuPillButton(
                            onClick = { onCategorySelected(cat.id) },
                            label = cat.name,
                            isSelected = isSelected,
                            icon = if (isSelected) Icons.Default.CheckCircle else null
                        )
                    }
                }
            }
        }

        // Products Catalog
        if (products.isEmpty()) {
            val isFiltered = searchQuery.isNotBlank() || selectedCategory != null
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
            items(products, key = { it.id }) { product ->
                val productVariants = variants.filter { it.productId == product.id }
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

        item {
            Spacer(modifier = Modifier.height(60.dp))
        }
    }
}

@Composable
private fun TopPerformersLeaderboardCard(
    profiles: List<LeaderboardProfile>,
    currentUser: UserEntity?
) {
    val sortedProfiles = remember(profiles, currentUser) {
        val baseList = if (currentUser != null && profiles.none { it.userId == currentUser.id }) {
            profiles + LeaderboardProfile(
                userId = currentUser.id,
                displayName = currentUser.name.ifBlank { currentUser.email.substringBefore("@") },
                sparks = currentUser.sparks,
                tasksCompletedCount = currentUser.tasksCompletedCount,
                combinedScore = calculateLeaderboardScore(currentUser.sparks, currentUser.tasksCompletedCount)
            )
        } else {
            profiles
        }
        baseList.sortedWith(
            compareByDescending<LeaderboardProfile> { it.combinedScore }
                .thenByDescending { it.tasksCompletedCount }
                .thenByDescending { it.sparks }
        )
    }

    val topFive = remember(sortedProfiles) { sortedProfiles.take(5) }
    val currentUserRank = remember(sortedProfiles, currentUser) {
        currentUser?.let { u ->
            sortedProfiles.indexOfFirst { it.userId == u.id }.takeIf { it >= 0 }?.plus(1)
        }
    }
    var showAll by remember { mutableStateOf(false) }
    val displayed = if (showAll) sortedProfiles.take(10) else topFive

    NeuSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("top_performers_widget"),
        cornerRadius = 22.dp,
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFF8E1)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Top Performers",
                            tint = AmberGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Top Performers",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = NeuTextPrimary
                        )
                        Text(
                            text = "Ranked by Sparks + Completed Tasks",
                            fontSize = 11.sp,
                            color = NeuTextSecondary
                        )
                    }
                }

                if (sortedProfiles.size > 5) {
                    TextButton(
                        onClick = { showAll = !showAll },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("top_performers_toggle")
                    ) {
                        Text(
                            text = if (showAll) "Top 5" else "View Top 10",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuBluePrimary
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFE3F2FD)
                    ) {
                        Text(
                            text = "1 Task = 100 pts",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuBluePrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (displayed.isEmpty()) {
                NeuInsetSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 14.dp,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Leaderboard warming up",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuTextPrimary
                        )
                        Text(
                            text = "Complete daily tasks and earn Sparks to claim #1.",
                            fontSize = 11.sp,
                            color = NeuTextSecondary
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    displayed.forEachIndexed { index, entry ->
                        val rank = index + 1
                        val isMe = currentUser != null && entry.userId == currentUser.id
                        val rankBg = when (rank) {
                            1 -> Color(0xFFFFF3CD)
                            2 -> Color(0xFFE2E8F0)
                            3 -> Color(0xFFFFE4D6)
                            else -> Color(0xFFE3F2FD)
                        }
                        val rankColor = when (rank) {
                            1 -> Color(0xFFB45309)
                            2 -> Color(0xFF475569)
                            3 -> Color(0xFF9A3412)
                            else -> NeuBluePrimary
                        }

                        NeuInsetSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("leaderboard_row_$rank"),
                            cornerRadius = 14.dp,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isMe) NeuBluePrimary.copy(alpha = 0.08f) else Color.Transparent)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(rankBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "#$rank",
                                        fontSize = 11.sp,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = rankColor
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = entry.displayName.ifBlank { "Member" },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuTextPrimary,
                                            maxLines = 1
                                        )
                                        if (isMe) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = NeuBluePrimary
                                            ) {
                                                Text(
                                                    text = "YOU",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "⚡ ${entry.sparks} Sparks",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFB45309)
                                        )
                                        Text(
                                            text = "✓ ${entry.tasksCompletedCount} Tasks",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EmeraldGreen
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = NeuSurface
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "${entry.combinedScore}",
                                            fontSize = 13.sp,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = NeuBluePrimary
                                        )
                                        Text(
                                            text = "SCORE",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (currentUser != null && currentUserRank != null && currentUserRank > displayed.size) {
                    val myScore = calculateLeaderboardScore(currentUser.sparks, currentUser.tasksCompletedCount)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NeuBluePrimary.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Your Standing: Rank #$currentUserRank",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeuBluePrimary
                            )
                            Text(
                                text = "⚡ ${currentUser.sparks} • ✓ ${currentUser.tasksCompletedCount} • $myScore pts",
                                fontSize = 10.sp,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = NeuTextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
