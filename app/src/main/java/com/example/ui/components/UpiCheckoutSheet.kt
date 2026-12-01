package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OrderEntity
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpiCheckoutSheet(
    order: OrderEntity,
    currentTime: Long,
    onDismiss: () -> Unit,
    onSubmitUtr: (orderId: String, utr: String, hasScreenshot: Boolean) -> Unit
) {
    var utrInput by remember { mutableStateOf("") }
    var hasScreenshot by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val clipboardManager = LocalClipboardManager.current
    var copiedToClipboard by remember { mutableStateOf(false) }

    val remainingMs = (order.expiresAt - currentTime).coerceAtLeast(0L)
    val isExpired = remainingMs <= 0 && order.status == "PENDING"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = NeuSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = NeuBorderLight) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Instant UPI Checkout",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeuTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Order #${order.id} • ${order.productTitle}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NeuTextSecondary
                    )
                }
                CountdownTimerPill(expiresAt = order.expiresAt, currentTime = currentTime)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Amount Display Card in Inset Surface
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
                            text = "Total Payable Amount",
                            fontSize = 12.sp,
                            color = NeuTextSecondary
                        )
                        Text(
                            text = "₹${order.totalAmountInr}",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = NeuBluePrimary
                        )
                    }
                    StatusBadge(status = order.status)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // UPI Receiver Payee Card with Copy Button
            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE3F2FD)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = "Bank",
                                    tint = NeuBluePrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Receiving UPI Account (Rotated)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NeuTextSecondary
                                )
                                Text(
                                    text = order.assignedUpiVpa,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuTextPrimary
                                )
                            }
                        }

                        NeuButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(order.assignedUpiVpa))
                                copiedToClipboard = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            cornerRadius = 10.dp
                        ) {
                            Icon(
                                imageVector = if (copiedToClipboard) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = "Copy VPA",
                                tint = if (copiedToClipboard) EmeraldGreen else NeuBluePrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (copiedToClipboard) "Copied!" else "Copy UPI",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeuTextPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // High contrast simulated QR Code Canvas inside a Neumorphic Card
            NeuSurface(
                modifier = Modifier
                    .size(210.dp)
                    .clip(RoundedCornerShape(22.dp)),
                cornerRadius = 22.dp,
                shape = RoundedCornerShape(22.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(170.dp)) {
                        val canvasSize = size.width
                        val strokeWidth = 14f

                        // Corner markers (Finder patterns)
                        fun drawFinder(x: Float, y: Float) {
                            drawRoundRect(
                                color = Color(0xFF1E293B),
                                topLeft = Offset(x, y),
                                size = Size(46f, 46f),
                                cornerRadius = CornerRadius(8f, 8f),
                                style = Stroke(width = strokeWidth)
                            )
                            drawRoundRect(
                                color = Color(0xFF1E293B),
                                topLeft = Offset(x + 13f, y + 13f),
                                size = Size(20f, 20f),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }

                        drawFinder(0f, 0f)
                        drawFinder(canvasSize - 46f, 0f)
                        drawFinder(0f, canvasSize - 46f)

                        // Data matrix dots
                        val step = canvasSize / 14
                        for (i in 1..12) {
                            for (j in 1..12) {
                                if ((i in 0..4 && j in 0..4) || (i in 8..12 && j in 0..4) || (i in 0..4 && j in 8..12)) continue
                                if ((i * 7 + j * 13 + order.id.hashCode()) % 2 == 0) {
                                    drawCircle(
                                        color = Color(0xFF1E293B),
                                        radius = step * 0.35f,
                                        center = Offset(i * step, j * step)
                                    )
                                }
                            }
                        }
                    }

                    // Centered UPI Badge
                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape),
                        color = NeuBluePrimary,
                        border = androidx.compose.foundation.BorderStroke(2.dp, Color.White)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "UPI",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Scan with Google Pay, PhonePe, Paytm, or BHIM",
                fontSize = 12.sp,
                color = NeuTextSecondary
            )

            Spacer(modifier = Modifier.height(18.dp))

            // UTR Submission Section
            NeuTextField(
                value = utrInput,
                onValueChange = {
                    if (it.length <= 12 && it.all { char -> char.isLetterOrDigit() }) {
                        utrInput = it
                        errorMessage = null
                    }
                },
                placeholder = "UTR or Transaction ID (Max 12 chars)",
                leadingIcon = Icons.Default.ReceiptLong,
                modifier = Modifier.testTag("utr_input")
            )

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${utrInput.length}/12 chars • UTR or Txn ID",
                    color = if (utrInput.length in 1..12) EmeraldGreen else NeuTextSecondary,
                    fontSize = 11.sp
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = DangerRed,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Screenshot Attached Toggle with 3D NeuSwitch
            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE3F2FD)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Receipt Screenshot",
                                tint = NeuBluePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Attach Payment Screenshot",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeuTextPrimary
                            )
                            Text(
                                text = "Optional verification backup",
                                fontSize = 11.sp,
                                color = NeuTextSecondary
                            )
                        }
                    }

                    NeuSwitch(
                        checked = hasScreenshot,
                        onCheckedChange = { hasScreenshot = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Submit Button
            NeuButton(
                onClick = {
                    if (isExpired) {
                        errorMessage = "This order has expired. Reserved stock has been returned."
                        return@NeuButton
                    }
                    if (utrInput.length !in 1..12) {
                        errorMessage = "Please enter a valid UTR or Transaction ID (max 12 characters)"
                        return@NeuButton
                    }
                    onSubmitUtr(order.id, utrInput, hasScreenshot)
                },
                isVibrantBlue = utrInput.length in 1..12,
                enabled = !isExpired && utrInput.length in 1..12,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_utr_button"),
                shape = RoundedCornerShape(16.dp),
                cornerRadius = 16.dp
            ) {
                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = "Submit", tint = if (utrInput.length in 1..12) Color.White else NeuTextSecondary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Submit UTR & Confirm Payment",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (utrInput.length in 1..12) Color.White else NeuTextSecondary
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
