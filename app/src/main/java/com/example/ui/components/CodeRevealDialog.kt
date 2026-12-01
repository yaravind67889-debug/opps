package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.crypto.InventoryCrypto
import com.example.data.model.OrderEntity
import com.example.ui.theme.*

data class DecryptedVoucherItem(
    val index: Int,
    val isBonus: Boolean,
    val plainCode: String,
    val fingerprint: String,
    val expirationDate: String
)

@Composable
fun CodeRevealDialog(
    order: OrderEntity,
    onDismiss: () -> Unit
) {
    var isDecrypted by remember { mutableStateOf(false) }
    var copiedIndex by remember { mutableStateOf<Int?>(null) }
    var copiedAll by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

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

    val paidCount = order.quantity.coerceAtLeast(1)
    val vouchers = remember(rawCodeList, paidCount) {
        if (rawCodeList.isEmpty()) {
            listOf(
                DecryptedVoucherItem(
                    index = 1,
                    isBonus = false,
                    plainCode = "NO_CODE_AVAILABLE",
                    fingerprint = "N/A",
                    expirationDate = order.codeExpirationDate ?: "31 Dec 2027"
                )
            )
        } else {
            rawCodeList.mapIndexed { idx, raw ->
                val plain = InventoryCrypto.decryptCode(raw)
                val fp = InventoryCrypto.generateFingerprint(plain)
                DecryptedVoucherItem(
                    index = idx + 1,
                    isBonus = idx >= paidCount,
                    plainCode = plain,
                    fingerprint = fp,
                    expirationDate = order.codeExpirationDate ?: "31 Dec 2027"
                )
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        NeuSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            cornerRadius = 28.dp,
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .heightIn(max = 600.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Security Shield Icon in 3D circle
                NeuSurface(
                    modifier = Modifier.size(54.dp),
                    cornerRadius = 27.dp,
                    shape = CircleShape
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isDecrypted) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = "Security State",
                            tint = if (isDecrypted) EmeraldGreen else NeuBluePrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = order.productTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = NeuTextPrimary,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "₹${order.denomination} • Order #${order.id}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NeuTextSecondary
                    )
                    if (vouchers.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFFFF3E0)
                        ) {
                            Text(
                                text = if (vouchers.size > paidCount) "PROMO: ${vouchers.size} CODES" else "${vouchers.size} CODES",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberGold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Render each voucher as an independent security card
                vouchers.forEach { voucher ->
                    NeuInsetSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        shape = RoundedCornerShape(16.dp),
                        cornerRadius = 16.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (voucher.isBonus) Color(0xFFE8F5E9) else Color(0xFFE3F2FD)
                                ) {
                                    Text(
                                        text = if (voucher.isBonus) "🎁 PROMO FREE BONUS" else "CARD #${voucher.index}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (voucher.isBonus) EmeraldGreen else NeuBluePrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Key,
                                        contentDescription = "AES Key",
                                        tint = if (isDecrypted) EmeraldGreen else AmberGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isDecrypted) "AES-256" else "ENCRYPTED",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDecrypted) EmeraldGreen else AmberGold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (isDecrypted) {
                                Text(
                                    text = voucher.plainCode,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = if (vouchers.size > 1) 18.sp else 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = NeuBluePrimary,
                                    letterSpacing = 2.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFE8F5E9)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Event,
                                            contentDescription = "Expiration Date",
                                            tint = EmeraldGreen,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Expires: ${voucher.expirationDate}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldGreen
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "••••  ••••  ••••  ••••",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuTextSecondary,
                                    letterSpacing = 2.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Expires: ${voucher.expirationDate}",
                                    fontSize = 10.sp,
                                    color = NeuTextSecondary
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "HMAC Fingerprint: #${voucher.fingerprint}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                color = NeuTextSecondary
                            )

                            if (isDecrypted) {
                                Spacer(modifier = Modifier.height(10.dp))
                                NeuButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(voucher.plainCode))
                                        copiedIndex = voucher.index
                                    },
                                    isVibrantBlue = copiedIndex != voucher.index,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .testTag("copy_code_button_${voucher.index}"),
                                    shape = RoundedCornerShape(10.dp),
                                    cornerRadius = 10.dp
                                ) {
                                    Icon(
                                        imageVector = if (copiedIndex == voucher.index) Icons.Default.Check else Icons.Default.ContentCopy,
                                        contentDescription = "Copy Card ${voucher.index}",
                                        tint = if (copiedIndex == voucher.index) EmeraldGreen else Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (copiedIndex == voucher.index) "Card #${voucher.index} Copied!" else "Copy Card #${voucher.index}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (copiedIndex == voucher.index) EmeraldGreen else Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Barcode simulation inside soft border
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, NeuBorderLight, RoundedCornerShape(10.dp)),
                    color = Color.White
                ) {
                    val codeHash = vouchers.firstOrNull()?.plainCode.hashCode()
                    Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp)) {
                        val canvasWidth = size.width
                        val canvasHeight = size.height
                        val bars = 36
                        val barStep = canvasWidth / bars

                        for (i in 0 until bars) {
                            val isThick = (i * 3 + codeHash) % 3 == 0
                            val stroke = if (isThick) 4.5f else 2.5f
                            drawLine(
                                color = Color.Black,
                                start = Offset(i * barStep, 0f),
                                end = Offset(i * barStep, canvasHeight),
                                strokeWidth = stroke
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Global Actions
                if (!isDecrypted) {
                    NeuButton(
                        onClick = { isDecrypted = true },
                        isVibrantBlue = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("decrypt_button"),
                        shape = RoundedCornerShape(16.dp),
                        cornerRadius = 16.dp
                    ) {
                        Icon(imageVector = Icons.Default.Visibility, contentDescription = "Reveal", tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (vouchers.size > 1) "Tap to Decrypt & Reveal All ${vouchers.size} Codes" else "Tap to Decrypt & Reveal Code",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (vouchers.size > 1) {
                            NeuButton(
                                onClick = {
                                    val allJoined = vouchers.joinToString("\n") { it.plainCode }
                                    clipboardManager.setText(AnnotatedString(allJoined))
                                    copiedAll = true
                                },
                                isVibrantBlue = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("copy_all_codes_button"),
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp
                            ) {
                                Icon(
                                    imageVector = if (copiedAll) Icons.Default.Check else Icons.Default.CopyAll,
                                    contentDescription = "Copy All",
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (copiedAll) "All Copied!" else "Copy All (${vouchers.size})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                            }
                        }

                        NeuButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            cornerRadius = 14.dp
                        ) {
                            Text(
                                text = "Close Safe",
                                color = NeuTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "🔒 Single-user private vault. Delivered in under 15 mins after verification.",
                    fontSize = 11.sp,
                    color = NeuTextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}
