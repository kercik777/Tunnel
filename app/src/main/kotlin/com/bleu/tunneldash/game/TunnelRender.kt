package com.bleu.tunneldash.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.bleu.tunneldash.CarDef
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/* ------------------------------------------------------------------------------------------
 * Places (world themes) + shared enums
 * ---------------------------------------------------------------------------------------- */

internal enum class TunnelPlace { PORTAL_HIGHWAY, DEEP_TUNNEL, NEON_CITY }

internal enum class VehicleKind(val width: Float, val height: Float, val depth: Float) {
    SEDAN(0.72f, 0.62f, 1.6f),
    TAXI(0.72f, 0.62f, 1.6f),
    SUV(0.78f, 0.80f, 1.8f),
    VAN(0.80f, 0.95f, 2.0f),
    TRUCK(0.86f, 1.40f, 2.9f)
}

internal fun pickKind(): VehicleKind {
    val r = Random.nextFloat()
    return when {
        r < 0.35f -> VehicleKind.SEDAN
        r < 0.50f -> VehicleKind.TAXI
        r < 0.70f -> VehicleKind.SUV
        r < 0.85f -> VehicleKind.VAN
        else -> VehicleKind.TRUCK
    }
}

private val SedanColors = listOf(
    Color(0xFF2F6BFF), Color(0xFF2EAD5B), Color(0xFFB0B7C3),
    Color(0xFF8E44AD), Color(0xFFEDEFF5), Color(0xFFE67E22)
)
private val SuvColors = listOf(
    Color(0xFF37474F), Color(0xFF8D1F2D), Color(0xFF1F6F8B), Color(0xFF5D6B3A)
)
private val VanColors = listOf(Color(0xFFF2F4F8), Color(0xFFD9E3F0), Color(0xFFF5E6C8))
private val TruckColors = listOf(
    Color(0xFFE8EAED), Color(0xFF3F6FD8), Color(0xFFE07B2E), Color(0xFF3E9B5B)
)

internal fun tintFor(kind: VehicleKind): Color = when (kind) {
    VehicleKind.SEDAN -> SedanColors.random()
    VehicleKind.TAXI -> Color(0xFFFFC107)
    VehicleKind.SUV -> SuvColors.random()
    VehicleKind.VAN -> VanColors.random()
    VehicleKind.TRUCK -> TruckColors.random()
}

/* ------------------------------------------------------------------------------------------
 * Projection
 * ---------------------------------------------------------------------------------------- */

internal data class TunnelPoint3D(val x: Float, val y: Float, val scale: Float)

internal class Cam(
    val centerX: Float,
    val horizonY: Float,
    val focal: Float,
    val bend: Float
) {
    /** Allocation-free screen X / Y, used when sampling long surfaces. */
    fun px(x: Float, z: Float): Float {
        val sz = max(0.25f, z)
        val dr = (sz / World.MAX_DEPTH).coerceIn(0f, 1f)
        return centerX + bend * dr * dr * focal * 0.35f + x * focal / sz
    }

    fun py(y: Float, z: Float): Float = horizonY + y * focal / max(0.25f, z)

    fun project(x: Float, y: Float, z: Float): TunnelPoint3D {
        val safeZ = max(0.25f, z)
        val scale = focal / safeZ
        val depthRatio = (safeZ / World.MAX_DEPTH).coerceIn(0f, 1f)
        val bendX = bend * depthRatio * depthRatio * focal * 0.35f
        return TunnelPoint3D(centerX + bendX + x * scale, horizonY + y * scale, scale)
    }
}

internal fun curveFor(place: TunnelPlace, distance: Float): Float = when (place) {
    TunnelPlace.DEEP_TUNNEL -> sin(distance * 0.045f) * 0.35f
    TunnelPlace.PORTAL_HIGHWAY -> sin(distance * 0.02f) * 0.12f
    TunnelPlace.NEON_CITY -> sin(distance * 0.035f) * 0.28f + sin(distance * 0.011f) * 0.1f
}

/** Depth of the i-th repeating element; moves toward the camera as [distance] grows. */
internal fun wrapZ(index: Int, count: Int, distance: Float): Float {
    val span = World.MAX_DEPTH - World.MIN_DEPTH
    val spacing = span / count
    val raw = (index * spacing - distance) % span
    return World.MIN_DEPTH + if (raw < 0f) raw + span else raw
}

private fun Path.quad(a: TunnelPoint3D, b: TunnelPoint3D, c: TunnelPoint3D, d: TunnelPoint3D): Path {
    rewind()
    moveTo(a.x, a.y)
    lineTo(b.x, b.y)
    lineTo(c.x, c.y)
    lineTo(d.x, d.y)
    close()
    return this
}

/* ------------------------------------------------------------------------------------------
 * Themes
 * ---------------------------------------------------------------------------------------- */

internal class TunnelTheme(
    val ceilingNear: Color, val ceilingFar: Color,
    val wallUpperNear: Color, val wallUpperFar: Color,
    val wallLowerNear: Color, val wallLowerFar: Color,
    val floorNear: Color, val floorFar: Color,
    val stripe: Color, val rib: Color, val light: Color,
    val edgeMark: Color, val fog: Color,
    val exit: Color, val exitGlow: Float,
    val fanAlpha: Float,
    val rainAlpha: Float,
    val neonAlpha: Float
)

private val HighwayTheme = TunnelTheme(
    ceilingNear = Color(0xFF8C8577), ceilingFar = Color(0xFF4A4339),
    wallUpperNear = Color(0xFFE9D9A8), wallUpperFar = Color(0xFF6B5E45),
    wallLowerNear = Color(0xFFB8A57A), wallLowerFar = Color(0xFF4F4433),
    floorNear = Color(0xFF3A3A3D), floorFar = Color(0xFF2A2825),
    stripe = Color(0xFFE8892B), rib = Color(0xFF5A4E38), light = Color(0xFFFFD27A),
    edgeMark = Color(0xFFF2C14E), fog = Color(0xFF4A4034),
    exit = Color(0xFFDFF3FF), exitGlow = 0.6f,
    fanAlpha = 0f, rainAlpha = 0f, neonAlpha = 0f
)

private val JetFanTheme = TunnelTheme(
    ceilingNear = Color(0xFF3A3C40), ceilingFar = Color(0xFF1A1B1E),
    wallUpperNear = Color(0xFFE8EAED), wallUpperFar = Color(0xFF3A3D42),
    wallLowerNear = Color(0xFF9AA0A6), wallLowerFar = Color(0xFF2A2C30),
    floorNear = Color(0xFF2B2D31), floorFar = Color(0xFF17181B),
    stripe = Color(0xFF1E8E3E), rib = Color(0xFF7A7F87), light = Color(0xFFFFFDE7),
    edgeMark = Color(0xFFF5F5F5), fog = Color(0xFF141619),
    exit = Color(0xFF2B3A55), exitGlow = 0.25f,
    fanAlpha = 1f, rainAlpha = 0f, neonAlpha = 0f
)

private val NeonTheme = TunnelTheme(
    ceilingNear = Color(0xFF2A1B3E), ceilingFar = Color(0xFF150D24),
    wallUpperNear = Color(0xFF7A4FB0), wallUpperFar = Color(0xFF3A2A55),
    wallLowerNear = Color(0xFF2E2444), wallLowerFar = Color(0xFF1A1430),
    floorNear = Color(0xFF1E1A2E), floorFar = Color(0xFF120F1E),
    stripe = Color(0xFF00E5FF), rib = Color(0xFF4A3B6B), light = Color(0xFFFF6EC7),
    edgeMark = Color(0xFF00E5FF), fog = Color(0xFF140C22),
    exit = Color(0xFF2B1B4A), exitGlow = 0.55f,
    fanAlpha = 0f, rainAlpha = 1f, neonAlpha = 1f
)

internal fun TunnelPlace.theme(): TunnelTheme = when (this) {
    TunnelPlace.PORTAL_HIGHWAY -> HighwayTheme
    TunnelPlace.DEEP_TUNNEL -> JetFanTheme
    TunnelPlace.NEON_CITY -> NeonTheme
}

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** Interpolates every colour of two themes; allocates only while a transition is in progress. */
private fun blendThemes(a: TunnelTheme, b: TunnelTheme, t: Float): TunnelTheme {
    if (t <= 0f) return a
    if (t >= 1f) return b
    return TunnelTheme(
        ceilingNear = lerp(a.ceilingNear, b.ceilingNear, t), ceilingFar = lerp(a.ceilingFar, b.ceilingFar, t),
        wallUpperNear = lerp(a.wallUpperNear, b.wallUpperNear, t), wallUpperFar = lerp(a.wallUpperFar, b.wallUpperFar, t),
        wallLowerNear = lerp(a.wallLowerNear, b.wallLowerNear, t), wallLowerFar = lerp(a.wallLowerFar, b.wallLowerFar, t),
        floorNear = lerp(a.floorNear, b.floorNear, t), floorFar = lerp(a.floorFar, b.floorFar, t),
        stripe = lerp(a.stripe, b.stripe, t), rib = lerp(a.rib, b.rib, t), light = lerp(a.light, b.light, t),
        edgeMark = lerp(a.edgeMark, b.edgeMark, t), fog = lerp(a.fog, b.fog, t),
        exit = lerp(a.exit, b.exit, t), exitGlow = mix(a.exitGlow, b.exitGlow, t),
        fanAlpha = mix(a.fanAlpha, b.fanAlpha, t),
        rainAlpha = mix(a.rainAlpha, b.rainAlpha, t),
        neonAlpha = mix(a.neonAlpha, b.neonAlpha, t)
    )
}

/** Smoothly blended theme between two places (eased 0..1 blend supplied by the caller). */
internal fun blendPlaceThemes(a: TunnelPlace, b: TunnelPlace, t: Float): TunnelTheme =
    blendThemes(a.theme(), b.theme(), t)

/* ------------------------------------------------------------------------------------------
 * Tunnel surfaces
 * ---------------------------------------------------------------------------------------- */

/** Tunnel surfaces are sampled along depth so floor, walls and road follow the curve. */
private const val Z_SAMPLES = 24
private val ZS = FloatArray(Z_SAMPLES + 1) { k ->
    if (k == Z_SAMPLES) World.MAX_DEPTH
    else World.MIN_DEPTH * (World.MAX_DEPTH / World.MIN_DEPTH).pow(k / Z_SAMPLES.toFloat())
}

/** A strip between two parallel 3D lines A and B, running from the near plane to the far plane. */
private fun Path.ribbon(cam: Cam, ax: Float, ay: Float, bx: Float, by: Float): Path {
    rewind()
    moveTo(cam.px(ax, ZS[0]), cam.py(ay, ZS[0]))
    for (k in 1 until ZS.size) lineTo(cam.px(ax, ZS[k]), cam.py(ay, ZS[k]))
    for (k in ZS.indices.reversed()) lineTo(cam.px(bx, ZS[k]), cam.py(by, ZS[k]))
    close()
    return this
}

/** Props that pass right by the camera fade in instead of slamming across the screen. */
private fun nearFade(z: Float): Float = ((z - World.MIN_DEPTH) / 1.5f).coerceIn(0f, 1f)

/** A real perspective tunnel: floor, ceiling and walls tile the screen, with streaming ribs and lights. */
internal fun DrawScope.drawTunnel(cam: Cam, theme: TunnelTheme, distance: Float, path: Path) {
    val hw = World.TUNNEL_HALF_W
    val ceil = World.CEILING_Y
    val floor = World.FLOOR_Y
    val split = 0.35f
    val zn = World.MIN_DEPTH
    val zf = World.MAX_DEPTH
    val span = zf - zn
    val hy = cam.horizonY

    drawRect(theme.fog)

    // Floor and ceiling
    drawPath(
        path.ribbon(cam, -hw, floor, hw, floor),
        Brush.verticalGradient(listOf(theme.floorFar, theme.floorNear), startY = hy, endY = size.height)
    )
    drawPath(
        path.ribbon(cam, -hw, ceil, hw, ceil),
        Brush.verticalGradient(listOf(theme.ceilingNear, theme.ceilingFar), startY = 0f, endY = hy)
    )

    // Walls: light upper panels, darker dado, coloured stripe between them
    for (side in floatArrayOf(-1f, 1f)) {
        val x = side * hw
        val startX = if (side < 0f) 0f else size.width
        val endX = cam.px(x, zf)

        drawPath(
            path.ribbon(cam, x, ceil, x, split),
            Brush.horizontalGradient(listOf(theme.wallUpperNear, theme.wallUpperFar), startX = startX, endX = endX)
        )
        drawPath(
            path.ribbon(cam, x, split, x, floor),
            Brush.horizontalGradient(listOf(theme.wallLowerNear, theme.wallLowerFar), startX = startX, endX = endX)
        )
        drawPath(
            path.ribbon(cam, x, split - 0.07f, x, split),
            Brush.horizontalGradient(
                listOf(theme.stripe, theme.stripe.copy(alpha = 0.25f)),
                startX = startX, endX = endX
            )
        )
    }

    // Far end: exit light (highway) or dark void (tunnel / city)
    path.quad(
        cam.project(-hw, ceil, zf), cam.project(hw, ceil, zf),
        cam.project(hw, floor, zf), cam.project(-hw, floor, zf)
    )
    drawPath(path, theme.exit)
    val far = cam.project(0f, (ceil + floor) * 0.5f, zf)
    val glowR = cam.focal * 0.22f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(theme.exit.copy(alpha = theme.exitGlow), Color.Transparent),
            center = Offset(far.x, far.y),
            radius = glowR
        ),
        radius = glowR,
        center = Offset(far.x, far.y)
    )

    // Structural ribs (open at the floor so they don't cross the road)
    val ribCount = 14
    for (i in 0 until ribCount) {
        val z = wrapZ(i, ribCount, distance)
        val t = (z - zn) / span
        val a = cam.project(-hw, floor, z)
        val b = cam.project(-hw, ceil, z)
        val c = cam.project(hw, ceil, z)
        val d = cam.project(hw, floor, z)
        path.rewind()
        path.moveTo(a.x, a.y)
        path.lineTo(b.x, b.y)
        path.lineTo(c.x, c.y)
        path.lineTo(d.x, d.y)
        drawPath(
            path,
            theme.rib,
            alpha = (1f - t) * 0.75f * nearFade(z),
            style = Stroke(width = (0.045f * a.scale).coerceIn(1f, 9f))
        )
    }

    // Ceiling light strips
    val lightCount = 7
    for (i in 0 until lightCount) {
        val z = wrapZ(i, lightCount, distance)
        val a = (1f - (z - zn) / span * 0.75f) * nearFade(z)
        if (a <= 0.01f) continue
        for (lx in floatArrayOf(-0.55f, 0.55f)) {
            path.quad(
                cam.project(lx - 0.30f, ceil + 0.02f, z), cam.project(lx + 0.30f, ceil + 0.02f, z),
                cam.project(lx + 0.30f, ceil + 0.02f, z + 0.9f), cam.project(lx - 0.30f, ceil + 0.02f, z + 0.9f)
            )
            drawPath(path, theme.light, alpha = a * 0.18f)
            path.quad(
                cam.project(lx - 0.12f, ceil + 0.02f, z + 0.1f), cam.project(lx + 0.12f, ceil + 0.02f, z + 0.1f),
                cam.project(lx + 0.12f, ceil + 0.02f, z + 0.8f), cam.project(lx - 0.12f, ceil + 0.02f, z + 0.8f)
            )
            drawPath(path, theme.light, alpha = a)
        }
    }

    // Green exit signs on both walls (jet-fan tunnel)
    if (theme.fanAlpha > 0.01f) {
        val signCount = 2
        for (i in 0 until signCount) {
            val z = wrapZ(i, signCount, distance)
            val a = (1f - (z - zn) / span * 0.8f).coerceIn(0.15f, 1f) * theme.fanAlpha * nearFade(z)
            for (side in floatArrayOf(-1f, 1f)) {
                val x = side * hw
                path.quad(
                    cam.project(x, -0.55f, z), cam.project(x, -0.55f, z + 0.9f),
                    cam.project(x, -0.2f, z + 0.9f), cam.project(x, -0.2f, z)
                )
                drawPath(path, Color(0xFF1E8E3E), alpha = a)
            }
        }
    }

    // Hanging jet fans, drawn far-to-near
    if (theme.fanAlpha > 0.01f) {
        val fanCount = 3
        val zs = FloatArray(fanCount) { wrapZ(it, fanCount, distance) }
        zs.sortDescending()
        val spin = distance * 2.5f
        for (z in zs) {
            val a = (1f - (z - zn) / span * 0.8f).coerceIn(0.15f, 1f) * theme.fanAlpha * nearFade(z)
            if (a <= 0.01f) continue
            for (fx in floatArrayOf(-0.62f, 0.62f)) {
                val c = cam.project(fx, -0.82f, z)
                val top = cam.project(fx, ceil, z)
                val r = 0.3f * c.scale
                val center = Offset(c.x, c.y)
                drawLine(
                    Color(0xFF18191B), Offset(c.x, top.y), center,
                    strokeWidth = (0.07f * c.scale).coerceIn(1f, 16f), alpha = a
                )
                drawCircle(Color(0xFF7B8088), r, center, alpha = a)
                drawCircle(Color(0xFF0F1012), r * 0.78f, center, alpha = a)
                for (k in 0 until 4) {
                    val ang = spin + k * 1.5707964f
                    drawLine(
                        Color(0xFF4A4E54), center,
                        Offset(c.x + cos(ang) * r * 0.72f, c.y + sin(ang) * r * 0.72f),
                        strokeWidth = (r * 0.1f).coerceAtLeast(1f), alpha = a
                    )
                }
                drawCircle(Color(0xFF4A4E54), r * 0.18f, center, alpha = a)
            }
        }
    }

    // Neon signs with glow (neon city)
    if (theme.neonAlpha > 0.01f) {
        val signCount = 3
        val palette = listOf(Color(0xFFFF2E93), Color(0xFF00E5FF), Color(0xFFFFD740))
        for (i in 0 until signCount) {
            val z = wrapZ(i, signCount, distance)
            val a = (1f - (z - zn) / span * 0.75f).coerceIn(0.1f, 1f) * theme.neonAlpha * nearFade(z)
            if (a <= 0.02f) continue
            for ((si, side) in floatArrayOf(-1f, 1f).withIndex()) {
                val x = side * hw
                val c1 = palette[(i + si) % palette.size]
                // Glow halo
                val center = cam.project(x, -0.55f, z + 0.55f)
                val r = (0.55f * center.scale).coerceIn(4f, 260f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(c1.copy(alpha = 0.45f * a), Color.Transparent),
                        center = Offset(center.x, center.y),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(center.x, center.y)
                )
                // Sign board
                path.quad(
                    cam.project(x, -0.72f, z), cam.project(x, -0.72f, z + 1.1f),
                    cam.project(x, -0.38f, z + 1.1f), cam.project(x, -0.38f, z)
                )
                drawPath(path, c1.copy(alpha = 0.9f), alpha = a)
                // Inner bright bar
                path.quad(
                    cam.project(x, -0.66f, z + 0.12f), cam.project(x, -0.66f, z + 0.98f),
                    cam.project(x, -0.44f, z + 0.98f), cam.project(x, -0.44f, z + 0.12f)
                )
                drawPath(path, Color.White, alpha = a * 0.85f)
            }
        }
    }

    // Rain (screen space, falls through the neon city)
    if (theme.rainAlpha > 0.01f) {
        val w = size.width
        val h = size.height
        val drops = 72
        for (i in 0 until drops) {
            val seed = i * 0.6180339f
            val spd = 0.75f + (i % 7) * 0.11f
            val x = ((seed * 17.31f + distance * 0.006f * spd) % 1f) * (w + 60f) - 30f
            val y = ((seed * 9.77f + distance * 0.055f * spd) % 1f) * h
            val len = 26f + (i % 5) * 7f
            drawLine(
                color = Color(0xFFBFE9FF).copy(alpha = (0.10f + 0.14f * ((i % 4) / 3f)) * theme.rainAlpha),
                start = Offset(x, y),
                end = Offset(x - len * 0.22f, y + len),
                strokeWidth = 1.5f + (i % 3) * 0.5f
            )
        }
    }
}

internal fun DrawScope.drawRoad(cam: Cam, theme: TunnelTheme, distance: Float, path: Path) {
    val zn = World.MIN_DEPTH
    val zf = World.MAX_DEPTH
    val span = zf - zn
    val y = World.FLOOR_Y
    val hw = World.TUNNEL_HALF_W
    val curb = lerp(theme.floorNear, Color.White, 0.3f)

    for (side in floatArrayOf(-1f, 1f)) {
        drawPath(path.ribbon(cam, side * 1.46f, y, side * hw, y), curb, alpha = 0.85f)
        drawPath(path.ribbon(cam, side * 1.40f, y, side * 1.33f, y), theme.edgeMark, alpha = 0.9f)
    }

    // Dashed lane dividers between the three lanes
    val dashes = 10
    for (i in 0 until dashes) {
        val z1 = wrapZ(i, dashes, distance)
        val z2 = min(zf, z1 + 1.4f)
        val a = (1f - (z1 - zn) / span * 0.7f).coerceIn(0.2f, 0.9f)
        for (dx in floatArrayOf(-0.46f, 0.46f)) {
            path.quad(
                cam.project(dx - 0.03f, y, z1), cam.project(dx + 0.03f, y, z1),
                cam.project(dx + 0.03f, y, z2), cam.project(dx - 0.03f, y, z2)
            )
            drawPath(path, Color.White, alpha = a)
        }
    }

    // Wet sheen: neon city reflects cyan light off the asphalt
    if (theme.neonAlpha > 0.01f) {
        drawPath(
            path.ribbon(cam, -hw, y, hw, y),
            Brush.verticalGradient(
                listOf(Color(0xFF00E5FF).copy(alpha = 0.04f), Color(0xFF00E5FF).copy(alpha = 0.15f)),
                startY = cam.horizonY,
                endY = size.height
            ),
            alpha = theme.neonAlpha
        )
    }
}

internal fun DrawScope.drawVignette() {
    drawRect(
        Brush.radialGradient(
            0.55f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.55f),
            center = Offset(size.width * 0.5f, size.height * 0.5f),
            radius = max(size.width, size.height) * 0.75f
        )
    )
}

/* ------------------------------------------------------------------------------------------
 * Vehicles
 * ---------------------------------------------------------------------------------------- */

private val Glass = Color(0xFF16222E)
private val TailRed = Color(0xFFFF2D2D)
private val BumperDark = Color(0xFF1B1D21)
private val PlateWhite = Color(0xFFF4F4EC)

/**
 * A vehicle described in its own box space: u = across (0..1), v = up (0..1), d = depth
 * (0 = rear bumper nearest the camera, 1 = front). [p] projects those into screen space.
 */
private class Vehicle(
    val cam: Cam,
    val cx: Float,
    val halfW: Float,
    val h: Float,
    val frontZ: Float,
    val backZ: Float,
    val shear: Float,
    val fog: Color,
    val fogT: Float,
    val alpha: Float,
    val path: Path
) {
    fun x(u: Float, v: Float) = cx - halfW + u * 2f * halfW + shear * v * h
    fun p(u: Float, v: Float, d: Float) =
        cam.project(x(u, v), World.FLOOR_Y - v * h, frontZ + d * (backZ - frontZ))
    fun c(color: Color): Color = lerp(color, fog, fogT)
}

/** A solid box: the visible side, the top (when below eye level) and the rear face. */
private fun DrawScope.vBox(
    v: Vehicle, u0: Float, u1: Float, v0: Float, v1: Float, d0: Float, d1: Float, color: Color
) {
    if (v.x(u1, v1) < 0f) {
        drawPath(
            v.path.quad(v.p(u1, v1, d0), v.p(u1, v1, d1), v.p(u1, v0, d1), v.p(u1, v0, d0)),
            v.c(lerp(color, Color.Black, 0.32f)), alpha = v.alpha
        )
    } else if (v.x(u0, v1) > 0f) {
        drawPath(
            v.path.quad(v.p(u0, v1, d0), v.p(u0, v1, d1), v.p(u0, v0, d1), v.p(u0, v0, d0)),
            v.c(lerp(color, Color.Black, 0.32f)), alpha = v.alpha
        )
    }
    if (World.FLOOR_Y - v1 * v.h > 0f) {
        drawPath(
            v.path.quad(v.p(u0, v1, d1), v.p(u1, v1, d1), v.p(u1, v1, d0), v.p(u0, v1, d0)),
            v.c(lerp(color, Color.White, 0.22f)), alpha = v.alpha
        )
    }
    drawPath(
        v.path.quad(v.p(u0, v1, d0), v.p(u1, v1, d0), v.p(u1, v0, d0), v.p(u0, v0, d0)),
        v.c(color), alpha = v.alpha
    )
}

/** A flat decal (lights, glass, plates) on the plane at depth [d]. */
private fun DrawScope.vRect(
    v: Vehicle, u0: Float, u1: Float, v0: Float, v1: Float, d: Float, color: Color, mul: Float = 1f
) {
    drawPath(
        v.path.quad(v.p(u0, v1, d), v.p(u1, v1, d), v.p(u1, v0, d), v.p(u0, v0, d)),
        v.c(color), alpha = v.alpha * mul
    )
}

private fun DrawScope.vShadow(v: Vehicle) {
    drawPath(
        v.path.quad(v.p(-0.06f, 0f, -0.02f), v.p(1.06f, 0f, -0.02f), v.p(1.06f, 0f, 1f), v.p(-0.06f, 0f, 1f)),
        Color.Black, alpha = 0.38f * v.alpha
    )
}

private fun DrawScope.vTail(v: Vehicle, u0: Float, u1: Float, v0: Float, v1: Float, d: Float) {
    vRect(v, u0, u1, v0, v1, d, TailRed)
    vRect(v, u0 + (u1 - u0) * 0.2f, u1 - (u1 - u0) * 0.2f, v0 + (v1 - v0) * 0.25f, v1 - (v1 - v0) * 0.25f, d, Color(0xFFFFB3B3), 0.7f)
}

private fun DrawScope.drawSedan(v: Vehicle, color: Color, taxi: Boolean) {
    vShadow(v)
    vBox(v, 0f, 1f, 0.08f, 0.46f, 0f, 1f, color)
    vBox(v, 0.14f, 0.86f, 0.46f, 0.98f, 0.24f, 0.76f, color)
    vRect(v, 0.20f, 0.80f, 0.52f, 0.92f, 0.24f, Glass)
    if (taxi) {
        vBox(v, 0.36f, 0.64f, 0.98f, 1.16f, 0.42f, 0.58f, Color(0xFFFFF59D))
    }
    vRect(v, 0.02f, 0.98f, 0f, 0.16f, 0f, BumperDark)
    vTail(v, 0.05f, 0.26f, 0.26f, 0.38f, 0f)
    vTail(v, 0.74f, 0.95f, 0.26f, 0.38f, 0f)
    vRect(v, 0.38f, 0.62f, 0.17f, 0.29f, 0f, PlateWhite)
}

private fun DrawScope.drawSuv(v: Vehicle, color: Color) {
    vShadow(v)
    vBox(v, 0f, 1f, 0.10f, 0.55f, 0f, 1f, color)
    vBox(v, 0.06f, 0.94f, 0.55f, 1.0f, 0.10f, 0.92f, color)
    vRect(v, 0.14f, 0.86f, 0.62f, 0.93f, 0.10f, Glass)
    vRect(v, 0.02f, 0.98f, 0f, 0.18f, 0f, BumperDark)
    vTail(v, 0.02f, 0.13f, 0.28f, 0.50f, 0f)
    vTail(v, 0.87f, 0.98f, 0.28f, 0.50f, 0f)
    vRect(v, 0.38f, 0.62f, 0.20f, 0.32f, 0f, PlateWhite)
}

private fun DrawScope.drawVan(v: Vehicle, color: Color) {
    vShadow(v)
    vBox(v, 0.02f, 0.98f, 0.12f, 1.0f, 0f, 1f, color)
    vRect(v, 0.10f, 0.47f, 0.60f, 0.90f, 0f, Glass)
    vRect(v, 0.53f, 0.90f, 0.60f, 0.90f, 0f, Glass)
    vRect(v, 0.495f, 0.505f, 0.14f, 0.98f, 0f, Color(0x66000000))
    vRect(v, 0.02f, 0.98f, 0.38f, 0.45f, 0f, Color(0xFF2F6BFF))
    vRect(v, 0.02f, 0.98f, 0f, 0.17f, 0f, BumperDark)
    vTail(v, 0.03f, 0.11f, 0.20f, 0.50f, 0f)
    vTail(v, 0.89f, 0.97f, 0.20f, 0.50f, 0f)
    vRect(v, 0.38f, 0.62f, 0.20f, 0.32f, 0f, PlateWhite)
}

private fun DrawScope.drawTruck(v: Vehicle, color: Color) {
    vShadow(v)
    vBox(v, 0.06f, 0.94f, 0.16f, 0.72f, 0.88f, 1f, lerp(color, Color.Black, 0.18f)) // cab
    vBox(v, 0.04f, 0.18f, 0f, 0.22f, 0.15f, 0.35f, BumperDark)                      // wheels
    vBox(v, 0.82f, 0.96f, 0f, 0.22f, 0.15f, 0.35f, BumperDark)
    vBox(v, 0f, 1f, 0.16f, 1.0f, 0f, 0.86f, color)                                    // cargo box
    vRect(v, 0.495f, 0.505f, 0.20f, 0.98f, 0f, Color(0x55000000))
    vRect(v, 0.02f, 0.98f, 0.20f, 0.27f, 0f, Color(0xFFFFEB3B))
    vRect(v, 0.10f, 0.90f, 0.52f, 0.60f, 0f, lerp(color, Color.Black, 0.2f))
    vRect(v, 0.10f, 0.90f, 0.14f, 0.20f, 0f, BumperDark)
    vTail(v, 0.03f, 0.15f, 0.28f, 0.42f, 0f)
    vTail(v, 0.85f, 0.97f, 0.28f, 0.42f, 0f)
    vRect(v, 0.40f, 0.60f, 0.29f, 0.40f, 0f, PlateWhite)
}

internal fun DrawScope.drawObstacles(
    cam: Cam,
    obstacles: List<Obstacle>,
    fog: Color,
    path: Path
) {
    // Obstacles are stored nearest-first, so iterating in reverse draws far-to-near without sorting.
    for (i in obstacles.indices.reversed()) {
        val b = obstacles[i]
        if (b.z <= 0.3f) continue

        val frontZ = max(0.375f, b.z - b.depth * 0.5f)
        val backZ = b.z + b.depth * 0.5f
        val fogT = (b.z / World.MAX_DEPTH * 0.5f).coerceIn(0f, 0.5f)
        val appear = ((World.MAX_DEPTH - b.z) / 4f).coerceIn(0f, 1f)
        val v = Vehicle(cam, b.x, b.width * 0.5f, b.height, frontZ, backZ, 0f, fog, fogT, appear, path)

        when (b.kind) {
            VehicleKind.SEDAN -> drawSedan(v, b.tint, taxi = false)
            VehicleKind.TAXI -> drawSedan(v, b.tint, taxi = true)
            VehicleKind.SUV -> drawSuv(v, b.tint)
            VehicleKind.VAN -> drawVan(v, b.tint)
            VehicleKind.TRUCK -> drawTruck(v, b.tint)
        }
    }
}

/* ------------------------------------------------------------------------------------------
 * Pickups
 * ---------------------------------------------------------------------------------------- */

/** Spinning gold coin floating above the asphalt. */
internal fun DrawScope.drawCoins(cam: Cam, coins: List<Coin>, distance: Float) {
    for (i in coins.indices.reversed()) {
        val c = coins[i]
        if (c.z <= 0.25f) continue
        val p = cam.project(c.x, World.FLOOR_Y - 0.42f, c.z)
        // Coins worth 5 are visibly bigger
        val r = (0.15f * p.scale * (if (c.value >= 5) 1.35f else 1f)).coerceIn(2f, 64f)
        val appear = ((World.MAX_DEPTH + 3f - c.z) / 3f).coerceIn(0f, 1f)
        if (appear <= 0.01f) continue
        val spin = abs(sin(distance * 5.5f + c.x * 3.1f))
        val w = r * (0.22f + 0.78f * spin)
        // Glow halo
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFFD54F).copy(alpha = 0.4f * appear), Color.Transparent),
                center = Offset(p.x, p.y),
                radius = r * 2.3f
            ),
            radius = r * 2.3f,
            center = Offset(p.x, p.y)
        )
        // Coin body
        drawOval(
            color = Color(0xFFFFB300),
            topLeft = Offset(p.x - w, p.y - r),
            size = Size(w * 2f, r * 2f),
            alpha = appear
        )
        drawOval(
            color = Color(0xFFFFE082),
            topLeft = Offset(p.x - w * 0.62f, p.y - r * 0.66f),
            size = Size(w * 1.24f, r * 1.32f),
            alpha = appear
        )
        drawOval(
            color = Color(0xFFFF8F00),
            topLeft = Offset(p.x - w * 0.9f, p.y - r * 0.88f),
            size = Size(w * 1.8f, r * 1.76f),
            alpha = appear * 0.9f,
            style = Stroke(width = (r * 0.12f).coerceAtLeast(1f))
        )
    }
}

internal fun powerColor(kind: PowerKind): Color = when (kind) {
    PowerKind.SHIELD -> Color(0xFF29B6F6)
    PowerKind.MAGNET -> Color(0xFFFF4081)
    PowerKind.MULT -> Color(0xFFFFD740)
}

/** Floating power-up orb with a hand-drawn glyph. */
internal fun DrawScope.drawPowers(cam: Cam, powers: List<Powerup>, time: Float) {
    for (i in powers.indices.reversed()) {
        val pu = powers[i]
        if (pu.z <= 0.25f) continue
        val bob = 0.06f * sin(time * 3f + pu.x * 2f)
        val p = cam.project(pu.x, World.FLOOR_Y - 0.55f + bob, pu.z)
        val r = (0.20f * p.scale).coerceIn(3f, 72f)
        val appear = ((World.MAX_DEPTH + 3f - pu.z) / 3f).coerceIn(0f, 1f)
        if (appear <= 0.01f) continue
        val c = powerColor(pu.kind)
        val center = Offset(p.x, p.y)
        // Glow
        drawCircle(
            brush = Brush.radialGradient(
                listOf(c.copy(alpha = 0.5f * appear), Color.Transparent),
                center = center,
                radius = r * 2.4f
            ),
            radius = r * 2.4f,
            center = center
        )
        // Orb
        drawCircle(c.copy(alpha = 0.92f * appear), r, center)
        drawCircle(Color.White.copy(alpha = 0.9f * appear), r * 0.62f, center)
        drawCircle(c, r * 0.62f, center, style = Stroke(width = (r * 0.1f).coerceAtLeast(1f)))
        // Glyph
        val glyph = c
        when (pu.kind) {
            PowerKind.SHIELD -> {
                val path = Path().apply {
                    moveTo(p.x, p.y - r * 0.42f)
                    lineTo(p.x + r * 0.36f, p.y - r * 0.20f)
                    lineTo(p.x + r * 0.30f, p.y + r * 0.14f)
                    lineTo(p.x, p.y + r * 0.46f)
                    lineTo(p.x - r * 0.30f, p.y + r * 0.14f)
                    lineTo(p.x - r * 0.36f, p.y - r * 0.20f)
                    close()
                }
                drawPath(path, glyph, alpha = appear)
            }
            PowerKind.MAGNET -> {
                drawArc(
                    color = glyph,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(p.x - r * 0.34f, p.y - r * 0.38f),
                    size = Size(r * 0.68f, r * 0.62f),
                    style = Stroke(width = (r * 0.18f).coerceAtLeast(1.5f), cap = StrokeCap.Butt),
                    alpha = appear
                )
                drawRect(
                    glyph,
                    Offset(p.x - r * 0.43f, p.y - r * 0.08f),
                    Size(r * 0.18f, r * 0.42f),
                    alpha = appear
                )
                drawRect(
                    glyph,
                    Offset(p.x + r * 0.25f, p.y - r * 0.08f),
                    Size(r * 0.18f, r * 0.42f),
                    alpha = appear
                )
            }
            PowerKind.MULT -> {
                // Lightning bolt = double points
                val path = Path().apply {
                    moveTo(p.x + r * 0.10f, p.y - r * 0.46f)
                    lineTo(p.x - r * 0.30f, p.y + r * 0.06f)
                    lineTo(p.x - r * 0.02f, p.y + r * 0.06f)
                    lineTo(p.x - r * 0.12f, p.y + r * 0.48f)
                    lineTo(p.x + r * 0.32f, p.y - r * 0.08f)
                    lineTo(p.x + r * 0.04f, p.y - r * 0.08f)
                    close()
                }
                drawPath(path, glyph, alpha = appear)
            }
        }
    }
}

/* ------------------------------------------------------------------------------------------
 * Player craft
 * ---------------------------------------------------------------------------------------- */

/** The player's car, seen from behind. It leans a little into turns. */
internal fun DrawScope.drawCraft(
    cam: Cam,
    playerX: Float,
    lean: Float,
    car: CarDef,
    path: Path,
    speedF: Float,
    time: Float,
    shieldOn: Boolean
) {
    val v = Vehicle(
        cam = cam,
        cx = playerX,
        halfW = 0.26f,
        h = 0.46f,
        frontZ = World.PLAYER_Z - 0.25f,
        backZ = World.PLAYER_Z + 0.25f,
        shear = lean * 0.6f,
        fog = Color.Black,
        fogT = 0f,
        alpha = 1f,
        path = path
    )
    val dark = lerp(car.trim, Color.Black, 0.35f)

    vShadow(v)
    vBox(v, 0f, 1f, 0.10f, 0.46f, 0f, 1f, car.body)                          // body
    vBox(v, 0.15f, 0.85f, 0.46f, 0.88f, 0.22f, 0.78f, car.roof)              // cabin
    vRect(v, 0.22f, 0.78f, 0.52f, 0.82f, 0.22f, Glass)
    vRect(v, 0.26f, 0.46f, 0.70f, 0.78f, 0.22f, Color(0x33FFFFFF))
    vBox(v, 0.14f, 0.22f, 0.46f, 0.52f, 0.02f, 0.14f, BumperDark)            // spoiler posts
    vBox(v, 0.78f, 0.86f, 0.46f, 0.52f, 0.02f, 0.14f, BumperDark)
    vBox(v, 0.03f, 0.97f, 0.52f, 0.58f, 0f, 0.18f, dark)                     // spoiler wing
    vRect(v, 0.02f, 0.98f, 0f, 0.16f, 0f, BumperDark)                        // bumper
    vTail(v, 0.04f, 0.34f, 0.24f, 0.36f, 0f)
    vTail(v, 0.66f, 0.96f, 0.24f, 0.36f, 0f)
    vRect(v, 0.34f, 0.66f, 0.28f, 0.31f, 0f, TailRed)
    vRect(v, 0.38f, 0.62f, 0.12f, 0.22f, 0f, PlateWhite)
    vRect(v, 0.18f, 0.30f, 0.02f, 0.09f, 0f, Color(0xFF3A3D44))              // exhausts
    vRect(v, 0.70f, 0.82f, 0.02f, 0.09f, 0f, Color(0xFF3A3D44))

    // Taxi roof sign
    if (car.taxiSign) {
        vBox(v, 0.36f, 0.64f, 0.88f, 1.08f, 0.40f, 0.60f, Color(0xFFFFF59D))
    }

    // Gold livery sparkle stripe
    if (car.gold) {
        vRect(v, 0.46f, 0.54f, 0.10f, 0.46f, 0f, Color(0xFF3E2723), 0.85f)
    }

    // Brake-light glow
    val l = v.p(0.19f, 0.30f, 0f)
    val r = v.p(0.81f, 0.30f, 0f)
    val glow = 0.22f * l.scale
    for (pt in arrayOf(l, r)) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(TailRed.copy(alpha = 0.45f), Color.Transparent),
                center = Offset(pt.x, pt.y), radius = glow
            ),
            radius = glow,
            center = Offset(pt.x, pt.y)
        )
    }

    // Exhaust flames flicker with speed
    if (speedF > 0.12f) {
        val flick = 0.55f + 0.45f * sin(time * 26f)
        val reach = (0.16f + 0.30f * speedF) * flick
        for (ex in floatArrayOf(0.24f, 0.76f)) {
            val a = v.p(ex - 0.045f, 0.055f, 0f)
            val b = v.p(ex + 0.045f, 0.055f, 0f)
            val c = v.p(ex + 0.028f, 0.055f, -reach)
            val d = v.p(ex - 0.028f, 0.055f, -reach)
            path.rewind()
            path.moveTo(a.x, a.y)
            path.lineTo(b.x, b.y)
            path.lineTo(c.x, c.y)
            path.lineTo(d.x, d.y)
            path.close()
            drawPath(path, Color(0xFFFFB300), alpha = 0.7f * speedF)
            // hot core
            val a2 = v.p(ex - 0.022f, 0.055f, 0f)
            val b2 = v.p(ex + 0.022f, 0.055f, 0f)
            val c2 = v.p(ex + 0.012f, 0.055f, -reach * 0.55f)
            val d2 = v.p(ex - 0.012f, 0.055f, -reach * 0.55f)
            path.rewind()
            path.moveTo(a2.x, a2.y)
            path.lineTo(b2.x, b2.y)
            path.lineTo(c2.x, c2.y)
            path.lineTo(d2.x, d2.y)
            path.close()
            drawPath(path, Color(0xFFFFF176), alpha = 0.85f * speedF)
        }
    }

    // Shield bubble
    if (shieldOn) {
        val c = cam.project(playerX, World.FLOOR_Y - 0.34f, World.PLAYER_Z)
        val rx = 0.60f * c.scale
        val ry = 0.48f * c.scale
        val tl = Offset(c.x - rx, c.y - ry)
        val sz = Size(rx * 2f, ry * 2f)
        drawOval(Color(0x2E4FC3F7), tl, sz)
        drawOval(
            Color(0xAA4FC3F7),
            tl,
            sz,
            style = Stroke(width = (0.035f * c.scale).coerceAtLeast(2f))
        )
        // moving highlight
        val hx = c.x + sin(time * 4f) * rx * 0.5f
        drawCircle(
            Color(0x55FFFFFF),
            (0.10f * c.scale).coerceAtLeast(3f),
            Offset(hx, c.y - ry * 0.45f)
        )
    }
}

/* ------------------------------------------------------------------------------------------
 * FX
 * ---------------------------------------------------------------------------------------- */

/** Streaks that fly outward from the vanishing point as the car gets faster. */
internal fun DrawScope.drawSpeedLines(cam: Cam, intensity: Float, distance: Float) {
    if (intensity <= 0.05f) return
    val count = 18
    val reach = max(size.width, size.height) * 0.8f
    for (i in 0 until count) {
        val angle = i * (6.2831855f / count) + sin(i * 1.7f) * 0.2f
        val phase = ((distance * 0.09f + i * 0.37f) % 1f)
        val r0 = reach * (0.35f + 0.65f * phase)
        val r1 = r0 + reach * 0.10f * (0.4f + intensity)
        val dx = cos(angle)
        val dy = sin(angle)
        drawLine(
            Color.White,
            Offset(cam.centerX + dx * r0, cam.horizonY + dy * r0),
            Offset(cam.centerX + dx * r1, cam.horizonY + dy * r1),
            strokeWidth = 2f + 2f * phase,
            alpha = intensity * 0.16f * phase
        )
    }
}

/** Screen-space spark / confetti particle (positions are normalised 0..1). */
internal class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val color: Color,
    val size: Float
)

internal fun DrawScope.drawParticles(list: List<Particle>) {
    if (list.isEmpty()) return
    for (p in list) {
        val t = (p.life / p.maxLife).coerceIn(0f, 1f)
        drawCircle(
            color = p.color,
            radius = p.size,
            center = Offset(p.x * size.width, p.y * size.height),
            alpha = t
        )
    }
}
