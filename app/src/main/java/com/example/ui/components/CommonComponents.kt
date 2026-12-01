package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@Composable
fun StatusBadge(status: String, modifier: Modifier = Modifier) {
    val (bgColor, textColor, label) = when (status.uppercase()) {
        "COMPLETED", "DELIVERED" -> Triple(NeoGreenLight, NeoInk, "COMPLETED")
        "PENDING" -> Triple(NeoAmberLight, NeoInk, "PENDING UPI")
        "PROCESSING" -> Triple(NeoCyanLight, NeoInk, "VERIFYING UTR")
        "EXPIRED" -> Triple(NeoRedLight, NeoInk, "EXPIRED")
        "CANCELLED" -> Triple(Color(0xFFE5E7EB), NeoInk, "CANCELLED")
        "AVAILABLE" -> Triple(NeoGreenLight, NeoInk, "IN STOCK")
        "RESERVED" -> Triple(NeoYellow, NeoInk, "RESERVED")
        else -> Triple(NeoSurfaceCream, NeoInk, status)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(2.dp, NeoBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun RoleSwitchPill(
    role: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAdmin = role == "ADMIN"
    NeuSurface(
        modifier = modifier
            .testTag("role_switch_pill")
            .height(38.dp)
            .clickable { onToggle() },
        cornerRadius = 10.dp,
        shape = RoundedCornerShape(10.dp),
        elevation = 3.dp,
        containerColor = if (isAdmin) NeoYellow else NeoSurfaceWhite
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isAdmin) NeoOrange else NeoGreen)
                    .border(1.dp, NeoBorder, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isAdmin) "MODE: ADMIN" else "VERIFIED USER",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = NeoInk
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.SwapHoriz,
                contentDescription = "Switch Role",
                tint = NeoInk,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun CountdownTimerPill(
    expiresAt: Long,
    currentTime: Long,
    modifier: Modifier = Modifier
) {
    val remainingMs = (expiresAt - currentTime).coerceAtLeast(0L)
    val totalSeconds = remainingMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val isCritical = totalSeconds < 60

    val timeFormatted = "%02d:%02d".format(minutes, seconds)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isCritical) NeoRedLight else NeoAmberLight)
            .border(2.dp, NeoBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Timer,
            contentDescription = "Timer",
            tint = if (isCritical) NeoRed else NeoInk,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = if (totalSeconds > 0) "Expires in $timeFormatted" else "Expired",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            fontFamily = JetBrainsMonoFamily,
            color = if (isCritical) NeoRed else NeoInk
        )
    }
}

@Composable
fun GradientCard(
    modifier: Modifier = Modifier,
    startColor: Color = NeoSurfaceWhite,
    endColor: Color = NeoSurfaceCream,
    borderColor: Color = NeoBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    NeuSurface(
        modifier = modifier,
        cornerRadius = 14.dp,
        shape = RoundedCornerShape(14.dp),
        elevation = 4.dp,
        containerColor = startColor
    ) {
        Column(
            modifier = if (onClick != null) Modifier.clickable { onClick() }.padding(16.dp) else Modifier.padding(16.dp),
            content = content
        )
    }
}
