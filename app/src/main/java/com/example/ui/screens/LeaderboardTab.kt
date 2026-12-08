package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.model.ChallengeTaskTier
import com.example.model.DuelChallenge
import com.example.model.DuelStatus
import com.example.model.GameMode
import com.example.model.LeaderboardEntry
import com.example.model.LocalPlayerStats
import com.example.model.UiState
import com.example.model.WordCategory
import com.example.ui.components.PlayerAvatar
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CobaltSecondary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.WordRushViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LeaderboardTab(
    viewModel: WordRushViewModel,
    isOnline: Boolean,
    isSignedIn: Boolean,
    selectedMode: GameMode,
    selectedCategory: WordCategory,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    duelChallenges: List<DuelChallenge>,
    localStats: LocalPlayerStats,
    onRequestSignInFromGuest: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Text(
            text = stringResource(R.string.leaderboard_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = if (isSignedIn) {
                if (isOnline) "Global rankings • Challenge any player!" else "Showing cached rankings (offline)"
            } else {
                "Sign in with Google to compete on global leaderboards"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (!isSignedIn) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Join the Global Leaderboard",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "You're playing in Offline Guest mode. Sign in with Google to upload your scores (${localStats.totalScore} local pts) and challenge players worldwide!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    GoogleSignInButton(
                        onAuthSuccess = { /* AuthStateListener switches automatically */ },
                        onAuthError = { _ -> onRequestSignInFromGuest() }
                    )
                }
            }
            return
        }

        // Scrollable mode filter chips (45s, 2m, 5m, Solo, Daily)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GameMode.entries.forEach { mode ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { viewModel.selectLeaderboardMode(mode) },
                    label = { Text(mode.shortLabel, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CobaltSecondary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LeaderboardChallengeTaskBanner(challengesCount = localStats.challengesCount)

        val completedChallenges = duelChallenges
            .filter { it.parsedStatus == DuelStatus.COMPLETED }
            .take(2)
        if (completedChallenges.isNotEmpty() && !viewModel.currentUserId.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            CompletedChallengesStrip(
                challenges = completedChallenges,
                currentUid = viewModel.currentUserId
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (leaderboardState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = leaderboardState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is UiState.Success -> {
                val entries = leaderboardState.data
                if (entries.isEmpty()) {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No scores yet for ${selectedMode.title}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Complete a round to claim the #1 spot!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    var challengeTarget by remember { mutableStateOf<LeaderboardEntry?>(null) }
                    var dialogCategory by remember(selectedCategory) { mutableStateOf(selectedCategory) }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(entries, key = { _, item -> item.id }) { index, entry ->
                            val isMe = entry.userId == viewModel.currentUserId
                            val resolvedAvatar = if (isMe) localStats.avatarId else entry.avatarId
                            LeaderboardRow(
                                rank = index + 1,
                                entry = entry,
                                avatarId = resolvedAvatar,
                                isCurrentUser = isMe,
                                canChallenge = isOnline && !isMe,
                                onChallengeClick = {
                                    dialogCategory = selectedCategory
                                    challengeTarget = entry
                                }
                            )
                        }
                    }

                    val target = challengeTarget
                    if (target != null) {
                        AlertDialog(
                            onDismissRequest = { challengeTarget = null },
                            title = { Text("Challenge ${target.displayName}") },
                            text = {
                                Column {
                                    Text(
                                        text = "Play your round first to set a target score on a shared board seed. Counts toward your 3 / 5 / 8 Challenge Tasks!",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Category",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        WordCategory.entries.forEach { cat ->
                                            val unlocked = cat.isUnlocked(
                                                localStats.challengesCount,
                                                localStats.unlockedCategories
                                            )
                                            FilterChip(
                                                selected = dialogCategory == cat,
                                                enabled = unlocked,
                                                onClick = { dialogCategory = cat },
                                                leadingIcon = if (!unlocked) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Lock,
                                                            contentDescription = "Locked",
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                } else null,
                                                label = { Text(cat.displayName, fontSize = 12.sp) }
                                            )
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            viewModel.startOutgoingChallenge(
                                                opponent = target,
                                                mode = GameMode.TIME_KILLER_45S,
                                                category = dialogCategory
                                            )
                                            challengeTarget = null
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary)
                                    ) {
                                        Text("45s Blitz")
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.startOutgoingChallenge(
                                                opponent = target,
                                                mode = GameMode.TIME_KILLER_2M,
                                                category = dialogCategory
                                            )
                                            challengeTarget = null
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CobaltSecondary)
                                    ) {
                                        Text("2 Min")
                                    }
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { challengeTarget = null }) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompletedChallengesStrip(
    challenges: List<DuelChallenge>,
    currentUid: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        challenges.forEach { c ->
            val iAmChallenger = c.challengerId == currentUid
            val myScore = if (iAmChallenger) c.challengerScore else c.opponentScore
            val oppScore = if (iAmChallenger) c.opponentScore else c.challengerScore
            val oppName = if (iAmChallenger) c.opponentName else c.challengerName
            val outcome = when {
                myScore > oppScore -> "WON"
                myScore < oppScore -> "LOST"
                else -> "TIE"
            }
            val badgeColor = when (outcome) {
                "WON" -> EmeraldTertiary
                "LOST" -> CoralPrimary
                else -> AmberGold
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "vs $oppName (${c.parsedCategory.displayName})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$myScore - $oppScore",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = badgeColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = outcome,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardChallengeTaskBanner(challengesCount: Int) {
    val nextTier = ChallengeTaskTier.entries.firstOrNull { challengesCount < it.targetChallenges }
    val progress = (challengesCount.toFloat() / 8f).coerceIn(0f, 1f)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, EmeraldTertiary.copy(alpha = 0.45f)),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_challenge_tasks_banner")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (nextTier == null) Icons.Rounded.CheckCircle else Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = if (nextTier == null) EmeraldTertiary else AmberGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (nextTier != null) {
                            val remaining = nextTier.targetChallenges - challengesCount
                            "Challenge $remaining more player(s): ${nextTier.rewardSummary}"
                        } else {
                            "All Challenge Tasks Complete (8/8)!"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$challengesCount/8",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = EmeraldTertiary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = EmeraldTertiary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun LeaderboardRow(
    rank: Int,
    entry: LeaderboardEntry,
    avatarId: String,
    isCurrentUser: Boolean,
    canChallenge: Boolean,
    onChallengeClick: () -> Unit
) {
    val rankColor = when (rank) {
        1 -> AmberGold
        2 -> Color(0xFF94A3B8)
        3 -> Color(0xFFD97706)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(
        color = if (isCurrentUser) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
        border = if (isCurrentUser) BorderStroke(1.5.dp, CobaltSecondary) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(rankColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$rank",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (rank <= 3) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            PlayerAvatar(
                avatarId = avatarId,
                contentDescription = "${entry.displayName} avatar",
                size = 42.dp,
                borderColor = if (rank == 1) AmberGold else CobaltSecondary.copy(alpha = 0.35f),
                borderWidth = if (rank == 1) 2.dp else 1.5.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isCurrentUser) "${entry.displayName} (You)" else entry.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val isMegaEntry = entry.mode == GameMode.MEGA_GRID.id
                Text(
                    text = if (isMegaEntry) {
                        "${entry.wordsFoundCount} words (Mega Grid) • ${entry.score} pts"
                    } else {
                        "${entry.wordsFoundCount} words • ${entry.score} pts"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isCurrentUser) {
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onChallengeClick,
                    enabled = canChallenge,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("challenge_button_${entry.userId}"),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = CoralPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Challenge", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Text(
                    text = if (entry.mode == GameMode.MEGA_GRID.id) "${entry.wordsFoundCount} words" else "${entry.score} pts",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = CoralPrimary
                )
            }
        }
    }
}
