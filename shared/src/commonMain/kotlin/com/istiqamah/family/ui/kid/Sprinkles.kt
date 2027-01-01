package com.istiqamah.family.ui.kid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private const val DOTS = 18
private const val SPRINKLE_MS = 900
private const val POP_MS = 160

/** Mostly gold, with kid mode's coral, teal and lavender between. */
private val COLOURS = listOf(
    Color(0xFFDDA62B), Color(0xFFE08A7C), Color(0xFFDDA62B), Color(0xFF4FA08B), Color(0xFFDDA62B), Color(0xFF9785CF),
)

private class Dot(val angle: Float, val reachDp: Float, val riseDp: Float, val radiusDp: Float, val colour: Color)

private class Burst(val anchor: Anchor) {
    val progress = Animatable(0f)
    val dots = List(DOTS) { i ->
        val far = Random.nextFloat()
        Dot(
            angle = (i + Random.nextFloat() * 0.7f) / DOTS * 2f * PI.toFloat(),
            reachDp = 6f + far * 32f,
            riseDp = 28f * (0.5f + far),
            radiusDp = 2f + Random.nextFloat() * 2.4f,
            colour = COLOURS[i % COLOURS.size],
        )
    }
}

private class Anchor {
    var coordinates: LayoutCoordinates? = null
    val scale = Animatable(1f)
}

/** Small sprinkles that fly out of a task as a child completes it. Drawn by [SprinklesBox], above the cards, so nothing cuts them off. */
@Stable
class SprinklesState {
    private val anchors = mutableMapOf<Any, Anchor>()
    private val bursts = mutableStateListOf<Burst>()
    private var host: LayoutCoordinates? = null

    /** Marks what the sprinkles for [key] fly out of. It also pops a little. */
    internal fun anchor(key: Any): Modifier {
        val anchor = anchors.getOrPut(key) { Anchor() }
        return Modifier.onPlaced { anchor.coordinates = it }.graphicsLayer {
            scaleX = anchor.scale.value
            scaleY = anchor.scale.value
        }
    }

    /** Returns when the sprinkles are gone: at once if [key] isn't on screen or the phone's animations are off. */
    suspend fun burstFrom(key: Any) {
        val anchor = anchors[key] ?: return
        if (placeOf(anchor) == null) return
        val burst = Burst(anchor)
        bursts += burst
        try {
            coroutineScope {
                launch {
                    anchor.scale.animateTo(1.12f, tween(POP_MS))
                    anchor.scale.animateTo(1f, tween(POP_MS))
                }
                burst.progress.animateTo(1f, tween(SPRINKLE_MS, easing = LinearEasing))
            }
        } finally {
            bursts -= burst
        }
    }

    private fun placeOf(anchor: Anchor): Rect? {
        val from = anchor.coordinates?.takeIf { it.isAttached } ?: return null
        val to = host?.takeIf { it.isAttached } ?: return null
        return to.localBoundingBoxOf(from, clipBounds = false)
    }

    @Composable
    internal fun Overlay() {
        Canvas(Modifier.fillMaxSize().onPlaced { host = it }) {
            for (burst in bursts) {
                val p = burst.progress.value
                if (p <= 0f || p >= 1f) continue
                // Looked up on every frame: the day's first star removes a card above, and the tasks move up.
                val from = placeOf(burst.anchor) ?: continue
                val out = 1f - (1f - p).pow(3)
                val alpha = sin(PI * (p * 0.85f + 0.15f)).toFloat().coerceIn(0f, 1f)
                for (dot in burst.dots) {
                    val reach = dot.reachDp.dp.toPx() * out
                    drawCircle(
                        dot.colour,
                        radius = dot.radiusDp.dp.toPx(),
                        // They start on the edge of the task, whether it is a circle, a tile or a wide chip.
                        center = from.center + Offset(
                            cos(dot.angle) * (from.width / 2 + reach),
                            sin(dot.angle) * (from.height / 2 + reach) - dot.riseDp.dp.toPx() * p,
                        ),
                        alpha = alpha,
                    )
                }
            }
        }
    }
}

@Composable
fun SprinklesBox(state: SprinklesState, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        content()
        state.Overlay()
    }
}

/**
 * Plays the sprinkles from [key] when a [result] arrives, and gives the result back once they are gone,
 * so the praise dialog doesn't cover them. With a null [key] the result comes back straight away.
 */
@Composable
fun <T : Any> afterSprinkles(sprinkles: SprinklesState, result: T?, key: Any?): T? {
    var shown by remember { mutableStateOf<T?>(null) }
    LaunchedEffect(result) {
        if (result != null && key != null) sprinkles.burstFrom(key)
        shown = result
    }
    return shown.takeIf { it == result }
}
