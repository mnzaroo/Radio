package com.mnzaroo.globalradio.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

val LocalHaptics = compositionLocalOf { true }
val LocalKeyBacklight = compositionLocalOf { true }

private val KeyTop = Color(0xFF303135)
private val KeyBottom = Color(0xFF1D1E21)
private val KeyEdge = Color(0xFF3C3D42)
private val Glow = Color(0xFF7CFFB2)

/** A hardware-style key. [active] lights it up; [tint] overrides the content colour. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DeviceKey(
    modifier: Modifier = Modifier,
    label: String? = null,
    icon: ImageVector? = null,
    caption: String? = null,
    active: Boolean = false,
    round: Boolean = false,
    tint: Color? = null,
    compact: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHaptics.current
    val backlight = LocalKeyBacklight.current
    val shape = if (round) CircleShape else RoundedCornerShape(8.dp)
    val base = if (backlight) Color(0xFFF2F2F2) else Color(0xFF8E8E93)
    val content = tint ?: if (active) Glow else base

    val longClick: (() -> Unit)? = if (onLongClick == null) null else {
        {
            if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongClick()
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(KeyTop, KeyBottom)))
            .border(1.dp, if (active) Glow.copy(alpha = 0.7f) else KeyEdge, shape)
            .combinedClickable(
                onClick = {
                    if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = longClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) {
                Icon(icon, contentDescription = caption ?: label, tint = content, modifier = Modifier.size(if (compact) 16.dp else 20.dp))
            }
            if (label != null) {
                Text(
                    label,
                    color = content,
                    fontSize = if (icon == null) (if (compact) 12.sp else 15.sp) else 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            if (!compact && caption != null) {
                Text(caption, color = content.copy(alpha = 0.65f), fontSize = 7.sp, maxLines = 1)
            }
        }
    }
}

/**
 * A rotary knob. Drag up/right to turn clockwise, down/left for anticlockwise, or tap the
 * right / left half for one notch.
 *
 * - [rotation] fixed (for knobs that represent a value) or null (free-spinning).
 * - [onDelta] receives every rotation delta in degrees (for continuous controls).
 * - [onSteps] receives whole detents of [stepDeg] degrees (for stepped controls).
 */
@Composable
fun Knob(
    modifier: Modifier = Modifier,
    knobSize: Dp = 56.dp,
    rotation: Float? = null,
    enabled: Boolean = true,
    stepDeg: Float = 20f,
    onDelta: ((Float) -> Unit)? = null,
    onSteps: ((Int) -> Unit)? = null,
) {
    var free by remember { mutableFloatStateOf(0f) }
    var acc by remember { mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHaptics.current

    fun turn(d: Float) {
        free += d
        onDelta?.invoke(d)
        acc += d
        if (abs(acc) >= stepDeg) {
            val steps = (acc / stepDeg).toInt()
            acc -= steps * stepDeg
            if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSteps?.invoke(steps)
        }
    }

    Canvas(
        modifier = modifier
            .size(knobSize)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures { change, drag ->
                    change.consume()
                    turn((drag.x - drag.y) * 0.7f)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    turn(if (offset.x >= this.size.width / 2f) stepDeg else -stepDeg)
                }
            },
    ) {
        drawKnob(rotation ?: free)
    }
}

private fun DrawScope.drawKnob(rotationDeg: Float) {
    val r = size.minDimension / 2f
    val c = center
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFF45464B), Color(0xFF121214)), center = c, radius = r),
        radius = r,
    )
    rotate(rotationDeg, pivot = c) {
        val ridges = 28
        for (i in 0 until ridges) {
            val a = Math.toRadians(i * 360.0 / ridges)
            val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
            drawLine(Color(0xFF5B5C62), c + dir * (r * 0.84f), c + dir * (r * 0.97f), strokeWidth = 2.2f)
        }
        drawLine(
            Color.White,
            c + Offset(0f, -r * 0.30f),
            c + Offset(0f, -r * 0.78f),
            strokeWidth = 4f,
            cap = StrokeCap.Round,
        )
    }
    drawCircle(Color.Black.copy(alpha = 0.6f), radius = r, style = Stroke(width = 2f))
}
