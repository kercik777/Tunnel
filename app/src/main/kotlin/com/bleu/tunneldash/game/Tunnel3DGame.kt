package com.bleu.tunneldash.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
import com.bleu.tunneldash.CarDef
import com.bleu.tunneldash.LocalStrings
import com.bleu.tunneldash.ShareHelper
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
import kotlin.math.sin
import kotlin.random.Random

/* ------------------------------------------------------------------------------------------
 * Constants & configuration
 * ---------------------------------------------------------------------------------------- */

internal object World {
    const val MAX_DEPTH = 28f
    const val MIN_DEPTH = 0.3f
    const val FLOOR_Y = 1.05f
    const val CEILING_Y = -1.35f
    const val TUNNEL_HALF_W = 1.65f

    const val PLAYER_Z = 2.2f
    const val PLAYER_RADIUS_X = 0.24f
    const val PLAYER_RADIUS_Z = 0.22f
    const val MAX_PLAYER_X = 1.12f

    val LANES = floatArrayOf(-0.92f, 0f, 0.92f)

    const val STEER_RANGE = 4.2f          // world units for a full-screen-width swipe
    const val STEER_SMOOTHING = 20f
    const val COUNTDOWN_SECONDS = 3
    const val RESUME_COUNTDOWN_SECONDS = 2
    const val MAX_FRAME_DT = 0.033f
    const val POINTS_PER_STAGE = 100
    const val CLOSE_CALL_GAP = 0.16f      // lateral clearance that counts as a close call
    const val PLACE_BLEND_SECONDS = 2.5f  // how long a place change takes to fade
    const val HIT_FORGIVENESS = 0.06f     // lateral overlap tolerated before a crash
    const val SPAWN_SAFE_BAND = 9f        // cars this close may never wall off the road
    const val COMBO_WINDOW = 4f           // seconds to keep a close-call chain alive
}

private object Palette {
    val textPrimary = Color(0xFFF5ECEA)
    val textMuted = Color(0xFFD5C4C0)
    val panel = Color(0xFF1F1917)
    val panelStrong = Color(0xFF221816)
    val gold = Color(0xFFFFCA28)
    val cyan = Color(0xFF4FC3F7)
}

private enum class Phase { Countdown, Running, Paused, GameOver }

private class Difficulty(hard: Boolean) {
    val baseSpeed = if (hard) 16f else 12f
    val rampPerSecond = if (hard) 0.55f else 0.35f
    val maxSpeedBoost = 11f
    val spawnStart = if (hard) 0.96f else 1.25f
    val spawnMin = if (hard) 0.44f else 0.60f
    val pointsPerBlock = if (hard) 20 else 10
}

/* ------------------------------------------------------------------------------------------
 * Entities
 * ---------------------------------------------------------------------------------------- */

internal class Obstacle(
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

internal class Coin(var x: Float, var z: Float, val value: Int)

internal enum class PowerKind { SHIELD, MAGNET, MULT }

internal class Powerup(val kind: PowerKind, val x: Float, var z: Float)

/** Everything a finished run contributes to lifetime progress. */
data class RunStats(
    val score: Int,
    val closeCalls: Int,
    val distanceM: Int,
    val bestCombo: Int,
    val coins: Int
)

/* ------------------------------------------------------------------------------------------
 * Game model (pure logic, no drawing)
 * ---------------------------------------------------------------------------------------- */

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
    var coinTick by mutableIntStateOf(0)
        private set
    var coinsRun by mutableIntStateOf(0)
        private set
    var combo by mutableIntStateOf(0)
        private set
    var bestComboRun by mutableIntStateOf(0)
        private set
    var pickupTick by mutableIntStateOf(0)
        private set
    var shieldBreakTick by mutableIntStateOf(0)
        private set
    var pickupKind: PowerKind = PowerKind.SHIELD

    // Whole-second counters for the HUD (recompose once per second, not every frame)
    var shieldUi by mutableIntStateOf(0)
        private set
    var magnetUi by mutableIntStateOf(0)
        private set
    var multUi by mutableIntStateOf(0)
        private set

    /** Read inside the canvas draw block to subscribe it to per-frame invalidation. */
    var frame by mutableLongStateOf(0L)
        private set

    val obstacles = ArrayList<Obstacle>(24)
    val coins = ArrayList<Coin>(12)
    val powers = ArrayList<Powerup>(4)
    val particles = ArrayList<Particle>(64)

    var playerX = 0f
        private set
    private var targetX = 0f
    val lean: Float get() = ((targetX - playerX) * 1.2f).coerceIn(-0.5f, 0.5f)
    var distance = 0f
        private set

    // Place blending: which theme we came from, where we're going, and how far along
    var blendFrom = 0
        private set
    var blendTo = 0
        private set
    var blend = 0f
        private set

    val place: TunnelPlace
        get() = TunnelPlace.entries[(score / World.POINTS_PER_STAGE) % TunnelPlace.entries.size]

    // Power-up timers (plain floats; HUD reads the whole-second mirrors above)
    var shieldTime = 0f
        private set
    var magnetTime = 0f
        private set
    var multTime = 0f
        private set

    private var comboLeft = 0f
    private var countdownTimer = World.COUNTDOWN_SECONDS.toFloat()
    private var resumeTo = Phase.Running
    private var elapsed = 0f
    private var spawnTimer = 0f
    private var coinTimer = 1.4f
    private var powerTimer = 11f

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
                val s2 = ceil(max(countdownTimer, 0f)).toInt()
                if (s2 != countdownStep) countdownStep = s2
                if (countdownTimer <= 0f) phase = Phase.Running
            }
            Phase.Running -> simulate(dt)
            else -> Unit
        }

        if (phase == Phase.Countdown || phase == Phase.Running) {
            playerX += (targetX - playerX) * (1f - exp(-World.STEER_SMOOTHING * dt))

            val target = place.ordinal
            if (target != blendTo) {
                blendFrom = blendTo
                blendTo = target
                blend = 0f
            }
            if (blend < 1f) blend = min(1f, blend + dt / World.PLACE_BLEND_SECONDS)
        }

        updateParticles(dt)

        val sh = ceil(shieldTime).toInt()
        if (sh != shieldUi) shieldUi = sh
        val mg = ceil(magnetTime).toInt()
        if (mg != magnetUi) magnetUi = mg
        val mx = ceil(multTime).toInt()
        if (mx != multUi) multUi = mx

        frame += 1
    }

    private fun currentSpeed(): Float =
        difficulty.baseSpeed + min(difficulty.maxSpeedBoost, elapsed * difficulty.rampPerSecond)

    /** 0..1 from base speed to top speed. Drives engine pitch and the speed lines. */
    val speedFraction: Float
        get() = ((currentSpeed() - difficulty.baseSpeed) / difficulty.maxSpeedBoost).coerceIn(0f, 1f)

    /** Combo multiplier without the ×2 power-up. */
    fun baseComboMult(): Int = (1 + combo / 2).coerceAtMost(6)

    /** Full score multiplier currently in effect. */
    fun currentMult(): Int = baseComboMult() * (if (multTime > 0f) 2 else 1)

    private fun markTaken(taken: BooleanArray, x: Float) {
        var best = 0
        for (k in World.LANES.indices) {
            if (abs(World.LANES[k] - x) < abs(World.LANES[best] - x)) best = k
        }
        taken[best] = true
    }

    /** Lanes blocked by recent cars (and, optionally, fresh pickups). */
    private fun takenLanes(band: Float): BooleanArray {
        val taken = BooleanArray(World.LANES.size)
        for (o in obstacles) {
            if (o.z > World.MAX_DEPTH - band) markTaken(taken, o.x)
        }
        return taken
    }

    /**
     * Random lane for a new car. Never walls off the road (all three lanes with cars)
     * and never drops a car on top of a fresh coin / power-up run. Null = skip this spawn.
     */
    private fun pickLane(): Float? {
        val carTaken = takenLanes(World.SPAWN_SAFE_BAND)
        val pickupTaken = BooleanArray(World.LANES.size)
        for (c in coins) if (c.z > World.MAX_DEPTH - 1f && c.z < World.MAX_DEPTH + 5f) markTaken(pickupTaken, c.x)
        for (p in powers) if (p.z > World.MAX_DEPTH - 1f && p.z < World.MAX_DEPTH + 5f) markTaken(pickupTaken, p.x)

        val carCount = carTaken.count { it }
        val candidates = World.LANES.indices.filter {
            !pickupTaken[it] && (carTaken[it] || carCount < 2)
        }
        if (candidates.isEmpty()) return null
        return World.LANES[candidates.random()]
    }

    private fun pickupLane(): Float? {
        val taken = takenLanes(8f)
        for (p in powers) if (p.z > World.MAX_DEPTH - 4f) markTaken(taken, p.x)
        for (c in coins) if (c.z > World.MAX_DEPTH - 6f) markTaken(taken, c.x)
        val free = World.LANES.indices.filter { !taken[it] }
        return if (free.isEmpty()) null else World.LANES[free.random()]
    }

    private fun spawnCoins() {
        val lane = pickupLane() ?: return
        val value = if (Random.nextFloat() < 0.10f) 5 else 1
        when (Random.nextInt(3)) {
            0 -> coins.add(Coin(lane, World.MAX_DEPTH, value))
            1 -> for (k in 0..2) coins.add(Coin(lane, World.MAX_DEPTH + k * 1.35f, if (k == 1 && value == 5) 5 else 1))
            else -> {
                coins.add(Coin(lane, World.MAX_DEPTH, value))
                val taken = takenLanes(8f)
                val others = World.LANES.indices.filter { !taken[it] && World.LANES[it] != lane }
                if (others.isNotEmpty()) {
                    val l2 = World.LANES[others.random()]
                    coins.add(Coin(l2, World.MAX_DEPTH + 1.7f, 1))
                    coins.add(Coin(l2, World.MAX_DEPTH + 3.0f, 1))
                }
            }
        }
    }

    private fun spawnPower() {
        val lane = pickupLane() ?: return
        powers.add(Powerup(PowerKind.entries.random(), lane, World.MAX_DEPTH))
    }

    private fun simulate(dt: Float) {
        elapsed += dt
        val speed = currentSpeed()
        distance += speed * dt

        if (shieldTime > 0f) shieldTime = max(0f, shieldTime - dt)
        if (magnetTime > 0f) magnetTime = max(0f, magnetTime - dt)
        if (multTime > 0f) multTime = max(0f, multTime - dt)
        if (comboLeft > 0f) {
            comboLeft -= dt
            if (comboLeft <= 0f) {
                comboLeft = 0f
                combo = 0
            }
        }

        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnTimer = max(difficulty.spawnMin, difficulty.spawnStart - elapsed * 0.015f)
            val lane = pickLane()
            if (lane != null) {
                val kind = pickKind()
                obstacles.add(
                    Obstacle(
                        x = lane,
                        z = World.MAX_DEPTH,
                        width = kind.width,
                        height = kind.height,
                        depth = kind.depth,
                        kind = kind,
                        tint = tintFor(kind)
                    )
                )
            }
        }

        coinTimer -= dt
        if (coinTimer <= 0f) {
            coinTimer = 0.9f + Random.nextFloat() * 1.2f
            spawnCoins()
        }

        powerTimer -= dt
        if (powerTimer <= 0f) {
            powerTimer = 13f + Random.nextFloat() * 9f
            spawnPower()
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
                if (gap < -World.HIT_FORGIVENESS) {
                    if (shieldTime > 0f) {
                        // Shield soaks the hit, pops, and deletes the obstacle
                        shieldTime = 0f
                        shieldBreakTick += 1
                        emitSparks(normX(playerX), 0.60f, Palette.cyan, 18, 1.2f)
                        obstacles.removeAt(i)
                        continue
                    }
                    crashed = true
                } else if (gap < b.closest) b.closest = gap
            }

            if (!crashed && !b.passed && b.z + halfD < World.PLAYER_Z - World.PLAYER_RADIUS_Z) {
                b.passed = true
                val mult = currentMult()
                var gained = difficulty.pointsPerBlock * mult
                if (b.closest < World.CLOSE_CALL_GAP) {
                    val bonus = max(1, (difficulty.pointsPerBlock / 2f * mult).toInt())
                    gained += bonus
                    closeCalls += 1
                    combo = if (comboLeft > 0f) combo + 1 else 1
                    comboLeft = World.COMBO_WINDOW
                    if (combo > bestComboRun) bestComboRun = combo
                    lastBonus = bonus
                    bonusTick += 1
                }
                score += gained
            }
            if (b.z < -2f) obstacles.removeAt(i)
        }

        // Coins
        for (i in coins.indices.reversed()) {
            val c = coins[i]
            c.z -= speed * dt
            if (magnetTime > 0f && c.z > World.PLAYER_Z - 0.5f && c.z < World.PLAYER_Z + 6f) {
                val dx = playerX - c.x
                if (abs(dx) < 2.0f) c.x += dx * (1f - exp(-7f * dt))
            }
            val overlapZ = c.z + 0.4f >= World.PLAYER_Z - 0.45f && c.z - 0.4f <= World.PLAYER_Z + 0.45f
            if (overlapZ && abs(c.x - playerX) < 0.48f) {
                coinsRun += c.value
                coinTick += 1
                emitSparks(normX(c.x), normY(c.z), Color(0xFFFFD54F), 8, 0.8f)
                coins.removeAt(i)
                continue
            }
            if (c.z < -1f) coins.removeAt(i)
        }

        // Power-ups
        for (i in powers.indices.reversed()) {
            val pu = powers[i]
            pu.z -= speed * dt
            val overlapZ = pu.z + 0.45f >= World.PLAYER_Z - 0.5f && pu.z - 0.45f <= World.PLAYER_Z + 0.5f
            if (overlapZ && abs(pu.x - playerX) < 0.52f) {
                when (pu.kind) {
                    PowerKind.SHIELD -> shieldTime = 12f
                    PowerKind.MAGNET -> magnetTime = 10f
                    PowerKind.MULT -> multTime = 12f
                }
                pickupKind = pu.kind
                pickupTick += 1
                emitSparks(normX(pu.x), normY(pu.z), powerColor(pu.kind), 14, 1f)
                powers.removeAt(i)
                continue
            }
            if (pu.z < -1f) powers.removeAt(i)
        }

        if (crashed) {
            emitSparks(normX(playerX), 0.58f, Color(0xFFFF8A65), 26, 1.4f)
            emitSparks(normX(playerX), 0.58f, Color.White, 10, 1.6f)
            combo = 0
            comboLeft = 0f
            phase = Phase.GameOver
        }
    }

    /* ---- particles (normalised screen space, updated even after game over) ---- */

    private fun updateParticles(dt: Float) {
        if (particles.isEmpty()) return
        for (i in particles.indices.reversed()) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeAt(i)
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += 0.45f * dt
            p.vx *= (1f - 1.1f * dt)
        }
    }

    fun emitSparks(x: Float, y: Float, color: Color, count: Int, spread: Float) {
        if (particles.size > 110) return
        for (k in 0 until count) {
            val ang = Random.nextFloat() * 6.2831855f
            val spd = (0.25f + Random.nextFloat() * 0.7f) * spread
            val life = 0.45f + Random.nextFloat() * 0.5f
            particles.add(
                Particle(
                    x = x, y = y,
                    vx = cos(ang) * spd, vy = sin(ang) * spd - 0.3f,
                    life = life, maxLife = life,
                    color = if (Random.nextFloat() < 0.35f) Color.White else color,
                    size = 3f + Random.nextFloat() * 5f
                )
            )
        }
    }

    /** Rough normalised screen position of a world point — good enough for sparks. */
    private fun normX(worldX: Float): Float = 0.5f + (worldX / World.TUNNEL_HALF_W) * 0.24f
    private fun normY(z: Float): Float = (0.44f + 0.26f / max(0.6f, z)).coerceIn(0.05f, 0.95f)
}

/* ------------------------------------------------------------------------------------------
 * Screen
 * ---------------------------------------------------------------------------------------- */

@Composable
fun Tunnel3DGame(
    car: CarDef,
    initialBestScore: Int = 0,
    hapticsEnabled: Boolean = true,
    soundEnabled: Boolean = true,
    showTutorialHint: Boolean = false,
    onExit: () -> Unit,
    onSessionFinished: (RunStats) -> Unit = {},
    onTutorialDone: () -> Unit = {}
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val difficulty = remember { Difficulty(false) }
    var restartToken by rememberSaveable { mutableIntStateOf(0) }
    val state = remember(restartToken, difficulty) { TunnelGameState(difficulty) }

    // Best score for this game. Seeded from saved storage (initialBestScore).
    var bestScore by rememberSaveable { mutableIntStateOf(initialBestScore) }
    // The best at the moment this run started; "New Record" means beating THIS, not 0.
    val bestAtRunStart = remember(state) { bestScore }
    val isNewBest = state.score > bestAtRunStart

    val haptics = LocalHapticFeedback.current
    val currentOnFinished by rememberUpdatedState(onSessionFinished)
    val currentOnTutorialDone by rememberUpdatedState(onTutorialDone)
    val crashFlash = remember { Animatable(0f) }
    val shieldFlash = remember { Animatable(0f) }
    val bonusAlpha = remember { Animatable(0f) }
    val bannerAlpha = remember { Animatable(0f) }
    val pickupAlpha = remember { Animatable(0f) }
    val scratch = remember { Path() }
    val shake = remember { Animatable(0f) }
    val audio = remember { GameAudio() }
    DisposableEffect(audio) { onDispose { audio.release() } }
    // Buttons on the end card wake up shortly after the crash so a late tap can't skip it.
    var buttonsReady by remember(state) { mutableStateOf(false) }
    var reported by remember(state) { mutableStateOf(false) }
    var hintVisible by remember(state) { mutableStateOf(showTutorialHint) }

    val phase = state.phase
    val place = state.place

    ImmersiveMode()

    fun reportRun(force: Boolean) {
        if (reported) return
        val meaningful = state.score > 0 || state.coinsRun > 0
        if (!force && !meaningful) return
        reported = true
        bestScore = max(bestScore, state.score)
        currentOnFinished(
            RunStats(
                score = state.score,
                closeCalls = state.closeCalls,
                distanceM = (state.distance * 3f).toInt(),
                bestCombo = state.bestComboRun,
                coins = state.coinsRun
            )
        )
    }

    fun leaveGame() {
        reportRun(force = false)
        onExit()
    }

    // If the composable goes away mid-run (system back on Home, etc.), still bank the run.
    DisposableEffect(state) {
        onDispose {
            if (!reported && state.phase != Phase.GameOver) reportRun(force = false)
        }
    }

    // Frame loop: alive unless paused. Restarting it resets the clock,
    // so there is never a large dt after a pause.
    val loopAlive = phase != Phase.Paused
    val moving = phase == Phase.Countdown || phase == Phase.Running
    LaunchedEffect(state, loopAlive) {
        if (!loopAlive) return@LaunchedEffect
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
    val engineOn = soundEnabled && moving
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

    // Game over: haptic, report once, flash, shake.
    LaunchedEffect(state, phase) {
        if (phase == Phase.GameOver) {
            if (soundEnabled) audio.playCrash()
            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            reportRun(force = true)
            shake.snapTo(1f)
            launch { shake.animateTo(0f, tween(500)) }
            crashFlash.snapTo(0.55f)
            crashFlash.animateTo(0f, tween(450))
        }
    }

    // Close call: light haptic + floating bonus label
    LaunchedEffect(state, state.bonusTick) {
        if (state.bonusTick > 0) {
            if (soundEnabled) audio.playCloseCall()
            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            bonusAlpha.snapTo(1f)
            bonusAlpha.animateTo(0f, tween(900, delayMillis = 250))
        }
    }

    // Coin pickup blip
    LaunchedEffect(state, state.coinTick) {
        if (state.coinTick > 0 && soundEnabled) audio.playCoin()
    }

    // Power-up collected: chime + floating label
    LaunchedEffect(state, state.pickupTick) {
        if (state.pickupTick > 0) {
            if (soundEnabled) audio.playPowerUp()
            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            pickupAlpha.snapTo(1f)
            pickupAlpha.animateTo(0f, tween(1100, delayMillis = 250))
        }
    }

    // Shield popped: crunch + blue flash
    LaunchedEffect(state, state.shieldBreakTick) {
        if (state.shieldBreakTick > 0) {
            if (soundEnabled) audio.playShieldBreak()
            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            shieldFlash.snapTo(0.45f)
            shieldFlash.animateTo(0f, tween(380))
        }
    }

    // Location banner when a new place begins (and at the start of a run)
    LaunchedEffect(state, place) {
        bannerAlpha.snapTo(0f)
        bannerAlpha.animateTo(1f, tween(350))
        delay(1500)
        bannerAlpha.animateTo(0f, tween(500))
    }

    // First-run tutorial hint
    LaunchedEffect(state, hintVisible) {
        if (hintVisible) {
            delay(9000)
            hintVisible = false
            currentOnTutorialDone()
        }
    }
    LaunchedEffect(state, state.closeCalls) {
        if (hintVisible && state.closeCalls > 0) {
            hintVisible = false
            currentOnTutorialDone()
        }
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
    BackHandler(enabled = moving) { state.pause() }

    // Blended background colour while the theme cross-fades
    val blendRaw = state.blend
    val blendEase = blendRaw * blendRaw * (3f - 2f * blendRaw)
    val bgFog = lerp(
        TunnelPlace.entries[state.blendFrom].theme().fog,
        TunnelPlace.entries[state.blendTo].theme().fog,
        blendEase
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgFog)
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
                    // Camera shake on impact, decaying to nothing + lean roll while steering
                    val sh = shake.value
                    translationX = sin(sh * 38f) * sh * 22f
                    translationY = cos(sh * 53f) * sh * 14f
                    rotationZ = -state.lean * 3.5f
                }
                .semantics { contentDescription = s.gameViewA11y }
        ) {
            state.frame // subscribe to per-frame invalidation
            val distance = state.distance

            // Eased 0..1 blend between the two places: colours, curve and props all fade together.
            val raw = state.blend
            val blend = raw * raw * (3f - 2f * raw)
            val fromPlace = TunnelPlace.entries[state.blendFrom]
            val toPlace = TunnelPlace.entries[state.blendTo]
            // FOV widens a little as the speed climbs — cheap but very effective speed feel
            val cam = Cam(
                centerX = size.width * 0.5f,
                horizonY = size.height * 0.44f,
                focal = min(size.width, size.height) * (0.62f - 0.09f * state.speedFraction),
                bend = {
                    val a = curveFor(fromPlace, distance)
                    a + (curveFor(toPlace, distance) - a) * blend
                }()
            )
            val theme = blendPlaceThemes(fromPlace, toPlace, blend)
            drawTunnel(cam, theme, distance, scratch)
            drawRoad(cam, theme, distance, scratch)
            drawObstacles(
                cam = cam,
                obstacles = state.obstacles,
                fog = theme.fog,
                path = scratch
            )
            drawCoins(cam, state.coins, distance)
            drawPowers(cam, state.powers, distance)
            if (phase == Phase.Running) drawSpeedLines(cam, state.speedFraction, distance)
            drawCraft(
                cam = cam,
                playerX = state.playerX,
                lean = state.lean,
                car = car,
                path = scratch,
                speedF = state.speedFraction,
                time = distance,
                shieldOn = state.shieldTime > 0f
            )
            drawParticles(state.particles)
            drawVignette()
        }

        // Crash / shield flash; drawn without recomposition
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    if (crashFlash.value > 0f) drawRect(Color(0xFFFF3B30), alpha = crashFlash.value)
                    if (shieldFlash.value > 0f) drawRect(Palette.cyan, alpha = shieldFlash.value)
                }
        )

        Hud(
            score = state.score,
            coins = state.coinsRun,
            mult = state.baseComboMult() * (if (state.multUi > 0) 2 else 1),
            showCombo = state.combo >= 2,
            shieldS = state.shieldUi,
            magnetS = state.magnetUi,
            multS = state.multUi,
            showPause = moving,
            onExit = { leaveGame() },
            onPause = state::pause
        )

        // Location banner
        Text(
            text = s.placeLabel(place.ordinal),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .topSafePadding()
                .padding(top = 96.dp)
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
            text = s.closeCall(state.lastBonus),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .topSafePadding()
                .padding(top = 140.dp)
                .graphicsLayer {
                    alpha = bonusAlpha.value
                    translationY = -(1f - bonusAlpha.value) * 28f
                },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Palette.textPrimary
        )

        // Combo badge (persistent while the chain lives)
        if (state.combo >= 2 && moving) {
            Text(
                text = s.combo(state.baseComboMult() * (if (state.multUi > 0) 2 else 1)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .topSafePadding()
                    .padding(top = 176.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Palette.gold.copy(alpha = 0.18f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Palette.gold
            )
        }

        // Power-up pickup toast
        Text(
            text = when (state.pickupKind) {
                PowerKind.SHIELD -> s.pShield
                PowerKind.MAGNET -> s.pMagnet
                PowerKind.MULT -> s.pX2
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .topSafePadding()
                .padding(top = 216.dp)
                .graphicsLayer {
                    alpha = pickupAlpha.value
                    translationY = -(1f - pickupAlpha.value) * 24f
                },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = when (state.pickupKind) {
                PowerKind.SHIELD -> Palette.cyan
                PowerKind.MAGNET -> Color(0xFFFF4081)
                PowerKind.MULT -> Palette.gold
            }
        )

        if (phase == Phase.Countdown) {
            Text(
                text = "${state.countdownStep}",
                modifier = Modifier
                    .align(Alignment.Center)
                    .semantics { contentDescription = s.countdownA11y.format(state.countdownStep) },
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                color = Palette.textPrimary
            )
        }

        if (moving) {
            Text(
                text = if (hintVisible) s.tutorialHint else s.steerHint,
                style = MaterialTheme.typography.labelMedium,
                color = Palette.textPrimary.copy(alpha = 0.82f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 22.dp, start = 32.dp, end = 32.dp)
            )
        }

        if (phase == Phase.Paused) {
            PauseCard(
                score = state.score,
                onResume = state::resume,
                onRestart = { restartToken++ },
                onExit = { leaveGame() }
            )
        }

        if (phase == Phase.GameOver) {
            if (isNewBest) ConfettiOverlay()
            GameOverCard(
                isNewBest = isNewBest,
                stats = RunStats(
                    score = state.score,
                    closeCalls = state.closeCalls,
                    distanceM = (state.distance * 3f).toInt(),
                    bestCombo = state.bestComboRun,
                    coins = state.coinsRun
                ),
                best = max(bestScore, state.score),
                enabled = buttonsReady,
                onRetry = { restartToken++ },
                onHome = { leaveGame() },
                onShare = {
                    val finalScore = max(bestScore, state.score)
                    ShareHelper.shareScore(
                        context = context,
                        highScore = finalScore,
                        tint = car.body,
                        text = s.shareText(finalScore),
                        chooserTitle = s.shareChooser,
                        errorToast = s.shareImageFailed,
                        cardLabel = s.shareCardLabel
                    )
                }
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

/* ------------------------------------------------------------------------------------------
 * HUD
 * ---------------------------------------------------------------------------------------- */

@Composable
private fun Hud(
    score: Int,
    coins: Int,
    mult: Int,
    showCombo: Boolean,
    shieldS: Int,
    magnetS: Int,
    multS: Int,
    showPause: Boolean,
    onExit: () -> Unit,
    onPause: () -> Unit
) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .topSafePadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            HudButton(description = s.hudExit, onClick = onExit) { drawBackArrow() }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ScorePill(score = score, coins = coins)
                if (showCombo) {
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = s.combo(mult),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Palette.gold
                    )
                }
            }
            if (showPause) {
                HudButton(description = s.hudPause, onClick = onPause) { drawPauseIcon() }
            } else {
                Spacer(Modifier.size(48.dp)) // keeps the score centred
            }
        }

        if (shieldS > 0 || magnetS > 0 || multS > 0) {
            Spacer(Modifier.size(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (shieldS > 0) PowerPill(s.pShield, shieldS, Palette.cyan)
                if (magnetS > 0) PowerPill(s.pMagnet, magnetS, Color(0xFFFF4081))
                if (multS > 0) PowerPill(s.pX2, multS, Palette.gold)
            }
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
private fun ScorePill(score: Int, coins: Int) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .clip(shape)
            .background(Palette.panel.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .widthIn(min = 104.dp)
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .semantics { contentDescription = "Score $score, coins $coins" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "$score",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Palette.textPrimary
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(11.dp)) { drawCoinDot() }
            Spacer(Modifier.size(4.dp))
            Text(
                text = "$coins",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Palette.gold
            )
        }
    }
}

@Composable
private fun PowerPill(label: String, seconds: Int, color: Color) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(Palette.panel.copy(alpha = 0.72f))
            .border(1.dp, color.copy(alpha = 0.7f), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = "$label ${seconds}s",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Palette.textPrimary
        )
    }
}

private fun DrawScope.drawCoinDot() {
    val r = size.minDimension / 2f
    drawCircle(Color(0xFFFFB300), r)
    drawCircle(Color(0xFFFFE082), r * 0.6f)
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

/* ------------------------------------------------------------------------------------------
 * Overlays
 * ---------------------------------------------------------------------------------------- */

/** Scrim that also swallows touches so the steering gesture can't leak through. */
@Composable
private fun BoxScope.OverlayScrim() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume() } }
    )
}

@Composable
private fun BoxScope.PauseCard(
    score: Int,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val enabled = true
    OverlayScrim()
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
                text = s.pausedTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = s.pausedBody(score),
                style = MaterialTheme.typography.bodyLarge,
                color = cs.onSurfaceVariant
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onResume,
                enabled = enabled,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) { Text(s.resume, fontWeight = FontWeight.Bold) }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onRestart,
                    enabled = enabled,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.secondaryContainer,
                        contentColor = cs.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Text(s.restart, fontWeight = FontWeight.SemiBold) }

                Button(
                    onClick = onExit,
                    enabled = enabled,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.secondaryContainer,
                        contentColor = cs.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Text(s.exit, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun BoxScope.GameOverCard(
    isNewBest: Boolean,
    stats: RunStats,
    best: Int,
    enabled: Boolean,
    onRetry: () -> Unit,
    onHome: () -> Unit,
    onShare: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    OverlayScrim()

    // Score counts up so the final number lands with a little drama
    val shownScore = remember { Animatable(0f) }
    LaunchedEffect(stats.score) {
        shownScore.snapTo(0f)
        shownScore.animateTo(stats.score.toFloat(), tween(650, easing = FastOutSlowInEasing))
    }

    Surface(
        modifier = Modifier
            .align(Alignment.Center)
            .padding(horizontal = 24.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = cs.surfaceContainerHigh.copy(alpha = 0.97f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cs.outlineVariant, RoundedCornerShape(28.dp))
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isNewBest) s.newBest else s.runEnded,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = if (isNewBest) Palette.gold else cs.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = "${shownScore.value.toInt()}",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )

            Spacer(Modifier.height(14.dp))
            // Stat grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EndStat(s.statBest, "$best", Modifier.weight(1f))
                    EndStat(s.statCoins, "+${stats.coins}", Modifier.weight(1f))
                    EndStat(s.statDistance, s.meters(stats.distanceM), Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EndStat(s.statCloseCalls, "${stats.closeCalls}", Modifier.weight(1f))
                    EndStat(s.statBestCombo, "×${stats.bestCombo}", Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onHome,
                    enabled = enabled,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.secondaryContainer,
                        contentColor = cs.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Text(s.home, fontWeight = FontWeight.SemiBold) }

                Button(
                    onClick = onShare,
                    enabled = enabled,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.secondaryContainer,
                        contentColor = cs.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Text("↗", fontWeight = FontWeight.Bold) }

                Button(
                    onClick = onRetry,
                    enabled = enabled,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                ) { Text(s.playAgain, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun EndStat(label: String, value: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(cs.surfaceContainerHighest.copy(alpha = 0.6f))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** Deterministic falling confetti for a new record — pure function of time, no state needed. */
@Composable
private fun ConfettiOverlay() {
    val transition = rememberInfiniteTransition(label = "confetti")
    val time by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
        label = "confettiTime"
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        val colors = listOf(
            Color(0xFFFFD740), Color(0xFFFF4081), Color(0xFF00E5FF),
            Color(0xFF69F0AE), Color(0xFFFF6E40), Color(0xFFB388FF)
        )
        for (i in 0 until 48) {
            val seed = i * 0.6180339f
            val speed = 0.5f + (i % 5) * 0.16f
            val x = ((seed * 13.7f + i * 0.13f) % 1f) * size.width
            val y = (((seed * 7.3f) + time * speed) % 1f) * size.height
            val c = colors[i % colors.size]
            val w = 9f + (i % 4) * 3f
            val h = 15f + (i % 3) * 5f
            drawRoundRect(
                color = c,
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = CornerRadius(3f),
                alpha = 0.85f
            )
        }
    }
}
