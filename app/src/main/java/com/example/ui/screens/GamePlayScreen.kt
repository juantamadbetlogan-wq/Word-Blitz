package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.key
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CategoryRecord
import com.example.model.GameMode
import com.example.model.GridCell
import com.example.model.MegaCategoryRecord
import com.example.model.PlacedWord
import com.example.model.PoppedTileInfo
import com.example.model.TileBonusKind
import com.example.model.WordCategory
import com.example.model.WordSearchBoard
import com.example.model.formatMegaDurationShort
import com.example.model.formatMegaDurationWords
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CobaltSecondary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.IndigoViolet
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.ChallengeSessionInfo
import com.example.viewmodel.GameSessionState
import com.example.viewmodel.GameplayEffectKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

internal val WordPillPalette = listOf(
    Color(0xFFEF4444),
    Color(0xFF2563EB),
    Color(0xFF22C55E),
    Color(0xFFF59E0B),
    Color(0xFF06B6D4),
    Color(0xFFEC4899),
    Color(0xFF8B5CF6),
    Color(0xFFF97316)
)

@Composable
fun GamePlayScreen(
    session: GameSessionState,
    currentUserId: String?,
    playerDisplayName: String,
    categoryRecord: CategoryRecord?,
    megaRecord: MegaCategoryRecord? = null,
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    levelClearedAdSignal: Long,
    isRewardedAdReady: Boolean,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
    onSwipeCellChanged: () -> Unit,
    readDraggedWord: (GridCell, GridCell) -> String,
    onSubmitSelection: (GridCell, GridCell) -> Unit,
    onUseHint: () -> Unit,
    onRemixBoard: () -> Unit = {},
    onWatchHintAd: () -> Unit,
    onShowLevelClearedAd: (() -> Unit) -> Unit,
    onLevelAdClosed: () -> Unit,
    onFinishEarly: () -> Unit,
    onPlayAgain: (GameMode) -> Unit,
    onExitToHub: () -> Unit
) {
    var lastHandledAdSignal by remember { mutableLongStateOf(levelClearedAdSignal) }
    LaunchedEffect(levelClearedAdSignal) {
        if (levelClearedAdSignal > lastHandledAdSignal) {
            lastHandledAdSignal = levelClearedAdSignal
            onShowLevelClearedAd(onLevelAdClosed)
        }
    }

    BackHandler {
        if (session.isFinished) {
            onExitToHub()
        } else {
            onFinishEarly()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (session.isFinished) {
            RoundSummaryContent(
                session = session,
                playerDisplayName = playerDisplayName,
                categoryRecord = categoryRecord,
                megaRecord = megaRecord,
                onPlayAgain = { onPlayAgain(session.mode) },
                onBackToHub = onExitToHub,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .align(Alignment.Center)
            )
        } else {
            ActiveWordSearchContent(
                session = session,
                currentUserId = currentUserId,
                playerDisplayName = playerDisplayName,
                categoryRecord = categoryRecord,
                megaRecord = megaRecord,
                soundEnabled = soundEnabled,
                musicEnabled = musicEnabled,
                isRewardedAdReady = isRewardedAdReady,
                onToggleSound = onToggleSound,
                onToggleMusic = onToggleMusic,
                onSwipeCellChanged = onSwipeCellChanged,
                readDraggedWord = readDraggedWord,
                onSubmitSelection = onSubmitSelection,
                onUseHint = onUseHint,
                onRemixBoard = onRemixBoard,
                onWatchHintAd = onWatchHintAd,
                onFinishEarly = onFinishEarly,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .align(Alignment.Center)
            )
        }
    }
}

private data class BurstParticle(
    val angleRad: Float,
    val speedScale: Float,
    val radiusDp: Float,
    val color: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveWordSearchContent(
    session: GameSessionState,
    currentUserId: String?,
    playerDisplayName: String,
    categoryRecord: CategoryRecord?,
    megaRecord: MegaCategoryRecord?,
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    isRewardedAdReady: Boolean,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
    onSwipeCellChanged: () -> Unit,
    readDraggedWord: (GridCell, GridCell) -> String,
    onSubmitSelection: (GridCell, GridCell) -> Unit,
    onUseHint: () -> Unit,
    onRemixBoard: () -> Unit,
    onWatchHintAd: () -> Unit,
    onFinishEarly: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isUrgent = !session.isUntimed && session.remainingSeconds <= 10
    val timerColor by animateColorAsState(
        targetValue = if (isUrgent) CoralPrimary else MaterialTheme.colorScheme.onSurface,
        label = "timerColor"
    )
    val displaySeconds = if (session.isUntimed) session.elapsedSeconds else session.remainingSeconds
    val minutes = displaySeconds / 60
    val seconds = displaySeconds % 60
    val timeText = String.format("%d:%02d", minutes, seconds)

    var dragStart by remember(session.board.boardId) { mutableStateOf<GridCell?>(null) }
    var dragEnd by remember(session.board.boardId) { mutableStateOf<GridCell?>(null) }

    val activePreviewWord = if (dragStart != null && dragEnd != null) {
        readDraggedWord(dragStart!!, dragEnd!!)
    } else ""

    // Animated gameplay juice states (confetti burst, mistake shake, score bounce, callout popup)
    val scoreScale = remember { Animatable(1f) }
    val shakeX = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(1f) }
    var burstParticles by remember { mutableStateOf<List<BurstParticle>>(emptyList()) }
    var mistakeFlash by remember { mutableStateOf(false) }
    var showCallout by remember { mutableStateOf(false) }
    var calloutText by remember { mutableStateOf("") }
    var calloutIsPositive by remember { mutableStateOf(true) }

    LaunchedEffect(session.effectEventId) {
        if (session.effectEventId <= 0L) return@LaunchedEffect
        when (session.lastEffectKind) {
            GameplayEffectKind.MISTAKE -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                calloutText = session.lastPraiseText ?: "Oops!"
                calloutIsPositive = false
                showCallout = true
                mistakeFlash = true
                launch {
                    shakeX.snapTo(0f)
                    listOf(-18f, 18f, -13f, 13f, -7f, 7f, 0f).forEach { target ->
                        shakeX.animateTo(target, animationSpec = tween(durationMillis = 38))
                    }
                }
                delay(280L)
                mistakeFlash = false
                delay(650L)
                showCallout = false
            }
            GameplayEffectKind.WORD_FOUND,
            GameplayEffectKind.COMBO_STREAK,
            GameplayEffectKind.BOARD_CLEARED,
            GameplayEffectKind.NEW_RECORD -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val praise = session.lastPraiseText ?: "Nice!"
                calloutText = if (session.lastPointsDelta > 0) "$praise +${session.lastPointsDelta}" else praise
                calloutIsPositive = true
                showCallout = true

                val particleCount = when (session.lastEffectKind) {
                    GameplayEffectKind.BOARD_CLEARED, GameplayEffectKind.NEW_RECORD -> 30
                    GameplayEffectKind.COMBO_STREAK -> 22
                    else -> 14
                }
                burstParticles = List(particleCount) { idx ->
                    BurstParticle(
                        angleRad = ((idx.toFloat() / particleCount) * 2f * PI.toFloat()) +
                            Random.nextFloat() * 0.35f,
                        speedScale = 0.55f + Random.nextFloat() * 0.65f,
                        radiusDp = 4f + Random.nextFloat() * 4.5f,
                        color = WordPillPalette[idx % WordPillPalette.size]
                    )
                }

                launch {
                    scoreScale.snapTo(1f)
                    scoreScale.animateTo(
                        1.22f,
                        animationSpec = spring(stiffness = Spring.StiffnessHigh)
                    )
                    scoreScale.animateTo(
                        1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                    )
                }
                launch {
                    burstProgress.snapTo(0f)
                    burstProgress.animateTo(
                        1f,
                        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
                    )
                }
                delay(1050L)
                showCallout = false
            }
            GameplayEffectKind.NONE -> Unit
        }
    }

    val feverInfinite = rememberInfiniteTransition(label = "feverBorderPulse")
    val feverGlowAlpha by feverInfinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "feverGlowAlpha"
    )

    val boardBorderColor by animateColorAsState(
        targetValue = when {
            mistakeFlash -> CoralPrimary
            session.isFeverActive -> CoralPrimary.copy(alpha = feverGlowAlpha)
            showCallout && calloutIsPositive -> EmeraldTertiary
            else -> Color(0xFFE2E8F0)
        },
        animationSpec = tween(durationMillis = 160),
        label = "boardBorderColor"
    )

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top HUD bar — sized with softWrap = false so score & timer never squish on narrow screens
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (session.isUntimed) {
                    FilledTonalButton(
                        onClick = onFinishEarly,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("end_round_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Save",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    IconButton(
                        onClick = onFinishEarly,
                        modifier = Modifier.testTag("end_round_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "End round",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.testTag("sound_toggle_button")
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = if (soundEnabled) "Mute sound effects" else "Enable sound effects",
                        tint = if (soundEnabled) CobaltSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (session.isUntimed) {
                    Surface(
                        color = EmeraldTertiary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, EmeraldTertiary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AllInclusive,
                                contentDescription = "Untimed Solo Level",
                                tint = EmeraldTertiary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "LV ${session.levelNumber} • $timeText",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = EmeraldTertiary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("countdown_timer_text")
                            )
                        }
                    }
                } else {
                    Surface(
                        color = if (isUrgent) CoralPrimary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(50),
                        border = if (isUrgent) BorderStroke(1.5.dp, CoralPrimary) else null
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Time remaining",
                                tint = timerColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = timeText,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = timerColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("countdown_timer_text")
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(50),
                modifier = Modifier.graphicsLayer {
                    scaleX = scoreScale.value
                    scaleY = scoreScale.value
                }
            ) {
                Text(
                    text = "${session.score} pts",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("score_hud_text")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (session.mode == GameMode.MEGA_GRID) {
            MegaGridRecordTopBanner(
                category = session.category,
                gridSize = session.board.rows,
                sessionDurationSeconds = session.totalSeconds,
                wordsFoundNow = session.totalWordsFoundInRun,
                currentUserId = currentUserId,
                playerDisplayName = playerDisplayName,
                megaRecord = megaRecord,
                surpassedMegaRecord = session.surpassedMegaRecord,
                surpassedMegaFromHolder = session.surpassedMegaFromHolder,
                surpassedMegaFromWords = session.surpassedMegaFromWords
            )
        } else {
            // Real-Time Category High Score Leader Banner (updates live via Firestore!)
            CategoryHighScoreTopBanner(
                category = session.category,
                currentScore = session.score,
                currentUserId = currentUserId,
                playerDisplayName = playerDisplayName,
                categoryRecord = categoryRecord,
                surpassedCategoryRecord = session.surpassedCategoryRecord,
                surpassedFromHolder = session.surpassedFromHolder,
                surpassedFromScore = session.surpassedFromScore
            )
        }

        // Async Challenge Target Bar (0 Firestore writes during gameplay!)
        session.challengeInfo?.let { challenge ->
            Spacer(modifier = Modifier.height(6.dp))
            AsyncChallengeBanner(
                challenge = challenge,
                myScore = session.score
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Theme + Category + Progress + Combo row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${session.board.themeName} • ${session.mode.shortLabel}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (session.comboStreak >= 2) {
                    Surface(
                        color = AmberGold.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${session.comboStreak}x",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (session.mode == GameMode.MEGA_GRID) {
                        "${session.totalWordsFoundInRun} found • Cascade"
                    } else {
                        "${session.foundWords.size}/${session.board.placedWords.size} words"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = {
                if (session.mode == GameMode.MEGA_GRID) {
                    val mod = session.totalWordsFoundInRun % 5
                    if (session.totalWordsFoundInRun > 0 && mod == 0) 1f else mod / 5f
                } else if (session.board.placedWords.isEmpty()) {
                    0f
                } else {
                    session.foundWords.size.toFloat() / session.board.placedWords.size.toFloat()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = if (session.mode == GameMode.MEGA_GRID) IndigoViolet else EmeraldTertiary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        Spacer(modifier = Modifier.height(6.dp))

        FeverRushHudBar(
            isFeverActive = session.isFeverActive,
            feverProgress = session.feverProgress,
            feverSecondsLeft = session.feverSecondsLeft,
            isUntimed = session.isUntimed,
            feverPulseAlpha = feverGlowAlpha
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Live selection word preview or feedback pill
        Box(
            modifier = Modifier.height(34.dp),
            contentAlignment = Alignment.Center
        ) {
            if (activePreviewWord.isNotEmpty()) {
                Surface(
                    color = CobaltSecondary,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = activePreviewWord.toCharArray().joinToString(" "),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 5.dp)
                    )
                }
            } else if (!session.feedbackText.isNullOrBlank()) {
                Surface(
                    color = if (session.isFeedbackPositive) {
                        EmeraldTertiary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = session.feedbackText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (session.isFeedbackPositive) {
                            EmeraldTertiary
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            } else {
                Text(
                    text = "Swipe across letters to find hidden words",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Classic Word Search Grid Card with shake, confetti burst, and Bookworm praise popup
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .offset { IntOffset(shakeX.value.roundToInt(), 0) }
        ) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                border = BorderStroke(
                    width = if (mistakeFlash || session.isFeverActive) 2.5.dp else 1.5.dp,
                    color = boardBorderColor
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("word_search_grid")
            ) {
                if (session.board.tileGrid != null) {
                    MegaCascadeGridCanvas(
                        board = session.board,
                        poppedCells = session.megaPoppedCells,
                        poppedTiles = session.poppedTiles,
                        poppedColorIndex = session.megaPoppedColorIndex,
                        hintedCell = session.hintedCell,
                        isUntimed = session.isUntimed,
                        dragStart = dragStart,
                        dragEnd = dragEnd,
                        onDragUpdated = { start, end ->
                            if (end != null && end != dragEnd) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwipeCellChanged()
                            }
                            dragStart = start
                            dragEnd = end
                        },
                        onDragFinished = { start, end ->
                            if (start != null && end != null) {
                                onSubmitSelection(start, end)
                            }
                            dragStart = null
                            dragEnd = null
                        }
                    )
                } else {
                    WordSearchGridCanvas(
                        board = session.board,
                        foundWords = session.foundWords,
                        hintedCell = session.hintedCell,
                        dragStart = dragStart,
                        dragEnd = dragEnd,
                        onDragUpdated = { start, end ->
                            if (end != null && end != dragEnd) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwipeCellChanged()
                            }
                            dragStart = start
                            dragEnd = end
                        },
                        onDragFinished = { start, end ->
                            if (start != null && end != null) {
                                onSubmitSelection(start, end)
                            }
                            dragStart = null
                            dragEnd = null
                        }
                    )
                }
            }

            // Particle Burst Canvas Overlay
            if (burstProgress.value < 1f && burstParticles.isNotEmpty()) {
                val p = burstProgress.value
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width * 0.5f, size.height * 0.45f)
                    val maxRadius = minOf(size.width, size.height) * 0.46f
                    val alpha = (1f - p).coerceIn(0f, 1f)
                    val gravityOffset = p * p * size.height * 0.14f
                    burstParticles.forEach { particle ->
                        val dist = maxRadius * p * particle.speedScale
                        val px = center.x + cos(particle.angleRad) * dist
                        val py = center.y + sin(particle.angleRad) * dist + gravityOffset
                        drawCircle(
                            color = particle.color.copy(alpha = alpha),
                            radius = particle.radiusDp.dp.toPx() * (1f - p * 0.35f),
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // Bookworm-style Animated Praise / Mistake Callout Overlay
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showCallout && calloutText.isNotBlank(),
                    enter = scaleIn(
                        initialScale = 0.65f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                    ) + fadeIn(animationSpec = tween(120)),
                    exit = scaleOut(targetScale = 0.85f) + fadeOut(animationSpec = tween(220))
                ) {
                    Surface(
                        color = if (calloutIsPositive) EmeraldTertiary else CoralPrimary,
                        shape = RoundedCornerShape(50),
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.5.dp, Color.White)
                    ) {
                        Text(
                            text = calloutText,
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Word Bank Header + Music Toggle + Shuffle + Limited Hint / Watch Ad Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (session.mode == GameMode.MEGA_GRID) {
                        "Board (${session.board.placedWords.size})"
                    } else {
                        "Words to Find"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(
                    onClick = onToggleMusic,
                    modifier = Modifier.testTag("game_music_toggle")
                ) {
                    Icon(
                        imageVector = if (musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                        contentDescription = if (musicEnabled) "Mute background music" else "Enable background music",
                        tint = if (musicEnabled) EmeraldTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            FilledTonalButton(
                onClick = onRemixBoard,
                enabled = session.remixesRemaining > 0 && !session.isBoardClearing,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("remix_board_button"),
                shape = RoundedCornerShape(50)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle board",
                    tint = if (session.remixesRemaining > 0) CobaltSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Mix (${session.remixesRemaining})",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false
                )
            }

            val hasHints = session.hintsRemaining > 0
            if (hasHints) {
                FilledTonalButton(
                    onClick = onUseHint,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("hint_button"),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Hint (${session.hintsRemaining})",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                Button(
                    onClick = onWatchHintAd,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = Color(0xFF1E1B18)
                    ),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("watch_ad_hint_button"),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isRewardedAdReady) "Ad +1 Hint" else "+1 Hint",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        WordChipBank(
            placedWords = session.board.placedWords,
            foundWordNames = session.foundWordNames,
            luckyWord = session.luckyWord,
            compact = session.board.rows >= 11
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun CategoryHighScoreTopBanner(
    category: WordCategory,
    currentScore: Int,
    currentUserId: String?,
    playerDisplayName: String,
    categoryRecord: CategoryRecord?,
    surpassedCategoryRecord: Boolean,
    surpassedFromHolder: String?,
    surpassedFromScore: Int
) {
    val cloudScore = (categoryRecord?.highScore ?: 0L).toInt()
    val isHolderSelf = !currentUserId.isNullOrBlank() && categoryRecord?.holderUid == currentUserId
    val isSurpassedOrLeadingNow = surpassedCategoryRecord ||
        (currentScore > 0 && currentScore > cloudScore) ||
        (isHolderSelf && currentScore > 0 && currentScore >= cloudScore)

    val containerColor = if (isSurpassedOrLeadingNow) {
        AmberGold.copy(alpha = 0.20f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    }
    val borderColor = if (isSurpassedOrLeadingNow) {
        AmberGold
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_high_score_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = if (isSurpassedOrLeadingNow) CoralPrimary else AmberGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    when {
                        isSurpassedOrLeadingNow -> {
                            val leaderName = playerDisplayName.substringBefore(" ")
                            val topPoints = maxOf(currentScore, cloudScore)
                            Text(
                                text = if (!surpassedFromHolder.isNullOrBlank()) {
                                    "$leaderName passed ${surpassedFromHolder.substringBefore(" ")} ($surpassedFromScore)!"
                                } else {
                                    "NEW ${category.displayName} Leader: $leaderName"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Live ${category.displayName} High Score",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldTertiary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        categoryRecord != null && cloudScore > 0 -> {
                            val holderLabel = if (isHolderSelf) {
                                "${categoryRecord.holderName} (You)"
                            } else {
                                categoryRecord.holderName
                            }
                            Text(
                                text = "${category.displayName} High: $holderLabel",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (currentScore > 0) {
                                    val needed = (cloudScore - currentScore + 1).coerceAtLeast(1)
                                    "$needed pts to surpass"
                                } else {
                                    "Real-time category record"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        else -> {
                            Text(
                                text = "${category.displayName} High Score: Unclaimed",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Score points to claim #1 in ${category.displayName}!",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            val displayScore = when {
                isSurpassedOrLeadingNow -> maxOf(currentScore, cloudScore)
                cloudScore > 0 -> cloudScore
                else -> currentScore
            }
            Surface(
                color = if (isSurpassedOrLeadingNow) CoralPrimary else CobaltSecondary.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "$displayScore pts",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (isSurpassedOrLeadingNow) Color.White else CobaltSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun AsyncChallengeBanner(
    challenge: ChallengeSessionInfo,
    myScore: Int
) {
    Surface(
        color = CobaltSecondary.copy(alpha = 0.12f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, CobaltSecondary.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("async_challenge_banner")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (challenge.targetScoreToBeat != null) {
                val target = challenge.targetScoreToBeat
                val total = (myScore + target).coerceAtLeast(1)
                val fraction = if (myScore == target) 0.5f else (myScore.toFloat() / total.toFloat()).coerceIn(0.12f, 0.88f)
                val animatedFraction by animateFloatAsState(targetValue = fraction, label = "challengeBar")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "YOU: $myScore pts",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = CoralPrimary
                    )
                    Text(
                        text = "CHALLENGE VS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${challenge.opponentName.substringBefore(" ")}: $target pts",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = CobaltSecondary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .weight(animatedFraction)
                            .fillMaxHeight()
                            .background(CoralPrimary)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f - animatedFraction)
                            .fillMaxHeight()
                            .background(CobaltSecondary)
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = CoralPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Challenging ${challenge.opponentName} • Set the score to beat!",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun FeverRushHudBar(
    isFeverActive: Boolean,
    feverProgress: Float,
    feverSecondsLeft: Int,
    isUntimed: Boolean,
    feverPulseAlpha: Float
) {
    val barColor = if (isFeverActive) {
        CoralPrimary.copy(alpha = (0.14f + feverPulseAlpha * 0.14f).coerceIn(0f, 0.3f))
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }
    val borderColor = if (isFeverActive) CoralPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val animatedFill by animateFloatAsState(
        targetValue = if (isFeverActive) (feverSecondsLeft / 10f).coerceIn(0f, 1f) else feverProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 240),
        label = "feverFill"
    )

    Surface(
        color = barColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fever_rush_bar")
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isFeverActive) Icons.Rounded.LocalFireDepartment else Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = if (isFeverActive) CoralPrimary else AmberGold,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isFeverActive) {
                            "FEVER RUSH! 3x SCORE • ${feverSecondsLeft}s"
                        } else {
                            "Fever Gauge • Match fast for 3x"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isFeverActive) CoralPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PowerLegendBadge(text = "2x", bg = Color(0xFFFEF08A), fg = Color(0xFF78350F))
                    PowerLegendBadge(
                        text = if (isUntimed) "+★" else "+5s",
                        bg = Color(0xFFCFFAFE),
                        fg = Color(0xFF155E75)
                    )
                    PowerLegendBadge(text = "⚡3x3", bg = Color(0xFFFED7AA), fg = Color(0xFF9A3412))
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { animatedFill },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (isFeverActive) CoralPrimary else AmberGold,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun PowerLegendBadge(text: String, bg: Color, fg: Color) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WordChipBank(
    placedWords: List<PlacedWord>,
    foundWordNames: Set<String>,
    luckyWord: String? = null,
    compact: Boolean = false
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        placedWords.forEach { placed ->
            val isFound = placed.word in foundWordNames
            val isLucky = !isFound && luckyWord != null && placed.word == luckyWord
            val pillColor = WordPillPalette[placed.colorIndex % WordPillPalette.size]
            Surface(
                color = when {
                    isFound -> pillColor
                    isLucky -> Color(0xFFFEF3C7)
                    else -> MaterialTheme.colorScheme.surface
                },
                shape = RoundedCornerShape(50),
                border = when {
                    isFound -> null
                    isLucky -> BorderStroke(1.5.dp, AmberGold)
                    else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                },
                tonalElevation = if (isFound) 0.dp else 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 9.dp else 12.dp,
                        vertical = if (compact) 4.dp else 6.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isFound) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(if (compact) 12.dp else 14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    } else if (isLucky) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = "Lucky Bonus Word",
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(if (compact) 13.dp else 15.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Text(
                        text = if (isLucky) "${placed.word} ★" else placed.word,
                        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (isFound) TextDecoration.LineThrough else TextDecoration.None,
                        color = when {
                            isFound -> Color.White
                            isLucky -> Color(0xFF78350F)
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun WordSearchGridCanvas(
    board: WordSearchBoard,
    foundWords: List<PlacedWord>,
    hintedCell: GridCell?,
    dragStart: GridCell?,
    dragEnd: GridCell?,
    onDragUpdated: (GridCell?, GridCell?) -> Unit,
    onDragFinished: (GridCell?, GridCell?) -> Unit,
    overrideLetterSize: TextUnit? = null
) {
    val rows = board.rows
    val cols = board.cols

    val foundCells = remember(foundWords) {
        foundWords.flatMap { it.cells() }.toSet()
    }

    val activeCells = remember(dragStart, dragEnd) {
        if (dragStart != null && dragEnd != null) {
            extractLine(dragStart, dragEnd).toSet()
        } else {
            emptySet()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp)
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val cellW = widthPx / cols
        val cellH = heightPx / rows

        var currentStart: GridCell? = null
        var currentEnd: GridCell? = null

        val hintPulseTransition = rememberInfiniteTransition(label = "hintPulse")
        val hintPulseFraction by hintPulseTransition.animateFloat(
            initialValue = 0.36f,
            targetValue = 0.50f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "hintRadiusFraction"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(board.boardId, rows, cols, cellW, cellH) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startCol = (down.position.x / cellW).toInt().coerceIn(0, cols - 1)
                        val startRow = (down.position.y / cellH).toInt().coerceIn(0, rows - 1)
                        val startCell = GridCell(startRow, startCol)
                        currentStart = startCell
                        currentEnd = startCell
                        onDragUpdated(startCell, startCell)
                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (event.type == PointerEventType.Release || !change.pressed) {
                                onDragFinished(currentStart, currentEnd)
                                currentStart = null
                                currentEnd = null
                                break
                            }
                            if (event.type == PointerEventType.Move) {
                                val snapped = snapToEightDirections(
                                    start = startCell,
                                    pointerX = change.position.x,
                                    pointerY = change.position.y,
                                    cellW = cellW,
                                    cellH = cellH,
                                    rows = rows,
                                    cols = cols
                                )
                                if (snapped != currentEnd) {
                                    currentEnd = snapped
                                    onDragUpdated(startCell, snapped)
                                }
                                change.consume()
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cW = size.width / cols
                val cH = size.height / rows
                val pillThickness = minOf(cW, cH) * 0.78f

                fun cellCenter(row: Int, col: Int): Offset {
                    return Offset((col + 0.5f) * cW, (row + 0.5f) * cH)
                }

                hintedCell?.let { hint ->
                    drawCircle(
                        color = AmberGold.copy(alpha = 0.45f),
                        radius = minOf(cW, cH) * hintPulseFraction,
                        center = cellCenter(hint.row, hint.col)
                    )
                }

                foundWords.forEach { placed ->
                    val pillColor = WordPillPalette[placed.colorIndex % WordPillPalette.size]
                    drawLine(
                        color = pillColor,
                        start = cellCenter(placed.startRow, placed.startCol),
                        end = cellCenter(placed.endRow, placed.endCol),
                        strokeWidth = pillThickness,
                        cap = StrokeCap.Round
                    )
                }

                if (dragStart != null && dragEnd != null) {
                    drawLine(
                        color = CobaltSecondary.copy(alpha = 0.40f),
                        start = cellCenter(dragStart.row, dragStart.col),
                        end = cellCenter(dragEnd.row, dragEnd.col),
                        strokeWidth = pillThickness,
                        cap = StrokeCap.Round
                    )
                }
            }

            val letterFontSize = overrideLetterSize ?: when {
                cols <= 8 -> 20.sp
                cols == 9 -> 18.sp
                cols == 10 -> 16.sp
                cols == 11 -> 14.sp
                else -> 13.sp
            }
            Column(modifier = Modifier.fillMaxSize()) {
                for (r in 0 until rows) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        for (c in 0 until cols) {
                            val cell = GridCell(r, c)
                            val isHighlighted = cell in foundCells || cell in activeCells
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = board.grid[r][c].toString(),
                                    fontFamily = FredokaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = letterFontSize,
                                    color = if (isHighlighted) Color.White else Color(0xFF131B2E)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val MegaTileSurfaceColors = listOf(
    Color(0xFFEEF2FF),
    Color(0xFFE0F2FE),
    Color(0xFFECFDF5),
    Color(0xFFFEF3C7),
    Color(0xFFFCE7F3),
    Color(0xFFF3E8FF)
)

private data class TileParticle(
    val originRow: Int,
    val originCol: Int,
    val angleRad: Float,
    val speedCells: Float,
    val gravityCells: Float,
    val radiusDp: Float,
    val spinDegrees: Float,
    val isSparkle: Boolean,
    val color: Color
)

@Composable
internal fun MegaCascadeGridCanvas(
    board: WordSearchBoard,
    poppedCells: List<GridCell>,
    poppedTiles: List<PoppedTileInfo> = emptyList(),
    poppedColorIndex: Int,
    hintedCell: GridCell?,
    isUntimed: Boolean = false,
    dragStart: GridCell?,
    dragEnd: GridCell?,
    onDragUpdated: (GridCell?, GridCell?) -> Unit,
    onDragFinished: (GridCell?, GridCell?) -> Unit
) {
    val tileGrid = board.tileGrid ?: return
    val rows = board.rows
    val cols = board.cols

    val activeCells = remember(dragStart, dragEnd) {
        if (dragStart != null && dragEnd != null) {
            extractLine(dragStart, dragEnd).toSet()
        } else {
            emptySet()
        }
    }

    val popBurstAnim = remember(board.boardId) { Animatable(1f) }
    var activeTileParticles by remember(board.boardId) { mutableStateOf<List<TileParticle>>(emptyList()) }
    var activePoppedSnapshot by remember(board.boardId) { mutableStateOf<List<PoppedTileInfo>>(emptyList()) }

    LaunchedEffect(board.boardId, board.collapseGeneration) {
        val cellsToBurst = if (poppedTiles.isNotEmpty()) {
            poppedTiles
        } else {
            poppedCells.map { cell ->
                PoppedTileInfo(
                    tileId = (cell.row * 100L + cell.col),
                    row = cell.row,
                    col = cell.col,
                    char = ' ',
                    colorIndex = poppedColorIndex
                )
            }
        }
        if (board.collapseGeneration > 1L && cellsToBurst.isNotEmpty()) {
            val baseColor = WordPillPalette[poppedColorIndex.coerceAtLeast(0) % WordPillPalette.size]
            val perTileCount = if (cellsToBurst.size > 8) 9 else 12
            val rng = Random(board.collapseGeneration * 131L + poppedColorIndex)
            val generated = buildList {
                cellsToBurst.forEach { pt ->
                    val tileColor = WordPillPalette[pt.colorIndex.coerceAtLeast(0) % WordPillPalette.size]
                    repeat(perTileCount) { i ->
                        val angle = ((i.toFloat() / perTileCount) * 2f * PI.toFloat()) +
                            (rng.nextFloat() - 0.5f) * 0.45f
                        val tint = when (i % 4) {
                            0 -> tileColor
                            1 -> AmberGold
                            2 -> Color.White
                            else -> baseColor
                        }
                        add(
                            TileParticle(
                                originRow = pt.row,
                                originCol = pt.col,
                                angleRad = angle,
                                speedCells = 0.75f + rng.nextFloat() * 1.45f,
                                gravityCells = 1.6f + rng.nextFloat() * 1.4f,
                                radiusDp = 2.8f + rng.nextFloat() * 3.4f,
                                spinDegrees = (rng.nextFloat() - 0.5f) * 320f,
                                isSparkle = i % 2 == 0,
                                color = tint
                            )
                        )
                    }
                }
            }
            activePoppedSnapshot = cellsToBurst
            activeTileParticles = generated
            popBurstAnim.snapTo(0f)
            popBurstAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 560, easing = LinearEasing)
            )
            activeTileParticles = emptyList()
            activePoppedSnapshot = emptyList()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(6.dp)
            .clipToBounds()
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val cellW = widthPx / cols
        val cellH = heightPx / rows
        val cellWDp = maxWidth / cols
        val cellHDp = maxHeight / rows

        var currentStart: GridCell? = null
        var currentEnd: GridCell? = null

        val hintPulseTransition = rememberInfiniteTransition(label = "megaHintPulse")
        val hintPulseAlpha by hintPulseTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 620, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "megaHintAlpha"
        )

        val letterFontSize = when {
            cols <= 8 -> 19.sp
            cols == 9 -> 17.sp
            cols == 10 -> 15.sp
            cols == 11 -> 13.5.sp
            else -> 12.5.sp
        }
        val tileCorner = if (cols >= 11) 6.dp else 8.dp
        val tileMargin = if (cols >= 11) 1.5.dp else 2.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(board.boardId, rows, cols, cellW, cellH) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startCol = (down.position.x / cellW).toInt().coerceIn(0, cols - 1)
                        val startRow = (down.position.y / cellH).toInt().coerceIn(0, rows - 1)
                        val startCell = GridCell(startRow, startCol)
                        currentStart = startCell
                        currentEnd = startCell
                        onDragUpdated(startCell, startCell)
                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (event.type == PointerEventType.Release || !change.pressed) {
                                onDragFinished(currentStart, currentEnd)
                                currentStart = null
                                currentEnd = null
                                break
                            }
                            if (event.type == PointerEventType.Move) {
                                val snapped = snapToEightDirections(
                                    start = startCell,
                                    pointerX = change.position.x,
                                    pointerY = change.position.y,
                                    cellW = cellW,
                                    cellH = cellH,
                                    rows = rows,
                                    cols = cols
                                )
                                if (snapped != currentEnd) {
                                    currentEnd = snapped
                                    onDragUpdated(startCell, snapped)
                                }
                                change.consume()
                            }
                        }
                    }
                }
        ) {
            // Falling candy-style letter tiles keyed by unique tile ID with GPU-smooth gravity & landing bounce
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val tile = tileGrid[r][c]
                    key(tile.id) {
                        val animatedRow = remember {
                            Animatable((r - tile.dropRows).toFloat())
                        }
                        val landingBounce = remember { Animatable(0f) }

                        LaunchedEffect(r, c, board.collapseGeneration) {
                            val dropDelta = kotlin.math.abs(r.toFloat() - animatedRow.value)
                            if (dropDelta > 0.01f) {
                                val popBeatDelay = if (board.collapseGeneration > 1L) 85L else 0L
                                val waveDelay = ((c * 14L) + ((rows - 1 - r) * 8L)).coerceAtMost(130L)
                                delay(popBeatDelay + waveDelay)
                                animatedRow.animateTo(
                                    targetValue = r.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = 0.66f,
                                        stiffness = 315f
                                    )
                                )
                                landingBounce.snapTo(0.85f)
                                landingBounce.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.45f,
                                        stiffness = 520f
                                    )
                                )
                            }
                        }

                        val cell = GridCell(r, c)
                        val isActive = cell in activeCells
                        val isHinted = hintedCell == cell
                        val bonusKind = tile.bonusKind
                        val tileColor = MegaTileSurfaceColors[(tile.id % MegaTileSurfaceColors.size).toInt()]
                        val bgColor = when {
                            isActive -> CobaltSecondary
                            isHinted -> AmberGold.copy(alpha = 0.35f + hintPulseAlpha * 0.35f)
                            bonusKind == TileBonusKind.GOLD_2X -> Color(0xFFFEF08A)
                            bonusKind == TileBonusKind.TIME_PLUS -> Color(0xFFCFFAFE)
                            bonusKind == TileBonusKind.BLAST -> Color(0xFFFED7AA)
                            else -> tileColor
                        }
                        val borderColor = when {
                            isActive -> Color.White
                            isHinted -> AmberGold
                            bonusKind == TileBonusKind.GOLD_2X -> Color(0xFFD97706)
                            bonusKind == TileBonusKind.TIME_PLUS -> Color(0xFF0891B2)
                            bonusKind == TileBonusKind.BLAST -> CoralPrimary
                            else -> IndigoViolet.copy(alpha = 0.24f)
                        }
                        val powerShimmerScale = if (!isActive && bonusKind != TileBonusKind.NONE) {
                            1f + (hintPulseAlpha - 0.35f) * 0.08f
                        } else {
                            1f
                        }

                        Box(
                            modifier = Modifier
                                .size(width = cellWDp, height = cellHDp)
                                .graphicsLayer {
                                    val bounce = landingBounce.value
                                    translationX = c * cellW
                                    translationY = animatedRow.value * cellH
                                    scaleX = (1f + bounce * 0.08f) * powerShimmerScale
                                    scaleY = (1f - bounce * 0.09f) * powerShimmerScale
                                }
                                .padding(tileMargin),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = bgColor,
                                shape = RoundedCornerShape(tileCorner),
                                border = BorderStroke(
                                    if (isActive || isHinted || bonusKind != TileBonusKind.NONE) 1.75.dp else 1.dp,
                                    borderColor
                                ),
                                shadowElevation = if (isActive || bonusKind != TileBonusKind.NONE) 3.dp else 1.dp,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tile.char.toString(),
                                        fontFamily = FredokaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = letterFontSize,
                                        color = when {
                                            isActive -> Color.White
                                            bonusKind == TileBonusKind.GOLD_2X -> Color(0xFF78350F)
                                            bonusKind == TileBonusKind.TIME_PLUS -> Color(0xFF155E75)
                                            bonusKind == TileBonusKind.BLAST -> Color(0xFF9A3412)
                                            else -> Color(0xFF131B2E)
                                        }
                                    )
                                    if (bonusKind != TileBonusKind.NONE) {
                                        val badgeBg = when (bonusKind) {
                                            TileBonusKind.GOLD_2X -> Color(0xFFD97706)
                                            TileBonusKind.TIME_PLUS -> Color(0xFF0891B2)
                                            TileBonusKind.BLAST -> CoralPrimary
                                            TileBonusKind.NONE -> Color.Transparent
                                        }
                                        val badgeLabel = when (bonusKind) {
                                            TileBonusKind.GOLD_2X -> "2x"
                                            TileBonusKind.TIME_PLUS -> if (isUntimed) "★" else "+5"
                                            TileBonusKind.BLAST -> "⚡"
                                            TileBonusKind.NONE -> ""
                                        }
                                        Surface(
                                            color = badgeBg,
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(1.5.dp)
                                        ) {
                                            Text(
                                                text = badgeLabel,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = if (cols >= 11) 6.5.sp else 7.5.sp,
                                                lineHeight = 8.sp,
                                                color = Color.White,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 2.5.dp, vertical = 0.5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Popped-tile ghosts, shockwaves, per-tile particle explosions & drag beam overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cW = size.width / cols
                val cH = size.height / rows
                val minCell = minOf(cW, cH)

                fun cellCenter(row: Int, col: Int): Offset {
                    return Offset((col + 0.5f) * cW, (row + 0.5f) * cH)
                }

                if (popBurstAnim.value < 1f && activePoppedSnapshot.isNotEmpty()) {
                    val t = popBurstAnim.value
                    val burstColor = WordPillPalette[poppedColorIndex.coerceAtLeast(0) % WordPillPalette.size]

                    // 1. Word sweep glow beam across matched tiles
                    if (t < 0.42f && activePoppedSnapshot.size >= 2) {
                        val beamP = t / 0.42f
                        val beamAlpha = (1f - beamP).coerceIn(0f, 1f)
                        val firstCell = activePoppedSnapshot.first()
                        val lastCell = activePoppedSnapshot.last()
                        drawLine(
                            color = burstColor.copy(alpha = beamAlpha * 0.55f),
                            start = cellCenter(firstCell.row, firstCell.col),
                            end = cellCenter(lastCell.row, lastCell.col),
                            strokeWidth = minCell * (0.78f + beamP * 0.35f),
                            cap = StrokeCap.Round
                        )
                    }

                    // 2. Popping ghost tiles + expanding shockwave rings per matched tile
                    activePoppedSnapshot.forEach { popped ->
                        val center = cellCenter(popped.row, popped.col)
                        val tileTint = WordPillPalette[popped.colorIndex.coerceAtLeast(0) % WordPillPalette.size]

                        if (t < 0.40f) {
                            val popP = t / 0.40f
                            val scale = if (popP < 0.35f) {
                                1f + (popP / 0.35f) * 0.22f
                            } else {
                                (1.22f * (1f - (popP - 0.35f) / 0.65f)).coerceAtLeast(0.08f)
                            }
                            val ghostAlpha = (1f - popP).coerceIn(0f, 1f)
                            val w = (cW - 6f) * scale
                            val h = (cH - 6f) * scale
                            rotate(degrees = popP * 14f, pivot = center) {
                                drawRoundRect(
                                    color = tileTint.copy(alpha = ghostAlpha * 0.85f),
                                    topLeft = Offset(center.x - w / 2f, center.y - h / 2f),
                                    size = Size(w, h),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                                drawRoundRect(
                                    color = Color.White.copy(alpha = ghostAlpha * 0.9f),
                                    topLeft = Offset(center.x - w / 2f, center.y - h / 2f),
                                    size = Size(w, h),
                                    cornerRadius = CornerRadius(10f, 10f),
                                    style = Stroke(width = 2.5f)
                                )
                            }
                        }

                        if (t < 0.58f) {
                            val ringP = t / 0.58f
                            val ringAlpha = (1f - ringP).coerceIn(0f, 1f)
                            drawCircle(
                                color = tileTint.copy(alpha = ringAlpha * 0.55f),
                                radius = minCell * (0.28f + 0.58f * ringP),
                                center = center,
                                style = Stroke(width = 3.5f * (1f - ringP * 0.6f))
                            )
                        }
                    }

                    // 3. Per-tile physics confetti & 4-point star sparkle particles
                    val easeOut = 1f - (1f - t) * (1f - t)
                    val particleAlpha = (1f - t * t).coerceIn(0f, 1f)
                    val sparklePath = Path()

                    activeTileParticles.forEach { particle ->
                        val origin = cellCenter(particle.originRow, particle.originCol)
                        val distPx = minCell * particle.speedCells * easeOut
                        val px = origin.x + cos(particle.angleRad) * distPx
                        val py = origin.y + sin(particle.angleRad) * distPx -
                            (minCell * 0.28f * easeOut) +
                            (minCell * particle.gravityCells * t * t)
                        val rPx = particle.radiusDp.dp.toPx() * (1f - t * 0.45f)

                        if (particle.isSparkle) {
                            val outer = rPx * 1.35f
                            val inner = rPx * 0.42f
                            sparklePath.reset()
                            sparklePath.moveTo(0f, -outer)
                            sparklePath.lineTo(inner, -inner)
                            sparklePath.lineTo(outer, 0f)
                            sparklePath.lineTo(inner, inner)
                            sparklePath.lineTo(0f, outer)
                            sparklePath.lineTo(-inner, inner)
                            sparklePath.lineTo(-outer, 0f)
                            sparklePath.lineTo(-inner, -inner)
                            sparklePath.close()

                            rotate(degrees = particle.spinDegrees * t, pivot = Offset(px, py)) {
                                drawCircle(
                                    color = particle.color.copy(alpha = particleAlpha * 0.30f),
                                    radius = outer * 1.15f,
                                    center = Offset(px, py)
                                )
                                drawPath(
                                    path = sparklePath.apply {
                                        translate(Offset(px, py))
                                    },
                                    color = particle.color.copy(alpha = particleAlpha)
                                )
                            }
                        } else {
                            drawCircle(
                                color = particle.color.copy(alpha = particleAlpha),
                                radius = rPx,
                                center = Offset(px, py)
                            )
                        }
                    }
                }

                if (dragStart != null && dragEnd != null) {
                    drawLine(
                        color = CobaltSecondary.copy(alpha = 0.45f),
                        start = cellCenter(dragStart.row, dragStart.col),
                        end = cellCenter(dragEnd.row, dragEnd.col),
                        strokeWidth = minCell * 0.65f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

private fun snapToEightDirections(
    start: GridCell,
    pointerX: Float,
    pointerY: Float,
    cellW: Float,
    cellH: Float,
    rows: Int,
    cols: Int
): GridCell {
    val startCenterX = (start.col + 0.5f) * cellW
    val startCenterY = (start.row + 0.5f) * cellH
    val dx = pointerX - startCenterX
    val dy = pointerY - startCenterY
    val dist = hypot(dx, dy)

    if (dist < minOf(cellW, cellH) * 0.35f) {
        return start
    }

    val angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
    val sector = ((angleDeg / 45.0).roundToInt() + 8) % 8
    val (dr, dc) = when (sector) {
        0 -> 0 to 1
        1 -> 1 to 1
        2 -> 1 to 0
        3 -> 1 to -1
        4 -> 0 to -1
        5 -> -1 to -1
        6 -> -1 to 0
        else -> -1 to 1
    }

    val unitStep = if (dr != 0 && dc != 0) hypot(cellW, cellH) else if (dr != 0) cellH else cellW
    val rawSteps = (dist / unitStep).roundToInt().coerceAtLeast(1)

    var maxValidSteps = 0
    for (s in 1..rawSteps) {
        val nr = start.row + dr * s
        val nc = start.col + dc * s
        if (nr in 0 until rows && nc in 0 until cols) {
            maxValidSteps = s
        } else {
            break
        }
    }
    return GridCell(start.row + dr * maxValidSteps, start.col + dc * maxValidSteps)
}

private fun extractLine(start: GridCell, end: GridCell): List<GridCell> {
    val dr = end.row.compareTo(start.row)
    val dc = end.col.compareTo(start.col)
    val steps = maxOf(kotlin.math.abs(end.row - start.row), kotlin.math.abs(end.col - start.col))
    return (0..steps).map { step ->
        GridCell(start.row + dr * step, start.col + dc * step)
    }
}

@Composable
private fun MegaGridRecordTopBanner(
    category: WordCategory,
    gridSize: Int,
    sessionDurationSeconds: Int,
    wordsFoundNow: Int,
    currentUserId: String?,
    playerDisplayName: String,
    megaRecord: MegaCategoryRecord?,
    surpassedMegaRecord: Boolean,
    surpassedMegaFromHolder: String?,
    surpassedMegaFromWords: Int
) {
    val cloudWords = (megaRecord?.wordsFound ?: 0L).toInt()
    val isHolderSelf = !currentUserId.isNullOrBlank() && megaRecord?.holderUid == currentUserId
    val isLeadingNow = surpassedMegaRecord ||
        (wordsFoundNow > 0 && wordsFoundNow > cloudWords) ||
        (isHolderSelf && wordsFoundNow > 0 && wordsFoundNow >= cloudWords)
    val sessionTimeShort = formatMegaDurationShort(sessionDurationSeconds)

    Surface(
        color = if (isLeadingNow) IndigoViolet.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isLeadingNow) IndigoViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mega_grid_top_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = if (isLeadingNow) AmberGold else IndigoViolet,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    when {
                        isLeadingNow -> {
                            val leaderName = playerDisplayName.substringBefore(" ")
                            Text(
                                text = if (!surpassedMegaFromHolder.isNullOrBlank()) {
                                    "$leaderName beat ${surpassedMegaFromHolder.substringBefore(" ")} ($surpassedMegaFromWords words)!"
                                } else {
                                    "NEW ${category.displayName} Mega Record!"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Most words in $sessionTimeShort (${category.displayName})",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldTertiary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        megaRecord != null && cloudWords > 0 -> {
                            val recordTimeText = formatMegaDurationShort(megaRecord.durationSeconds.toInt())
                            Text(
                                text = "\"${megaRecord.holderName}\" found $cloudWords words in $recordTimeText",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${category.displayName} Record • Need ${(cloudWords - wordsFoundNow + 1).coerceAtLeast(1)} more to beat",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        else -> {
                            Text(
                                text = "Mega Grid ${gridSize}×${gridSize} • $sessionTimeShort (${category.displayName})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Find as many words as you can in ${formatMegaDurationWords(sessionDurationSeconds)}!",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            val displayWords = maxOf(wordsFoundNow, if (isLeadingNow) cloudWords else 0)
            Surface(
                color = if (isLeadingNow) IndigoViolet else CobaltSecondary.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = if (megaRecord != null && cloudWords > 0 && !isLeadingNow) {
                        "$wordsFoundNow/${cloudWords}w"
                    } else {
                        "${displayWords}w"
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (isLeadingNow) Color.White else CobaltSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun RoundSummaryContent(
    session: GameSessionState,
    playerDisplayName: String,
    categoryRecord: CategoryRecord?,
    megaRecord: MegaCategoryRecord?,
    onPlayAgain: () -> Unit,
    onBackToHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val challenge = session.challengeInfo
    val headline = when {
        challenge != null && challenge.isChallenger -> "Challenge Sent!"
        challenge != null && challenge.targetScoreToBeat != null -> {
            when {
                session.score > challenge.targetScoreToBeat -> "You Won the Challenge!"
                session.score < challenge.targetScoreToBeat -> "${challenge.opponentName} Wins!"
                else -> "It's a Tie Challenge!"
            }
        }
        session.mode == GameMode.SOLO_CATEGORY -> "Solo Run Saved!"
        session.mode == GameMode.MEGA_GRID -> "Mega Grid Complete!"
        session.timeBonusAwarded > 0 -> "Daily Cleared!"
        else -> "Time's Up!"
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(AmberGold.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = AmberGold,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (session.surpassedMegaRecord) {
            Surface(
                color = IndigoViolet,
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Text(
                    text = "NEW ${session.category.displayName.uppercase()} MEGA RECORD!",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }

        if (session.surpassedCategoryRecord) {
            Surface(
                color = AmberGold,
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Text(
                    text = "NEW ${session.category.displayName.uppercase()} RECORD!",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF1E1B18),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }

        if (session.isNewPersonalBest) {
            Surface(
                color = EmeraldTertiary,
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Text(
                    text = "NEW PERSONAL BEST!",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }

        if (session.mode == GameMode.MEGA_GRID) {
            val sessionTimeWords = formatMegaDurationWords(session.totalSeconds)
            Text(
                text = "\"$playerDisplayName\" found ${session.totalWordsFoundInRun} words in $sessionTimeWords in ${session.category.displayName} Category",
                style = MaterialTheme.typography.labelLarge,
                color = IndigoViolet,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            if (!session.surpassedMegaRecord && megaRecord != null && megaRecord.wordsFound > 0L) {
                Text(
                    text = "Record to beat: \"${megaRecord.holderName}\" found ${megaRecord.wordsFound} words in ${formatMegaDurationWords(megaRecord.durationSeconds.toInt())}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
        } else if (!session.surpassedCategoryRecord && categoryRecord != null && categoryRecord.highScore > 0) {
            Text(
                text = "${session.category.displayName} Record: ${categoryRecord.holderName} (${categoryRecord.highScore} pts)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        Text(
            text = headline,
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = "${session.mode.title} • Category: ${session.category.displayName}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(18.dp))

        if (challenge != null && challenge.targetScoreToBeat != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChallengeScoreCard(
                    name = "You",
                    score = session.score,
                    words = session.totalWordsFoundInRun,
                    boards = session.boardsCleared,
                    accent = CoralPrimary,
                    modifier = Modifier.weight(1f)
                )
                ChallengeScoreCard(
                    name = challenge.opponentName,
                    score = challenge.targetScoreToBeat,
                    words = challenge.targetWordsToBeat,
                    boards = challenge.targetBoardsToBeat,
                    accent = CobaltSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SummaryStat(
                        label = "Final Score",
                        value = "${session.score}",
                        accent = CoralPrimary
                    )
                    SummaryStat(
                        label = "Words Found",
                        value = "${session.totalWordsFoundInRun}",
                        accent = CobaltSecondary
                    )
                    SummaryStat(
                        label = "Levels Cleared",
                        value = "${session.boardsCleared}",
                        accent = EmeraldTertiary
                    )
                }
            }
        }

        if (session.powerTilesTriggeredCount > 0 || session.maxComboReached >= 2 || session.bonusSecondsEarnedInSession > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                if (session.maxComboReached >= 2) {
                    Surface(
                        color = CoralPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Peak Streak ${session.maxComboReached}x",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CoralPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                if (session.powerTilesTriggeredCount > 0) {
                    Surface(
                        color = IndigoViolet.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${session.powerTilesTriggeredCount} Power Tiles",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = IndigoViolet,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                if (session.bonusSecondsEarnedInSession > 0) {
                    Surface(
                        color = CobaltSecondary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "+${session.bonusSecondsEarnedInSession}s Added",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CobaltSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        if (session.coinsEarnedInSession > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                color = AmberGold.copy(alpha = 0.22f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, AmberGold)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MonetizationOn,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "+${session.coinsEarnedInSession} Coins Earned!",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (challenge != null && challenge.isChallenger) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Your target (${session.score} pts) was sent to ${challenge.opponentName}!",
                style = MaterialTheme.typography.labelLarge,
                color = IndigoViolet
            )
        } else if (session.timeBonusAwarded > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Includes +${session.timeBonusAwarded} Speed Clear Bonus!",
                style = MaterialTheme.typography.labelLarge,
                color = EmeraldTertiary
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (session.mode != GameMode.DAILY_CHALLENGE && challenge == null) {
            Button(
                onClick = onPlayAgain,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("play_again_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary)
            ) {
                Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Play Another Round", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        OutlinedButton(
            onClick = onBackToHub,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("back_to_hub_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("Back to Home", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun ChallengeScoreCard(
    name: String,
    score: Int,
    words: Int,
    boards: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$score",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = accent
            )
            Text(
                text = "points",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "$words words • $boards grids",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            color = accent
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
