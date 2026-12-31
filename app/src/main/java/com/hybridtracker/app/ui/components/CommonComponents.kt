package com.hybridtracker.app.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hybridtracker.app.model.*
import com.hybridtracker.app.service.RestTimerState
import com.hybridtracker.app.ui.theme.LocalHybridColors
import com.hybridtracker.app.ui.theme.parseHexColor
import com.hybridtracker.app.viewmodel.AppUiState
import com.hybridtracker.app.viewmodel.SyncStatus
import com.hybridtracker.app.viewmodel.WeeklyRings
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min

/** Exact cubic-bezier(0.22, 1, 0.36, 1) ease-out curve from power-cardio-trainer.web.app */
val HybridEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

val LocalNavAnimMs = compositionLocalOf { 280 }
val LocalSegAnimMs = compositionLocalOf { 260 }
val LocalAccAnimMs = compositionLocalOf { 280 }
val LocalModalAnimMs = compositionLocalOf { 260 }
val LocalTransMult = compositionLocalOf { 1.0f }

fun Modifier.pressScale(
    pressedScale: Float = 0.96f,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = tween(durationMillis = 120, easing = HybridEase),
        label = "press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

@Composable
fun AnimatedCheckBadge(
    checked: Boolean,
    size: Dp = 30.dp,
    cornerRadius: Dp = 8.dp,
    uncheckedBg: Color = LocalHybridColors.current.card,
    onClick: (() -> Unit)? = null
) {
    val c = LocalHybridColors.current
    val bgCol by animateColorAsState(
        targetValue = if (checked) c.grn else uncheckedBg,
        animationSpec = tween(200, easing = HybridEase),
        label = "chk_bg"
    )
    val bdrCol by animateColorAsState(
        targetValue = if (checked) c.grn else c.bdr2,
        animationSpec = tween(200, easing = HybridEase),
        label = "chk_bdr"
    )
    val popScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.95f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "chk_pop"
    )
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = popScale
                scaleY = popScale
            }
            .clip(shape)
            .background(bgCol)
            .border(1.5.dp, bdrCol, shape)
            .then(if (onClick != null) Modifier.pressScale(0.90f, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = checked,
            enter = scaleIn(
                initialScale = 0.4f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) + fadeIn(tween(140, easing = HybridEase)),
            exit = scaleOut(targetScale = 0.5f, animationSpec = tween(120)) + fadeOut(tween(120))
        ) {
            Text(
                text = "✓",
                color = Color.White,
                fontSize = if (size >= 28.dp) 14.sp else 13.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
fun LivePulsingDot(
    color: Color,
    active: Boolean,
    size: Dp = 7.dp
) {
    if (!active) {
        Box(Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.5f)))
        return
    }
    val inf = rememberInfiniteTransition(label = "live_pulse")
    val alpha by inf.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = HybridEase),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val scale by inf.animateFloat(
        initialValue = 1.15f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = HybridEase),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun SlidingSegmentedToggle(
    leftLabel: String,
    rightLabel: String,
    isRightSelected: Boolean,
    onSelect: (Boolean) -> Unit,
    animDurationMs: Int = 260,
    modifier: Modifier = Modifier,
    pillStyle: Boolean = false,
    height: Dp = 34.dp
) {
    val c = LocalHybridColors.current
    val outerShape = if (pillStyle) RoundedCornerShape(999.dp) else RoundedCornerShape(12.dp)
    val innerShape = if (pillStyle) RoundedCornerShape(999.dp) else RoundedCornerShape(9.dp)
    val pad = if (pillStyle) 3.dp else 4.dp
    val dur = animDurationMs.coerceAtLeast(1)

    BoxWithConstraints(
        modifier = modifier
            .clip(outerShape)
            .background(if (pillStyle) c.card2 else c.card)
            .border(1.dp, c.bdr, outerShape)
            .padding(pad)
    ) {
        val halfWidth = (maxWidth - 4.dp) / 2f
        val indicatorOffset by animateDpAsState(
            targetValue = if (isRightSelected) halfWidth + 4.dp else 0.dp,
            animationSpec = tween(durationMillis = dur, easing = HybridEase),
            label = "seg_ind"
        )
        val leftTxtColor by animateColorAsState(
            targetValue = if (!isRightSelected) Color.White else c.sub,
            animationSpec = tween(durationMillis = dur, easing = HybridEase),
            label = "seg_left_txt"
        )
        val rightTxtColor by animateColorAsState(
            targetValue = if (isRightSelected) Color.White else c.sub,
            animationSpec = tween(durationMillis = dur, easing = HybridEase),
            label = "seg_right_txt"
        )

        // Gliding indigo indicator pill
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(halfWidth)
                .height(height)
                .clip(innerShape)
                .background(c.ind)
        )

        Row(
            modifier = Modifier.fillMaxWidth().height(height),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(innerShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(false) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = leftLabel,
                    color = leftTxtColor,
                    fontSize = if (pillStyle) 10.5.sp else 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(innerShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(true) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = rightLabel,
                    color = rightTxtColor,
                    fontSize = if (pillStyle) 10.5.sp else 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun HybridCard(
    modifier: Modifier = Modifier,
    topAccentColor: Color? = null,
    contentPadding: Dp = 13.dp,
    watermarkOverlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalHybridColors.current
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, c.bdr, shape),
        color = c.card,
        shape = shape,
        shadowElevation = if (c.isDark) 4.dp else 2.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (topAccentColor != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(topAccentColor)
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
            if (watermarkOverlay != null) {
                watermarkOverlay()
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null
) {
    val animColor by animateColorAsState(
        targetValue = color,
        animationSpec = tween(220, easing = HybridEase),
        label = "pill_col"
    )
    val animBorder by animateColorAsState(
        targetValue = borderColor ?: Color.Transparent,
        animationSpec = tween(220, easing = HybridEase),
        label = "pill_bdr"
    )
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(animColor.copy(alpha = 0.16f))
            .then(
                if (borderColor != null) Modifier.border(1.dp, animBorder, shape)
                else Modifier
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = animColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun QuickEditPen(
    visible: Boolean,
    onClick: () -> Unit
) {
    val c = LocalHybridColors.current
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(initialScale = 0.7f, animationSpec = tween(180, easing = HybridEase)) + fadeIn(tween(180)),
        exit = scaleOut(targetScale = 0.7f, animationSpec = tween(140)) + fadeOut(tween(140))
    ) {
        Box(
            modifier = Modifier
                .padding(start = 5.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(c.ind.copy(alpha = 0.2f))
                .pressScale(0.90f, onClick = onClick)
                .padding(horizontal = 5.dp, vertical = 2.dp)
        ) {
            Text("✎", color = c.indL, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CompactInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    textAlign: TextAlign = TextAlign.Start,
    singleLine: Boolean = true,
    minHeight: Dp = 36.dp
) {
    val c = LocalHybridColors.current
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .heightIn(min = minHeight)
            .clip(shape)
            .background(c.card2)
            .border(1.dp, c.bdr2, shape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = when (textAlign) {
            TextAlign.Center -> Alignment.Center
            else -> Alignment.CenterStart
        }
    ) {
        if (value.isEmpty() && placeholder.isNotEmpty()) {
            Text(
                text = placeholder,
                color = c.mut,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth()
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            cursorBrush = SolidColor(c.indL),
            textStyle = TextStyle(
                color = c.txt,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = textAlign,
                fontFeatureSettings = "tnum"
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun CompactDropdown(
    selectedLabel: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 34.dp
) {
    val c = LocalHybridColors.current
    var expanded by remember { mutableStateOf(false) }
    val chevRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(210, easing = HybridEase),
        label = "dd_chev"
    )
    val bdrCol by animateColorAsState(
        targetValue = if (expanded) c.indL else c.bdr2,
        animationSpec = tween(180, easing = HybridEase),
        label = "dd_bdr"
    )
    val shape = RoundedCornerShape(8.dp)
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .background(c.card2)
                .border(1.dp, bdrCol, shape)
                .pressScale(0.98f) { expanded = true }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = selectedLabel,
                color = c.txt,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "▾",
                color = c.sub,
                fontSize = 11.sp,
                modifier = Modifier.graphicsLayer { rotationZ = chevRot }
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(c.card)
        ) {
            options.forEach { (key, label) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            label,
                            color = c.txt,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(key)
                    }
                )
            }
        }
    }
}

data class MenuAction(
    val label: String,
    val isDanger: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun KebabMenuButton(actions: List<MenuAction>) {
    val c = LocalHybridColors.current
    var open by remember { mutableStateOf(false) }
    val bgCol by animateColorAsState(
        targetValue = if (open) c.card2 else Color.Transparent,
        animationSpec = tween(180, easing = HybridEase),
        label = "kebab_bg"
    )
    Box {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(bgCol)
                .pressScale(0.90f) { open = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Menu",
                tint = c.sub,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.background(c.card)
        ) {
            actions.forEach { act ->
                DropdownMenuItem(
                    text = {
                        Text(
                            act.label,
                            color = if (act.isDanger) c.red else c.txt,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    onClick = {
                        open = false
                        act.onClick()
                    }
                )
            }
        }
    }
}

@Composable
fun SmoothAccordion(
    title: @Composable RowScope.() -> Unit,
    initiallyExpanded: Boolean = false,
    animDurationMs: Int = 260,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalHybridColors.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val dur = animDurationMs.coerceAtLeast(1)
    val chevRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = dur, easing = HybridEase),
        label = "acc_chev"
    )
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card2)
            .border(1.dp, c.bdr, shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                content = title
            )
            if (trailing != null) {
                trailing()
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = "▾",
                color = c.sub,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer { rotationZ = chevRotation }
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(dur, easing = HybridEase)) + fadeIn(tween(dur, easing = HybridEase)),
            exit = shrinkVertically(tween(dur, easing = HybridEase)) + fadeOut(tween((dur * 0.75f).toInt().coerceAtLeast(1), easing = HybridEase))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 0.dp, color = Color.Transparent)
            ) {
                HorizontalDivider(color = c.bdr, thickness = 1.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
fun AnimatedProgressRing(
    progress: Float,
    color: Color,
    label: String
) {
    val c = LocalHybridColors.current
    val mult = LocalTransMult.current
    val animProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween((440f * mult).toInt().coerceAtLeast(1), easing = HybridEase),
        label = "ring"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Canvas(modifier = Modifier.size(32.dp)) {
            val stroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            val pad = stroke.width / 2f
            val arcSize = Size(size.width - stroke.width, size.height - stroke.width)
            drawArc(
                color = c.bdr,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = stroke
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * animProgress,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = stroke
            )
        }
        Text(
            text = label,
            color = c.sub,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
fun GpsRouteCanvas(
    points: List<GpsPoint>,
    strokeColor: Color,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) return
    val c = LocalHybridColors.current
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.card2.copy(alpha = 0.7f))
            .border(1.dp, c.bdr, RoundedCornerShape(10.dp))
    ) {
        val minLat = points.minOf { it.lat }
        val maxLat = points.maxOf { it.lat }
        val minLon = points.minOf { it.lon }
        val maxLon = points.maxOf { it.lon }
        val latSpan = (maxLat - minLat).takeIf { it > 1e-6 } ?: 1e-4
        val lonSpan = (maxLon - minLon).takeIf { it > 1e-6 } ?: 1e-4
        val pad = 16.dp.toPx()
        val w = (size.width - pad * 2).coerceAtLeast(1f)
        val h = (size.height - pad * 2).coerceAtLeast(1f)

        val path = Path()
        points.forEachIndexed { idx, pt ->
            val x = pad + ((pt.lon - minLon) / lonSpan).toFloat() * w
            val y = pad + (1f - ((pt.lat - minLat) / latSpan).toFloat()) * h
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Start & End markers
        val startX = pad + ((points.first().lon - minLon) / lonSpan).toFloat() * w
        val startY = pad + (1f - ((points.first().lat - minLat) / latSpan).toFloat()) * h
        val endX = pad + ((points.last().lon - minLon) / lonSpan).toFloat() * w
        val endY = pad + (1f - ((points.last().lat - minLat) / latSpan).toFloat()) * h
        drawCircle(c.grn, radius = 4.5.dp.toPx(), center = Offset(startX, startY))
        drawCircle(c.red, radius = 4.5.dp.toPx(), center = Offset(endX, endY))
    }
}

/**
 * Full-card translucent GPS route watermark matching power-cardio-trainer.web.app's
 * `.route-bg` / `@keyframes drawRoute` visual overlay across logged run cards.
 */
@Composable
fun GpsRouteWatermark(
    points: List<GpsPoint>,
    strokeColor: Color,
    modifier: Modifier = Modifier,
    animDurationMs: Int = 1100
) {
    if (points.size < 2) return
    val c = LocalHybridColors.current
    val progress = remember(points) { Animatable(0f) }

    LaunchedEffect(points) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = animDurationMs.coerceAtLeast(10),
                easing = FastOutSlowInEasing
            )
        )
    }

    Canvas(modifier = modifier) {
        val meanLatRad = Math.toRadians(points.map { it.lat }.average())
        val lonScale = cos(meanLatRad).coerceIn(0.25, 1.0)

        val xs = points.map { it.lon * lonScale }
        val ys = points.map { it.lat }
        val minX = xs.min()
        val maxX = xs.max()
        val minY = ys.min()
        val maxY = ys.max()
        val spanX = (maxX - minX).takeIf { it > 1e-6 } ?: 1e-4
        val spanY = (maxY - minY).takeIf { it > 1e-6 } ?: 1e-4

        // Aspect-preserving fit inside card with generous breathing room
        val padX = size.width * 0.10f
        val padTop = size.height * 0.16f
        val padBottom = size.height * 0.10f
        val availW = (size.width - padX * 2f).coerceAtLeast(1f)
        val availH = (size.height - padTop - padBottom).coerceAtLeast(1f)

        val scale = min(availW / spanX.toFloat(), availH / spanY.toFloat())
        val drawnW = spanX.toFloat() * scale
        val drawnH = spanY.toFloat() * scale
        val offsetX = padX + (availW - drawnW) / 2f
        val offsetY = padTop + (availH - drawnH) / 2f

        val fullPath = Path()
        for (i in points.indices) {
            val px = offsetX + (xs[i] - minX).toFloat() * scale
            val py = offsetY + (maxY - ys[i]).toFloat() * scale
            if (i == 0) fullPath.moveTo(px, py) else fullPath.lineTo(px, py)
        }

        val measure = PathMeasure()
        measure.setPath(fullPath, false)
        val drawPath = Path()
        val segLen = measure.length * progress.value
        if (segLen > 0f) {
            measure.getSegment(0f, segLen, drawPath, true)
        }

        val glowAlpha = if (c.isDark) 0.11f else 0.09f
        val lineAlpha = if (c.isDark) 0.25f else 0.22f

        // Soft outer halo stroke
        drawPath(
            path = drawPath,
            color = strokeColor.copy(alpha = glowAlpha),
            style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Main crisp translucent watermark stroke
        drawPath(
            path = drawPath,
            color = strokeColor.copy(alpha = lineAlpha),
            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Subtle endpoint markers once path completes
        if (progress.value > 0.92f) {
            val startX = offsetX + (xs.first() - minX).toFloat() * scale
            val startY = offsetY + (maxY - ys.first()).toFloat() * scale
            val endX = offsetX + (xs.last() - minX).toFloat() * scale
            val endY = offsetY + (maxY - ys.last()).toFloat() * scale
            drawCircle(strokeColor.copy(alpha = lineAlpha * 1.25f), radius = 5.dp.toPx(), center = Offset(startX, startY))
            drawCircle(strokeColor.copy(alpha = lineAlpha * 1.25f), radius = 5.dp.toPx(), center = Offset(endX, endY))
        }
    }
}

@Composable
fun TopAppBarHeader(
    ui: AppUiState,
    onOpenAccounts: () -> Unit,
    onOpenJson: () -> Unit,
    onToggleTheme: () -> Unit,
    onQuickEdit: (String) -> Unit
) {
    val c = LocalHybridColors.current
    val (badgeTxt, badgeCol) = when (ui.syncStatus) {
        SyncStatus.LOCAL_SAVED -> "SAVED ✓" to c.grn
        SyncStatus.SYNCING -> "SYNCING..." to c.indL
        SyncStatus.CLOUD_SYNCED -> "CLOUD ✓" to c.grn
        SyncStatus.OFFLINE -> "OFFLINE" to c.amb
        SyncStatus.ERROR -> "SYNC ERR" to c.red
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            // Brand Indigo Dumbbell Icon
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF6366F1)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FitnessCenter,
                    contentDescription = "Hybrid Tracker",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = ui.state.titles.appTitle,
                        color = c.txt,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    QuickEditPen(ui.state.qeMode) { onQuickEdit("appTitle") }
                }
                ui.activeUser?.let { user ->
                    Text(
                        text = "${user.displayName} · ${ui.activeRegimen.name}",
                        color = c.sub,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            StatusPill(
                text = badgeTxt,
                color = badgeCol,
                borderColor = badgeCol.copy(alpha = 0.3f)
            )
            // User Profile Avatar Chip (Multi-User Switcher)
            val userCol = parseHexColor(ui.activeUser?.avatarColorHex ?: "#4f46e5")
            val initials = (ui.activeUser?.displayName ?: "A").take(1).uppercase(Locale.US)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(userCol)
                    .border(1.5.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                    .pressScale(0.90f, onClick = onOpenAccounts),
                contentAlignment = Alignment.Center
            ) {
                Text(initials, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
            }
            // JSON Backup button
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.card)
                    .border(1.dp, c.bdr, RoundedCornerShape(10.dp))
                    .pressScale(0.90f, onClick = onOpenJson),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "JSON Backup",
                    tint = c.sub,
                    modifier = Modifier.size(16.dp)
                )
            }
            // Theme Toggle button with smooth icon flip
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.card)
                    .border(1.dp, c.bdr, RoundedCornerShape(10.dp))
                    .pressScale(0.90f, onClick = onToggleTheme),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = c.isDark,
                    transitionSpec = {
                        (scaleIn(initialScale = 0.6f, animationSpec = tween(200, easing = HybridEase)) +
                            fadeIn(tween(200, easing = HybridEase))) togetherWith
                            (scaleOut(targetScale = 0.6f, animationSpec = tween(140)) + fadeOut(tween(140)))
                    },
                    label = "theme_icon"
                ) { dark ->
                    Text(
                        text = if (dark) "☾" else "☀",
                        color = c.sub,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun WeekStripHeaderCard(
    ui: AppUiState,
    rings: WeeklyRings,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onSelectWeek: (Int) -> Unit,
    onQuickEditCountdown: () -> Unit
) {
    val c = LocalHybridColors.current
    val curWk = ui.plan.getOrNull(ui.state.wk - 1) ?: ui.plan.first()
    val wkLabel = ui.state.wkTitles["w${curWk.w}"]
        ?: "W${curWk.w} · ${String.format(Locale.US, "%.1f", curWk.mi)}mi ${curWk.phase}"

    val wkOptions = ui.plan.map { wk ->
        val lbl = ui.state.wkTitles["w${wk.w}"]
            ?: "W${wk.w} · ${String.format(Locale.US, "%.1f", wk.mi)}mi ${wk.phase}"
        wk.w.toString() to lbl
    }

    HybridCard(contentPadding = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Countdown Box
            Column(modifier = Modifier.widthIn(min = 56.dp)) {
                Text(
                    text = "${ui.daysToRace}d",
                    color = c.amb,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = ui.state.titles.countdownLbl,
                        color = c.sub,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    QuickEditPen(ui.state.qeMode, onQuickEditCountdown)
                }
            }

            // Week Selector
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(c.card2)
                        .border(1.dp, c.bdr, RoundedCornerShape(9.dp))
                        .pressScale(0.90f, enabled = ui.state.wk > 1, onClick = onPrevWeek),
                    contentAlignment = Alignment.Center
                ) {
                    Text("‹", color = if (ui.state.wk > 1) c.sub else c.mut.copy(alpha = 0.4f), fontSize = 18.sp, fontWeight = FontWeight.Black)
                }

                CompactDropdown(
                    selectedLabel = wkLabel,
                    options = wkOptions,
                    onSelect = { it.toIntOrNull()?.let(onSelectWeek) },
                    modifier = Modifier.weight(1f),
                    height = 32.dp
                )

                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(c.card2)
                        .border(1.dp, c.bdr, RoundedCornerShape(9.dp))
                        .pressScale(0.90f, enabled = ui.state.wk < ui.plan.size, onClick = onNextWeek),
                    contentAlignment = Alignment.Center
                ) {
                    Text("›", color = if (ui.state.wk < ui.plan.size) c.sub else c.mut.copy(alpha = 0.4f), fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            }

            // Weekly Progress Rings
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                val miPct = if (rings.miTot > 0.0) (rings.miDone / rings.miTot).toFloat() else 0f
                val stPct = if (rings.stTot > 0) rings.stDone.toFloat() / rings.stTot.toFloat() else 0f
                val miDoneFmt = String.format(Locale.US, "%.1f", rings.miDone).removeSuffix(".0")
                val miTotFmt = String.format(Locale.US, "%.1f", rings.miTot).removeSuffix(".0")
                AnimatedProgressRing(
                    progress = miPct,
                    color = c.grn,
                    label = "$miDoneFmt/${miTotFmt}mi"
                )
                AnimatedProgressRing(
                    progress = stPct,
                    color = c.indL,
                    label = "${rings.stDone}/${rings.stTot}s"
                )
            }
        }
    }
}

@Composable
fun FloatingRestTimerBar(
    timer: RestTimerState,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalHybridColors.current
    val dur = LocalModalAnimMs.current.coerceAtLeast(1)
    AnimatedVisibility(
        visible = timer.running,
        enter = slideInVertically(tween(dur, easing = HybridEase)) { it } +
            scaleIn(initialScale = 0.96f, animationSpec = tween(dur, easing = HybridEase)) +
            fadeIn(tween(dur, easing = HybridEase)),
        exit = slideOutVertically(tween((dur * 0.8f).toInt().coerceAtLeast(1), easing = HybridEase)) { it } +
            fadeOut(tween((dur * 0.7f).toInt().coerceAtLeast(1))),
        modifier = modifier
    ) {
        val m = timer.remainingSec / 60
        val s = timer.remainingSec % 60
        val formatted = "$m:${if (s < 10) "0" else ""}$s"
        val shape = RoundedCornerShape(14.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(shape)
                .background(c.card.copy(alpha = 0.96f))
                .border(1.5.dp, c.indL, shape)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LivePulsingDot(color = c.indL, active = timer.running, size = 7.dp)
                Text("REST", color = c.sub, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text(
                    text = formatted,
                    color = c.indL,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallActionChip("-15s", c.card2, c.txt, c.bdr2) { onAdjust(-15) }
                SmallActionChip("+15s", c.card2, c.txt, c.bdr2) { onAdjust(15) }
                SmallActionChip("Skip", c.red.copy(alpha = 0.16f), c.red, c.red.copy(alpha = 0.4f), onSkip)
            }
        }
    }
}

@Composable
fun SmallActionChip(
    text: String,
    bg: Color,
    fg: Color,
    border: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .pressScale(0.94f, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun HybridBottomNavBar(
    activeTab: String,
    titles: TitleConfig,
    onSelectTab: (String) -> Unit
) {
    val c = LocalHybridColors.current
    val segMs = LocalSegAnimMs.current.coerceAtLeast(1)
    val items: List<Triple<String, String, ImageVector>> = listOf(
        Triple("today", titles.navToday, Icons.Rounded.Bolt),
        Triple("plan", titles.navPlan, Icons.Rounded.CalendarMonth),
        Triple("coach", titles.navCoach, Icons.AutoMirrored.Rounded.ShowChart),
        Triple("settings", titles.navSettings, Icons.Rounded.Settings)
    )
    val activeIdx = items.indexOfFirst { it.first == activeTab }.coerceAtLeast(0)
    Surface(
        color = if (c.isDark) Color(0xEB0B0F19) else Color(0xF0FFFFFF),
        border = BorderStroke(1.dp, c.bdr)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            val gap = 4.dp
            val slotW = (maxWidth - gap * (items.size - 1)) / items.size
            val pillOffset by animateDpAsState(
                targetValue = (slotW + gap) * activeIdx,
                animationSpec = tween(durationMillis = segMs, easing = HybridEase),
                label = "nav_pill_offset"
            )

            // Gliding active tab highlight pill matching the segmented toggle feel
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(slotW)
                    .height(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.ind.copy(alpha = 0.16f))
                    .border(1.dp, c.indL.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                items.forEach { (id, label, icon) ->
                    val selected = activeTab == id
                    val tintCol by animateColorAsState(
                        targetValue = if (selected) c.indL else c.sub,
                        animationSpec = tween(durationMillis = segMs, easing = HybridEase),
                        label = "nav_tint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1f,
                        animationSpec = tween(durationMillis = segMs, easing = HybridEase),
                        label = "nav_icon_scale"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .pressScale(0.94f) { onSelectTab(id) }
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = tintCol,
                            modifier = Modifier
                                .size(19.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = label,
                            color = tintCol,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ToastOverlay(message: String?, modifier: Modifier = Modifier) {
    val c = LocalHybridColors.current
    val dur = LocalModalAnimMs.current.coerceAtLeast(1)
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(tween(dur, easing = HybridEase)) { -it } +
            scaleIn(initialScale = 0.92f, animationSpec = tween(dur, easing = HybridEase)) +
            fadeIn(tween(dur, easing = HybridEase)),
        exit = slideOutVertically(tween((dur * 0.75f).toInt().coerceAtLeast(1), easing = HybridEase)) { -it } +
            fadeOut(tween((dur * 0.75f).toInt().coerceAtLeast(1))),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFF0F172A))
                .border(1.dp, c.indL, RoundedCornerShape(999.dp))
                .padding(horizontal = 16.dp, vertical = 9.dp)
        ) {
            Text(
                text = message.orEmpty(),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
