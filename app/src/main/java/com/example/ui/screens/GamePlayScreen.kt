package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GameMode
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BerryPink
import com.example.ui.theme.CobaltSecondary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.IndigoViolet
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SkyCyan
import com.example.viewmodel.GameSessionState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamePlayScreen(
    session: GameSessionState,
    onTapRackTile: (Int) -> Unit,
    onTapSlot: (Int) -> Unit,
    onClear: () -> Unit,
    onShuffle: () -> Unit,
    onSubmit: () -> Unit,
    onFinishEarly: () -> Unit,
    onPlayAgain: (GameMode) -> Unit,
    onExitToHub: () -> Unit
) {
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
                onPlayAgain = { onPlayAgain(session.mode) },
                onBackToHub = onExitToHub,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .align(Alignment.Center)
            )
        } else {
            ActiveGameContent(
                session = session,
                onTapRackTile = onTapRackTile,
                onTapSlot = onTapSlot,
                onClear = onClear,
                onShuffle = onShuffle,
                onSubmit = onSubmit,
                onFinishEarly = onFinishEarly,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .align(Alignment.Center)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveGameContent(
    session: GameSessionState,
    onTapRackTile: (Int) -> Unit,
    onTapSlot: (Int) -> Unit,
    onClear: () -> Unit,
    onShuffle: () -> Unit,
    onSubmit: () -> Unit,
    onFinishEarly: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUrgent = session.remainingSeconds <= 10
    val timerColor by animateColorAsState(
        targetValue = if (isUrgent) CoralPrimary else MaterialTheme.colorScheme.onSurface,
        label = "timerColor"
    )
    val minutes = session.remainingSeconds / 60
    val seconds = session.remainingSeconds % 60
    val timeText = String.format("%d:%02d", minutes, seconds)

    Column(
        modifier = modifier
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top HUD row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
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

            Surface(
                color = if (isUrgent) CoralPrimary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(50),
                border = if (isUrgent) BorderStroke(1.5.dp, CoralPrimary) else null
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = "Time remaining",
                        tint = timerColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = timeText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = timerColor,
                        modifier = Modifier.testTag("countdown_timer_text")
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "${session.score} pts",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("score_hud_text")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Mode label + combo streak
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = session.mode.title,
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
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${session.comboStreak}x Streak",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = "${session.foundWords.size}/${session.board.validWords.size} words",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = {
                if (session.board.validWords.isEmpty()) 0f
                else session.foundWords.size.toFloat() / session.board.validWords.size.toFloat()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = EmeraldTertiary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Discovered Words Pill Cloud (scrollable area taking remaining vertical space)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                if (session.foundWords.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tap letters below to spell words!\n3+ letters count — find all ${session.board.validWords.size}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    val pillColors = listOf(
                        CoralPrimary,
                        CobaltSecondary,
                        EmeraldTertiary,
                        AmberGold,
                        SkyCyan,
                        BerryPink,
                        IndigoViolet
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        session.foundWords.forEachIndexed { idx, word ->
                            val pillColor = pillColors[idx % pillColors.size]
                            Surface(
                                color = pillColor,
                                shape = RoundedCornerShape(50),
                                shadowElevation = 1.dp
                            ) {
                                Text(
                                    text = word,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Feedback Banner
        AnimatedVisibility(visible = !session.feedbackText.isNullOrBlank()) {
            Surface(
                color = if (session.isFeedbackPositive) {
                    EmeraldTertiary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.errorContainer
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Text(
                    text = session.feedbackText ?: "",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (session.isFeedbackPositive) {
                        EmeraldTertiary
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        // Typed Word Slots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val slotCount = session.rackLetters.size
            for (slotIdx in 0 until slotCount) {
                val rackIdx = session.selectedRackIndices.getOrNull(slotIdx)
                val letter = rackIdx?.let { session.rackLetters.getOrNull(it) }
                Surface(
                    color = if (letter != null) CobaltSecondary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    border = if (letter == null) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null,
                    shadowElevation = if (letter != null) 3.dp else 0.dp,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = letter != null) { onTapSlot(slotIdx) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (letter != null) {
                            Text(
                                text = letter.toString(),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 7-Letter Scrambled Rack Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            session.rackLetters.forEachIndexed { index, ch ->
                val isUsed = index in session.selectedRackIndices
                val scale by animateFloatAsState(
                    targetValue = if (isUsed) 0.90f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "tileScale"
                )
                Surface(
                    color = if (isUsed) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = 2.dp,
                        color = if (isUsed) MaterialTheme.colorScheme.outline.copy(alpha = 0.4f) else AmberGold
                    ),
                    shadowElevation = if (isUsed) 0.dp else 4.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .scale(scale)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onTapRackTile(index) }
                        .testTag("rack_tile_$index")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = ch.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isUsed) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Control Action Bar: Clear, Shuffle, Submit
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalButton(
                onClick = onClear,
                enabled = session.selectedRackIndices.isNotEmpty(),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("clear_word_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = "Clear word"
                )
            }

            FilledTonalButton(
                onClick = onShuffle,
                modifier = Modifier
                    .height(54.dp)
                    .testTag("shuffle_rack_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle letters"
                )
            }

            Button(
                onClick = onSubmit,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("submit_word_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CoralPrimary,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Submit Word",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoundSummaryContent(
    session: GameSessionState,
    onPlayAgain: () -> Unit,
    onBackToHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val missedWords = session.board.validWords.filterNot { it in session.foundWords }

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

        Text(
            text = "Time's Up!",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = "${session.mode.title} • Rack: ${session.board.rackString}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(18.dp))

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
                    value = "${session.foundWords.size}/${session.board.validWords.size}",
                    accent = CobaltSecondary
                )
                SummaryStat(
                    label = "Best Streak",
                    value = "${session.comboStreak}x",
                    accent = EmeraldTertiary
                )
            }
        }

        if (session.timeBonusAwarded > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Includes +${session.timeBonusAwarded} Full-Clear Time Bonus!",
                style = MaterialTheme.typography.labelLarge,
                color = EmeraldTertiary
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (missedWords.isNotEmpty()) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Words You Could Have Found (${missedWords.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        missedWords.take(24).forEach { word ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = word,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        if (session.mode != GameMode.DAILY_CHALLENGE) {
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

        TextButton(onClick = onBackToHub) {
            Text("View Leaderboard & Stats")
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
