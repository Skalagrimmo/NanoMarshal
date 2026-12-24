package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NanoCyan
import com.example.ui.theme.NanoPurple
import com.example.ui.theme.VoidDark
import kotlin.math.sqrt

@Composable
fun Joystick(
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    testTagStr: String = "joystick",
    accentColor: Color = NanoCyan,
    onMove: (dx: Float, dy: Float) -> Unit,
    onRelease: () -> Unit = {}
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val currentMove by rememberUpdatedState(onMove)
    val currentRelease by rememberUpdatedState(onRelease)

    Box(
        modifier = modifier
            .size(size)
            .testTag(testTagStr)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val maxRadius = (minOf(this.size.width, this.size.height) * 0.325f).coerceAtLeast(1f)
                    fun updateKnob(position: Offset) {
                        val offset = position - center
                        val distance = sqrt(offset.x * offset.x + offset.y * offset.y)
                        knobOffset = if (distance > maxRadius) offset * (maxRadius / distance) else offset
                        currentMove(knobOffset.x / maxRadius, knobOffset.y / maxRadius)
                    }
                    try {
                        down.consume()
                        updateKnob(down.position)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            updateKnob(change.position)
                            change.consume()
                        }
                    } finally {
                        knobOffset = Offset.Zero
                        currentRelease()
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = this.size.width / 2f

            // Outer Base Ring
            drawCircle(
                color = VoidDark.copy(alpha = 0.7f),
                radius = radius,
                center = center
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.5f),
                radius = radius,
                center = center,
                style = Stroke(width = 4.dp.toPx())
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.15f),
                radius = radius * 0.6f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Inner Knob
            val knobCenter = center + knobOffset
            drawCircle(
                color = accentColor,
                radius = radius * 0.35f,
                center = knobCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.8f),
                radius = radius * 0.15f,
                center = knobCenter
            )
        }
    }
}
