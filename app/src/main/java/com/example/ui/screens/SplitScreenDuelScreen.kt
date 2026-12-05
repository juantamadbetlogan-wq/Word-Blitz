package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GridCell
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CobaltSecondary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.DuelSessionState

@Composable
fun SplitScreenDuelScreen(
    duel: DuelSessionState,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onSwipeCellChanged: () -> Unit,
    readDraggedWord: (GridCell, GridCell) -> String,
    onSubmitSelection: (GridCell, GridCell) -> Unit,
    onUseHint: () -> Unit,
    onFinishEarly: () -> Unit,
    onExitToHub: () -> Unit
) {
    BackHandler {
        if (duel.isFinished) {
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
        if (duel.isFinished) {
            DuelSummaryContent(
                duel = duel,
                onBackToHub = onExitToHub,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .align(Alignment.Center)
            )
        } else {
            ActiveSplitScreenDuelContent(
                duel = duel,
                soundEnabled = soundEnabled,
                onToggleSound = onToggleSound,
                onSwipeCellChanged = onSwipeCellChanged,
                readDraggedWord = readDraggedWord,
                onSubmitSelection = onSubmitSelection,
                onUseHint = onUseHint,
                onFinishEarly = onFinishEarly
            )
        }
    }
}

@Composable
private fun ActiveSplitScreenDuelContent(
    duel: DuelSessionState,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onSwipeCellChanged: () -> Unit,
    readDraggedWord: (GridCell, GridCell) -> String,
    onSubmitSelection: (GridCell, GridCell) -> Unit,
    onUseHint: () -> Unit,
    onFinishEarly: () -> Unit
) {
    val isUrgent = duel.remainingSeconds <= 10
    val timerColor by animateColorAsState(
        targetValue = if (isUrgent) CoralPrimary else MaterialTheme.colorScheme.onSurface,
        label = "duelTimerColor"
    )
    val minutes = duel.remainingSeconds / 60
    val seconds = duel.remainingSeconds % 60
    val timeText = String.format("%d:%02d", minutes, seconds)

    var dragStart by remember(duel.board.boardId) { mutableStateOf<GridCell?>(null) }
    var dragEnd by remember(duel.board.boardId) { mutableStateOf<GridCell?>(null) }

    val activePreviewWord = if (dragStart != null && dragEnd != null) {
        readDraggedWord(dragStart!!, dragEnd!!)
    } else ""

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // Shared Duel Top HUD
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onFinishEarly,
                        modifier = Modifier.size(40.dp).testTag("duel_end_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "End duel",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Toggle sound",
                            tint = if (soundEnabled) CobaltSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = CoralPrimary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = CoralPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LIVE DUEL",
                            style = MaterialTheme.typography.labelMedium,
                            color = CoralPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    color = if (isUrgent) CoralPrimary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50),
                    border = if (isUrgent) BorderStroke(1.5.dp, CoralPrimary) else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = "Duel timer",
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
                            modifier = Modifier.testTag("duel_timer_text")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (isWide) {
                // Wide / Tablet side-by-side Split Screen
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.9f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Center
                    ) {
                        OpponentSplitPane(duel = duel)
                        Spacer(modifier = Modifier.height(12.dp))
                        LiveScoreTugOfWar(duel = duel)
                    }
                    PlayerSplitPane(
                        duel = duel,
                        activePreviewWord = activePreviewWord,
                        dragStart = dragStart,
                        dragEnd = dragEnd,
                        onSwipeCellChanged = onSwipeCellChanged,
                        onDragUpdated = { s, e ->
                            dragStart = s
                            dragEnd = e
                        },
                        onSubmitSelection = { s, e ->
                            onSubmitSelection(s, e)
                            dragStart = null
                            dragEnd = null
                        },
                        onUseHint = onUseHint,
                        modifier = Modifier
                            .weight(1.2f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // Portrait Top/Bottom Real-Time Split Screen
                OpponentSplitPane(duel = duel)

                Spacer(modifier = Modifier.height(6.dp))

                LiveScoreTugOfWar(duel = duel)

                Spacer(modifier = Modifier.height(6.dp))

                PlayerSplitPane(
                    duel = duel,
                    activePreviewWord = activePreviewWord,
                    dragStart = dragStart,
                    dragEnd = dragEnd,
                    onSwipeCellChanged = onSwipeCellChanged,
                    onDragUpdated = { s, e ->
                        dragStart = s
                        dragEnd = e
                    },
                    onSubmitSelection = { s, e ->
                        onSubmitSelection(s, e)
                        dragStart = null
                        dragEnd = null
                    },
                    onUseHint = onUseHint,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun OpponentSplitPane(duel: DuelSessionState) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, CobaltSecondary.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("opponent_split_pane")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Miniature real-time Opponent Grid preview showing shared board & opponent word progress
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.size(82.dp)
            ) {
                val oppBoard = duel.opponentBoard
                val oppBoardWords = oppBoard.placedWords
                val litWordCount = (duel.opponentWords - duel.opponentBoards * oppBoardWords.size)
                    .coerceIn(0, oppBoardWords.size)
                val litWords = oppBoardWords.take(litWordCount)

                Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cW = size.width / oppBoard.cols
                        val cH = size.height / oppBoard.rows
                        val thick = minOf(cW, cH) * 0.72f
                        litWords.forEach { placed ->
                            val color = WordPillPalette[placed.colorIndex % WordPillPalette.size]
                            drawLine(
                                color = color.copy(alpha = 0.78f),
                                start = Offset((placed.startCol + 0.5f) * cW, (placed.startRow + 0.5f) * cH),
                                end = Offset((placed.endCol + 0.5f) * cW, (placed.endRow + 0.5f) * cH),
                                strokeWidth = thick,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        for (r in 0 until oppBoard.rows) {
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                for (c in 0 until oppBoard.cols) {
                                    Box(
                                        modifier = Modifier.weight(1f).fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = oppBoard.grid[r][c].toString(),
                                            fontFamily = FredokaFontFamily,
                                            fontSize = 6.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF334155)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (duel.opponentDone) AmberGold else EmeraldTertiary)
                    )
                    Text(
                        text = duel.opponentName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = if (duel.opponentDone) AmberGold.copy(alpha = 0.2f) else EmeraldTertiary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (duel.opponentDone) "DONE" else "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (duel.opponentDone) AmberGold else EmeraldTertiary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${duel.opponentScore}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = CobaltSecondary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "pts",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "• ${duel.opponentWords} words • ${duel.opponentBoards} grids",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (duel.opponentLastWord.isNotBlank()) {
                        "Just found: ${duel.opponentLastWord}!"
                    } else {
                        "Theme: ${duel.opponentBoard.themeName} • Searching..."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (duel.opponentLastWord.isNotBlank()) EmeraldTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LiveScoreTugOfWar(duel: DuelSessionState) {
    val total = (duel.myScore + duel.opponentScore).coerceAtLeast(1)
    val targetFraction = if (duel.myScore == duel.opponentScore) {
        0.5f
    } else {
        (duel.myScore.toFloat() / total.toFloat()).coerceIn(0.12f, 0.88f)
    }
    val animatedFraction by animateFloatAsState(targetValue = targetFraction, label = "tugOfWar")

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "YOU: ${duel.myScore} pts",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = CoralPrimary
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "VS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Text(
                text = "${duel.opponentName.substringBefore(" ")}: ${duel.opponentScore} pts",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = CobaltSecondary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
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
    }
}

@Composable
private fun PlayerSplitPane(
    duel: DuelSessionState,
    activePreviewWord: String,
    dragStart: GridCell?,
    dragEnd: GridCell?,
    onSwipeCellChanged: () -> Unit,
    onDragUpdated: (GridCell?, GridCell?) -> Unit,
    onSubmitSelection: (GridCell, GridCell) -> Unit,
    onUseHint: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Preview + Limited Hint Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (activePreviewWord.isNotEmpty()) {
                    Surface(
                        color = CobaltSecondary,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = activePreviewWord.toCharArray().joinToString(" "),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                } else if (!duel.feedbackText.isNullOrBlank()) {
                    Surface(
                        color = if (duel.isFeedbackPositive) {
                            EmeraldTertiary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = duel.feedbackText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (duel.isFeedbackPositive) {
                                EmeraldTertiary
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Text(
                        text = "${duel.board.themeName} • ${duel.foundWords.size}/${duel.board.placedWords.size} words",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            val hasHints = duel.hintsRemaining > 0
            FilledTonalButton(
                onClick = onUseHint,
                enabled = hasHints,
                modifier = Modifier.height(34.dp).testTag("duel_hint_button"),
                shape = RoundedCornerShape(50)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = if (hasHints) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (hasHints) "Hint (${duel.hintsRemaining})" else "Hint (0)",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Player Interactive Word Search Grid (constrained nicely to fit split-screen)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            border = BorderStroke(1.5.dp, CoralPrimary.copy(alpha = 0.45f)),
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .testTag("player_duel_grid")
        ) {
            WordSearchGridCanvas(
                board = duel.board,
                foundWords = duel.foundWords,
                hintedCell = duel.hintedCell,
                dragStart = dragStart,
                dragEnd = dragEnd,
                onDragUpdated = { s, e ->
                    if (e != null && e != dragEnd) {
                        onSwipeCellChanged()
                    }
                    onDragUpdated(s, e)
                },
                onDragFinished = { s, e ->
                    if (s != null && e != null) {
                        onSubmitSelection(s, e)
                    }
                },
                overrideLetterSize = if (duel.board.cols <= 8) 17.sp else 15.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        WordChipBank(
            placedWords = duel.board.placedWords,
            foundWordNames = duel.foundWordNames,
            compact = true
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun DuelSummaryContent(
    duel: DuelSessionState,
    onBackToHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resultTitle = when {
        duel.myScore > duel.opponentScore -> "You Won the Duel!"
        duel.myScore < duel.opponentScore -> "${duel.opponentName} Takes the Lead!"
        else -> "It's a Tie Duel!"
    }
    val accent = when {
        duel.myScore > duel.opponentScore -> EmeraldTertiary
        duel.myScore < duel.opponentScore -> CobaltSecondary
        else -> AmberGold
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(42.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = resultTitle,
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = if (duel.opponentDone) {
                "Both players finished • Final Split-Screen Score"
            } else {
                "${duel.opponentName} is still finishing — score updates live!"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DuelResultCard(
                label = "${duel.myName} (You)",
                score = duel.myScore,
                words = duel.myWordsFoundInRun,
                boards = duel.myBoardsCleared,
                accent = CoralPrimary,
                modifier = Modifier.weight(1f)
            )
            DuelResultCard(
                label = duel.opponentName,
                score = duel.opponentScore,
                words = duel.opponentWords,
                boards = duel.opponentBoards,
                accent = CobaltSecondary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onBackToHub,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("duel_back_home_button"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary)
        ) {
            Text("Back to Leaderboard", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun DuelResultCard(
    label: String,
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
                text = label,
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
                fontSize = 28.sp,
                color = accent
            )
            Text(
                text = "points",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$words words • $boards grids",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
