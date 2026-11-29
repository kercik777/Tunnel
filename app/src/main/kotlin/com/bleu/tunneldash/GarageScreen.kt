package com.bleu.tunneldash

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ScreenMaxWidth = 560.dp

/* ------------------------------------------------------------------------------------------
 * Shared bits for the secondary screens
 * ---------------------------------------------------------------------------------------- */

@Composable
internal fun SecondaryTopBar(
    title: String,
    coins: Int,
    onBack: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = ScreenMaxWidth)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundIconButton(description = "Back", onClick = onBack) {
            BackGlyph(color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = cs.onBackground
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(cs.surfaceContainerHigh.copy(alpha = 0.85f))
                .border(1.dp, cs.outlineVariant.copy(alpha = 0.8f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(Modifier.size(14.dp)) {
                val r = size.minDimension / 2f
                drawCircle(Color(0xFFFFB300), r)
                drawCircle(Color(0xFFFFE082), r * 0.6f)
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = "$coins",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
        }
    }
}

@Composable
private fun RoundIconButton(
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = if (pressed) 0.9f else 1f
    Box(
        modifier = Modifier
            .size(46.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(cs.surfaceContainerHigh.copy(alpha = 0.85f))
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.8f), CircleShape)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClickLabel = description,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
internal fun BackGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension
        val sw = s * 0.12f
        val tip = Offset(s * 0.12f, s * 0.5f)
        drawLine(color, tip, Offset(s * 0.88f, s * 0.5f), sw, StrokeCap.Round)
        drawLine(color, tip, Offset(s * 0.5f, s * 0.14f), sw, StrokeCap.Round)
        drawLine(color, tip, Offset(s * 0.5f, s * 0.86f), sw, StrokeCap.Round)
    }
}

/* ------------------------------------------------------------------------------------------
 * Garage
 * ---------------------------------------------------------------------------------------- */

@Composable
fun GarageScreen(prefs: Prefs, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val s = LocalStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coins = prefs.coins

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        // Accent wash
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.verticalGradient(listOf(prefs.accent.copy(alpha = 0.35f), Color.Transparent))
                )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            SecondaryTopBar(title = s.garageTitle, coins = coins, onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = ScreenMaxWidth)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    text = s.garageSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Text(
                    text = s.ownedCount(prefs.unlockedCars.size, Garage.cars.size),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = prefs.accent,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                Garage.cars.forEach { car ->
                    val unlocked = prefs.isCarUnlocked(car.id)
                    val selected = prefs.selectedCarId == car.id
                    CarCard(
                        car = car,
                        unlocked = unlocked,
                        selected = selected,
                        canAfford = coins >= car.price,
                        accent = prefs.accent,
                        ru = s.ru,
                        onSelect = {
                            if (prefs.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            prefs.selectedCarId = car.id
                        },
                        onBuy = {
                            if (prefs.spendCoins(car.price) && prefs.unlockCar(car.id)) {
                                if (prefs.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                prefs.selectedCarId = car.id
                                Toast.makeText(
                                    context,
                                    if (s.ru) "${car.nameRu} открыта!" else "${car.nameEn} unlocked!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(context, s.notEnough, Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun CarCard(
    car: CarDef,
    unlocked: Boolean,
    selected: Boolean,
    canAfford: Boolean,
    accent: Color,
    ru: Boolean,
    onSelect: () -> Unit,
    onBuy: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val s = LocalStrings.current
    val shape = RoundedCornerShape(22.dp)
    val borderColor = when {
        selected -> accent
        unlocked -> cs.outlineVariant
        else -> cs.outlineVariant.copy(alpha = 0.6f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cs.surfaceContainerHigh.copy(alpha = 0.92f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Preview
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF2A2F3A), Color(0xFF14161C))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                // road hint
                drawLine(
                    Color.White.copy(alpha = 0.18f),
                    Offset(size.width * 0.1f, size.height * 0.86f),
                    Offset(size.width * 0.9f, size.height * 0.86f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
                drawCarRear(
                    cx = size.width / 2f,
                    bottom = size.height * 0.84f,
                    w = size.width * 0.68f,
                    body = car.body
                )
            }
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = car.name(ru),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
            Spacer(Modifier.height(2.dp))
            when {
                selected -> Text(
                    text = s.selected,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                unlocked -> Text(
                    text = s.select,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant
                )
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(13.dp)) {
                        val r = size.minDimension / 2f
                        drawCircle(Color(0xFFFFB300), r)
                        drawCircle(Color(0xFFFFE082), r * 0.6f)
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${car.price}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (canAfford) Color(0xFFFFCA28) else cs.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.width(10.dp))

        val buttonColors = when {
            selected -> ButtonDefaults.buttonColors(
                containerColor = cs.primary.copy(alpha = 0.25f),
                contentColor = cs.primary
            )
            unlocked -> ButtonDefaults.buttonColors(
                containerColor = cs.primary,
                contentColor = cs.onPrimary
            )
            canAfford -> ButtonDefaults.buttonColors(
                containerColor = Color(0xFFFFCA28),
                contentColor = Color(0xFF1B1400)
            )
            else -> ButtonDefaults.buttonColors(
                containerColor = cs.surfaceContainerHighest,
                contentColor = cs.onSurfaceVariant
            )
        }
        Button(
            onClick = { if (selected) Unit else if (unlocked) onSelect() else onBuy() },
            enabled = !selected,
            shape = CircleShape,
            colors = buttonColors,
            modifier = Modifier.height(42.dp)
        ) {
            Text(
                text = when {
                    selected -> s.selected
                    unlocked -> s.select
                    else -> s.buy
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/* ------------------------------------------------------------------------------------------
 * Achievements
 * ---------------------------------------------------------------------------------------- */

@Composable
fun AchievementsScreen(prefs: Prefs, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val s = LocalStrings.current
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.verticalGradient(listOf(prefs.accent.copy(alpha = 0.35f), Color.Transparent))
                )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            SecondaryTopBar(title = s.achievementsTitle, coins = prefs.coins, onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = ScreenMaxWidth)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    text = s.achievementsSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                val doneCount = Achievements.all.count { it.isDone(prefs) }
                Text(
                    text = s.progress(doneCount, Achievements.all.size),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = prefs.accent,
                    modifier = Modifier.padding(bottom = 14.dp)
                )

                Achievements.all.forEach { a ->
                    val claimed = prefs.claimedAchievements.contains(a.id)
                    AchievementRow(
                        achievement = a,
                        prefs = prefs,
                        accent = prefs.accent,
                        claimed = claimed,
                        onClaim = {
                            if (prefs.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            prefs.claimAchievement(a.id, a.reward)
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun AchievementRow(
    achievement: Achievement,
    prefs: Prefs,
    accent: Color,
    claimed: Boolean,
    onClaim: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val s = LocalStrings.current
    val ru = s.ru
    val (cur, goal) = achievement.progress(prefs)
    val done = cur >= goal
    val shape = RoundedCornerShape(20.dp)
    val fraction = (cur.toFloat() / goal.toFloat()).coerceIn(0f, 1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cs.surfaceContainerHigh.copy(alpha = 0.92f))
            .border(
                1.dp,
                if (done && !claimed) accent.copy(alpha = 0.7f) else cs.outlineVariant.copy(alpha = 0.7f),
                shape
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Medal
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    if (done) accent.copy(alpha = 0.2f)
                    else cs.surfaceContainerHighest.copy(alpha = 0.7f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(22.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * 0.42f
                val color = if (done) accent else cs.onSurfaceVariant.copy(alpha = 0.6f)
                drawCircle(color, r, c, style = Stroke(width = size.minDimension * 0.09f))
                val outer = r * 0.6f
                val inner = outer * 0.45f
                val path = Path()
                for (i in 0 until 10) {
                    val rr = if (i % 2 == 0) outer else inner
                    val ang = Math.toRadians((i * 36 - 90).toDouble())
                    val x = c.x + (rr * Math.cos(ang)).toFloat()
                    val y = c.y + (rr * Math.sin(ang)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, color)
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = achievement.title(ru),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
            Text(
                text = achievement.desc(ru),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 2
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Progress bar
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(cs.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (done) accent else cs.primary)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = s.progress(cur.coerceAtMost(goal), goal),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Reward chip
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFFFCA28).copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(Modifier.size(11.dp)) {
                    val r = size.minDimension / 2f
                    drawCircle(Color(0xFFFFB300), r)
                    drawCircle(Color(0xFFFFE082), r * 0.6f)
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = s.reward(achievement.reward),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFCA28)
                )
            }
            Spacer(Modifier.height(6.dp))
            when {
                claimed -> Text(
                    text = "✓ ${s.claimed}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurfaceVariant
                )
                done -> Button(
                    onClick = onClaim,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(s.claim, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                else -> Text(
                    text = s.locked,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}


