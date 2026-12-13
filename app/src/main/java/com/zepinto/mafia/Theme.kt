package com.zepinto.mafia

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

object Palette {
    val Ink = Color(0xFF0B0A12)
    val Night = Color(0xFF1B1830)
    val Dusk = Color(0xFF3A2747)
    val Dawn = Color(0xFFE9A15B)
    val Blood = Color(0xFFE5383B)
    val Moon = Color(0xFFF4E9C1)
    val Gold = Color(0xFFFFC857)
    val Mint = Color(0xFF6EE7B7)
    val Aqua = Color(0xFF5CE1E6)
    val Lilac = Color(0xFFB69CFF)
    /** The felt of the fedora. */
    val Felt = Color(0xFF3F3560)
    val avatars = listOf(Gold, Aqua, Mint, Lilac, Color(0xFFFF8A5C), Color(0xFFFF7AB6))
    fun avatar(index: Int) = avatars[index % avatars.size]

    fun role(role: Role) = when (role) {
        Role.MAFIA -> Blood
        Role.DETECTIVE -> Aqua
        Role.DOCTOR -> Mint
        Role.VILLAGER -> Gold
    }
}

val Pill = RoundedCornerShape(50)
val Soft = RoundedCornerShape(22.dp)

fun Color.lighten(f: Float) = lerp(this, Color.White, f)
fun Color.darken(f: Float) = lerp(this, Color.Black, f)

fun roleEmoji(role: Role) = when (role) {
    Role.MAFIA -> "🎩"
    Role.DETECTIVE -> "🔍"
    Role.DOCTOR -> "💊"
    Role.VILLAGER -> "🏡"
}

/** Fredoka (SIL Open Font License, see licenses/): one variable font file, used at four weights. */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun fredoka(weight: Int) = Font(
    R.font.fredoka,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Fredoka = FontFamily(fredoka(400), fredoka(500), fredoka(600), fredoka(700))

val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Fredoka),
        displayMedium = displayMedium.copy(fontFamily = Fredoka),
        displaySmall = displaySmall.copy(fontFamily = Fredoka),
        headlineLarge = headlineLarge.copy(fontFamily = Fredoka),
        headlineMedium = headlineMedium.copy(fontFamily = Fredoka),
        headlineSmall = headlineSmall.copy(fontFamily = Fredoka),
        titleLarge = titleLarge.copy(fontFamily = Fredoka),
        titleMedium = titleMedium.copy(fontFamily = Fredoka),
        titleSmall = titleSmall.copy(fontFamily = Fredoka),
        bodyLarge = bodyLarge.copy(fontFamily = Fredoka),
        bodyMedium = bodyMedium.copy(fontFamily = Fredoka),
        bodySmall = bodySmall.copy(fontFamily = Fredoka),
        labelLarge = labelLarge.copy(fontFamily = Fredoka),
        labelMedium = labelMedium.copy(fontFamily = Fredoka),
        labelSmall = labelSmall.copy(fontFamily = Fredoka),
    )
}

/** Seconds since this composable entered the screen, updated every frame. Read it while drawing, not while composing. */
@Composable
fun rememberTime(): State<Float> {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time.floatValue = (it - start) / 1e9f }
    }
    return time
}

private class Orb(val color: Color?, val x: Float, val y: Float, val r: Float, val speed: Float, val phase: Float, val depth: Float)
private class Star(val x: Float, val y: Float, val r: Float, val speed: Float, val phase: Float)

/**
 * The town behind every screen: night sky with slowly drifting lights, the moon's glow in the top corner and a few
 * twinkling stars. The big light at the bottom takes [accent] (blood red at night, dawn by day, the winners' colour
 * at the end) and the lights shift a little when the phone is tilted. It draws in its own layer, so it never redraws
 * the screen above it.
 */
@Composable
fun Backdrop(modifier: Modifier = Modifier, accent: Color = Palette.Blood) {
    val time = rememberTime()
    val tilt = LocalTilt.current
    val glow = animateColorAsState(accent, tween(700), label = "accent")
    val orbs = remember {
        listOf(
            Orb(null, 0.50f, 1.04f, 0.95f, 0.17f, 0.0f, 30f),
            Orb(Palette.Moon, 0.94f, 0.03f, 0.55f, 0.21f, 1.7f, 24f),
            Orb(Palette.Lilac, 0.04f, 0.32f, 0.36f, 0.26f, 3.1f, 16f),
            Orb(Palette.Gold, 0.96f, 0.62f, 0.22f, 0.31f, 4.4f, 44f),
        )
    }
    val stars = remember {
        val rng = Random(11)
        List(34) { Star(rng.nextFloat(), rng.nextFloat(), 0.5f + rng.nextFloat() * 1.1f, 0.6f + rng.nextFloat() * 1.6f, rng.nextFloat() * 6.28f) }
    }
    Canvas(modifier.graphicsLayer()) {
        val t = time.value
        val lean = tilt.value
        drawRect(Brush.verticalGradient(listOf(Palette.Ink, Palette.Night)))
        orbs.forEach { o ->
            val color = o.color ?: glow.value
            val strength = if (o.color == null) 1.7f else 0.75f
            val radius = size.width * o.r
            val centre = Offset(
                size.width * (o.x + 0.05f * sin(t * o.speed + o.phase)) + lean.x * o.depth * density,
                size.height * (o.y + 0.025f * sin(t * o.speed * 1.3f + o.phase * 2f)) + lean.y * o.depth * density,
            )
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = 0.27f * strength), color.copy(alpha = 0.10f * strength), Color.Transparent), centre, radius),
                radius, centre,
            )
        }
        stars.forEach { s ->
            val twinkle = 0.5f + 0.5f * sin(t * s.speed + s.phase)
            drawCircle(
                Color.White.copy(alpha = 0.05f + 0.32f * twinkle),
                s.r * density,
                Offset(size.width * s.x + lean.x * 8f * density, size.height * s.y + lean.y * 8f * density),
            )
        }
    }
}

/** A glossy ball of radius [r] sitting on a darker rim. */
fun DrawScope.ball(color: Color, r: Float, c: Offset, lip: Float = r * 0.14f) {
    drawCircle(color.darken(0.45f), r, c + Offset(0f, lip))
    drawCircle(
        Brush.radialGradient(
            listOf(color.lighten(0.55f), color, color.darken(0.22f)),
            center = c + Offset(-r * 0.35f, -r * 0.4f),
            radius = r * 1.7f,
        ),
        r, c,
    )
    drawOval(Color.White.copy(alpha = 0.45f), topLeft = c + Offset(-r * 0.62f, -r * 0.78f), size = Size(r * 0.62f, r * 0.34f))
}

/** A player's token: a glossy ball with their initial; a grey one with a cross once they are out of the game. */
@Composable
fun Avatar(name: String, index: Int, size: Dp = 44.dp, dead: Boolean = false) {
    val color = if (dead) Color(0xFF6C6880) else Palette.avatar(index)
    Box(
        Modifier
            .size(size)
            .drawBehind {
                val s = this.size.minDimension
                val lip = s * 0.07f
                val r = (s - lip) / 2f
                ball(color, r, Offset(s / 2f, r), lip)
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (dead) "✝" else name.firstOrNull()?.uppercase() ?: "?",
            color = if (dead) Color.White.copy(alpha = 0.8f) else Palette.Ink,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.44f).sp,
            modifier = Modifier.graphicsLayer { translationY = -this.size.height * 0.05f },
        )
    }
}

/** A frosted panel that groups things on a screen. */
@Composable
fun Panel(modifier: Modifier = Modifier, tint: Color = Color.White, content: @Composable () -> Unit) {
    Box(
        modifier
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.14f), tint.copy(alpha = 0.06f))), Soft)
            .border(1.dp, Color.White.copy(alpha = 0.10f), Soft)
    ) { content() }
}

/** The game's mark: a fedora with a red band, bobbing gently. */
@Composable
fun Hat(modifier: Modifier = Modifier, bob: Boolean = true, color: Color = Color.White, band: Color = Palette.Blood) {
    val transition = rememberInfiniteTransition(label = "hat")
    val lift by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (bob) 1f else 0f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "lift",
    )
    Canvas(modifier) {
        val s = size.minDimension
        translate(top = -lift * s * 0.04f) {
            // the crown, pinched in at the top
            val crown = Path().apply {
                moveTo(s * 0.24f, s * 0.64f)
                cubicTo(s * 0.24f, s * 0.42f, s * 0.26f, s * 0.26f, s * 0.36f, s * 0.24f)
                cubicTo(s * 0.44f, s * 0.22f, s * 0.47f, s * 0.31f, s * 0.5f, s * 0.31f)
                cubicTo(s * 0.53f, s * 0.31f, s * 0.56f, s * 0.22f, s * 0.64f, s * 0.24f)
                cubicTo(s * 0.74f, s * 0.26f, s * 0.76f, s * 0.42f, s * 0.76f, s * 0.64f)
                close()
            }
            drawPath(crown, color)
            drawRoundRect(band, Offset(s * 0.235f, s * 0.53f), Size(s * 0.53f, s * 0.1f), CornerRadius(s * 0.02f))
            // the brim, curled up at both ends
            val brim = Path().apply {
                moveTo(s * 0.04f, s * 0.6f)
                cubicTo(s * 0.2f, s * 0.7f, s * 0.8f, s * 0.7f, s * 0.96f, s * 0.6f)
                cubicTo(s * 0.92f, s * 0.74f, s * 0.75f, s * 0.8f, s * 0.5f, s * 0.8f)
                cubicTo(s * 0.25f, s * 0.8f, s * 0.08f, s * 0.74f, s * 0.04f, s * 0.6f)
                close()
            }
            drawPath(brim, color)
        }
    }
}

@Composable
fun Chip(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(shape = Pill, color = color.copy(alpha = 0.22f), modifier = modifier) {
        Text(
            text,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

internal const val TWO_PI = (2 * PI).toFloat()
