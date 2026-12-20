package com.sudokunoads.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudokunoads.app.model.BottomTab
import com.sudokunoads.app.model.StrategyLesson
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 6.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color(0x140E1A2B),
                spotColor = Color(0x1A0E1A2B)
            )
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = containerColor,
        tonalElevation = 0.dp
    ) {
        Column(content = content)
    }
}

@Composable
fun TopBackBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    accentTitlePart: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(Modifier.width(4.dp))
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (accentTitlePart != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = accentTitlePart,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun PillBadge(
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    text: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    showDot: Boolean = false
) {
    Surface(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(50), ambientColor = Color(0x12000000), spotColor = Color(0x18000000))
            .clip(RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(50)
    ) {
        Box {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = SansFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 5.dp)
                        .size(8.dp)
                        .background(AccentRed, CircleShape)
                )
            }
        }
    }
}

/** Crisp pill switch matching the blue/gray toggles from screenshots 04–07 & 12. */
@Composable
fun EditorialSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    thumbIcon: ImageVector? = null
) {
    val trackW = if (compact) 42.dp else 50.dp
    val trackH = if (compact) 24.dp else 28.dp
    val thumbSize = if (compact) 19.dp else 22.dp
    val pad = (trackH - thumbSize) / 2

    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else Color(0xFFA7B0BC),
        animationSpec = tween(180),
        label = "trackColor"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) trackW - thumbSize - pad else pad,
        animationSpec = tween(180),
        label = "thumbOffset"
    )

    Box(
        modifier = modifier
            .size(width = trackW, height = trackH)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(thumbSize)
                .shadow(2.dp, CircleShape)
                .background(Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (thumbIcon != null) {
                Icon(
                    imageVector = thumbIcon,
                    contentDescription = null,
                    tint = if (checked) MaterialTheme.colorScheme.primary else Color(0xFF7D8794),
                    modifier = Modifier.size(thumbSize * 0.68f)
                )
            }
        }
    }
}

@Composable
fun EditorialBottomBar(
    currentTab: BottomTab,
    onSelect: (BottomTab) -> Unit
) {
    val strings = LocalStrings.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp), ambientColor = Color(0x14000000)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                icon = Icons.Rounded.Home,
                label = strings.tabHome,
                selected = currentTab == BottomTab.HOME,
                onClick = { onSelect(BottomTab.HOME) }
            )
            BottomNavItem(
                icon = Icons.AutoMirrored.Rounded.AltRoute,
                label = strings.tabArrows,
                selected = currentTab == BottomTab.ARROWS,
                onClick = { onSelect(BottomTab.ARROWS) }
            )
            BottomNavItem(
                icon = Icons.Rounded.Person,
                label = strings.tabPersonal,
                selected = currentTab == BottomTab.PERSONAL,
                onClick = { onSelect(BottomTab.PERSONAL) }
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(25.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = SerifFont,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 12.sp
            ),
            color = color
        )
    }
}

/** Playful vector trophy card illustration for Daily Challenge (replaces external raster). */
@Composable
fun TrophyIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val goldGrad = Brush.linearGradient(
            colors = listOf(Color(0xFFFFDF7A), Color(0xFFF3B03A), Color(0xFFC47B14)),
            start = Offset(w * 0.2f, 0f),
            end = Offset(w * 0.85f, h * 0.85f)
        )
        // Base plinth
        drawRoundRect(
            color = Color(0xFF2B2825),
            topLeft = Offset(w * 0.24f, h * 0.78f),
            size = Size(w * 0.52f, h * 0.16f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        drawRoundRect(
            color = Color(0xFFE7B84E),
            topLeft = Offset(w * 0.36f, h * 0.82f),
            size = Size(w * 0.28f, h * 0.08f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        // Stem
        drawRoundRect(
            brush = goldGrad,
            topLeft = Offset(w * 0.42f, h * 0.54f),
            size = Size(w * 0.16f, h * 0.26f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        // Cup bowl
        val cup = Path().apply {
            moveTo(w * 0.22f, h * 0.18f)
            lineTo(w * 0.78f, h * 0.18f)
            cubicTo(w * 0.78f, h * 0.52f, w * 0.62f, h * 0.60f, w * 0.50f, h * 0.60f)
            cubicTo(w * 0.38f, h * 0.60f, w * 0.22f, h * 0.52f, w * 0.22f, h * 0.18f)
            close()
        }
        drawPath(cup, brush = goldGrad)
        // Side handles
        drawArc(
            color = Color(0xFFE5A42A),
            startAngle = 95f,
            sweepAngle = 175f,
            useCenter = false,
            topLeft = Offset(w * 0.09f, h * 0.21f),
            size = Size(w * 0.26f, h * 0.24f),
            style = Stroke(width = w * 0.06f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color(0xFFE5A42A),
            startAngle = -90f,
            sweepAngle = 175f,
            useCenter = false,
            topLeft = Offset(w * 0.65f, h * 0.21f),
            size = Size(w * 0.26f, h * 0.24f),
            style = Stroke(width = w * 0.06f, cap = StrokeCap.Round)
        )
        // Star shine on cup
        drawCircle(
            color = Color(0x99FFFFFF),
            radius = w * 0.07f,
            center = Offset(w * 0.40f, h * 0.31f)
        )
    }
}

/** Tactile wooden-tile arrows illustration matching the Arrows GO! card from screenshot 01. */
@Composable
fun ArrowsCardIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = w * 0.08f
        val innerW = w - pad * 2
        val innerH = h - pad * 2

        // Tilted-feel wooden board background
        drawRoundRect(
            color = Color(0x28000000),
            topLeft = Offset(pad + 3f, pad + 6f),
            size = Size(innerW, innerH),
            cornerRadius = CornerRadius(24f, 24f)
        )
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFFF3E2C5), Color(0xFFE2C9A2))),
            topLeft = Offset(pad, pad),
            size = Size(innerW, innerH),
            cornerRadius = CornerRadius(24f, 24f)
        )
        drawRoundRect(
            color = Color(0xFFC29E6E),
            topLeft = Offset(pad, pad),
            size = Size(innerW, innerH),
            cornerRadius = CornerRadius(24f, 24f),
            style = Stroke(width = 3f)
        )

        fun drawMiniArrow(points: List<Pair<Float, Float>>, color: Color) {
            val stroke = Stroke(width = w * 0.042f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val p = Path().apply {
                moveTo(pad + innerW * points[0].first, pad + innerH * points[0].second)
                for (i in 1 until points.size) {
                    lineTo(pad + innerW * points[i].first, pad + innerH * points[i].second)
                }
            }
            drawPath(p, color = color, style = stroke)
            val a = points[points.size - 2]
            val b = points.last()
            val ex = pad + innerW * b.first
            val ey = pad + innerH * b.second
            val dx = b.first - a.first
            val dy = b.second - a.second
            val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            val ux = dx / len
            val uy = dy / len
            val headLen = w * 0.085f
            val headW = w * 0.055f
            val headPath = Path().apply {
                moveTo(ex + ux * headLen * 0.45f, ey + uy * headLen * 0.45f)
                lineTo(ex - ux * headLen * 0.55f - uy * headW, ey - uy * headLen * 0.55f + ux * headW)
                lineTo(ex - ux * headLen * 0.55f + uy * headW, ey - uy * headLen * 0.55f - ux * headW)
                close()
            }
            drawPath(headPath, color = color)
        }

        drawMiniArrow(listOf(0.16f to 0.52f, 0.16f to 0.18f, 0.44f to 0.18f, 0.44f to 0.36f, 0.62f to 0.36f), Color(0xFFD63B30))
        drawMiniArrow(listOf(0.84f to 0.46f, 0.84f to 0.18f, 0.62f to 0.18f), Color(0xFF2E8555))
        drawMiniArrow(listOf(0.18f to 0.84f, 0.18f to 0.66f, 0.56f to 0.66f, 0.56f to 0.82f, 0.82f to 0.82f), Color(0xFF454E5A))
        drawMiniArrow(listOf(0.34f to 0.50f, 0.72f to 0.50f, 0.72f to 0.66f), Color(0xFF2E8555))
        drawMiniArrow(listOf(0.86f to 0.62f, 0.86f to 0.70f), Color(0xFFD63B30))
    }
}

/** Playful vector gift icon for the Daily Reward box. */
@Composable
fun GiftBoxIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Box body
        drawRoundRect(
            color = Color(0xFF2E70E8),
            topLeft = Offset(w * 0.14f, h * 0.38f),
            size = Size(w * 0.72f, h * 0.52f),
            cornerRadius = CornerRadius(10f, 10f)
        )
        // Lid
        drawRoundRect(
            color = Color(0xFF4788FF),
            topLeft = Offset(w * 0.08f, h * 0.24f),
            size = Size(w * 0.84f, h * 0.20f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        // Vertical ribbon
        drawRect(
            color = Color(0xFFF6C642),
            topLeft = Offset(w * 0.43f, h * 0.24f),
            size = Size(w * 0.14f, h * 0.66f)
        )
        // Bow loops
        drawOval(
            color = Color(0xFFF6C642),
            topLeft = Offset(w * 0.25f, h * 0.08f),
            size = Size(w * 0.24f, h * 0.20f),
            style = Stroke(width = w * 0.07f)
        )
        drawOval(
            color = Color(0xFFF6C642),
            topLeft = Offset(w * 0.51f, h * 0.08f),
            size = Size(w * 0.24f, h * 0.20f),
            style = Stroke(width = w * 0.07f)
        )
    }
}

/** Clean offline avatar badges for Personal screen. */
@Composable
fun PlayerAvatar(index: Int, name: String, size: Dp = 64.dp, onClick: (() -> Unit)? = null) {
    val palettes = listOf(
        listOf(Color(0xFF3E8E7E), Color(0xFF1D5EE0)),
        listOf(Color(0xFFF09D2B), Color(0xFFE05A47)),
        listOf(Color(0xFF6B63F6), Color(0xFF39A0ED)),
        listOf(Color(0xFF27AE60), Color(0xFF1B8089)),
        listOf(Color(0xFFE8649A), Color(0xFF8A4FFF))
    )
    val emojis = listOf("\uD83E\uDD8E", "\uD83E\uDD8A", "\uD83D\uDC27", "\uD83E\uDD89", "\uD83D\uDC31")
    val pal = palettes[index.mod(palettes.size)]
    Box(
        modifier = Modifier
            .size(size)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.linearGradient(pal))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = emojis.getOrElse(index.mod(emojis.size)) { name.take(1).uppercase() },
            fontSize = (size.value * 0.44f).sp
        )
    }
}

/** Interactive 9x9 mini-board visual used in Strategies Learn sheets & Basic Rules. */
@Composable
fun StrategyMiniBoard(
    lesson: StrategyLesson,
    modifier: Modifier = Modifier
) {
    val lineColor = Color(0xFFCFD6E2)
    val boxColor = Color(0xFF3D4754)
    val bgPeer = Color(0xFFEAF1FF)
    val bgFocus = Color(0xFFFFF0C7)
    val bgTarget = Color(0xFFBDD4FF)
    val bgElim = Color(0xFFFEE4E2)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .border(2.dp, boxColor, RoundedCornerShape(8.dp))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            for (r in 0 until 9) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    for (c in 0 until 9) {
                        val idx = r * 9 + c
                        val value = lesson.board[idx]
                        val cellNotes = lesson.notes[idx]
                        val elimList = lesson.eliminateNotes[idx].orEmpty()
                        val isTarget = lesson.targetCell == idx
                        val isFocus = idx in lesson.focusCells
                        val isElim = elimList.isNotEmpty()
                        val isPeer = idx in lesson.peerCells

                        val cellBg = when {
                            isTarget -> bgTarget
                            isFocus -> bgFocus
                            isElim -> bgElim
                            isPeer -> bgPeer
                            else -> Color.White
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(cellBg)
                                .border(
                                    width = 0.5.dp,
                                    color = lineColor
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                isTarget && lesson.targetValue != null -> {
                                    Text(
                                        text = lesson.targetValue.toString(),
                                        color = BrandBlue,
                                        fontFamily = SerifFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                                value != 0 -> {
                                    Text(
                                        text = value.toString(),
                                        color = if (isFocus) BrandBlue else Color(0xFF222933),
                                        fontFamily = SerifFont,
                                        fontWeight = if (isFocus) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 15.sp
                                    )
                                }
                                !cellNotes.isNullOrEmpty() -> {
                                    Column(modifier = Modifier.fillMaxSize().padding(1.dp)) {
                                        for (nr in 0 until 3) {
                                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                                for (nc in 0 until 3) {
                                                    val d = nr * 3 + nc + 1
                                                    val present = d in cellNotes
                                                    val elim = d in elimList
                                                    Box(
                                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (present) {
                                                            Text(
                                                                text = d.toString(),
                                                                fontSize = 7.5.sp,
                                                                fontWeight = if (elim || isFocus) FontWeight.Bold else FontWeight.Medium,
                                                                color = when {
                                                                    elim -> AccentRed
                                                                    isFocus -> BrandBlue
                                                                    else -> Color(0xFF5D6775)
                                                                },
                                                                textAlign = TextAlign.Center
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // Crisp 3x3 subgrid lines overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stepX = size.width / 3f
            val stepY = size.height / 3f
            for (i in 1..2) {
                drawLine(boxColor, Offset(stepX * i, 0f), Offset(stepX * i, size.height), strokeWidth = 3.5f)
                drawLine(boxColor, Offset(0f, stepY * i), Offset(size.width, stepY * i), strokeWidth = 3.5f)
            }
        }
    }
}

/** Lightweight confetti burst for Mid-Game Boost (50%) and Win celebrations. */
@Composable
fun ConfettiOverlay(
    triggerKey: Int,
    modifier: Modifier = Modifier
) {
    if (triggerKey <= 0) return
    val progress = remember(triggerKey) { Animatable(0f) }
    val particles = remember(triggerKey) {
        val rng = Random(triggerKey * 1337)
        val colors = listOf(BrandBlue, AccentAmber, AccentGreen, AccentMint, Color(0xFFEC5C8A), Color(0xFF7B61FF))
        List(44) {
            val angle = rng.nextDouble(0.0, Math.PI * 2.0)
            val speed = rng.nextFloat() * 0.45f + 0.18f
            ConfettiParticle(
                angle = angle,
                speed = speed,
                color = colors[it % colors.size],
                size = rng.nextFloat() * 7f + 5f,
                spin = rng.nextFloat() * 6f - 3f
            )
        }
    }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 1500, easing = LinearEasing))
    }

    if (progress.value < 1f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val t = progress.value
            val cx = size.width / 2f
            val cy = size.height * 0.36f
            val alpha = (1f - t * t).coerceIn(0f, 1f)
            for (p in particles) {
                val dist = p.speed * size.width * t
                val x = cx + (cos(p.angle) * dist).toFloat()
                val y = cy + (sin(p.angle) * dist).toFloat() + t * t * size.height * 0.42f
                drawCircle(
                    color = p.color.copy(alpha = alpha),
                    radius = p.size,
                    center = Offset(x, y)
                )
            }
        }
    }
}

private data class ConfettiParticle(
    val angle: Double,
    val speed: Float,
    val color: Color,
    val size: Float,
    val spin: Float
)
