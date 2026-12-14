package com.natsuki.chat

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

/** Áreas do sprite (542×790) – úteis como "câmara" do avatar. */
object Viewport {
    val Full = Rect(0f, 0f, 542f, 790f)
    val Head = Rect(95f, 15f, 445f, 365f)
}

private enum class Mouth { CLOSED, SMALL, MID, WIDE }

private class Sprites(
    val base: Map<Expression, ImageBitmap>,
    val eyesClosed: ImageBitmap,
    val mouth: Map<Mouth, ImageBitmap>,
)

// Posição (no sprite original) dos recortes de sobreposição.
private const val EYES_X = 148f
private const val EYES_Y = 150f
private const val MOUTH_X = 192f
private const val MOUTH_Y = 222f

/** Expressões que partilham a mesma pose de cabeça e por isso aceitam olhos/boca sobrepostos. */
private val rigged = setOf(Expression.NEUTRAL, Expression.HAPPY, Expression.EMBARRASSED)

@Composable
fun NatsukiAvatar(
    expression: Expression,
    speaking: Boolean,
    modifier: Modifier = Modifier,
    viewport: Rect = Viewport.Full,
    animateIdle: Boolean = true,
) {
    val res = LocalContext.current.resources
    val sprites = remember {
        Sprites(
            base = mapOf(
                Expression.NEUTRAL to ImageBitmap.imageResource(res, R.drawable.nat_neutral),
                Expression.HAPPY to ImageBitmap.imageResource(res, R.drawable.nat_happy),
                Expression.ANGRY to ImageBitmap.imageResource(res, R.drawable.nat_angry),
                Expression.EMBARRASSED to ImageBitmap.imageResource(res, R.drawable.nat_embarrassed),
                Expression.SAD to ImageBitmap.imageResource(res, R.drawable.nat_sad),
            ),
            eyesClosed = ImageBitmap.imageResource(res, R.drawable.ov_eyes_closed),
            mouth = mapOf(
                Mouth.CLOSED to ImageBitmap.imageResource(res, R.drawable.ov_mouth_closed),
                Mouth.SMALL to ImageBitmap.imageResource(res, R.drawable.ov_mouth_small),
                Mouth.MID to ImageBitmap.imageResource(res, R.drawable.ov_mouth_mid),
                Mouth.WIDE to ImageBitmap.imageResource(res, R.drawable.ov_mouth_wide),
            ),
        )
    }

    // Piscar: intervalos aleatórios, com piscadela dupla ocasional.
    var blink by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(Random.nextLong(2200, 5200))
            blink = true; delay(130); blink = false
            if (Random.nextInt(5) == 0) { delay(150); blink = true; delay(120); blink = false }
        }
    }

    // Falar: a boca alterna entre formas enquanto `speaking` for verdadeiro.
    var mouth by remember { mutableStateOf<Mouth?>(null) }
    LaunchedEffect(speaking) {
        if (!speaking) { mouth = null; return@LaunchedEffect }
        var last: Mouth? = null
        while (true) {
            val next = Mouth.entries.filter { it != last }.random()
            mouth = next; last = next
            delay(Random.nextLong(75, 160))
            if (Random.nextInt(6) == 0) { mouth = Mouth.CLOSED; delay(110) }
        }
    }

    val t = rememberInfiniteTransition(label = "idle")
    val breath by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Reverse), label = "breath")
    val talk by t.animateFloat(0f, 1f, infiniteRepeatable(tween(240, easing = LinearEasing), RepeatMode.Reverse), label = "talk")

    Box(modifier.aspectRatio(viewport.width / viewport.height).clipToBounds()) {
        Crossfade(targetState = expression, animationSpec = tween(220), label = "expr", modifier = Modifier.fillMaxSize()) { expr ->
            Canvas(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        val b = if (animateIdle) breath else 0f
                        scaleY = 1f + 0.006f * b + if (speaking) 0.006f * talk else 0f
                        translationY = if (speaking) -size.height * 0.004f * talk else 0f
                    }
            ) {
                val sx = size.width / viewport.width
                val sy = size.height / viewport.height
                fun at(x: Float, y: Float) = IntOffset(((x - viewport.left) * sx).roundToInt(), ((y - viewport.top) * sy).roundToInt())
                fun sized(i: ImageBitmap) = IntSize((i.width * sx).roundToInt(), (i.height * sy).roundToInt())

                val base = sprites.base.getValue(expr)
                drawImage(
                    base,
                    srcOffset = IntOffset(viewport.left.roundToInt(), viewport.top.roundToInt()),
                    srcSize = IntSize(viewport.width.roundToInt(), viewport.height.roundToInt()),
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = FilterQuality.High,
                )
                if (expr in rigged) {
                    if (blink && expr == Expression.NEUTRAL) {
                        drawImage(sprites.eyesClosed, dstOffset = at(EYES_X, EYES_Y), dstSize = sized(sprites.eyesClosed), filterQuality = FilterQuality.High)
                    }
                    mouth?.let { m ->
                        val img = sprites.mouth.getValue(m)
                        drawImage(img, dstOffset = at(MOUTH_X, MOUTH_Y), dstSize = sized(img), filterQuality = FilterQuality.High)
                    }
                }
            }
        }
    }
}
