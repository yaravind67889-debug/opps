package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.firebase.AuthManager
import com.example.notifications.AdminAlertNotifier
import com.example.notifications.AdminAlertPollJobService
import com.example.notifications.UserNotificationNotifier
import com.example.notifications.UserNotificationPollJobService
import com.example.ui.components.*
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.RedeemHubViewModel
import com.google.firebase.auth.FirebaseUser
import androidx.core.util.Consumer

enum class Screen {
    STORE,
    ORDERS,
    VAULT,
    ARENA,
    DASHBOARD,
    ADMIN
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }
        runCatching { AuthManager.initListener(applicationContext) }
        setContent {
            RedeemHubTheme {
                val firebaseUser by AuthManager.currentUser.collectAsStateWithLifecycle()

                // STRICT AUTH GATE:
                // Feature ViewModels and screens open ONLY after successful Google Sign-In.
                val activeUser = firebaseUser
                if (activeUser == null) {
                    AuthScreen(
                        onAuthSuccess = { /* AuthStateListener updates firebaseUser automatically */ }
                    )
                } else {
                    val uid = activeUser.uid
                    key(uid) {
                        val vm: RedeemHubViewModel = viewModel(key = uid)
                        LaunchedEffect(uid) {
                            vm.syncUserProfile(
                                activeUser.displayName ?: "",
                                activeUser.email ?: ""
                            )
                        }
                        RedeemHubApp(vm = vm, firebaseUser = activeUser)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RedeemHubApp(
    vm: RedeemHubViewModel,
    firebaseUser: FirebaseUser
) {
    val context = LocalContext.current
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    val scope = rememberCoroutineScope()

    // Role verification: Admin panel can be accessed ONLY for authorized admin emails
    val isAdmin = AuthManager.isAdminEmail(firebaseUser.email)
    val isPrimaryAlertAdmin = AuthManager.isPrimaryAlertAdminEmail(firebaseUser.email)

    var currentScreen by remember { mutableStateOf(Screen.STORE) }
    var showCartScreen by remember { mutableStateOf(false) }
    var adminUnlocked by remember { mutableStateOf(false) }
    var requestedAdminTab by remember { mutableStateOf<String?>(null) }
    var requestedArenaTab by remember { mutableStateOf<String?>(null) }
    var hasNotificationPermission by remember(context) {
        mutableStateOf(UserNotificationNotifier.isPermissionGranted(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || UserNotificationNotifier.isPermissionGranted(context)
        if (granted) {
            UserNotificationNotifier.ensureNotificationChannel(context)
            if (isPrimaryAlertAdmin) {
                AdminAlertNotifier.ensureNotificationChannel(context)
                vm.replayUnreadAdminAlerts(context)
            }
        }
    }

    val requestAdminNotificationPermission = remember(isPrimaryAlertAdmin) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                try {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } catch (_: Exception) {}
            }
        }
    }

    // Initialize notification channels, background job schedulers, and permission request
    LaunchedEffect(firebaseUser.uid, isPrimaryAlertAdmin) {
        try {
            UserNotificationNotifier.ensureNotificationChannel(context)
            UserNotificationPollJobService.scheduleForUser(context, firebaseUser.uid)
            hasNotificationPermission = UserNotificationNotifier.isPermissionGranted(context)
            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (isPrimaryAlertAdmin) {
                AdminAlertNotifier.ensureNotificationChannel(context)
                AdminAlertPollJobService.scheduleIfPrimaryAdmin(context, firebaseUser.email)
            } else {
                AdminAlertPollJobService.cancelSchedule(context)
            }
        } catch (_: Exception) {}
    }

    // Listen for notification tap deep-link extras (initial launch + singleTop onNewIntent)
    DisposableEffect(context, isPrimaryAlertAdmin) {
        val activity = context as? ComponentActivity
        val handleIntent: (Intent?) -> Unit = { intent ->
            try {
                val tabExtra = intent?.getStringExtra(AdminAlertNotifier.EXTRA_ADMIN_TAB)
                if (!tabExtra.isNullOrBlank() && isPrimaryAlertAdmin) {
                    requestedAdminTab = tabExtra
                    intent.removeExtra(AdminAlertNotifier.EXTRA_ADMIN_TAB)
                }
                val openVault = intent?.getBooleanExtra(UserNotificationNotifier.EXTRA_OPEN_VAULT, false) ?: false
                if (openVault) {
                    currentScreen = Screen.VAULT
                    intent?.removeExtra(UserNotificationNotifier.EXTRA_OPEN_VAULT)
                }
                val openArenaTasks = intent?.getBooleanExtra(UserNotificationNotifier.EXTRA_OPEN_ARENA_TASKS, false) ?: false
                if (openArenaTasks) {
                    requestedArenaTab = "TASKS"
                    currentScreen = Screen.ARENA
                    intent?.removeExtra(UserNotificationNotifier.EXTRA_OPEN_ARENA_TASKS)
                }
            } catch (_: Exception) {}
        }
        handleIntent(activity?.intent)
        val consumer = Consumer<Intent> { newIntent -> handleIntent(newIntent) }
        activity?.addOnNewIntentListener(consumer)
        onDispose {
            activity?.removeOnNewIntentListener(consumer)
        }
    }

    // Enforce admin permission for ADMIN screen via password unlock AND verified admin Google account
    LaunchedEffect(currentScreen, adminUnlocked, isAdmin) {
        if (currentScreen == Screen.ADMIN && !(adminUnlocked && isAdmin)) {
            currentScreen = Screen.STORE
        }
    }

    // Collect UI state
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val adminSparksMaxDiscountPercent by vm.adminSparksMaxDiscountPercent.collectAsStateWithLifecycle()
    val activeHeroBanners by vm.activeHeroBanners.collectAsStateWithLifecycle()
    val allHeroBanners by vm.allHeroBanners.collectAsStateWithLifecycle()
    val carouselIntervalSeconds by vm.carouselIntervalSeconds.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val selectedCategory by vm.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    val variants by vm.variants.collectAsStateWithLifecycle()
    val cartItems by vm.cartItems.collectAsStateWithLifecycle()
    val cartTotalInr by vm.cartTotalInr.collectAsStateWithLifecycle()
    val userOrders by vm.userOrders.collectAsStateWithLifecycle()
    val allOrders by vm.allOrders.collectAsStateWithLifecycle()
    val allInventoryCodes by vm.allInventoryCodes.collectAsStateWithLifecycle()
    val allUpiAccounts by vm.allUpiAccounts.collectAsStateWithLifecycle()
    val walletTransactions by vm.walletTransactions.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val adminAlerts by vm.adminAlerts.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val allTournaments by vm.allTournaments.collectAsStateWithLifecycle()
    val allTaskSubmissions by vm.allTaskSubmissions.collectAsStateWithLifecycle()
    val approvedTaskIds by vm.approvedTaskIdsForCurrentUser.collectAsStateWithLifecycle()
    val pendingTaskIds by vm.pendingTaskIdsForCurrentUser.collectAsStateWithLifecycle()
    val isSpeedArenaPaused by vm.isSpeedArenaPaused.collectAsStateWithLifecycle()
    val isReactionGamePaused by vm.isReactionGamePaused.collectAsStateWithLifecycle()
    val isMathGamePaused by vm.isMathGamePaused.collectAsStateWithLifecycle()
    val reactionLeaderboard by vm.reactionLeaderboard.collectAsStateWithLifecycle()
    val mathLeaderboard by vm.mathLeaderboard.collectAsStateWithLifecycle()
    val reactionState by vm.reactionState.collectAsStateWithLifecycle()
    val isMathRunning by vm.isMathGameRunning.collectAsStateWithLifecycle()
    val mathTimeLeft by vm.mathTimeLeftSeconds.collectAsStateWithLifecycle()
    val mathScore by vm.mathScore.collectAsStateWithLifecycle()
    val mathStreak by vm.mathStreak.collectAsStateWithLifecycle()
    val currentMathQuestion by vm.currentMathQuestion.collectAsStateWithLifecycle()
    val activeCheckoutOrder by vm.activeCheckoutOrder.collectAsStateWithLifecycle()
    val activeVaultOrder by vm.activeVaultOrder.collectAsStateWithLifecycle()
    val selectedProduct by vm.selectedProduct.collectAsStateWithLifecycle()
    val currentTime by vm.currentTimestamp.collectAsStateWithLifecycle()
    val stockCounts by vm.stockCountsPerVariant.collectAsStateWithLifecycle()
    val codeAnalytics by vm.codeAnalytics.collectAsStateWithLifecycle()
    val allUsers by vm.allUsers.collectAsStateWithLifecycle()
    val leaderboardProfiles by vm.leaderboardProfiles.collectAsStateWithLifecycle()
    val uiMessage by vm.uiMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiMessage) {
        uiMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearMessage()
        }
    }

    // Real-time user push notifications (triggered when an order is approved or admin sends a campaign)
    LaunchedEffect(notifications) {
        try {
            notifications.filter { !it.isRead }.forEach { notif ->
                if (UserNotificationNotifier.shouldDispatchToUser(notif)) {
                    UserNotificationNotifier.dispatchUserNotification(context, notif)
                }
            }
        } catch (_: Exception) {}
    }

    // Back handler
    BackHandler(enabled = currentScreen != Screen.STORE) {
        currentScreen = Screen.STORE
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = NeuBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NeuSurface(
                                modifier = Modifier.size(40.dp),
                                cornerRadius = 10.dp,
                                shape = RoundedCornerShape(10.dp),
                                elevation = 3.dp,
                                containerColor = NeoYellow
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    androidx.compose.foundation.Image(
                                        painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_app_logo),
                                        contentDescription = "Logo",
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                val userName = currentUser?.name?.ifBlank { "Member" } ?: "Member"
                                Text(
                                    text = "RedeemHub",
                                    fontSize = 11.sp,
                                    color = NeoOrange,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.5.sp
                                )
                                Text(
                                    text = userName,
                                    fontSize = 15.sp,
                                    color = NeoInk,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        var showAdminPasswordDialog by remember { mutableStateOf(false) }
                        var showNotificationsDialog by remember { mutableStateOf(false) }
                        val unreadNotifCount = remember(notifications) { notifications.count { !it.isRead } }

                        // Wallet Quick Pill
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.5.dp, NeoBorder, RoundedCornerShape(8.dp))
                                .clickable { currentScreen = Screen.DASHBOARD }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            color = NeoGreenLight
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "₹${currentUser?.walletBalanceInr ?: 0}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = NeoInk
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "⚡${currentUser?.sparks ?: 0}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = NeoOrange
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Notification Bell Icon beside Cart in top-right corner
                        NeuSurface(
                            modifier = Modifier
                                .size(38.dp)
                                .clickable { showNotificationsDialog = true }
                                .testTag("notifications_icon_button"),
                            cornerRadius = 8.dp,
                            shape = RoundedCornerShape(8.dp),
                            elevation = 2.dp,
                            containerColor = if (unreadNotifCount > 0) NeoYellow else NeoSurfaceWhite
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                BadgedBox(
                                    badge = {
                                        if (unreadNotifCount > 0) {
                                            Badge(
                                                containerColor = NeoRed,
                                                contentColor = Color.White
                                            ) {
                                                Text(
                                                    text = if (unreadNotifCount > 9) "9+" else "$unreadNotifCount",
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (unreadNotifCount > 0) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                                        contentDescription = "Notifications",
                                        tint = NeoInk,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))

                        // Cart Icon with Badge (Tap = Cart, 10s Hold = Admin Password Prompt)
                        NeuSurface(
                            modifier = Modifier
                                .size(38.dp)
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        var releasedOrCancelled = false
                                        val upEvent = withTimeoutOrNull(10_000L) {
                                            val up = waitForUpOrCancellation()
                                            releasedOrCancelled = true
                                            up
                                        }
                                        if (!releasedOrCancelled) {
                                            showAdminPasswordDialog = true
                                            waitForUpOrCancellation()
                                        } else if (upEvent != null) {
                                            showCartScreen = true
                                        }
                                    }
                                }
                                .testTag("cart_icon_button"),
                            cornerRadius = 8.dp,
                            shape = RoundedCornerShape(8.dp),
                            elevation = 2.dp,
                            containerColor = NeoSurfaceWhite
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                BadgedBox(
                                    badge = {
                                        if (cartItems.isNotEmpty()) {
                                            Badge(
                                                containerColor = NeoOrange,
                                                contentColor = Color.White
                                            ) {
                                                Text(
                                                    text = "${cartItems.sumOf { it.quantity }}",
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ShoppingCart,
                                        contentDescription = "Cart",
                                        tint = NeoInk,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))

                        if (showNotificationsDialog) {
                            AlertDialog(
                                onDismissRequest = { showNotificationsDialog = false },
                                containerColor = NeuBackground,
                                title = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Notifications ($unreadNotifCount new)",
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NeuTextPrimary
                                        )
                                        if (unreadNotifCount > 0) {
                                            TextButton(onClick = { vm.markNotificationsRead() }) {
                                                Text("Mark Read", color = NeuBluePrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                },
                                text = {
                                    if (notifications.isEmpty()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Notifications,
                                                contentDescription = null,
                                                tint = NeuTextSecondary,
                                                modifier = Modifier.size(36.dp)
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = "No notifications yet",
                                                fontSize = 13.sp,
                                                color = NeuTextSecondary
                                            )
                                        }
                                    } else {
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 360.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            items(notifications) { notif ->
                                                NeuSurface(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = RoundedCornerShape(14.dp),
                                                    cornerRadius = 14.dp
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalAlignment = Alignment.Top
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(32.dp)
                                                                .clip(CircleShape)
                                                                .background(if (!notif.isRead) Color(0xFFE3F2FD) else Color(0xFFECEFF1)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = if (!notif.isRead) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                                                contentDescription = null,
                                                                tint = if (!notif.isRead) NeuBluePrimary else NeuTextSecondary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = notif.title,
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = NeuTextPrimary
                                                            )
                                                            Spacer(modifier = Modifier.height(2.dp))
                                                            Text(
                                                                text = notif.message,
                                                                fontSize = 11.sp,
                                                                color = NeuTextSecondary,
                                                                lineHeight = 15.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = { showNotificationsDialog = false }) {
                                        Text("Close", color = NeuBluePrimary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            )
                        }

                        LaunchedEffect(requestedAdminTab, adminUnlocked, isPrimaryAlertAdmin) {
                            if (requestedAdminTab != null && isPrimaryAlertAdmin) {
                                if (adminUnlocked) {
                                    currentScreen = Screen.ADMIN
                                } else {
                                    showAdminPasswordDialog = true
                                }
                            }
                        }

                        if (showAdminPasswordDialog) {
                            var pwdInput by remember { mutableStateOf("") }
                            var pwdError by remember { mutableStateOf<String?>(null) }
                            AlertDialog(
                                onDismissRequest = { showAdminPasswordDialog = false },
                                title = { Text("Admin Panel Authentication", fontWeight = FontWeight.Bold) },
                                text = {
                                    Column {
                                        Text("Enter administrator password to access the admin console.", fontSize = 13.sp, color = NeuTextSecondary)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        OutlinedTextField(
                                            value = pwdInput,
                                            onValueChange = { pwdInput = it; pwdError = null },
                                            label = { Text("Admin Password") },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                            modifier = Modifier.fillMaxWidth().testTag("admin_password_input")
                                        )
                                        pwdError?.let { err ->
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(text = err, color = DangerRed, fontSize = 12.sp)
                                        }
                                    }
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            when {
                                                !isAdmin -> {
                                                    pwdError = "Signed-in email '${firebaseUser.email ?: "unknown"}' is not an authorized admin account."
                                                }
                                                pwdInput == "Wow@14325678890" -> {
                                                    showAdminPasswordDialog = false
                                                    adminUnlocked = true
                                                    currentScreen = Screen.ADMIN
                                                    vm.showMessage("Admin Access Granted")
                                                }
                                                else -> {
                                                    pwdError = "Incorrect admin password"
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("admin_login_button")
                                    ) {
                                        Text("Unlock Admin")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showAdminPasswordDialog = false }) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = NeuBackground
                    )
                )
            },
            bottomBar = {
                val profileScreen = Screen.DASHBOARD
                val profileLabel = "Profile"
                val profileIcon = Icons.Default.AccountCircle

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NeoCanvas)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 14.dp,
                        shape = RoundedCornerShape(14.dp),
                        elevation = 4.dp,
                        containerColor = NeoSurfaceWhite
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NeuSquircleIconButton(
                                icon = Icons.Default.Storefront,
                                label = "Store",
                                isSelected = currentScreen == Screen.STORE,
                                onClick = { currentScreen = Screen.STORE },
                                modifier = Modifier.testTag("nav_store")
                            )

                            NeuSquircleIconButton(
                                icon = Icons.Default.ReceiptLong,
                                label = "Orders",
                                isSelected = currentScreen == Screen.ORDERS,
                                onClick = { currentScreen = Screen.ORDERS },
                                modifier = Modifier.testTag("nav_orders")
                            )

                            NeuSquircleIconButton(
                                icon = Icons.Default.LockReset,
                                label = "Vault",
                                isSelected = currentScreen == Screen.VAULT,
                                onClick = { currentScreen = Screen.VAULT },
                                modifier = Modifier.testTag("nav_vault")
                            )

                            NeuSquircleIconButton(
                                icon = Icons.Default.SportsEsports,
                                label = "Arena",
                                isSelected = currentScreen == Screen.ARENA,
                                onClick = { currentScreen = Screen.ARENA },
                                modifier = Modifier.testTag("nav_arena")
                            )

                            NeuSquircleIconButton(
                                icon = profileIcon,
                                label = profileLabel,
                                isSelected = currentScreen == Screen.DASHBOARD || currentScreen == Screen.ADMIN,
                                onClick = { currentScreen = profileScreen },
                                modifier = Modifier.testTag("nav_profile")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                Screen.STORE -> HomeScreen(
                    user = currentUser,
                    banners = activeHeroBanners,
                    carouselIntervalSeconds = carouselIntervalSeconds,
                    products = products,
                    categories = categories,
                    variants = variants,
                    stockCounts = stockCounts,
                    leaderboardProfiles = leaderboardProfiles,
                    selectedCategory = selectedCategory,
                    searchQuery = searchQuery,
                    onCategorySelected = { vm.selectCategory(it) },
                    onSearchChanged = { vm.setSearchQuery(it) },
                    onProductClick = { vm.openProductDetails(it) },
                    onAddToCart = { prod, variant -> vm.addToCart(prod, variant) },
                    tasks = tasks,
                    approvedTaskIds = approvedTaskIds
                )
                Screen.ORDERS -> OrdersScreen(
                    orders = userOrders,
                    currentTime = currentTime,
                    currentUserEmail = currentUser?.email ?: firebaseUser.email ?: "",
                    onOpenCheckout = { vm.openCheckoutOrder(it) },
                    onOpenVault = { vm.openVaultOrder(it) }
                )
                Screen.VAULT -> VaultScreen(
                    orders = userOrders,
                    currentUserEmail = currentUser?.email ?: firebaseUser.email ?: "",
                    inventoryCodes = allInventoryCodes,
                    products = products,
                    categories = categories,
                    variants = variants,
                    stockCounts = stockCounts,
                    analytics = codeAnalytics,
                    isAdmin = adminUnlocked && isAdmin,
                    tasks = tasks,
                    approvedTaskIds = approvedTaskIds,
                    onOpenRevealOrder = { vm.openVaultOrder(it) },
                    onProductClick = { vm.openProductDetails(it) },
                    onAddToCart = { prod, variant -> vm.addToCart(prod, variant) },
                    onAddNewProduct = { title, catId, brand, desc, badge, rating, startC, endC, orig, sell, stock, promo, customId, imageUrl, requiredTaskIds, onDone ->
                        vm.addNewProduct(title, catId, brand, desc, badge, rating, startC, endC, orig, sell, stock, promo, customId, imageUrl, requiredTaskIds, onDone)
                    },
                    onUpdateProduct = { updated, promoUpdates, onDone -> vm.updateProduct(updated, promoUpdates, onDone) },
                    onDeleteProduct = { vm.deleteProduct(it) },
                    onToggleProductStatus = { vm.toggleProductActive(it) },
                    onAddCodesByProductId = { prodId, varId, rawCodes, exp, onDone ->
                        vm.addCodesByProductId(prodId, varId, rawCodes, exp, onDone)
                    },
                    onRevokeCode = { vm.revokeCode(it) },
                    onBulkRevokeCodes = { vm.bulkRevokeCodes(it) },
                    onBulkUpdateExpiry = { ids, exp -> vm.bulkUpdateExpiry(ids, exp) },
                    onDeleteCode = { vm.deleteCode(it) }
                )
                Screen.ARENA -> SpeedArenaScreen(
                    reactionState = reactionState,
                    isMathGameRunning = isMathRunning,
                    mathTimeLeft = mathTimeLeft,
                    mathScore = mathScore,
                    mathStreak = mathStreak,
                    currentMathQuestion = currentMathQuestion,
                    reactionLeaderboard = reactionLeaderboard,
                    mathLeaderboard = mathLeaderboard,
                    tasks = tasks,
                    tournaments = allTournaments,
                    taskSubmissions = allTaskSubmissions,
                    currentUserId = currentUser?.id ?: firebaseUser.uid,
                    requestedArenaTab = requestedArenaTab,
                    onConsumeRequestedArenaTab = { requestedArenaTab = null },
                    isSpeedArenaPaused = isSpeedArenaPaused,
                    isReactionGamePaused = isReactionGamePaused,
                    isMathGamePaused = isMathGamePaused,
                    onStartReaction = { vm.startReactionGame() },
                    onReactionTap = { vm.onReactionScreenTapped() },
                    onStartMath = { vm.startMathGame() },
                    onAnswerMath = { vm.answerMathQuestion(it) },
                    onCompleteTask = { vm.completeTask(it) },
                    onSubmitTaskProof = { taskId, title, proof, pType, rType, rAmount, hint ->
                        vm.submitTaskProof(taskId, title, proof, pType, rType, rAmount, hint)
                    },
                    onRegisterTournament = { vm.registerForTournament(it) }
                )
                Screen.DASHBOARD -> DashboardScreen(
                    user = currentUser,
                    transactions = walletTransactions,
                    orders = userOrders,
                    firebaseUser = firebaseUser,
                    isAdminUnlocked = adminUnlocked,
                    onToggleRole = {
                        if (adminUnlocked && isAdmin) {
                            vm.toggleRole()
                            currentScreen = Screen.ADMIN
                        }
                    },
                    onTopUp = { vm.topUpWallet(it) },
                    onOpenCheckout = { vm.openCheckoutOrder(it) },
                    onSignOut = {
                        AuthManager.signOut(credentialManager, scope) {
                            vm.showMessage("Signed out successfully")
                        }
                    }
                )
                Screen.ADMIN -> {
                    if (adminUnlocked && isAdmin) {
                        AdminScreen(
                            orders = allOrders,
                            inventoryCodes = allInventoryCodes,
                            upiAccounts = allUpiAccounts,
                            variants = variants,
                            users = allUsers,
                            products = products,
                            categories = categories,
                            banners = allHeroBanners,
                            stockCounts = stockCounts,
                            carouselIntervalSeconds = carouselIntervalSeconds,
                            sparksMaxDiscountPercent = adminSparksMaxDiscountPercent,
                            onSetCarouselInterval = { vm.setCarouselInterval(it) },
                            onAddBanner = { t, s, b, u, onDone -> vm.addHeroBanner(t, s, b, u, onComplete = onDone) },
                            onToggleBannerActive = { vm.toggleBannerActive(it) },
                            onDeleteBanner = { vm.deleteHeroBanner(it) },
                            onSetSparksMaxDiscountPercent = { vm.setAdminSparksMaxDiscountPercent(it) },
                            onApproveOrder = { vm.adminApproveOrder(it) },
                            onCancelOrder = { id, reason -> vm.adminCancelOrder(id, reason) },
                            onTriggerCron = { vm.triggerCronNow() },
                            onImportCodes = { vId, text, exp, onDone -> vm.importCodes(vId, text, exp) { onDone() } },
                            onAddCodesByProductId = { prodId, varId, rawCodes, exp, onDone ->
                                vm.addCodesByProductId(prodId, varId, rawCodes, exp, onDone)
                            },
                            onGenerateStock = { vId, cnt, pfx, exp -> vm.generateStock(vId, cnt, pfx, exp) },
                            onAddUpiAccount = { n, v, b, onDone -> vm.addUpiAccount(n, v, b, onDone) },
                            onToggleUpiStatus = { vm.toggleUpiStatus(it) },
                            onExportJson = { vm.exportDatabaseJson() },
                            onAddNewProduct = { title, catId, brand, desc, badge, rating, startC, endC, orig, sell, stock, promo, customId, imageUrl, requiredTaskIds, onDone ->
                                vm.addNewProduct(title, catId, brand, desc, badge, rating, startC, endC, orig, sell, stock, promo, customId, imageUrl, requiredTaskIds, onDone)
                            },
                            onUpdateProduct = { updated, promoUpdates, onDone -> vm.updateProduct(updated, promoUpdates, onDone) },
                            onDeleteUser = { vm.deleteUser(it) },
                            onDeleteAllNonAdminUsers = { vm.deleteAllNonAdminUsers() },
                            onDeleteProduct = { vm.deleteProduct(it) },
                            onDeleteVariant = { vm.deleteVariant(it) },
                            onDeleteAllProducts = { vm.deleteAllProducts() },
                            onDeleteCode = { vm.deleteCode(it) },
                            onDeleteCodesByStatus = { vm.deleteCodesByStatus(it) },
                            onDeleteAllCodes = { vm.deleteAllCodes() },
                            onDeleteOrder = { vm.deleteOrder(it) },
                            onDeleteOrdersByStatus = { vm.deleteOrdersByStatus(it) },
                            onDeleteAllOrders = { vm.deleteAllOrders() },
                            onDeleteUpiAccount = { vm.deleteUpiAccount(it) },
                            onDeleteAllUpiAccounts = { vm.deleteAllUpiAccounts() },
                            onDeleteAllTasks = { vm.deleteAllTasks() },
                            onDeleteAllTournaments = { vm.deleteAllTournaments() },
                            onDeleteAllHeroBanners = { vm.deleteAllHeroBanners() },
                            onPurgeAllDatabase = { vm.purgeAllDatabaseCollections() },
                            onSendCampaign = { title, message, targetEmail, onDone ->
                                vm.adminSendCampaignNotification(title, message, targetEmail, onDone)
                            },
                            tournaments = allTournaments,
                            tasks = tasks,
                            taskSubmissions = allTaskSubmissions,
                            isSpeedArenaPaused = isSpeedArenaPaused,
                            isReactionGamePaused = isReactionGamePaused,
                            isMathGamePaused = isMathGamePaused,
                            onSetGamePaused = { key, paused -> vm.setGamePaused(key, paused) },
                            onCreateTournament = { title, gType, mode, prize, code, link, slots, onDone ->
                                vm.createTournament(title, gType, mode, prize, code, link, slots, onDone)
                            },
                            onToggleTournamentActive = { id, active -> vm.toggleTournamentActive(id, active) },
                            onDeleteTournament = { vm.deleteTournament(it) },
                            onCreateTask = { title, desc, rType, rAmount, cat, pType, hint, onDone ->
                                vm.createTask(title, desc, rType, rAmount, cat, pType, hint, onDone)
                            },
                            onDeleteTask = { vm.deleteTask(it) },
                            onReviewTaskSubmission = { subId, approved, uid, rType, rAmount, title ->
                                vm.reviewTaskSubmission(subId, approved, uid, rType, rAmount, title)
                            },
                            requestedAdminTab = requestedAdminTab,
                            onConsumeRequestedTab = { requestedAdminTab = null },
                            isPrimaryAlertAdmin = isPrimaryAlertAdmin,
                            hasNotificationPermission = hasNotificationPermission,
                            onRequestNotificationPermission = requestAdminNotificationPermission,
                            adminAlerts = adminAlerts,
                            onMarkAdminAlertsRead = { vm.markAllAdminAlertsRead() }
                        )
                    } else {
                        // Regular user redirected to Store
                        LaunchedEffect(Unit) { currentScreen = Screen.STORE }
                    }
                }
            }
        }
    }

    // FULL SCREEN OVERLAYS (Replacing half-screen sheets throughout the app)
    selectedProduct?.let { product ->
        ProductDetailScreen(
            product = product,
            variants = variants,
            stockCounts = stockCounts,
            user = currentUser,
            adminMaxDiscountPercent = adminSparksMaxDiscountPercent,
            tasks = tasks,
            approvedTaskIds = approvedTaskIds,
            pendingTaskIds = pendingTaskIds,
            onGoToTasks = {
                vm.closeProductDetails()
                requestedArenaTab = "TASKS"
                currentScreen = Screen.ARENA
            },
            onDismiss = { vm.closeProductDetails() },
            onAddToCart = { prod, variant -> vm.addToCart(prod, variant) },
            onBuyNow = { prod, variant, mode, recipientEmail, qty ->
                vm.buyNow(prod, variant, mode, recipientEmail, quantity = qty)
            },
            onTopUpWallet = { amt -> vm.topUpWallet(amt) }
        )
    }

    if (showCartScreen) {
        CartScreen(
            cartItems = cartItems,
            totalAmount = cartTotalInr,
            user = currentUser,
            adminMaxDiscountPercent = adminSparksMaxDiscountPercent,
            onDismiss = { showCartScreen = false },
            onUpdateQuantity = { vId, delta -> vm.updateCartQuantity(vId, delta) },
            onCheckout = { items, mode, recipientEmail ->
                vm.checkoutCart(items, mode, recipientEmail) {
                    showCartScreen = false
                }
            },
            onClearCart = { vm.clearCart() },
            onTopUpWallet = { amt ->
                vm.topUpWallet(amt) {
                    showCartScreen = false
                }
            }
        )
    }

    activeCheckoutOrder?.let { order ->
        UpiCheckoutScreen(
            order = order,
            currentTime = currentTime,
            onDismiss = { vm.dismissCheckoutOrder() },
            onSubmitUtr = { orderId, utr, hasScreenshot ->
                vm.submitUtr(orderId, utr, hasScreenshot)
            }
        )
    }

    activeVaultOrder?.let { order ->
        CodeRevealDialog(
            order = order,
            onDismiss = { vm.dismissVaultOrder() }
        )
    }

    // Root-level SnackbarHost rendered above all full-screen overlays so feedback is always visible
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 12.dp),
        snackbar = { data ->
            NeuSurface(
                modifier = Modifier.padding(16.dp),
                cornerRadius = 14.dp,
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = data.visuals.message,
                        color = NeuTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    )
    }
}
