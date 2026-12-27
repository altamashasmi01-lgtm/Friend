package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppLanguage
import com.example.data.avatarBadgeById
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceElevated
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun ArenaBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "arena_glow")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBg, ObsidianDeep, Color(0xFF0B1022))
                )
            )
            .drawBehind {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ElectricCyan.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(w * (0.15f + 0.12f * drift), h * 0.12f),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * (0.15f + 0.12f * drift), h * 0.12f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ElectricViolet.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(w * (0.88f - 0.10f * drift), h * 0.38f),
                        radius = w * 0.78f
                    ),
                    radius = w * 0.78f,
                    center = Offset(w * (0.88f - 0.10f * drift), h * 0.38f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(WarmGold.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.92f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.5f, h * 0.92f)
                )
            },
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    elevated: Boolean = false,
    accentBorder: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (accentBorder != null) {
        Brush.linearGradient(
            listOf(accentBorder.copy(alpha = 0.85f), accentBorder.copy(alpha = 0.25f))
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.18f),
                ElectricViolet.copy(alpha = 0.22f),
                ElectricCyan.copy(alpha = 0.18f)
            )
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (elevated) GlassSurfaceElevated else GlassSurface)
            .border(BorderStroke(1.dp, borderBrush), shape),
        content = content
    )
}

@Composable
fun BrandTopBar(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    onLockApp: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (leadingContent != null) {
                leadingContent()
            } else {
                BrandEmblem(size = 36.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Team Quiz",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (trailingText != null) {
                        Text(
                            text = trailingText,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            LanguageTogglePill(
                language = language,
                onClick = onToggleLanguage
            )
            if (trailingAction != null) {
                trailingAction()
            }
            if (onLockApp != null) {
                IconButton(
                    onClick = onLockApp,
                    modifier = Modifier.testTag("lock_app_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Lock app",
                        tint = WarmGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (onSignOut != null) {
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Logout,
                        contentDescription = "Sign out",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BrandEmblem(size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_team_quiz_emblem)
    } else null

    AsyncImage(
        model = R.drawable.img_team_quiz_emblem,
        contentDescription = "Team Quiz emblem",
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(ElectricCyan, ElectricViolet)),
                shape = RoundedCornerShape(size * 0.28f)
            )
    )
}

@Composable
fun LanguageTogglePill(
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = GlassSurfaceElevated,
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("language_toggle_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = "Toggle Hindi or English",
                tint = ElectricCyan,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (language == AppLanguage.EN) "EN ↔ हिं" else "हिं ↔ EN",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun AvatarBadgeCircle(
    avatarId: String,
    size: Dp = 48.dp,
    selected: Boolean = false,
    showHostCrown: Boolean = false,
    modifier: Modifier = Modifier
) {
    val badge = avatarBadgeById(avatarId)
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(badge.primaryColor, badge.secondaryColor))
                )
                .border(
                    width = if (selected) 2.5.dp else 1.5.dp,
                    color = if (selected) TextPrimary else Color.White.copy(alpha = 0.35f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = badge.icon,
                contentDescription = badge.labelEn,
                tint = Color.White,
                modifier = Modifier.size(size * 0.52f)
            )
        }
        if (showHostCrown) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(size * 0.38f)
                    .clip(CircleShape)
                    .background(WarmGold)
                    .border(1.5.dp, ObsidianBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = "Host crown",
                    tint = InkOnAccent,
                    modifier = Modifier.size(size * 0.24f)
                )
            }
        }
    }
}

@Composable
fun PrimaryGlowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    testTag: String = "primary_button",
    leadingIcon: (@Composable () -> Unit)? = null,
    colors: List<Color> = listOf(ElectricCyan, ElectricViolet)
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !isLoading) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "btn_scale"
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .scale(scale)
            .height(54.dp)
            .clip(shape)
            .background(
                if (enabled) Brush.horizontalGradient(colors)
                else Brush.horizontalGradient(listOf(GlassBorder, GlassBorder))
            )
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = InkOnAccent,
                strokeWidth = 2.5.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) InkOnAccent else TextSecondary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun CountdownRing(
    remainingSeconds: Float,
    totalSeconds: Int,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val progress = if (totalSeconds > 0) (remainingSeconds / totalSeconds.toFloat()).coerceIn(0f, 1f) else 0f
    val smoothProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 80, easing = LinearEasing),
        label = "timer_arc"
    )
    val activeColor = when {
        remainingSeconds > totalSeconds * 0.5f -> ElectricCyan
        remainingSeconds > 4f -> WarmGold
        else -> CoralDanger
    }
    val pulseTransition = rememberInfiniteTransition(label = "timer_pulse")
    val urgentScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (remainingSeconds in 0.1f..4.2f) 1.09f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "urgent_scale"
    )

    Box(
        modifier = modifier
            .size(size)
            .scale(urgentScale),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 7.dp.toPx()
            val inset = strokePx / 2f + 4.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            // Soft outer glow halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(activeColor.copy(alpha = 0.28f), Color.Transparent),
                    radius = this.size.minDimension * 0.54f
                ),
                radius = this.size.minDimension * 0.54f
            )

            // Track ring
            drawArc(
                color = Color.White.copy(alpha = 0.12f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Glowing progress sweep
            drawArc(
                color = activeColor.copy(alpha = 0.35f),
                startAngle = -90f,
                sweepAngle = 360f * smoothProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx + 6.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = 360f * smoothProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = remainingSeconds.roundToInt().coerceAtLeast(0).toString(),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = if (remainingSeconds <= 4f && remainingSeconds > 0f) CoralDanger else TextPrimary
            )
        }
    }
}

@Composable
fun FloatingEmojiBubble(
    emoji: String,
    modifier: Modifier = Modifier
) {
    val anim = rememberInfiniteTransition(label = "emoji_pop")
    val rise by anim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rise"
    )
    Surface(
        shape = CircleShape,
        color = GlassSurfaceElevated,
        border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.6f)),
        modifier = modifier.alpha((1f - rise * 0.25f).coerceIn(0.4f, 1f))
    ) {
        Text(
            text = emoji,
            fontSize = 20.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private data class ConfettiParticle(
    val xFraction: Float,
    val startDelay: Float,
    val speed: Float,
    val driftAmp: Float,
    val driftFreq: Float,
    val sizeDp: Float,
    val rotationSpeed: Float,
    val color: Color
)

@Composable
fun ConfettiCanvas(modifier: Modifier = Modifier) {
    val palette = remember {
        listOf(WarmGold, ElectricCyan, ElectricViolet, EmeraldSuccess, CoralDanger, Color(0xFFFFFFFF))
    }
    val particles = remember {
        List(72) { idx ->
            val r = Random(idx * 97 + 13)
            ConfettiParticle(
                xFraction = r.nextFloat(),
                startDelay = r.nextFloat() * 0.8f,
                speed = 0.14f + r.nextFloat() * 0.22f,
                driftAmp = 14f + r.nextFloat() * 34f,
                driftFreq = 1.5f + r.nextFloat() * 2.5f,
                sizeDp = 5f + r.nextFloat() * 6f,
                rotationSpeed = (r.nextFloat() - 0.5f) * 320f,
                color = palette[idx % palette.size]
            )
        }
    }

    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                elapsedSeconds = ((now - startNanos) / 1_000_000L)
            }
        }
    }
    val timeSec = elapsedSeconds / 1000f

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        particles.forEach { p ->
            val localTime = (timeSec - p.startDelay).coerceAtLeast(0f)
            val yFrac = (localTime * p.speed) % 1.25f - 0.12f
            val x = p.xFraction * w + sin(localTime * p.driftFreq * PI).toFloat() * p.driftAmp
            val y = yFrac * h
            val rectSize = p.sizeDp.dp.toPx()
            rotate(degrees = localTime * p.rotationSpeed, pivot = Offset(x, y)) {
                drawRect(
                    color = p.color.copy(alpha = 0.88f),
                    topLeft = Offset(x - rectSize / 2f, y - rectSize * 0.3f),
                    size = Size(rectSize, rectSize * 0.6f)
                )
            }
        }
    }
}

@Composable
fun StatPill(
    label: String,
    accent: Color = ElectricCyan,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}
