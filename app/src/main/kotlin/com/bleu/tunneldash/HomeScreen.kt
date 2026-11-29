package com.bleu.tunneldash

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ------------------------------------------------------------------------------------------
 * Constants & helpers
 * ---------------------------------------------------------------------------------------- */

private object Links {
    const val X = "https://x.com/Bleueyis"
    const val DISCORD = "https://discord.gg/WzqsSYSFD"
}

/** Max content width so the layout stays tidy on tablets and in landscape. */
private val ContentMaxWidth = 560.dp

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: ActivityNotFoundException) {
        // No app/browser available to open the link
    }
}

private fun copyToClipboard(context: Context, text: String, s: Strings) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Link", text))
    Toast.makeText(context, s.linkCopied, Toast.LENGTH_SHORT).show()
}

/** Springy scale-down while the element is pressed. */
@Composable
private fun Modifier.pressScale(source: MutableInteractionSource, target: Float = 0.95f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) target else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/* ------------------------------------------------------------------------------------------
 * Home screen
 * ---------------------------------------------------------------------------------------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    prefs: Prefs,
    onPlay: () -> Unit,
    onGarage: () -> Unit,
    onAchievements: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val s = LocalStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    var showSettings by remember { mutableStateOf(false) }

    val accent = prefs.accent
    val highScore = prefs.highScore
    val plays = prefs.plays
    val coins = prefs.coins
    val hasPlayed = highScore.toLong() > 0L

    fun tap() {
        if (prefs.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    // Slow "breathing" motion for the cover art. Values are read in the draw/layer phase only,
    // so the screen does not recompose every frame.
    val transition = rememberInfiniteTransition(label = "home")
    val coverScroll = transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.46f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Reverse),
        label = "coverScroll"
    )
    val coverFloat = transition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            tween(3200, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "coverFloat"
    )
    val playGlow = transition.animateFloat(
        initialValue = 6f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            tween(1700, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "playGlow"
    )
    val ringPulse = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing)),
        label = "ringPulse"
    )
    val starDrift = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "starDrift"
    )
    val titlePulse = transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            tween(2400, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "titlePulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        // Drifting star field behind everything
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.9f }
        ) {
            val drift = starDrift.value
            for (i in 0 until 46) {
                val seed = i * 0.6180339f
                val speed = 0.3f + (i % 6) * 0.14f
                val x = ((seed * 13.7f) % 1f) * size.width
                val y = (((seed * 7.3f) + drift * speed) % 1f) * size.height
                val r = 1.4f + (i % 4) * 0.9f
                drawCircle(
                    Color.White.copy(alpha = 0.08f + (i % 5) * 0.035f),
                    r,
                    Offset(x, y)
                )
            }
        }

        // Ambient accent wash behind everything
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(460.dp)
                .background(
                    Brush.verticalGradient(listOf(accent.copy(alpha = 0.42f), Color.Transparent))
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = ContentMaxWidth)
                    .fillMaxWidth()
            ) {
                Spacer(modifier = Modifier.statusBarsPadding().height(64.dp))

                // Cover with a soft glow and gentle float
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 290.dp, height = 290.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(accent.copy(alpha = 0.50f), Color.Transparent)
                                ),
                                radius = size.minDimension * 0.52f
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 176.dp, height = 224.dp)
                            .graphicsLayer { translationY = coverFloat.value.dp.toPx() }
                            .clip(RoundedCornerShape(28.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(28.dp))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawTunnelScene(accent, scroll = coverScroll.value)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = s.appTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = cs.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = titlePulse.value
                            scaleY = titlePulse.value
                        }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = s.studio,
                    style = MaterialTheme.typography.labelMedium,
                    letterSpacing = 3.sp,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Stats card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(cs.surfaceContainerHigh.copy(alpha = 0.85f))
                        .border(1.dp, cs.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                        .padding(vertical = 16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatColumn(
                            label = s.statBest,
                            value = if (hasPlayed) formatScore(highScore) else "—",
                            modifier = Modifier.weight(1f)
                        ) { TrophyIcon(cs.primary, Modifier.size(16.dp)) }
                        VerticalDivider(
                            modifier = Modifier.height(36.dp),
                            color = cs.outlineVariant.copy(alpha = 0.7f)
                        )
                        StatColumn(
                            label = s.statRuns,
                            value = "$plays",
                            modifier = Modifier.weight(1f)
                        ) { ReplayIcon(cs.primary, Modifier.size(16.dp)) }
                        VerticalDivider(
                            modifier = Modifier.height(36.dp),
                            color = cs.outlineVariant.copy(alpha = 0.7f)
                        )
                        StatColumn(
                            label = s.statRank,
                            value = s.rank(highScore),
                            modifier = Modifier.weight(1f)
                        ) { StarIcon(cs.primary, Modifier.size(16.dp)) }
                    }
                    if (!hasPlayed) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = s.noRunsYet,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Garage + Achievements entry cards
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NavCard(
                        title = s.garageCard,
                        subtitle = s.garageCardSub,
                        modifier = Modifier.weight(1f),
                        onClick = { tap(); onGarage() }
                    ) { color -> GarageIcon(color, Modifier.size(22.dp)) }
                    NavCard(
                        title = s.achievementsCard,
                        subtitle = s.achievementsCardSub,
                        modifier = Modifier.weight(1f),
                        onClick = { tap(); onAchievements() }
                    ) { color -> MedalIcon(color, Modifier.size(22.dp)) }
                }

                Spacer(modifier = Modifier.height(26.dp))

                // Info sheet
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 420.dp),
                    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                    color = cs.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 130.dp)
                    ) {
                        InfoHeading(s.aboutTitle)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = s.aboutBody,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                            color = cs.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(26.dp))
                        InfoHeading(s.howToTitle)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HowToTile(s.howToDragT, s.howToDragB, Modifier.weight(1f))
                            HowToTile(s.howToCloseT, s.howToCloseB, Modifier.weight(1f))
                            HowToTile(s.howToSurviveT, s.howToSurviveB, Modifier.weight(1f))
                        }

                        Spacer(modifier = Modifier.height(26.dp))
                        InfoHeading(s.statRank)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RankTile(s.rank(0), Modifier.weight(1f))
                            RankTile(s.rank(500), Modifier.weight(1f))
                            RankTile(s.rank(2000), Modifier.weight(1f))
                            RankTile(s.rank(5000), Modifier.weight(1f))
                        }

                        Spacer(modifier = Modifier.height(26.dp))
                        InfoHeading(if (s.ru) "Теги" else "Tags")
                        Spacer(modifier = Modifier.height(12.dp))
                        TagRow(s.tags)
                    }
                }
            }
        }

        // Top buttons: coins (left), share + settings (right)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoinPill(coins = coins)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircleButton(
                    description = s.shareDesc,
                    dimmed = !hasPlayed,
                    onClick = {
                        tap()
                        if (hasPlayed) {
                            ShareHelper.shareScore(
                                context = context,
                                highScore = highScore,
                                tint = accent,
                                text = s.shareText(highScore),
                                chooserTitle = s.shareChooser,
                                errorToast = s.shareImageFailed,
                                cardLabel = s.shareCardLabel
                            )
                        } else {
                            Toast.makeText(context, s.shareNoRuns, Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    ShareIcon(color = cs.onSurface, modifier = Modifier.size(18.dp))
                }
                CircleButton(
                    description = s.settingsDesc,
                    onClick = {
                        tap()
                        showSettings = true
                    }
                ) {
                    SettingsIcon(color = cs.onSurface, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Bottom dock with the single Play button + pulsing rings
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, cs.background.copy(alpha = 0.94f), cs.background)
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            val source = remember { MutableInteractionSource() }
            val glowColor = cs.primary
            Box(contentAlignment = Alignment.Center) {
                // Expanding pulse ring behind the button (read only in layer/draw phase)
                Canvas(
                    modifier = Modifier
                        .size(width = 340.dp, height = 96.dp)
                        .graphicsLayer { alpha = (1f - ringPulse.value) * 0.55f }
                ) {
                    val rx = size.width / 2f
                    val ry = size.height / 2f
                    val grow = 0.72f + ringPulse.value * 0.28f
                    drawOval(
                        color = glowColor,
                        topLeft = Offset(rx - rx * grow, ry - ry * grow),
                        size = Size(rx * 2f * grow, ry * 2f * grow),
                        alpha = 0.8f,
                        style = Stroke(width = 3f)
                    )
                }
                Row(
                    modifier = Modifier
                        .widthIn(max = ContentMaxWidth)
                        .fillMaxWidth()
                        .height(58.dp)
                        .pressScale(source, 0.97f)
                        .graphicsLayer {
                            shadowElevation = playGlow.value.dp.toPx()
                            shape = CircleShape
                            ambientShadowColor = glowColor
                            spotShadowColor = glowColor
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(cs.primary, lerp(cs.primary, Color.White, 0.22f))
                            )
                        )
                        .clickable(
                            interactionSource = source,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = s.playLabel
                        ) {
                            tap()
                            onPlay()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayTriangleIcon(color = cs.onPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = s.playLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = cs.onPrimary
                    )
                }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            prefs = prefs,
            onDismiss = { showSettings = false }
        )
    }
}

/* ------------------------------------------------------------------------------------------
 * Small building blocks
 * ---------------------------------------------------------------------------------------- */

@Composable
private fun CoinPill(coins: Int) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(cs.surfaceContainerHigh.copy(alpha = 0.85f))
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.8f), shape)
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

@Composable
private fun NavCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = modifier
            .pressScale(source, 0.96f)
            .clip(shape)
            .background(cs.surfaceContainerHigh.copy(alpha = 0.9f))
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.7f), shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(cs.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            icon(cs.primary)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun InfoHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun HowToTile(title: String, body: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(cs.surfaceContainerHigh)
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.6f), shape)
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = cs.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun RankTile(rank: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(cs.surfaceContainerHigh)
            .border(1.dp, cs.primary.copy(alpha = 0.3f), shape)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            rank,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagRow(tags: List<String>) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tags.forEach { tag ->
            Text(
                text = tag,
                style = MaterialTheme.typography.labelMedium,
                color = cs.onSurface,
                modifier = Modifier
                    .clip(shape)
                    .background(cs.surfaceContainerHigh)
                    .border(1.dp, cs.primary.copy(alpha = 0.25f), shape)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun StatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        icon()
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun CircleButton(
    description: String,
    onClick: () -> Unit,
    dimmed: Boolean = false,
    content: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp) // recommended minimum touch target
            .pressScale(source, 0.9f)
            .graphicsLayer { alpha = if (dimmed) 0.5f else 1f }
            .clip(CircleShape)
            .background(cs.surfaceContainerHigh.copy(alpha = 0.8f))
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.8f), CircleShape)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClickLabel = description,
                onClick = onClick
            )
            .semantics {
                contentDescription = description
                if (dimmed) disabled()
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/* ------------------------------------------------------------------------------------------
 * Settings sheet
 * ---------------------------------------------------------------------------------------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(prefs: Prefs, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val s = LocalStrings.current
    val context = LocalContext.current
    val themeModes = ThemeMode.entries
    val langModes = LangMode.entries
    var confirmReset by remember { mutableStateOf(false) }

    // Open fully expanded so everything is visible right away
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
        ) {
            Text(
                text = s.settingsTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = s.settingsSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(22.dp))
            SectionLabel(s.sectionLanguage)
            SettingsGroup {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(s.language, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                    Spacer(modifier = Modifier.height(10.dp))
                    SegmentedChoice(
                        options = listOf(s.langAuto, s.langEn, s.langRu),
                        selectedIndex = langModes.indexOf(prefs.langMode),
                        onSelect = { prefs.langMode = langModes[it] }
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            SectionLabel(s.sectionAppearance)
            SettingsGroup {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(s.theme, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                    Spacer(modifier = Modifier.height(10.dp))
                    SegmentedChoice(
                        options = themeModes.map { s.themeLabel(it) },
                        selectedIndex = themeModes.indexOf(prefs.themeMode),
                        onSelect = { prefs.themeMode = themeModes[it] }
                    )
                }
                GroupDivider()
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp)) {
                    Text(s.accentColor, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        AccentOptions.forEachIndexed { index, option ->
                            AccentSwatch(
                                name = s.accentName(option.name),
                                color = option.color,
                                selected = prefs.accentIndex == index,
                                onClick = { prefs.accentIndex = index },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    GroupDivider()
                    SwitchRow(
                        title = s.matchPhone,
                        subtitle = s.matchPhoneSub,
                        checked = prefs.dynamicColor,
                        onCheckedChange = { prefs.dynamicColor = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            SectionLabel(s.sectionGame)
            SettingsGroup {
                SwitchRow(
                    title = s.haptics,
                    subtitle = s.hapticsSub,
                    checked = prefs.hapticsEnabled,
                    onCheckedChange = { prefs.hapticsEnabled = it }
                )
                GroupDivider()
                SwitchRow(
                    title = s.sound,
                    subtitle = s.soundSub,
                    checked = prefs.soundEnabled,
                    onCheckedChange = { prefs.soundEnabled = it }
                )
            }

            Spacer(modifier = Modifier.height(22.dp))
            SectionLabel(s.sectionCommunity)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LinkCard(
                    title = s.xTitle,
                    subtitle = s.xSub,
                    haptics = prefs.hapticsEnabled,
                    onClick = { openUrl(context, Links.X) },
                    onLongClick = { copyToClipboard(context, Links.X, s) }
                ) { XLogo(it, Modifier.size(18.dp)) }
                LinkCard(
                    title = s.discordTitle,
                    subtitle = s.discordSub,
                    haptics = prefs.hapticsEnabled,
                    onClick = { openUrl(context, Links.DISCORD) },
                    onLongClick = { copyToClipboard(context, Links.DISCORD, s) }
                ) { DiscordLogo(it, cs.surfaceContainerHigh, Modifier.size(22.dp)) }
                LinkCard(
                    title = s.rateTitle,
                    subtitle = s.rateSub,
                    haptics = prefs.hapticsEnabled,
                    onClick = { openUrl(context, Links.DISCORD) }
                ) { StarIcon(it, Modifier.size(20.dp)) }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = s.resetProgress,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { confirmReset = true }
                    .padding(vertical = 8.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = s.versionLine,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(s.resetTitle, fontWeight = FontWeight.Bold) },
            text = { Text(s.resetBody) },
            confirmButton = {
                TextButton(onClick = {
                    prefs.resetProgress()
                    confirmReset = false
                }) { Text(s.resetConfirm, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(s.cancel) }
            }
        )
    }
}

/** A rounded card that groups related settings rows. */
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cs.surfaceContainerHigh)
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.6f), shape)
    ) {
        content()
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
    )
}

/** Equal-width pill selector, used for the theme choice. */
@Composable
private fun SegmentedChoice(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surfaceContainerHighest)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (selected) cs.primary else Color.Transparent,
                label = "segmentBg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(bg)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(i) }),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) cs.onPrimary else cs.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AccentSwatch(
    name: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    // Each swatch shares the row evenly and keeps a 48dp-tall touch target
    Box(
        modifier = modifier
            .height(48.dp)
            .pressScale(source, 0.9f)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.RadioButton,
                onClickLabel = name,
                onClick = onClick
            )
            .semantics { contentDescription = "$name accent" },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) cs.onSurface else Color.White.copy(alpha = 0.2f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Text(
                    "✓",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clearAndSetSemantics { }
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LinkCard(
    title: String,
    subtitle: String,
    haptics: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    icon: @Composable (Color) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(source, 0.97f)
            .clip(shape)
            .background(cs.surfaceContainerHigh)
            .border(1.dp, cs.outlineVariant, shape)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClickLabel = title,
                onLongClickLabel = if (onLongClick != null) "Copy link" else null,
                onLongClick = onLongClick?.let { cb ->
                    {
                        if (haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        cb()
                    }
                },
                onClick = {
                    if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(cs.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            icon(cs.primary)
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface
            )
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Text(
            "↗",
            color = cs.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

/* ------------------------------------------------------------------------------------------
 * Icons (drawn, no assets needed)
 * ---------------------------------------------------------------------------------------- */

@Composable
private fun ShareIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val r = w * 0.15f
        val top = Offset(w * 0.78f, h * 0.2f)
        val mid = Offset(w * 0.22f, h * 0.5f)
        val bot = Offset(w * 0.78f, h * 0.8f)
        val sw = w * 0.09f
        drawLine(color, mid, top, strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, mid, bot, strokeWidth = sw, cap = StrokeCap.Round)
        drawCircle(color, r, top)
        drawCircle(color, r, mid)
        drawCircle(color, r, bot)
    }
}

@Composable
private fun SettingsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension * 0.26f
        val sw = size.minDimension * 0.10f
        drawCircle(color, r, c, style = Stroke(width = sw))
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val dx = Math.cos(a).toFloat()
            val dy = Math.sin(a).toFloat()
            drawLine(
                color,
                Offset(c.x + dx * r * 1.25f, c.y + dy * r * 1.25f),
                Offset(c.x + dx * r * 1.75f, c.y + dy * r * 1.75f),
                strokeWidth = sw * 1.2f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun PlayTriangleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.2f, size.height * 0.12f)
            lineTo(size.width * 0.88f, size.height * 0.5f)
            lineTo(size.width * 0.2f, size.height * 0.88f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
private fun TrophyIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cup = Path().apply {
            moveTo(w * 0.2f, h * 0.08f)
            lineTo(w * 0.8f, h * 0.08f)
            lineTo(w * 0.7f, h * 0.52f)
            lineTo(w * 0.3f, h * 0.52f)
            close()
        }
        drawPath(cup, color)
        drawRect(color, Offset(w * 0.44f, h * 0.52f), Size(w * 0.12f, h * 0.22f))
        drawRoundRect(
            color,
            Offset(w * 0.28f, h * 0.76f),
            Size(w * 0.44f, h * 0.14f),
            CornerRadius(w * 0.05f, w * 0.05f)
        )
    }
}

@Composable
private fun ReplayIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val sw = w * 0.13f
        val inset = sw
        drawArc(
            color = color,
            startAngle = -60f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2, size.height - inset * 2),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        val tip = Path().apply {
            moveTo(w * 0.62f, 0f)
            lineTo(w * 0.98f, 0f)
            lineTo(w * 0.98f, size.height * 0.34f)
            close()
        }
        drawPath(tip, color)
    }
}

@Composable
private fun StarIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outer = size.minDimension / 2f
        val inner = outer * 0.45f
        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outer else inner
            val ang = Math.toRadians((i * 36 - 90).toDouble())
            val x = cx + (r * Math.cos(ang)).toFloat()
            val y = cy + (r * Math.sin(ang)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color)
    }
}

/** Little car glyph for the Garage card. */
@Composable
private fun GarageIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val body = Path().apply {
            moveTo(w * 0.08f, h * 0.62f)
            lineTo(w * 0.2f, h * 0.34f)
            lineTo(w * 0.8f, h * 0.34f)
            lineTo(w * 0.92f, h * 0.62f)
            close()
        }
        drawPath(body, color)
        drawRoundRect(
            color,
            Offset(w * 0.06f, h * 0.58f),
            Size(w * 0.88f, h * 0.2f),
            CornerRadius(h * 0.08f)
        )
        drawCircle(color, w * 0.16f, Offset(w * 0.26f, h * 0.82f))
        drawCircle(color, w * 0.16f, Offset(w * 0.74f, h * 0.82f))
    }
}

/** Medal (star in a ring) for the Achievements card. */
@Composable
private fun MedalIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension * 0.44f
        drawCircle(color, r, c, style = Stroke(width = size.minDimension * 0.1f))
        val outer = r * 0.62f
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

@Composable
private fun XLogo(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawLine(
            color, Offset(w * 0.08f, h * 0.06f), Offset(w * 0.92f, h * 0.94f),
            strokeWidth = w * 0.15f, cap = StrokeCap.Round
        )
        drawLine(
            color, Offset(w * 0.92f, h * 0.06f), Offset(w * 0.08f, h * 0.94f),
            strokeWidth = w * 0.08f, cap = StrokeCap.Round
        )
    }
}

@Composable
private fun DiscordLogo(color: Color, holeColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.06f, h * 0.18f),
            size = Size(w * 0.88f, h * 0.62f),
            cornerRadius = CornerRadius(w * 0.3f, w * 0.3f)
        )
        drawCircle(holeColor, w * 0.11f, Offset(w * 0.34f, h * 0.5f))
        drawCircle(holeColor, w * 0.11f, Offset(w * 0.66f, h * 0.5f))
    }
}
