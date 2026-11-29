package com.bleu.tunneldash

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.withFrameNanos
import kotlin.math.floor

/** Endless scroll position for the animated preview. Read `.value` inside a draw block. */
@Composable
internal fun rememberSceneScroll(speed: Float = 3f): State<Float> =
    produceState(initialValue = 0f) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) value += (now - last) / 1_000_000_000f * speed
                last = now
            }
        }
    }

/**
 * Draws the tunnel scene used by both the animated video-style preview (moving [scroll])
 * and the static cover art (fixed [scroll]).
 */
internal fun DrawScope.drawTunnelScene(accent: Color, scroll: Float, craftSway: Float = 0f) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val hy = h * 0.34f
    val slots = 9

    fun halfWidth(p: Float) = (0.05f + 0.62f * p) * w
    fun yAt(p: Float) = hy + (h - hy) * p
    fun pOf(m: Float): Float {
        val q = ((m - scroll) / slots).coerceAtMost(1f)
        val n = 1f - q
        return n * n
    }

    // Sky / back wall
    drawRect(
        Brush.verticalGradient(
            listOf(lerp(accent, Color.Black, 0.35f), lerp(accent, Color.Black, 0.78f))
        )
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.38f), Color.Transparent),
            center = Offset(cx, hy),
            radius = w * 0.3f
        ),
        radius = w * 0.3f,
        center = Offset(cx, hy)
    )

    // Floor
    val floorPath = Path().apply {
        moveTo(cx - halfWidth(0f), hy)
        lineTo(cx + halfWidth(0f), hy)
        lineTo(cx + halfWidth(1f), h)
        lineTo(cx - halfWidth(1f), h)
        close()
    }
    drawPath(floorPath, lerp(accent, Color.Black, 0.82f))
    for (side in floatArrayOf(-1f, 1f)) {
        drawLine(
            color = lerp(accent, Color.White, 0.45f).copy(alpha = 0.8f),
            start = Offset(cx + side * halfWidth(0f), hy),
            end = Offset(cx + side * halfWidth(1f), h),
            strokeWidth = w * 0.008f,
            cap = StrokeCap.Round
        )
    }

    val first = floor(scroll).toInt() - 1

    // Rungs + lane dashes
    for (m in first until first + slots + 1) {
        val p = pOf(m.toFloat())
        if (p < 0.005f) continue
        val y = yAt(p)
        drawLine(
            color = Color.White.copy(alpha = 0.06f + 0.22f * p.coerceAtMost(1f)),
            start = Offset(cx - halfWidth(p), y),
            end = Offset(cx + halfWidth(p), y),
            strokeWidth = 1f + 2f * p
        )
        val pFar = pOf(m + 0.5f)
        for (divider in floatArrayOf(-0.335f, 0.335f)) {
            drawLine(
                color = Color.White.copy(alpha = 0.35f + 0.4f * p.coerceAtMost(1f)),
                start = Offset(cx + divider * halfWidth(p), yAt(p)),
                end = Offset(cx + divider * halfWidth(pFar), yAt(pFar)),
                strokeWidth = 1f + 5f * p
            )
        }
    }

    // Traffic, far to near
    for (m in (first + slots) downTo first) {
        if (m < 0 || m % 3 != 0) continue
        val lane = ((m * 37) % 3 + 3) % 3 - 1
        val p = pOf(m.toFloat())
        if (p < 0.02f) continue
        val variant = (m / 3) % 4
        val bodyColor = when (variant) {
            0 -> Color(0xFF2F6BFF)
            1 -> Color(0xFFE8EAED)
            2 -> Color(0xFFFFC107)
            else -> Color(0xFF2EAD5B)
        }
        val carW = halfWidth(p) * 0.5f
        drawCarRear(
            cx = cx + lane * halfWidth(p) * 0.67f,
            bottom = yAt(p),
            w = carW,
            body = bodyColor,
            truck = variant == 1,
            alpha = (p * 4f).coerceIn(0f, 1f)
        )
    }

    // Player car
    val pc = 0.9f
    drawCarRear(
        cx = cx + craftSway.coerceIn(-1f, 1f) * halfWidth(pc) * 0.6f,
        bottom = yAt(pc),
        w = w * 0.2f,
        body = accent
    )

    // Soft vignette
    drawRect(
        Brush.radialGradient(
            0.6f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.45f),
            center = Offset(cx, h * 0.5f),
            radius = maxOf(w, h) * 0.8f
        )
    )
}

/** A simple rear view of a car (or a box truck when [truck] is true). */
internal fun DrawScope.drawCarRear(
    cx: Float,
    bottom: Float,
    w: Float,
    body: Color,
    truck: Boolean = false,
    alpha: Float = 1f
) {
    val glass = Color(0xFF16222E)
    val red = Color(0xFFFF2D2D)
    val dark = Color(0xFF1B1D21)
    val left = cx - w / 2f

    drawOval(
        color = Color.Black.copy(alpha = 0.4f * alpha),
        topLeft = Offset(left - w * 0.05f, bottom - w * 0.06f),
        size = Size(w * 1.1f, w * 0.16f)
    )

    if (truck) {
        val boxH = w * 0.95f
        drawRoundRect(
            color = body.copy(alpha = alpha),
            topLeft = Offset(left, bottom - boxH - w * 0.1f),
            size = Size(w, boxH),
            cornerRadius = CornerRadius(w * 0.05f)
        )
        drawRect(
            color = Color.Black.copy(alpha = 0.25f * alpha),
            topLeft = Offset(cx - w * 0.01f, bottom - boxH - w * 0.05f),
            size = Size(w * 0.02f, boxH - w * 0.08f)
        )
        drawRect(
            color = Color(0xFFFFEB3B).copy(alpha = alpha),
            topLeft = Offset(left + w * 0.03f, bottom - w * 0.28f),
            size = Size(w * 0.94f, w * 0.06f)
        )
        drawRect(
            color = dark.copy(alpha = alpha),
            topLeft = Offset(left + w * 0.06f, bottom - w * 0.12f),
            size = Size(w * 0.88f, w * 0.12f)
        )
        drawRect(red.copy(alpha = alpha), Offset(left + w * 0.04f, bottom - w * 0.22f), Size(w * 0.14f, w * 0.08f))
        drawRect(red.copy(alpha = alpha), Offset(left + w * 0.82f, bottom - w * 0.22f), Size(w * 0.14f, w * 0.08f))
        return
    }

    val bodyH = w * 0.36f
    val cabinH = w * 0.28f
    val cabin = Path().apply {
        moveTo(cx - w * 0.36f, bottom - bodyH)
        lineTo(cx - w * 0.27f, bottom - bodyH - cabinH)
        lineTo(cx + w * 0.27f, bottom - bodyH - cabinH)
        lineTo(cx + w * 0.36f, bottom - bodyH)
        close()
    }
    drawPath(cabin, lerp(body, Color.Black, 0.1f), alpha = alpha)
    val window = Path().apply {
        moveTo(cx - w * 0.29f, bottom - bodyH - w * 0.02f)
        lineTo(cx - w * 0.22f, bottom - bodyH - cabinH + w * 0.04f)
        lineTo(cx + w * 0.22f, bottom - bodyH - cabinH + w * 0.04f)
        lineTo(cx + w * 0.29f, bottom - bodyH - w * 0.02f)
        close()
    }
    drawPath(window, glass, alpha = alpha)
    drawRoundRect(
        color = body.copy(alpha = alpha),
        topLeft = Offset(left, bottom - bodyH - w * 0.04f),
        size = Size(w, bodyH),
        cornerRadius = CornerRadius(w * 0.08f)
    )
    drawRect(red.copy(alpha = alpha), Offset(left + w * 0.06f, bottom - bodyH * 0.85f), Size(w * 0.2f, bodyH * 0.22f))
    drawRect(red.copy(alpha = alpha), Offset(left + w * 0.74f, bottom - bodyH * 0.85f), Size(w * 0.2f, bodyH * 0.22f))
    drawRect(
        color = dark.copy(alpha = alpha),
        topLeft = Offset(left + w * 0.04f, bottom - bodyH * 0.4f),
        size = Size(w * 0.92f, bodyH * 0.36f)
    )
}
