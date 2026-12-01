package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/**
 * Neo-Brutalist Card Surface
 * Distinctive features:
 * - 2.5dp solid black outline border
 * - Solid crisp unblurred black drop shadow (Offset 4.dp, 4.dp)
 * - Tactile pressed state where card moves towards the shadow
 */
@Composable
fun NeuSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    cornerRadius: Dp = 14.dp,
    elevation: Dp = 4.dp,
    isPressed: Boolean = false,
    containerColor: Color = NeoSurfaceWhite,
    borderColor: Color = NeoBorder,
    borderWidth: Dp = 2.dp,
    hasShadow: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val currentCornerRadius = cornerRadius
    val shadowOffsetPx = if (isPressed) 1.5.dp else elevation

    Box(
        modifier = modifier
            .drawBehind {
                if (hasShadow) {
                    val cornerPx = currentCornerRadius.toPx()
                    val offsetPx = shadowOffsetPx.toPx()
                    drawRoundRect(
                        color = NeoShadow,
                        topLeft = Offset(offsetPx, offsetPx),
                        size = size,
                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                    )
                }
            }
            .clip(shape)
            .background(containerColor)
            .border(borderWidth, borderColor, shape),
        content = content
    )
}

/**
 * Neo-Brutalist Inset / Contrasting Panel
 * Used for data blocks, input fields, pricing breakdowns, code cards.
 * Crisp cream/sand background with 2dp solid black border.
 */
@Composable
fun NeuInsetSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    cornerRadius: Dp = 12.dp,
    containerColor: Color = NeoSurfaceCream,
    borderColor: Color = NeoBorder,
    borderWidth: Dp = 2.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(borderWidth, borderColor, shape),
        content = content
    )
}

/**
 * Neo-Brutalist Tactile Action Button
 * Provides physical mechanical feedback:
 * - Resting: 2.5dp black border + 4dp solid black drop shadow
 * - Pressed: shifts by (2.5dp, 2.5dp) towards shadow, shadow compresses
 */
@Composable
fun NeuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isVibrantBlue: Boolean = false,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(12.dp),
    cornerRadius: Dp = 12.dp,
    containerColor: Color? = null,
    content: @Composable RowScope.() -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentEnabled by rememberUpdatedState(enabled)

    val effectiveBg = remember(isVibrantBlue, enabled, containerColor) {
        when {
            containerColor != null -> containerColor
            !enabled -> Color(0xFFE5E7EB)
            isVibrantBlue -> NeoOrange
            else -> NeoSurfaceWhite
        }
    }

    val animatedOffset by animateDpAsState(
        targetValue = if (isPressed) 2.5.dp else 0.dp,
        animationSpec = tween(70),
        label = "btn_press_offset"
    )

    val shadowOffset = if (isPressed) 1.5.dp else 4.dp

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .pointerInput(enabled) {
                if (enabled) {
                    detectTapGestures(
                        onPress = {
                            isPressed = true
                            tryAwaitRelease()
                            isPressed = false
                        },
                        onTap = {
                            if (currentEnabled) {
                                currentOnClick()
                            }
                        }
                    )
                }
            }
            .drawBehind {
                if (enabled) {
                    val cornerPx = cornerRadius.toPx()
                    val sPx = shadowOffset.toPx()
                    drawRoundRect(
                        color = NeoShadow,
                        topLeft = Offset(sPx, sPx),
                        size = size,
                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                    )
                }
            }
            .offset(x = animatedOffset, y = animatedOffset)
            .clip(shape)
            .background(effectiveBg)
            .border(
                2.dp,
                if (enabled) NeoBorder else Color(0xFF9CA3AF),
                shape
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

/**
 * Neo-Brutalist Navigation Squircle Icon Button
 * When selected: Punchy Cyber Yellow with 2dp black border and bold label
 * When unselected: Clean white box with 2dp black border
 */
@Composable
fun NeuSquircleIconButton(
    icon: ImageVector,
    label: String,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .drawBehind {
                    val cornerPx = 12.dp.toPx()
                    val shadowOffsetPx = if (isSelected) 1.5.dp.toPx() else 3.dp.toPx()
                    drawRoundRect(
                        color = NeoShadow,
                        topLeft = Offset(shadowOffsetPx, shadowOffsetPx),
                        size = size,
                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                    )
                }
                .offset(
                    x = if (isSelected) 1.5.dp else 0.dp,
                    y = if (isSelected) 1.5.dp else 0.dp
                )
                .clip(RoundedCornerShape(12.dp))
                .background(if (isSelected) NeoYellow else NeoSurfaceWhite)
                .border(2.dp, NeoBorder, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = NeoInk,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
            color = if (isSelected) NeoOrange else NeoInk
        )
    }
}

/**
 * Neo-Brutalist Toggle Switch
 * Chunky physical rocker toggle with 2dp solid black border and hard shadow.
 */
@Composable
fun NeuSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(66.dp)
            .height(36.dp)
            .drawBehind {
                drawRoundRect(
                    color = NeoShadow,
                    topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                )
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable { onCheckedChange(!checked) }
            .background(if (checked) NeoGreen else NeoSurfaceCream)
            .border(2.dp, NeoBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 4.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalArrangement = if (checked) Arrangement.Start else Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (checked) "ON" else "OFF",
                color = if (checked) Color.White else NeoInk,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black
            )
        }

        // Chunky White Stamp Thumb
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(2.dp, NeoBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (checked) NeoGreen else Color(0xFF9CA3AF))
            )
        }
    }
}

/**
 * Circular Gauge / Donut Dial with Neo-Brutalist bold outlines & hard center stamp
 */
@Composable
fun NeuCircularGauge(
    percentage: Float,
    centerTitle: String,
    centerValue: String,
    modifier: Modifier = Modifier,
    size: Dp = 160.dp
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 12.dp.toPx()
            val arcSize = Size(this.size.width - strokeWidth * 2, this.size.height - strokeWidth * 2)
            val arcOffset = Offset(strokeWidth, strokeWidth)

            // Outer dark track with black outline
            drawArc(
                color = Color(0xFFE5E7EB),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = arcOffset,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Outer vibrant orange progress arc
            drawArc(
                color = NeoOrange,
                startAngle = 135f,
                sweepAngle = 270f * (percentage.coerceIn(0f, 1f)),
                useCenter = false,
                topLeft = arcOffset,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        // Center Neo-Brutalist stamp circle
        Box(
            modifier = Modifier
                .size(size * 0.65f)
                .drawBehind {
                    drawCircle(
                        color = NeoShadow,
                        radius = this.size.width / 2,
                        center = center + Offset(3.dp.toPx(), 3.dp.toPx())
                    )
                }
                .clip(CircleShape)
                .background(Color.White)
                .border(2.5.dp, NeoBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = centerTitle,
                    fontSize = 10.sp,
                    color = NeoTextSecondary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = centerValue,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = NeoInk
                )
            }
        }
    }
}

/**
 * Neo-Brutalist Step / Timeline Stepper with thick track and bold checkpoint badges
 */
@Composable
fun NeuTimelineStepper(
    steps: List<String> = listOf("2023", "2024", "2025", "2026"),
    activeStepIndex: Int = 3,
    modifier: Modifier = Modifier
) {
    NeuSurface(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                contentAlignment = Alignment.Center
            ) {
                // Inset horizontal rail
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFFE5E7EB))
                        .border(1.5.dp, NeoBorder, RoundedCornerShape(4.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((activeStepIndex.toFloat() / (steps.size - 1)).coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(NeoOrange)
                    )
                }

                // Step nodes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.forEachIndexed { idx, _ ->
                        val isReached = idx <= activeStepIndex
                        val isCurrent = idx == activeStepIndex

                        Box(
                            modifier = Modifier
                                .size(if (isCurrent) 20.dp else 16.dp)
                                .clip(CircleShape)
                                .background(if (isReached) NeoYellow else Color.White)
                                .border(2.dp, NeoBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(NeoInk)
                                )
                            }
                        }
                    }
                }
            }

            // Year Labels with active sticker pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                steps.forEachIndexed { idx, label ->
                    val isCurrent = idx == activeStepIndex
                    if (isCurrent) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NeoOrange,
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, NeoBorder)
                        ) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            color = NeoTextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * 7-Day Spline Wave Chart with solid black line and electric contrast
 */
@Composable
fun NeuWaveLineChart(
    points: List<Float> = listOf(0.2f, 0.6f, 0.4f, 0.7f, 0.5f, 0.9f, 0.3f),
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val stepX = width / (points.size - 1)

        val path = Path()
        val fillPath = Path()

        points.forEachIndexed { i, pt ->
            val x = i * stepX
            val y = height - (pt * height * 0.75f) - (height * 0.15f)

            if (i == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, height)
                fillPath.lineTo(x, y)
            } else {
                val prevX = (i - 1) * stepX
                val prevY = height - (points[i - 1] * height * 0.75f) - (height * 0.15f)
                val cx = (prevX + x) / 2
                path.cubicTo(cx, prevY, cx, y, x, y)
                fillPath.cubicTo(cx, prevY, cx, y, x, y)
            }
        }

        fillPath.lineTo(width, height)
        fillPath.close()

        // Vibrant orange-yellow fill under wave
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(NeoYellow.copy(alpha = 0.45f), Color.Transparent)
            )
        )

        // Bold black contour line
        drawPath(
            path = path,
            color = NeoInk,
            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
        )

        // Highlight active point at peak with sticker ring
        val peakIdx = points.indexOf(points.maxOrNull() ?: 0f)
        val peakX = peakIdx * stepX
        val peakY = height - (points[peakIdx] * height * 0.75f) - (height * 0.15f)
        drawCircle(
            color = NeoInk,
            radius = 7.dp.toPx(),
            center = Offset(peakX, peakY)
        )
        drawCircle(
            color = NeoYellow,
            radius = 5.dp.toPx(),
            center = Offset(peakX, peakY)
        )
    }
}

/**
 * Neo-Brutalist Inset Text Field
 * Features:
 * - 2.dp solid black border
 * - 3.dp hard drop shadow
 * - Crisp high-contrast placeholder & text
 */
@Composable
fun NeuTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isPassword: Boolean = false,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    NeuSurface(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 12.dp,
        shape = RoundedCornerShape(12.dp),
        elevation = 3.dp,
        containerColor = NeoSurfaceWhite
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingIcon?.let { icon ->
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NeoInk,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }

            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = Color(0xFF9CA3AF),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    keyboardOptions = keyboardOptions,
                    textStyle = TextStyle(
                        color = NeoInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            trailingIcon?.invoke()
        }
    }
}

/**
 * Neo-Brutalist Tactile Pill / Chip Button
 * Ideal for category filters, status chips, quick actions.
 */
@Composable
fun NeuPillButton(
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconContainerColor: Color? = null,
    iconTint: Color = Color.White,
    isSelected: Boolean = false
) {
    val bg = if (isSelected) NeoYellow else NeoSurfaceWhite
    val shadowOffset = if (isSelected) 1.5.dp else 3.dp

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clickable { onClick() }
            .drawBehind {
                drawRoundRect(
                    color = NeoShadow,
                    topLeft = Offset(shadowOffset.toPx(), shadowOffset.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )
            }
            .offset(
                x = if (isSelected) 1.5.dp else 0.dp,
                y = if (isSelected) 1.5.dp else 0.dp
            )
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(2.dp, NeoBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null && iconContainerColor != null) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(iconContainerColor)
                        .border(1.dp, NeoBorder, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NeoInk,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }

            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                color = NeoInk,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Neo-Brutalist Progress Slider
 */
@Composable
fun NeuSlider(
    progress: Float,
    modifier: Modifier = Modifier,
    showTooltip: Boolean = true,
    tooltipText: String? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Track with black border
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFE5E7EB))
                    .border(2.dp, NeoBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.CenterStart
            ) {
                // Vibrant Orange Filled Progress
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(NeoOrange)
                )

                // Thumb indicator
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .wrapContentWidth(Alignment.End)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(NeoYellow)
                            .border(2.dp, NeoBorder, CircleShape)
                    )
                }
            }

            // Percentage badge
            Text(
                text = "${(progress * 100).toInt()}%",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = NeoInk
            )
        }

        if (showTooltip && tooltipText != null) {
            Spacer(modifier = Modifier.height(4.dp))
            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 8.dp,
                shape = RoundedCornerShape(8.dp),
                elevation = 2.dp,
                containerColor = NeoSurfaceCream
            ) {
                Text(
                    text = tooltipText,
                    fontSize = 10.sp,
                    color = NeoTextSecondary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * Dual Mountain / Peak Chart with bold comic-style outlines
 */
@Composable
fun NeuPeakChart(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Gray background mountain path
        val grayPath = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.7f)
            cubicTo(w * 0.1f, h * 0.5f, w * 0.2f, h * 0.75f, w * 0.35f, h * 0.65f)
            cubicTo(w * 0.45f, h * 0.6f, w * 0.5f, h * 0.4f, w * 0.6f, h * 0.7f)
            cubicTo(w * 0.7f, h * 0.8f, w * 0.85f, h * 0.6f, w, h * 0.85f)
            lineTo(w, h)
            close()
        }
        drawPath(
            path = grayPath,
            color = Color(0xFFD1D5DB)
        )

        // Vibrant orange foreground mountain peaks with black outline
        val orangePath = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.9f)
            cubicTo(w * 0.15f, h * 0.9f, w * 0.25f, h * 0.5f, w * 0.35f, h * 0.8f)
            cubicTo(w * 0.45f, h * 0.95f, w * 0.55f, h * 0.55f, w * 0.65f, h * 0.7f)
            cubicTo(w * 0.75f, h * 0.8f, w * 0.8f, h * 0.15f, w * 0.88f, h * 0.2f)
            cubicTo(w * 0.93f, h * 0.25f, w * 0.96f, h * 0.7f, w, h * 0.8f)
            lineTo(w, h)
            close()
        }
        drawPath(
            path = orangePath,
            color = NeoOrange
        )
        drawPath(
            path = orangePath,
            color = NeoInk,
            style = Stroke(width = 2.dp.toPx())
        )
    }
}
