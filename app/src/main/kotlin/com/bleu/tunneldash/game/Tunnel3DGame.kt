package com.bleu.tunneldash.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/* ------------------------------------------------------------------------------------------
 * Constants & configuration
 * ---------------------------------------------------------------------------------------- */

private object World {
    const val MAX_DEPTH = 28f
    const val MIN_DEPTH = 0.3f
    const val FLOOR_Y = 1.05f
    const val CEILING_Y = -1.35f
    const val TUNNEL_HALF_W = 1.65f

    const val PLAYER_Z = 2.2f
    const val PLAYER_RADIUS_X = 0.24f
    const val PLAYER_RADIUS_Z = 0.22f
    const val MAX_PLAYER_X = 1.12f

    const val BLOCK_DEPTH = 1.1f
    val LANES = floatArrayOf(-0.92f, 0f, 0.92f)

    const val STEER_RANGE = 4.2f          // world units for a full-screen-width swipe
    const val STEER_SMOOTHING = 20f
    const val COUNTDOWN_SECONDS = 3
    const val RESUME_COUNTDOWN_SECONDS = 2
    const val MAX_FRAME_DT = 0.033f
    const val POINTS_PER_STAGE = 100
    const val CLOSE_CALL_GAP = 0.16f      // lateral clearance (world units) that counts as a close call
    const val PLACE_BLEND_SECONDS = 2.5f   // how long a place change takes to fade
    const val HIT_FORGIVENESS = 0.06f      // lateral overlap tolerated before a touch counts as a crash
    const val SPAWN_SAFE_BAND = 9f         // cars spawned this close together may never wall off the road
}

private object Palette {
    val textPrimary = Color(0xFFF5ECEA)
    val textMuted = Color(0xFFD5C4C0)
    val panel = Color(0xFF1F1917)
    val panelStrong = Color(0xFF221816)
    val secondaryButton = Color(0xFF2E2321)
    val primaryButton = Color(0xFF536DFE)
    val gold = Color(0xFFFFCA28)
}

private enum class TunnelPlace(val label: String) {
    PORTAL_HIGHWAY("HIGHWAY PORTAL"),
    DEEP_TUNNEL("JET-FAN TUNNEL")
}

private enum class Phase { Countdown, Running, Paused, GameOver }

private class Difficulty(hard: Boolean) {
    val baseSpeed = if (hard) 16f else 12f
    val rampPerSecond = if (hard) 0.55f else 0.35f
    val maxSpeedBoost = 11f
    val spawnStart = if (hard) 0.96f else 1.25f
    val spawnMin = if (hard) 0.44f else 0.60f
    val blockWidth = if (hard) 0.86f else 0.80f
    val blockHeight = if (hard) 1.12f else 0.92f
    val pointsPerBlock = if (hard) 20 else 10
    val blockColor = if (hard) Color(0xFFFF5252) else Color(0xFFFF7043)
}

/* ------------------------------------------------------------------------------------------
 * Game model (pure logic, no drawing)
 * ---------------------------------------------------------------------------------------- */

private class Obstacle(
    val x: Float,
    var z: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
    val kind: VehicleKind,
    val tint: Color
) {
    var passed = false
    var closest = Float.MAX_VALUE   // smallest lateral gap to the player while overlapping in depth
}

/**
 * Owns all simulation state. Only values the UI composes on are Compose state; per-frame values
 * (positions, distance) are plain fields and the canvas is invalidated through [frame].
 */
@Stable
private class TunnelGameState(private val difficulty: Difficulty) {
    var phase by mutableStateOf(Phase.Countdown)
        private set
    var score by mutableIntStateOf(0)
        private set
    var countdownStep by mutableIntStateOf(World.COUNTDOWN_SECONDS)
        private set
    var closeCalls by mutableIntStateOf(0)
        private set
    var bonusTick by mutableIntStateOf(0)
        private set
    var lastBonus by mutableIntStateOf(0)
        private set

    /** Read inside the canvas draw block to subscribe it to per-frame invalidation. */
    var frame by mutableLongStateOf(0L)
        private set

    val obstacles = ArrayList<Obstacle>(24)
    var playerX = 0f
        private set
    private var targetX = 0f
    val lean: Float get() = ((targetX - playerX) * 1.2f).coerceIn(-0.5f, 0.5f)
    var distance = 0f
        private set

    /** 0 = highway portal, 1 = jet-fan tunnel. Eases toward the target place; never jumps. */
    var placeBlend = 0f
        private set

    val place: TunnelPlace
        get() = if ((score / World.POINTS_PER_STAGE) % 2 == 0) {
            TunnelPlace.PORTAL_HIGHWAY
        } else {
            TunnelPlace.DEEP_TUNNEL
        }

    private var countdownTimer = World.COUNTDOWN_SECONDS.toFloat()
    private var resumeTo = Phase.Running
    private var elapsed = 0f
    private var spawnTimer = 0f

    fun steer(fractionOfWidth: Float) {
        if (phase == Phase.GameOver || phase == Phase.Paused) return
        targetX = (targetX + fractionOfWidth * World.STEER_RANGE)
            .coerceIn(-World.MAX_PLAYER_X, World.MAX_PLAYER_X)
    }

    fun pause() {
        if (phase == Phase.Running || phase == Phase.Countdown) {
            resumeTo = phase
            phase = Phase.Paused
        }
    }

    /** Resuming always gives a short countdown so the player is never surprised. */
    fun resume() {
        if (phase != Phase.Paused) return
        countdownTimer = World.RESUME_COUNTDOWN_SECONDS.toFloat()
        countdownStep = World.RESUME_COUNTDOWN_SECONDS
        phase = Phase.Countdown
    }

    fun step(dt: Float) {
        when (phase) {
            Phase.Countdown -> {
                countdownTimer -= dt
                val s = ceil(max(countdownTimer, 0f)).toInt()
                if (s != countdownStep) countdownStep = s
                if (countdownTimer <= 0f) phase = Phase.Running
            }
            Phase.Running -> simulate(dt)
            else -> return
        }
        playerX += (targetX - playerX) * (1f - exp(-World.STEER_SMOOTHING * dt))

        val blendTarget = if (place == TunnelPlace.DEEP_TUNNEL) 1f else 0f
        val maxDelta = dt / World.PLACE_BLEND_SECONDS
        placeBlend += (blendTarget - placeBlend).coerceIn(-maxDelta, maxDelta)
        frame += 1
    }

    private fun currentSpeed(): Float =
        difficulty.baseSpeed + min(difficulty.maxSpeedBoost, elapsed * difficulty.rampPerSecond)

    /** 0..1 from base speed to top speed. Drives engine pitch and the speed lines. */
    val speedFraction: Float
        get() = ((currentSpeed() - difficulty.baseSpeed) / difficulty.maxSpeedBoost).coerceIn(0f, 1f)

    /** Random lane, except it never lets recent cars fill all three lanes (there is always a gap). */
    private fun pickLane(): Float {
        val taken = BooleanArray(World.LANES.size)
        for (o in obstacles) {
            if (o.z > World.MAX_DEPTH - World.SPAWN_SAFE_BAND) {
                var best = 0
                for (k in World.LANES.indices) {
                    if (abs(World.LANES[k] - o.x) < abs(World.LANES[best] - o.x)) best = k
                }
                taken[best] = true
            }
        }
        val free = World.LANES.indices.filter { !taken[it] }
        val index = if (free.size == 1) {
            // Using the last free lane would wall off the road, so stack behind a car instead.
            World.LANES.indices.filter { taken[it] }.random()
        } else {
            World.LANES.indices.random()
        }
        return World.LANES[index]
    }

    private fun simulate(dt: Float) {
        elapsed += dt
        val speed = currentSpeed()
        distance += speed * dt

        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnTimer = max(difficulty.spawnMin, difficulty.spawnStart - elapsed * 0.015f)
            val kind = pickKind()
            obstacles.add(
                Obstacle(
                    x = pickLane(),
                    z = World.MAX_DEPTH,
                    width = kind.width,
                    height = kind.height,
                    depth = kind.depth,
                    kind = kind,
                    tint = tintFor(kind)
                )
            )
        }

        var crashed = false
        for (i in obstacles.indices.reversed()) {
            val b = obstacles[i]
            val prevZ = b.z
            b.z -= speed * dt
            val halfD = b.depth * 0.5f

            // Swept test over the distance travelled this frame, so fast blocks can't tunnel through.
            val overlapZ = b.z - halfD <= World.PLAYER_Z + World.PLAYER_RADIUS_Z &&
                prevZ + halfD >= World.PLAYER_Z - World.PLAYER_RADIUS_Z
            if (overlapZ) {
                val gap = abs(b.x - playerX) - (b.width * 0.5f + World.PLAYER_RADIUS_X)
                // A sliver of forgiveness: only a clear overlap is a crash; a graze is a close call.
                if (gap < -World.HIT_FORGIVENESS) crashed = true else if (gap < b.closest) b.closest = gap
            }

            if (!crashed && !b.passed && b.z + halfD < World.PLAYER_Z - World.PLAYER_RADIUS_Z) {
                b.passed = true
                var gained = difficulty.pointsPerBlock
                if (b.closest < World.CLOSE_CALL_GAP) {
                    val bonus = difficulty.pointsPerBlock / 2
                    gained += bonus
                    closeCalls += 1
                    lastBonus = bonus
                    bonusTick += 1
                }
                score += gained
            }
            if (b.z < -2f) obstacles.removeAt(i)
        }
        if (crashed) phase = Phase.GameOver
    }
}

/* ------------------------------------------------------------------------------------------
 * Projection
 * ---------------------------------------------------------------------------------------- */

private data class TunnelPoint3D(val x: Float, val y: Float, val scale: Float)

private class Cam(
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

private fun curveFor(place: TunnelPlace, distance: Float): Float = when (place) {
    TunnelPlace.DEEP_TUNNEL -> sin(distance * 0.045f) * 0.35f
    TunnelPlace.PORTAL_HIGHWAY -> sin(distance * 0.02f) * 0.12f
}

/** Depth of the i-th repeating element; moves toward the camera as [distance] grows. */
private fun wrapZ(index: Int, count: Int, distance: Float): Float {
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
 * Rendering
 * ---------------------------------------------------------------------------------------- */

private class TunnelTheme(
    val ceilingNear: Color, val ceilingFar: Color,
    val wallUpperNear: Color, val wallUpperFar: Color,
    val wallLowerNear: Color, val wallLowerFar: Color,
    val floorNear: Color, val floorFar: Color,
    val stripe: Color, val rib: Color, val light: Color,
    val edgeMark: Color, val fog: Color,
    val exit: Color, val exitGlow: Float,
    val fanAlpha: Float
)

private val HighwayTheme = TunnelTheme(
    ceilingNear = Color(0xFF8C8577), ceilingFar = Color(0xFF4A4339),
    wallUpperNear = Color(0xFFE9D9A8), wallUpperFar = Color(0xFF6B5E45),
    wallLowerNear = Color(0xFFB8A57A), wallLowerFar = Color(0xFF4F4433),
    floorNear = Color(0xFF3A3A3D), floorFar = Color(0xFF2A2825),
    stripe = Color(0xFFE8892B), rib = Color(0xFF5A4E38), light = Color(0xFFFFD27A),
    edgeMark = Color(0xFFF2C14E), fog = Color(0xFF4A4034),
    exit = Color(0xFFDFF3FF), exitGlow = 0.6f,
    fanAlpha = 0f
)

private val JetFanTheme = TunnelTheme(
    ceilingNear = Color(0xFF3A3C40), ceilingFar = Color(0xFF1A1B1E),
    wallUpperNear = Color(0xFFE8EAED), wallUpperFar = Color(0xFF3A3D42),
    wallLowerNear = Color(0xFF9AA0A6), wallLowerFar = Color(0xFF2A2C30),
    floorNear = Color(0xFF2B2D31), floorFar = Color(0xFF17181B),
    stripe = Color(0xFF1E8E3E), rib = Color(0xFF7A7F87), light = Color(0xFFFFFDE7),
    edgeMark = Color(0xFFF5F5F5), fog = Color(0xFF141619),
    exit = Color(0xFF2B3A55), exitGlow = 0.25f,
    fanAlpha = 1f
)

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
        fanAlpha = mix(a.fanAlpha, b.fanAlpha, t)
    )
}

private fun TunnelPlace.theme(): TunnelTheme = when (this) {
    TunnelPlace.PORTAL_HIGHWAY -> HighwayTheme
    TunnelPlace.DEEP_TUNNEL -> JetFanTheme
}

/** Tunnel surfaces are sampled along depth so floor, walls and road follow the curve instead of cutting across it. */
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
private fun DrawScope.drawTunnel(cam: Cam, theme: TunnelTheme, distance: Float, path: Path) {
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
                startX = startX,
                endX = endX
            )
        )
    }

    // Far end: exit light (highway) or dark void (jet-fan tunnel)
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

    if (theme.fanAlpha <= 0.01f) return

    // Green exit signs on both walls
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

    // Hanging jet fans, drawn far-to-near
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

private fun DrawScope.drawRoad(cam: Cam, theme: TunnelTheme, distance: Float, path: Path) {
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
}

private fun DrawScope.drawVignette() {
    drawRect(
        Brush.radialGradient(
            0.55f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.55f),
            center = Offset(size.width * 0.5f, size.height * 0.5f),
            radius = max(size.width, size.height) * 0.75f
        )
    )
}

private enum class VehicleKind(val width: Float, val height: Float, val depth: Float) {
    SEDAN(0.72f, 0.62f, 1.6f),
    TAXI(0.72f, 0.62f, 1.6f),
    SUV(0.78f, 0.80f, 1.8f),
    VAN(0.80f, 0.95f, 2.0f),
    TRUCK(0.86f, 1.40f, 2.9f)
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

private fun pickKind(): VehicleKind {
    val r = Random.nextFloat()
    return when {
        r < 0.35f -> VehicleKind.SEDAN
        r < 0.50f -> VehicleKind.TAXI
        r < 0.70f -> VehicleKind.SUV
        r < 0.85f -> VehicleKind.VAN
        else -> VehicleKind.TRUCK
    }
}

private fun tintFor(kind: VehicleKind): Color = when (kind) {
    VehicleKind.SEDAN -> SedanColors.random()
    VehicleKind.TAXI -> Color(0xFFFFC107)
    VehicleKind.SUV -> SuvColors.random()
    VehicleKind.VAN -> VanColors.random()
    VehicleKind.TRUCK -> TruckColors.random()
}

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

private fun DrawScope.drawObstacles(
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

/** Streaks that fly outward from the vanishing point as the car gets faster. */
private fun DrawScope.drawSpeedLines(cam: Cam, intensity: Float, distance: Float) {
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

/** The player's car, seen from behind. It leans a little into turns. */
private fun DrawScope.drawCraft(cam: Cam, playerX: Float, lean: Float, accent: Color, path: Path) {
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
    val dark = lerp(accent, Color.Black, 0.35f)

    vShadow(v)
    vBox(v, 0f, 1f, 0.10f, 0.46f, 0f, 1f, accent)                       // body
    vBox(v, 0.15f, 0.85f, 0.46f, 0.88f, 0.22f, 0.78f, lerp(accent, Color.Black, 0.1f)) // cabin
    vRect(v, 0.22f, 0.78f, 0.52f, 0.82f, 0.22f, Glass)
    vRect(v, 0.26f, 0.46f, 0.70f, 0.78f, 0.22f, Color(0x33FFFFFF))
    vBox(v, 0.14f, 0.22f, 0.46f, 0.52f, 0.02f, 0.14f, BumperDark)       // spoiler posts
    vBox(v, 0.78f, 0.86f, 0.46f, 0.52f, 0.02f, 0.14f, BumperDark)
    vBox(v, 0.03f, 0.97f, 0.52f, 0.58f, 0f, 0.18f, dark)                // spoiler wing
    vRect(v, 0.02f, 0.98f, 0f, 0.16f, 0f, BumperDark)                   // bumper
    vTail(v, 0.04f, 0.34f, 0.24f, 0.36f, 0f)
    vTail(v, 0.66f, 0.96f, 0.24f, 0.36f, 0f)
    vRect(v, 0.34f, 0.66f, 0.28f, 0.31f, 0f, TailRed)
    vRect(v, 0.38f, 0.62f, 0.12f, 0.22f, 0f, PlateWhite)
    vRect(v, 0.18f, 0.30f, 0.02f, 0.09f, 0f, Color(0xFF3A3D44))         // exhausts
    vRect(v, 0.70f, 0.82f, 0.02f, 0.09f, 0f, Color(0xFF3A3D44))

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
}

/* ------------------------------------------------------------------------------------------
 * Screen
 * ---------------------------------------------------------------------------------------- */

@Composable
fun Tunnel3DGame(
    accent: Color,
    initialBestScore: Int = 0,
    hapticsEnabled: Boolean = true,
    soundEnabled: Boolean = true,
    onExit: () -> Unit,
    onSessionFinished: (score: Int) -> Unit = {}
) {
    val difficulty = remember { Difficulty(false) }
    var restartToken by rememberSaveable { mutableIntStateOf(0) }
    val state = remember(restartToken, difficulty) { TunnelGameState(difficulty) }

    // Best score for this game + mode. Seeded from saved storage (initialBestScore).
    var bestScore by rememberSaveable { mutableIntStateOf(initialBestScore) }
    // The best at the moment this run started; "New Best" means beating THIS, not 0.
    val bestAtRunStart = remember(state) { bestScore }
    val isNewBest = state.score > bestAtRunStart

    val haptics = LocalHapticFeedback.current
    val currentOnFinished by rememberUpdatedState(onSessionFinished)
    val crashFlash = remember { Animatable(0f) }
    val bonusAlpha = remember { Animatable(0f) }
    val bannerAlpha = remember { Animatable(0f) }
    val scratch = remember { Path() }
    val shake = remember { Animatable(0f) }
    val audio = remember { GameAudio() }
    DisposableEffect(audio) { onDispose { audio.release() } }
    // Buttons on the end card wake up shortly after the crash so a late tap can't skip it.
    var buttonsReady by remember(state) { mutableStateOf(false) }

    val phase = state.phase
    val place = state.place

    ImmersiveMode()

    // Frame loop: only alive while the world should advance. Restarting it resets the clock,
    // so there is never a large dt after a pause.
    val advancing = phase == Phase.Countdown || phase == Phase.Running
    LaunchedEffect(state, advancing) {
        if (!advancing) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceIn(0.0005f, World.MAX_FRAME_DT)
                    state.step(dt)
                }
                last = now
            }
        }
    }

    // Sound: engine hum while the world moves (pitch climbs with speed); silent when paused or over.
    LaunchedEffect(audio, soundEnabled) {
        if (soundEnabled) withContext(Dispatchers.Default) { audio.warmUp() }
    }
    val engineOn = soundEnabled && advancing
    LaunchedEffect(audio, state, engineOn) {
        if (!engineOn) {
            audio.stopEngine()
            return@LaunchedEffect
        }
        audio.startEngine()
        while (true) {
            audio.setSpeed(state.speedFraction, running = state.phase == Phase.Running)
            delay(80)
        }
    }

    LaunchedEffect(state, phase) {
        if (phase == Phase.GameOver) {
            delay(650)
            buttonsReady = true
        }
    }

    // Game over: haptic, report once, record best, flash.
    LaunchedEffect(state, phase) {
        if (phase == Phase.GameOver) {
            if (soundEnabled) audio.playCrash()
            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            bestScore = max(bestScore, state.score)
            currentOnFinished(state.score)
            shake.snapTo(1f)
            launch { shake.animateTo(0f, tween(500)) }
            crashFlash.snapTo(0.55f)
            crashFlash.animateTo(0f, tween(450))
        }
    }

    // Close call: light haptic + floating "+bonus" label
    LaunchedEffect(state, state.bonusTick) {
        if (state.bonusTick > 0) {
            if (soundEnabled) audio.playCloseCall()
            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            bonusAlpha.snapTo(1f)
            bonusAlpha.animateTo(0f, tween(900, delayMillis = 250))
        }
    }

    // Location banner when a new place begins (and at the start of a run)
    LaunchedEffect(state, place) {
        bannerAlpha.snapTo(0f)
        bannerAlpha.animateTo(1f, tween(350))
        delay(1500)
        bannerAlpha.animateTo(0f, tween(500))
    }

    // Auto-pause when the app leaves the foreground; back press pauses mid-run.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, state) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) state.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    BackHandler(enabled = advancing) { state.pause() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(place.theme().fog)
            .pointerInput(state) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    state.steer(dragAmount / size.width)
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Camera shake on impact, decaying to nothing
                    val s = shake.value
                    translationX = sin(s * 38f) * s * 22f
                    translationY = cos(s * 53f) * s * 14f
                }
                .semantics { contentDescription = "Tunnel game view. Drag left or right to steer." }
        ) {
            state.frame // subscribe to per-frame invalidation
            val distance = state.distance

            // Eased 0..1 blend between the two places: colours, curve and props all fade together.
            val raw = state.placeBlend
            val blend = raw * raw * (3f - 2f * raw)
            val cam = Cam(
                centerX = size.width * 0.5f,
                horizonY = size.height * 0.44f,
                focal = min(size.width, size.height) * 0.62f,
                bend = mix(
                    curveFor(TunnelPlace.PORTAL_HIGHWAY, distance),
                    curveFor(TunnelPlace.DEEP_TUNNEL, distance),
                    blend
                )
            )
            val theme = blendThemes(HighwayTheme, JetFanTheme, blend)
            drawTunnel(cam, theme, distance, scratch)
            drawRoad(cam, theme, distance, scratch)
            drawObstacles(
                cam = cam,
                obstacles = state.obstacles,
                fog = theme.fog,
                path = scratch
            )
            if (phase == Phase.Running) drawSpeedLines(cam, state.speedFraction, distance)
            drawCraft(cam, state.playerX, state.lean, accent, scratch)
            drawVignette()
        }

        // Crash flash; drawn without recomposition
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    if (crashFlash.value > 0f) drawRect(Color(0xFFFF3B30), alpha = crashFlash.value)
                }
        )

        Hud(
            score = state.score,
            hardMode = false,
            showPause = advancing,
            onExit = onExit,
            onPause = state::pause
        )

        // Location banner
        Text(
            text = place.label,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .topSafePadding()
                .padding(top = 88.dp)
                .graphicsLayer { alpha = bannerAlpha.value }
                .clip(RoundedCornerShape(50))
                .background(Palette.panel.copy(alpha = 0.6f))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            color = Palette.gold
        )

        // Close-call bonus
        Text(
            text = "CLOSE CALL +${state.lastBonus}",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .topSafePadding()
                .padding(top = 124.dp)
                .graphicsLayer {
                    alpha = bonusAlpha.value
                    translationY = -(1f - bonusAlpha.value) * 28f
                },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Palette.textPrimary
        )

        if (phase == Phase.Countdown) {
            Text(
                text = "${state.countdownStep}",
                modifier = Modifier
                    .align(Alignment.Center)
                    .semantics { contentDescription = "Starting in ${state.countdownStep}" },
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                color = Palette.textPrimary
            )
        }

        if (advancing) {
            Text(
                text = "Drag left or right to steer",
                style = MaterialTheme.typography.labelMedium,
                color = Palette.textPrimary.copy(alpha = 0.82f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 22.dp)
            )
        }

        if (phase == Phase.Paused) {
            OverlayCard(
                title = "Paused",
                body = "Score: ${state.score}",
                primaryLabel = "Resume",
                onPrimary = state::resume,
                secondaryLabel = "Exit",
                onSecondary = onExit
            )
        }

        if (phase == Phase.GameOver) {
            OverlayCard(
                title = if (isNewBest) "New Best!" else "Run Ended",
                body = "Score: ${state.score}  •  Best: ${max(bestScore, state.score)}\nClose calls: ${state.closeCalls}",
                primaryLabel = "Play Again",
                onPrimary = { restartToken++ },
                enabled = buttonsReady,
                secondaryLabel = "Exit",
                onSecondary = onExit
            )
        }
    }
}

/** True full screen while playing: hides status/navigation bars (swipe reveals them briefly). */
@Composable
private fun ImmersiveMode() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun Modifier.topSafePadding(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))

@Composable
private fun Hud(
    score: Int,
    hardMode: Boolean,
    showPause: Boolean,
    onExit: () -> Unit,
    onPause: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .topSafePadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        HudButton(description = "Exit game", onClick = onExit) { drawBackArrow() }
        ScorePill(score = score, hardMode = hardMode)
        if (showPause) {
            HudButton(description = "Pause game", onClick = onPause) { drawPauseIcon() }
        } else {
            Spacer(Modifier.size(48.dp)) // keeps the score centred
        }
    }
}

@Composable
private fun HudButton(description: String, onClick: () -> Unit, icon: DrawScope.() -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp) // minimum recommended touch target
            .clip(CircleShape)
            .background(Palette.panel.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(20.dp)) { icon() }
    }
}

@Composable
private fun ScorePill(score: Int, hardMode: Boolean) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .clip(shape)
            .background(Palette.panel.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .widthIn(min = 96.dp)
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .semantics { contentDescription = "Score $score" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "$score",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Palette.textPrimary
        )
        if (hardMode) {
            Text(
                text = "HYPER",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = Palette.gold
            )
        }
    }
}

private fun DrawScope.drawBackArrow() {
    val s = size.minDimension
    val sw = s * 0.12f
    val c = Palette.textPrimary
    val tip = Offset(s * 0.1f, s * 0.5f)
    drawLine(c, tip, Offset(s * 0.9f, s * 0.5f), sw, StrokeCap.Round)
    drawLine(c, tip, Offset(s * 0.48f, s * 0.12f), sw, StrokeCap.Round)
    drawLine(c, tip, Offset(s * 0.48f, s * 0.88f), sw, StrokeCap.Round)
}

private fun DrawScope.drawPauseIcon() {
    val s = size.minDimension
    val radius = CornerRadius(s * 0.08f, s * 0.08f)
    val barSize = Size(s * 0.26f, s * 0.8f)
    drawRoundRect(Palette.textPrimary, Offset(s * 0.14f, s * 0.1f), barSize, radius)
    drawRoundRect(Palette.textPrimary, Offset(s * 0.60f, s * 0.1f), barSize, radius)
}

@Composable
private fun BoxScope.OverlayCard(
    title: String,
    body: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
    enabled: Boolean = true
) {
    val cs = MaterialTheme.colorScheme
    // Scrim also swallows touches so the steering gesture can't leak through.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume() } }
    )
    Surface(
        modifier = Modifier
            .align(Alignment.Center)
            .padding(horizontal = 28.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = cs.surfaceContainerHigh.copy(alpha = 0.97f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cs.outlineVariant, RoundedCornerShape(28.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onSecondary,
                    enabled = enabled,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.secondaryContainer,
                        contentColor = cs.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Text(secondaryLabel, fontWeight = FontWeight.SemiBold) }

                Button(
                    onClick = onPrimary,
                    enabled = enabled,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Text(primaryLabel, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
