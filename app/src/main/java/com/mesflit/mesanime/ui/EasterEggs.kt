package com.mesflit.mesanime.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.composed
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mesflit.mesanime.ui.theme.MesColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Long-press handler that always invokes the latest callback. */
fun Modifier.longPressable(onLongPress: () -> Unit): Modifier = composed {
    val latest by rememberUpdatedState(onLongPress)
    pointerInput(Unit) { detectTapGestures(onLongPress = { latest() }) }
}

private data class Petal(
    val xFraction: Float,
    val startOffset: Float,
    val speed: Float,
    val size: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val spin: Float,
    val color: Color
)

/** Gently falling sakura petals drawn over the UI. Does not consume touches. */
@Composable
fun SakuraRain(modifier: Modifier = Modifier, petalCount: Int = 22) {
    val petals = remember(petalCount) {
        val palette = listOf(Color(0xFFFBCFE8), Color(0xFFF9A8D4), Color(0xFFF472B6), Color(0xFFFFE4F1))
        List(petalCount) {
            Petal(
                xFraction = Random.nextFloat(),
                startOffset = Random.nextFloat(),
                speed = 0.05f + Random.nextFloat() * 0.07f,
                size = 7f + Random.nextFloat() * 9f,
                swayAmp = 14f + Random.nextFloat() * 26f,
                swayFreq = 0.4f + Random.nextFloat() * 0.8f,
                spin = 40f + Random.nextFloat() * 120f,
                color = palette.random().copy(alpha = 0.55f + Random.nextFloat() * 0.35f)
            )
        }
    }
    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now -> timeSec = (now - start) / 1_000_000_000f }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = timeSec
        for (p in petals) {
            val progress = (p.startOffset + t * p.speed) % 1f
            val y = -30f + progress * (size.height + 60f)
            val x = p.xFraction * size.width +
                p.swayAmp * sin((t * p.swayFreq + p.startOffset * 10f) * 2f * PI.toFloat())
            rotate(degrees = (t * p.spin + p.startOffset * 360f) % 360f, pivot = Offset(x, y)) {
                drawOval(
                    color = p.color,
                    topLeft = Offset(x - p.size / 2f, y - p.size / 3f),
                    size = Size(p.size, p.size * 0.66f)
                )
            }
        }
    }
}

/** Bottom popup announcing an easter egg; auto-dismisses after a few seconds. */
@Composable
fun EggPopupHost(popup: EggPopup?, onDismiss: () -> Unit) {
    var visiblePopup by remember { mutableStateOf<EggPopup?>(null) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(popup?.seq) {
        if (popup != null) {
            visiblePopup = popup
            visible = true
            delay(4_000)
            visible = false
            delay(300)
            onDismiss()
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = visible && visiblePopup != null,
            enter = fadeIn() + scaleIn(
                initialScale = 0.6f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            ),
            exit = fadeOut() + scaleOut(targetScale = 0.85f)
        ) {
            val p = visiblePopup ?: return@AnimatedVisibility
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MesColors.CardElevated,
                border = BorderStroke(1.dp, MesColors.Accent.copy(alpha = 0.7f)),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { visible = false }
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(p.emoji, fontSize = 38.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = p.title,
                        color = MesColors.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = p.message,
                        color = MesColors.TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
