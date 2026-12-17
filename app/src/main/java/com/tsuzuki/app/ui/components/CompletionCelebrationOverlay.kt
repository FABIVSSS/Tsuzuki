package com.tsuzuki.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tsuzuki.app.data.MangaEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val sizeW: Float,
    val sizeH: Float,
    val colorIndex: Int,
    val rotationStart: Float,
    val rotationSpeed: Float,
    val isCircle: Boolean
)

@Composable
fun CompletionCelebrationOverlay(
    manga: MangaEntry,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val confettiProgress = remember(manga.id) { Animatable(0f) }
    val cardScale = remember(manga.id) { Animatable(0.72f) }
    val cardAlpha = remember(manga.id) { Animatable(0f) }

    val particles = remember(manga.id) {
        val rng = Random(manga.id.toLong() * 31L + System.currentTimeMillis())
        List(56) {
            ConfettiParticle(
                angleRad = (rng.nextFloat() * 2f * PI).toFloat(),
                speed = 260f + rng.nextFloat() * 680f,
                sizeW = 10f + rng.nextFloat() * 14f,
                sizeH = 6f + rng.nextFloat() * 10f,
                colorIndex = rng.nextInt(6),
                rotationStart = rng.nextFloat() * 360f,
                rotationSpeed = (rng.nextFloat() - 0.5f) * 720f,
                isCircle = rng.nextFloat() < 0.25f
            )
        }
    }

    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        Color(0xFFFFD54F),
        Color(0xFF69F0AE),
        MaterialTheme.colorScheme.secondary,
        Color(0xFFFF5C77),
        Color(0xFF4DD0E1)
    )

    LaunchedEffect(manga.id) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        launch {
            confettiProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2200, easing = LinearEasing)
            )
        }
        launch {
            cardScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            cardAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        }
        delay(2300)
        cardAlpha.animateTo(0f, animationSpec = tween(durationMillis = 320))
        onDismiss()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f * cardAlpha.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        // Confetti burst
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = confettiProgress.value
            val alpha = (1f - ((t - 0.55f) / 0.45f).coerceIn(0f, 1f))
            if (alpha <= 0f) return@Canvas
            val cx = size.width / 2f
            val cy = size.height * 0.44f
            val gravity = 1150f

            for (p in particles) {
                val vx = cos(p.angleRad) * p.speed
                val vy = sin(p.angleRad) * p.speed - 220f
                val x = cx + vx * t
                val y = cy + vy * t + 0.5f * gravity * t * t
                val rot = p.rotationStart + p.rotationSpeed * t
                val color = palette[p.colorIndex % palette.size].copy(alpha = alpha)

                withTransform({
                    rotate(degrees = rot, pivot = Offset(x, y))
                }) {
                    if (p.isCircle) {
                        drawCircle(color = color, radius = p.sizeH * 0.6f, center = Offset(x, y))
                    } else {
                        drawRect(
                            color = color,
                            topLeft = Offset(x - p.sizeW / 2f, y - p.sizeH / 2f),
                            size = Size(p.sizeW, p.sizeH)
                        )
                    }
                }
            }
        }

        // Celebration card
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .padding(horizontal = 36.dp)
                .scale(cardScale.value)
                .alpha(cardAlpha.value)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFD54F).copy(alpha = 0.22f))
                ) {
                    Icon(
                        Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = Color(0xFFFFCA28),
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    "Lettura completata!",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                if (!manga.coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = manga.coverUrl,
                        contentDescription = manga.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 64.dp, height = 90.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                    )
                }
                Text(
                    manga.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                val total = manga.effectiveTotalChapters ?: manga.progress
                if (total > 0) {
                    Text(
                        "$total capitoli letti",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
