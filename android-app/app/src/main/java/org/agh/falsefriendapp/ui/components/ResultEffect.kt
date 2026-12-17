package org.agh.falsefriendapp.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import org.agh.falsefriendapp.ui.state.ScoreLevel
import org.agh.falsefriendapp.ui.theme.BOMB_BURST_MS
import org.agh.falsefriendapp.ui.theme.BOMB_FUSE_MS
import org.agh.falsefriendapp.ui.theme.BOMB_WOBBLE_DEGREES
import org.agh.falsefriendapp.ui.theme.CONFETTI_COUNT
import org.agh.falsefriendapp.ui.theme.CONFETTI_MS
import org.agh.falsefriendapp.ui.theme.DEBRIS_COUNT
import org.agh.falsefriendapp.ui.theme.PARTICLE_GRAVITY
import org.agh.falsefriendapp.ui.theme.RESULT_EFFECT_DELAY
import org.agh.falsefriendapp.ui.theme.RING_FILL_MIN_MS
import org.agh.falsefriendapp.ui.theme.RING_FILL_MS
import org.agh.falsefriendapp.ui.theme.SHAKE_MS
import org.agh.falsefriendapp.ui.theme.SHAKE_OFFSET
import org.agh.falsefriendapp.ui.theme.SPARKLE_COUNT
import org.agh.falsefriendapp.ui.theme.SPARKLE_MS
import org.agh.falsefriendapp.ui.theme.exerciseColors
import org.agh.falsefriendapp.ui.theme.success
import org.agh.falsefriendapp.ui.theme.warning
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val FULL_TURN = (2 * PI).toFloat()
private const val HALF_TURN = PI.toFloat()
private const val QUARTER_TURN = (PI / 2).toFloat()
private const val MS_PER_SECOND = 1000f
private const val FADE_START = 0.7f

private val CONFETTI_SPEED = 700f..1400f
private val CONFETTI_SIZE = 6f..11f
private val CONFETTI_SPIN = -540f..540f
private val CONFETTI_FLUTTER = 6f..14f
private const val CONFETTI_SPREAD = 0.9f
private const val CONFETTI_DRAG = 2f
private const val CONFETTI_ROUND_CHANCE = 0.25f
private const val CONFETTI_ASPECT = 0.6f

private val DEBRIS_SPEED = 250f..750f
private val DEBRIS_SIZE = 3f..8f
private val DEBRIS_SPIN = -720f..720f
private const val DEBRIS_DRAG = 1.5f

private val SPARKLE_RADIUS = 72f..92f
private val SPARKLE_SIZE = 16f..24f
private val SPARKLE_SPIN = -90f..90f
private const val SPARKLE_JITTER = 0.2f
private const val SPARKLE_MAX_DELAY = 0.35f
private const val SPARKLE_DRIFT = 14f
private const val STAR_INNER = 0.25f

private const val BOMB_POP_END = 0.3f
private const val BOMB_SWELL = 0.15f
private const val BOMB_WOBBLE_CYCLES = 2f
private const val BOMB_WOBBLE_EXTRA_CYCLES = 4f
private const val FLASH_END = 0.35f
private const val FLASH_ALPHA = 0.55f
private const val BOOM_END = 0.55f
private const val BOOM_START_SCALE = 0.6f
private const val BOOM_GROWTH = 0.8f
private const val SHAKE_CYCLES = 4f

private val FLASH_RADIUS = 140.dp
private val EMOJI_SIZE = 56.sp

private class Particle(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val color: Color,
    val spin: Float,
    val flutter: Float,
    val round: Boolean
)

private class Sparkle(
    val angle: Float,
    val radius: Float,
    val size: Float,
    val color: Color,
    val spin: Float,
    val delay: Float
)

@Composable
fun ResultEffectHost(
    level: ScoreLevel?,
    progress: Float,
    content: @Composable (anchor: Modifier, reveal: () -> Float) -> Unit
) {
    var played by rememberSaveable { mutableStateOf(false) }
    var hostCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var anchorCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val startsRevealed = played || level == null || LocalInspectionMode.current
    val reveal = remember { Animatable(if (startsRevealed) 1f else 0f) }
    val fuse = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current

    val scheme = MaterialTheme.colorScheme
    val colors = when (level) {
        ScoreLevel.LOW -> listOf(scheme.error, scheme.primary, scheme.warning, scheme.onSurface)
        ScoreLevel.MEDIUM -> listOf(scheme.warning, scheme.primary)
        ScoreLevel.HIGH -> listOf(
            scheme.primary,
            scheme.secondary,
            scheme.success,
            scheme.warning,
            MaterialTheme.exerciseColors.definitionForeground
        )
        null -> emptyList()
    }
    val flashColor = scheme.warning
    val particles = remember(level, colors) {
        when (level) {
            ScoreLevel.LOW -> debris(colors)
            ScoreLevel.HIGH -> confetti(colors)
            else -> emptyList()
        }
    }
    val sparkles = remember(level, colors) {
        if (level == ScoreLevel.MEDIUM) sparkles(colors) else emptyList()
    }
    val star = remember { starPath() }
    val textMeasurer = rememberTextMeasurer()
    val bomb = remember(textMeasurer) { textMeasurer.measure("💣", TextStyle(fontSize = EMOJI_SIZE)) }
    val boom = remember(textMeasurer) { textMeasurer.measure("💥", TextStyle(fontSize = EMOJI_SIZE)) }
    val isAnchored = anchorCoordinates != null

    LaunchedEffect(level, isAnchored) {
        if (level == null || !isAnchored || played) {
            return@LaunchedEffect
        }
        played = true
        if (currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f) {
            reveal.snapTo(1f)
            return@LaunchedEffect
        }
        delay(RESULT_EFFECT_DELAY)
        reveal.animateTo(1f, tween(ringFillMs(progress), easing = FastOutSlowInEasing))
        if (level == ScoreLevel.LOW) {
            fuse.animateTo(1f, tween(BOMB_FUSE_MS, easing = LinearEasing))
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        burst.animateTo(1f, tween(level.burstMs(), easing = LinearEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = if (level == ScoreLevel.LOW) {
                    shakeOffset(burst.value) * SHAKE_OFFSET.toPx()
                } else {
                    0f
                }
            }
            .onGloballyPositioned { hostCoordinates = it }
    ) {
        content(Modifier.onGloballyPositioned { anchorCoordinates = it }) { reveal.value }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val host = hostCoordinates ?: return@Canvas
            val anchor = anchorCoordinates ?: return@Canvas
            if (!host.isAttached || !anchor.isAttached) {
                return@Canvas
            }
            val center = host.localPositionOf(
                anchor,
                Offset(anchor.size.width / 2f, anchor.size.height / 2f)
            )

            when (level) {
                ScoreLevel.LOW -> drawBomb(center, particles, bomb, boom, flashColor, fuse.value, burst.value)
                ScoreLevel.MEDIUM -> drawSparkles(center, sparkles, star, burst.value)
                ScoreLevel.HIGH -> drawConfetti(center, particles, burst.value)
                null -> Unit
            }
        }
    }
}

private fun ringFillMs(progress: Float): Int {
    return (RING_FILL_MS * progress).roundToInt().coerceAtLeast(RING_FILL_MIN_MS)
}

private fun ScoreLevel.burstMs(): Int {
    return when (this) {
        ScoreLevel.LOW -> BOMB_BURST_MS
        ScoreLevel.MEDIUM -> SPARKLE_MS
        ScoreLevel.HIGH -> CONFETTI_MS
    }
}

private fun Random.nextIn(range: ClosedFloatingPointRange<Float>): Float {
    return range.start + nextFloat() * (range.endInclusive - range.start)
}

private fun debris(colors: List<Color>): List<Particle> {
    return List(DEBRIS_COUNT) {
        Particle(
            angle = Random.nextIn(0f..FULL_TURN),
            speed = Random.nextIn(DEBRIS_SPEED),
            size = Random.nextIn(DEBRIS_SIZE),
            color = colors.random(),
            spin = Random.nextIn(DEBRIS_SPIN),
            flutter = 0f,
            round = Random.nextBoolean()
        )
    }
}

private fun confetti(colors: List<Color>): List<Particle> {
    return List(CONFETTI_COUNT) {
        Particle(
            angle = -QUARTER_TURN + Random.nextIn(-CONFETTI_SPREAD..CONFETTI_SPREAD),
            speed = Random.nextIn(CONFETTI_SPEED),
            size = Random.nextIn(CONFETTI_SIZE),
            color = colors.random(),
            spin = Random.nextIn(CONFETTI_SPIN),
            flutter = Random.nextIn(CONFETTI_FLUTTER),
            round = Random.nextFloat() < CONFETTI_ROUND_CHANCE
        )
    }
}

private fun sparkles(colors: List<Color>): List<Sparkle> {
    return List(SPARKLE_COUNT) { index ->
        Sparkle(
            angle = FULL_TURN * index / SPARKLE_COUNT + Random.nextIn(-SPARKLE_JITTER..SPARKLE_JITTER),
            radius = Random.nextIn(SPARKLE_RADIUS),
            size = Random.nextIn(SPARKLE_SIZE),
            color = colors.random(),
            spin = Random.nextIn(SPARKLE_SPIN),
            delay = Random.nextIn(0f..SPARKLE_MAX_DELAY)
        )
    }
}

private fun starPath(): Path {
    return Path().apply {
        moveTo(0f, -1f)
        lineTo(STAR_INNER, -STAR_INNER)
        lineTo(1f, 0f)
        lineTo(STAR_INNER, STAR_INNER)
        lineTo(0f, 1f)
        lineTo(-STAR_INNER, STAR_INNER)
        lineTo(-1f, 0f)
        lineTo(-STAR_INNER, -STAR_INNER)
        close()
    }
}

private fun fadeOut(progress: Float): Float {
    return if (progress < FADE_START) {
        1f
    } else {
        (1f - (progress - FADE_START) / (1f - FADE_START)).coerceIn(0f, 1f)
    }
}

private fun shakeOffset(progress: Float): Float {
    val elapsed = progress * BOMB_BURST_MS
    if (progress <= 0f || elapsed >= SHAKE_MS) {
        return 0f
    }
    val fraction = elapsed / SHAKE_MS
    return sin(fraction * SHAKE_CYCLES * FULL_TURN) * (1f - fraction)
}

private fun DrawScope.positionOf(
    particle: Particle,
    center: Offset,
    seconds: Float,
    drag: Float
): Offset {
    val decay = (1f - exp(-drag * seconds)) / drag
    val terminalSpeed = PARTICLE_GRAVITY / drag
    val x = cos(particle.angle) * particle.speed * decay
    val y = (sin(particle.angle) * particle.speed - terminalSpeed) * decay + terminalSpeed * seconds
    return center + Offset(x, y) * density
}

private fun DrawScope.drawParticle(
    particle: Particle,
    position: Offset,
    width: Float,
    height: Float,
    angle: Float,
    alpha: Float
) {
    if (particle.round) {
        drawCircle(color = particle.color, radius = height / 2, center = position, alpha = alpha)
    } else {
        rotate(angle, pivot = position) {
            drawRect(
                color = particle.color,
                topLeft = Offset(position.x - width / 2, position.y - height / 2),
                size = Size(width, height),
                alpha = alpha
            )
        }
    }
}

private fun DrawScope.drawConfetti(center: Offset, particles: List<Particle>, progress: Float) {
    if (progress <= 0f || progress >= 1f) {
        return
    }
    val seconds = progress * CONFETTI_MS / MS_PER_SECOND
    val alpha = fadeOut(progress)

    particles.forEach { particle ->
        val size = particle.size * density
        drawParticle(
            particle = particle,
            position = positionOf(particle, center, seconds, CONFETTI_DRAG),
            width = size * abs(cos(particle.flutter * seconds)),
            height = size * CONFETTI_ASPECT,
            angle = particle.spin * seconds,
            alpha = alpha
        )
    }
}

private fun DrawScope.drawSparkles(center: Offset, sparkles: List<Sparkle>, star: Path, progress: Float) {
    if (progress <= 0f || progress >= 1f) {
        return
    }

    sparkles.forEach { sparkle ->
        val local = ((progress - sparkle.delay) / (1f - SPARKLE_MAX_DELAY)).coerceIn(0f, 1f)
        if (local <= 0f || local >= 1f) {
            return@forEach
        }
        val distance = (sparkle.radius + SPARKLE_DRIFT * local) * density
        val position = center + Offset(cos(sparkle.angle), sin(sparkle.angle)) * distance
        val radius = sparkle.size / 2 * density * sin(local * HALF_TURN)

        withTransform({
            translate(position.x, position.y)
            rotate(sparkle.spin * local, Offset.Zero)
            scale(radius, radius, Offset.Zero)
        }) {
            drawPath(star, sparkle.color)
        }
    }
}

private fun DrawScope.drawBomb(
    center: Offset,
    debris: List<Particle>,
    bomb: TextLayoutResult,
    boom: TextLayoutResult,
    flashColor: Color,
    fuse: Float,
    burst: Float
) {
    if (fuse > 0f && burst == 0f) {
        val pop = FastOutSlowInEasing.transform((fuse / BOMB_POP_END).coerceAtMost(1f))
        val cycles = BOMB_WOBBLE_CYCLES * fuse + BOMB_WOBBLE_EXTRA_CYCLES * fuse * fuse
        drawEmoji(
            layout = bomb,
            center = center,
            factor = pop * (1f + BOMB_SWELL * fuse * fuse),
            angle = BOMB_WOBBLE_DEGREES * sin(cycles * FULL_TURN),
            alpha = 1f
        )
        return
    }
    if (burst <= 0f || burst >= 1f) {
        return
    }

    if (burst < FLASH_END) {
        val flash = burst / FLASH_END
        drawCircle(
            color = flashColor,
            radius = FLASH_RADIUS.toPx() * FastOutSlowInEasing.transform(flash),
            center = center,
            alpha = FLASH_ALPHA * (1f - flash)
        )
    }

    val seconds = burst * BOMB_BURST_MS / MS_PER_SECOND
    val alpha = fadeOut(burst)
    debris.forEach { particle ->
        val size = particle.size * density
        drawParticle(
            particle = particle,
            position = positionOf(particle, center, seconds, DEBRIS_DRAG),
            width = size,
            height = size,
            angle = particle.spin * seconds,
            alpha = alpha
        )
    }

    if (burst < BOOM_END) {
        val boomProgress = burst / BOOM_END
        drawEmoji(
            layout = boom,
            center = center,
            factor = BOOM_START_SCALE + BOOM_GROWTH * FastOutSlowInEasing.transform(boomProgress),
            angle = 0f,
            alpha = 1f - boomProgress * boomProgress
        )
    }
}

private fun DrawScope.drawEmoji(
    layout: TextLayoutResult,
    center: Offset,
    factor: Float,
    angle: Float,
    alpha: Float
) {
    val width = layout.size.width.toFloat()
    val height = layout.size.height.toFloat()

    withTransform({
        rotate(angle, Offset(center.x, center.y + height / 2))
        scale(factor, factor, center)
    }) {
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(center.x - width / 2, center.y - height / 2),
            alpha = alpha
        )
    }
}
