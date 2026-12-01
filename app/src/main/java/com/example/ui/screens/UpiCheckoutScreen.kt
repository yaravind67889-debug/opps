package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.OrderEntity
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.LocalUpiOcrScanner
import com.example.util.QrCodeGenerator
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpiCheckoutScreen(
    order: OrderEntity,
    currentTime: Long,
    onDismiss: () -> Unit,
    onSubmitUtr: (orderId: String, utr: String, hasScreenshot: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler { onDismiss() }

    val isWalletTopUp = order.variantId == "WALLET_TOPUP"
    val remainingMs = (order.expiresAt - currentTime).coerceAtLeast(0L)
    val isExpired = remainingMs <= 0 && order.status == "PENDING"

    // Construct standard UPI deep link payload (never exposing raw UPI ID in plaintext on UI)
    val upiPayload = remember(order) {
        val notePrefix = if (isWalletTopUp) "WalletTopup" else "Order"
        "upi://pay?pa=${order.assignedUpiVpa}&pn=RedeemHub&am=${order.totalAmountInr}&cu=INR&tn=${notePrefix}_${order.id}"
    }

    // Generate crisp QR Code Bitmap via ZXing
    val qrBitmap: Bitmap? = remember(upiPayload) {
        QrCodeGenerator.generateQrBitmap(upiPayload, 512)
    }

    // OCR & Screenshot state
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var isOcrScanning by remember { mutableStateOf(false) }
    var detectedUtr by remember { mutableStateOf<String?>(null) }
    var detectedApp by remember { mutableStateOf<String?>(null) }
    var failedDetectionAttempts by remember { mutableIntStateOf(0) }
    var manualUtrInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    // Android zero-permission Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
            isOcrScanning = true
            statusMessage = "Analyzing payment screenshot proof locally on device..."
            scope.launch {
                val result = LocalUpiOcrScanner.extractUtrFromScreenshot(context, uri)
                isOcrScanning = false
                if (result.isSuccess && result.detectedUtr != null) {
                    detectedUtr = result.detectedUtr
                    detectedApp = result.detectedApp
                    manualUtrInput = result.detectedUtr
                    statusMessage = "Transaction reference verified from ${result.detectedApp ?: "receipt"}!"
                } else {
                    failedDetectionAttempts += 1
                    statusMessage = result.errorMessage ?: "Could not detect a 12-digit UPI reference number."
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = NeuBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isWalletTopUp) "Wallet Top-Up QR" else "UPI Checkout",
                            style = MaterialTheme.typography.titleLarge,
                            color = NeuTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isWalletTopUp) "Ref #${order.id} • Add ₹${order.totalAmountInr} to Wallet" else "Order #${order.id} • Delivery under 15 mins",
                            fontSize = 12.sp,
                            color = NeuTextSecondary
                        )
                    }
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
                    CountdownTimerPill(expiresAt = order.expiresAt, currentTime = currentTime)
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
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Order Amount Inset Card
            NeuInsetSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = when {
                                isWalletTopUp -> "Wallet Top-Up Amount"
                                order.walletPaidInr > 0 -> "Remaining UPI Payable"
                                else -> "Total Payable Amount"
                            },
                            fontSize = 12.sp,
                            color = NeuTextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "₹${order.totalAmountInr}",
                                fontSize = 32.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = NeuBluePrimary
                            )
                            if (order.walletPaidInr > 0 && !isWalletTopUp) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFE8F5E9)
                                ) {
                                    Text(
                                        text = "Wallet -₹${order.walletPaidInr}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldGreen,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (order.sparksDiscountInr > 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFE8F5E9)
                                ) {
                                    Text(
                                        text = "Sparks -₹${order.sparksDiscountInr}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldGreen,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    StatusBadge(status = order.status)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Crisp Dynamic QR Code Card (NO plaintext UPI ID shown, strictly QR code!)
            NeuSurface(
                modifier = Modifier.size(240.dp),
                cornerRadius = 24.dp,
                shape = RoundedCornerShape(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Dynamic UPI Payment QR Code",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        CircularProgressIndicator(color = NeuBluePrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Scan QR with Google Pay, PhonePe, Paytm, or BHIM",
                fontSize = 12.sp,
                color = NeuTextSecondary,
                fontWeight = FontWeight.Medium
            )
            if (isWalletTopUp) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Wallet balance will be added only after payment verification.",
                    fontSize = 11.sp,
                    color = NeuBluePrimary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // "Open UPI App" Button
            NeuButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiPayload))
                    try {
                        context.startActivity(Intent.createChooser(intent, "Pay ₹${order.totalAmountInr} via UPI"))
                    } catch (e: Exception) {
                        statusMessage = "No UPI app detected. Please scan the QR code using your payment app."
                    }
                },
                isVibrantBlue = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("open_upi_app_button"),
                shape = RoundedCornerShape(16.dp),
                cornerRadius = 16.dp
            ) {
                Icon(
                    imageVector = Icons.Default.FlashOn,
                    contentDescription = "Pay",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Open UPI App",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Payment Proof & Auto-Extraction Card
            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE3F2FD)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DocumentScanner,
                                contentDescription = "Scanner",
                                tint = NeuBluePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Submit Payment Screenshot Proof",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeuTextPrimary
                            )
                            Text(
                                text = "Transaction ID will be locally extracted on your device",
                                fontSize = 11.sp,
                                color = NeuTextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Image picker trigger
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeuButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Pick Image",
                                tint = NeuTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (selectedImageUri != null) "Change Screenshot" else "Select Screenshot",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NeuTextPrimary
                            )
                        }

                        if (selectedImageUri != null) {
                            AsyncImage(
                                model = selectedImageUri,
                                contentDescription = "Screenshot Preview",
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                    }

                    if (isOcrScanning) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = NeuBluePrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Locally detecting UTR or Transaction ID...",
                                fontSize = 11.sp,
                                color = NeuBluePrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Auto-Detected UTR Success Badge
                    detectedUtr?.let { utr ->
                        Spacer(modifier = Modifier.height(14.dp))
                        NeuInsetSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 14.dp,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Success",
                                            tint = EmeraldGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Auto-Extracted Reference (${detectedApp ?: "UPI"})",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldGreen
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = utr,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = NeuTextPrimary,
                                        letterSpacing = 1.sp
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = EmeraldGreen
                                ) {
                                    Text(
                                        text = "VERIFIED",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Status / Failure notice
                    if (statusMessage != null && detectedUtr == null && !isOcrScanning) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = statusMessage!!,
                            color = if (failedDetectionAttempts >= 3) DangerRed else AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Fallback to manual entry: ONLY revealed after 3 failed detection attempts!
                    if (failedDetectionAttempts >= 3 && detectedUtr == null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFFF3E0),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Notice: Device was unable to detect reference after $failedDetectionAttempts attempts. Please enter your UTR or Transaction ID manually below (max 12 chars):",
                                fontSize = 11.sp,
                                color = Color(0xFFE65100),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        NeuTextField(
                            value = manualUtrInput,
                            onValueChange = {
                                if (it.length <= 12 && it.all { c -> c.isLetterOrDigit() }) {
                                    manualUtrInput = it
                                }
                            },
                            placeholder = "UTR or Transaction ID (Max 12 chars)",
                            leadingIcon = Icons.Default.ReceiptLong
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Primary Submit Proof Action
            val effectiveUtr = detectedUtr ?: (if (failedDetectionAttempts >= 3) manualUtrInput else null)
            val canSubmit = !isExpired && effectiveUtr != null && effectiveUtr.length in 1..12 && selectedImageUri != null

            NeuButton(
                onClick = {
                    if (isExpired) {
                        statusMessage = "Order has expired. Please create a new order."
                        return@NeuButton
                    }
                    if (effectiveUtr == null || effectiveUtr.length !in 1..12) {
                        statusMessage = "A valid UTR or Transaction ID (max 12 characters) is required."
                        return@NeuButton
                    }
                    onSubmitUtr(order.id, effectiveUtr, true)
                },
                isVibrantBlue = canSubmit,
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_utr_button"),
                shape = RoundedCornerShape(16.dp),
                cornerRadius = 16.dp
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Submit Proof",
                    tint = if (canSubmit) Color.White else NeuTextSecondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (detectedUtr != null) "Submit Auto-Detected Proof" else "Submit Payment Proof",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (canSubmit) Color.White else NeuTextSecondary
                )
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
