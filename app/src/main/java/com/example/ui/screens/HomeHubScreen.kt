package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.model.CategoryRecord
import com.example.model.ChallengeTaskTier
import com.example.model.DuelChallenge
import com.example.model.DuelStatus
import com.example.model.GameMode
import com.example.model.LocalPlayerStats
import com.example.model.MEGA_MAX_DURATION_MINUTES
import com.example.model.MEGA_MIN_DURATION_MINUTES
import com.example.model.MegaCategoryRecord
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WordCategory
import com.example.model.formatMegaDurationShort
import com.example.model.formatMegaDurationWords
import com.example.model.megaGridSpecForDuration
import com.example.ui.components.PlayerAvatar
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CobaltSecondary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.IndigoViolet
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.WordRushViewModel

@Composable
fun HomeHubScreen(
    viewModel: WordRushViewModel,
    isSignedIn: Boolean,
    isRewardedAdReady: Boolean = false,
    onWatchCoinsAd: () -> Unit = {},
    onRequestSignInFromGuest: () -> Unit,
    onSignedOut: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val localStats by viewModel.localStats.collectAsStateWithLifecycle()
    val cloudProfile by viewModel.cloudProfile.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val selectedTimeKillerMode by viewModel.selectedTimeKillerMode.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedLeaderboardMode by viewModel.selectedLeaderboardMode.collectAsStateWithLifecycle()
    val duelChallenges by viewModel.duelChallenges.collectAsStateWithLifecycle()
    val categoryRecords by viewModel.categoryRecords.collectAsStateWithLifecycle()
    val megaRecords by viewModel.megaRecords.collectAsStateWithLifecycle()
    val megaGridDurationSeconds by viewModel.megaGridDurationSeconds.collectAsStateWithLifecycle()
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val musicEnabled by viewModel.musicEnabled.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()

    val uid = viewModel.currentUserId
    val incomingChallenge = if (isSignedIn && !uid.isNullOrBlank()) {
        duelChallenges.firstOrNull { it.opponentId == uid && it.parsedStatus == DuelStatus.PENDING }
    } else null
    val outgoingChallenge = if (isSignedIn && !uid.isNullOrBlank()) {
        duelChallenges.firstOrNull { it.challengerId == uid && it.parsedStatus == DuelStatus.PENDING }
    } else null

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(syncMessage) {
        val msg = syncMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSyncMessage()
        }
    }

    val navItems = listOf(
        Triple("Play", Icons.Rounded.SportsEsports, "nav_play"),
        Triple("Leaderboard", Icons.Rounded.Leaderboard, "nav_leaderboard"),
        Triple("Profile", Icons.Rounded.Person, "nav_profile")
    )

    var isSidePanelExpanded by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                LeftSidePanel(
                    navItems = navItems,
                    selectedTab = selectedTab,
                    expanded = isSidePanelExpanded || isWideScreen,
                    showCollapseToggle = !isWideScreen,
                    avatarId = localStats.avatarId,
                    isSignedIn = isSignedIn,
                    onToggleExpanded = { isSidePanelExpanded = !isSidePanelExpanded },
                    onSelectTab = { selectedTab = it },
                    onSignInClick = onRequestSignInFromGuest,
                    onHelpClick = { viewModel.replayWelcomeTutorial() }
                )

                VerticalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter)

                    Column(modifier = Modifier.fillMaxSize()) {
                        if (incomingChallenge != null) {
                            IncomingChallengeBanner(
                                challenge = incomingChallenge,
                                onPlayChallenge = { viewModel.playIncomingChallenge(incomingChallenge) },
                                onDecline = { viewModel.declineChallenge(incomingChallenge) }
                            )
                        } else if (outgoingChallenge != null) {
                            OutgoingChallengeWaitingBanner(
                                challenge = outgoingChallenge,
                                onCancel = { viewModel.cancelChallenge(outgoingChallenge) }
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (selectedTab) {
                                0 -> PlayHubTab(
                                    viewModel = viewModel,
                                    isOnline = isOnline,
                                    isSignedIn = isSignedIn,
                                    isRewardedAdReady = isRewardedAdReady,
                                    soundEnabled = soundEnabled,
                                    musicEnabled = musicEnabled,
                                    localStats = localStats,
                                    cloudProfile = cloudProfile,
                                    categoryRecords = categoryRecords,
                                    megaRecords = megaRecords,
                                    megaGridDurationSeconds = megaGridDurationSeconds,
                                    selectedMode = selectedTimeKillerMode,
                                    selectedCategory = selectedCategory,
                                    onWatchCoinsAd = onWatchCoinsAd,
                                    onOpenLeaderboardForChallenges = { selectedTab = 1 },
                                    modifier = contentModifier
                                )
                                1 -> LeaderboardTab(
                                    viewModel = viewModel,
                                    isOnline = isOnline,
                                    isSignedIn = isSignedIn,
                                    selectedMode = selectedLeaderboardMode,
                                    selectedCategory = selectedCategory,
                                    leaderboardState = leaderboardState,
                                    duelChallenges = duelChallenges,
                                    localStats = localStats,
                                    onRequestSignInFromGuest = onRequestSignInFromGuest,
                                    modifier = contentModifier
                                )
                                else -> ProfileTab(
                                    viewModel = viewModel,
                                    isOnline = isOnline,
                                    isSignedIn = isSignedIn,
                                    isRewardedAdReady = isRewardedAdReady,
                                    localStats = localStats,
                                    cloudProfile = cloudProfile,
                                    onWatchCoinsAd = onWatchCoinsAd,
                                    onOpenLeaderboardForChallenges = { selectedTab = 1 },
                                    onRequestSignInFromGuest = onRequestSignInFromGuest,
                                    onSignedOut = onSignedOut,
                                    modifier = contentModifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomingChallengeBanner(
    challenge: DuelChallenge,
    onPlayChallenge: () -> Unit,
    onDecline: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = CobaltSecondary),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("incoming_duel_banner")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = AmberGold,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${challenge.challengerName} challenged you!",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Target to beat: ${challenge.challengerScore} pts • ${challenge.parsedMode.shortLabel} • ${challenge.parsedCategory.displayName}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.92f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onPlayChallenge,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldTertiary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f).testTag("accept_duel_button")
                ) {
                    Text("Play Challenge", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onDecline,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.weight(1f).testTag("decline_duel_button")
                ) {
                    Text("Decline")
                }
            }
        }
    }
}

@Composable
private fun OutgoingChallengeWaitingBanner(
    challenge: DuelChallenge,
    onCancel: () -> Unit
) {
    Surface(
        color = AmberGold.copy(alpha = 0.16f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, AmberGold),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("outgoing_duel_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = CoralPrimary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Challenged ${challenge.opponentName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Your score: ${challenge.challengerScore} pts • ${challenge.parsedMode.shortLabel} (${challenge.parsedCategory.displayName})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onCancel) {
                Text("Cancel", color = CoralPrimary)
            }
        }
    }
}

@Composable
private fun PlayHubTab(
    viewModel: WordRushViewModel,
    isOnline: Boolean,
    isSignedIn: Boolean,
    isRewardedAdReady: Boolean,
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    localStats: LocalPlayerStats,
    cloudProfile: UiState<UserProfile?>,
    categoryRecords: Map<WordCategory, CategoryRecord>,
    megaRecords: Map<WordCategory, MegaCategoryRecord>,
    megaGridDurationSeconds: Int,
    selectedMode: GameMode,
    selectedCategory: WordCategory,
    onWatchCoinsAd: () -> Unit,
    onOpenLeaderboardForChallenges: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profileData = (cloudProfile as? UiState.Success)?.data
    val dailyStreak = maxOf(localStats.dailyStreak, (profileData?.dailyStreak ?: 0L).toInt())
    val lastDailyDone = profileData?.lastDailyDate ?: localStats.lastDailyDate
    val completedDailyToday = lastDailyDone == viewModel.todayDate

    val best45s = maxOf(localStats.bestScore45s, (profileData?.bestScore45s ?: 0L).toInt())
    val best2m = maxOf(localStats.bestScore2m, (profileData?.bestScore2m ?: 0L).toInt())
    val best5m = maxOf(localStats.bestScore5m, (profileData?.bestScore5m ?: 0L).toInt())
    val bestSolo = maxOf(localStats.bestScoreSolo, (profileData?.bestScoreSolo ?: 0L).toInt())
    val bestWordsMega = maxOf(localStats.bestWordsMega, (profileData?.bestWordsMega ?: 0L).toInt())
    val totalWords = maxOf(localStats.totalWordsFound, (profileData?.totalWordsFound ?: 0L).toInt())
    val totalScore = maxOf(localStats.totalScore, (profileData?.totalScore ?: 0L).toInt())
    val gamesPlayed = maxOf(localStats.gamesPlayed, (profileData?.gamesPlayed ?: 0L).toInt())
    val clearedInSelected = if (selectedCategory == WordCategory.ALL) {
        localStats.categoryClears.values.sum()
    } else {
        localStats.categoryClears[selectedCategory.id] ?: 0
    }

    var categoryToUnlock by remember { mutableStateOf<WordCategory?>(null) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        // Compact Header Row with Title, Sync Status, Coin Wallet, and Audio controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isOnline && isSignedIn) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = if (isOnline && isSignedIn) EmeraldTertiary else AmberGold,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when {
                            isOnline && isSignedIn -> "Online Synced"
                            isSignedIn -> "Offline • Queued"
                            else -> "Offline Mode"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = AmberGold.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, AmberGold),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onWatchCoinsAd() }
                        .testTag("home_coins_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = "Coins",
                            tint = AmberGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${localStats.coins}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                IconButton(
                    onClick = { viewModel.toggleMusic() },
                    modifier = Modifier.testTag("home_music_toggle")
                ) {
                    Icon(
                        imageVector = if (musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                        contentDescription = if (musicEnabled) "Mute background music" else "Enable background music",
                        tint = if (musicEnabled) EmeraldTertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { viewModel.toggleSound() },
                    modifier = Modifier.testTag("home_sound_toggle")
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = if (soundEnabled) "Mute sound effects and voice" else "Enable sound effects and voice",
                        tint = if (soundEnabled) CobaltSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Real-Time Category High Score Leaders Strip at top of Home
        CategoryHighScoreTopStrip(
            selectedCategory = selectedCategory,
            categoryRecords = categoryRecords,
            currentUserId = viewModel.currentUserId,
            onSelectCategory = { cat ->
                if (cat.isUnlocked(localStats.challengesCount, localStats.unlockedCategories)) {
                    viewModel.selectCategory(cat)
                } else {
                    categoryToUnlock = cat
                }
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Challenge Tasks (3 / 5 / 8 Players) & Coins Card
        ChallengeTasksHomeCard(
            challengesCount = localStats.challengesCount,
            coins = localStats.coins,
            isRewardedAdReady = isRewardedAdReady,
            onGoChallenge = onOpenLeaderboardForChallenges,
            onWatchCoinsAd = onWatchCoinsAd
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Daily Challenge Hero Card
        Card(
            shape = MaterialTheme.shapes.large,
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(CobaltSecondary, IndigoViolet)
                        )
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "DAILY • ${viewModel.todayDate}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }

                        Surface(
                            color = AmberGold.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = Color(0xFF1E1B18),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$dailyStreak Day Streak",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF1E1B18),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.daily_challenge_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (completedDailyToday) {
                                    "Completed today! Replay to beat your score."
                                } else {
                                    "Shared daily word search grid worldwide!"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }

                        ModeWordTilePreview(
                            word = "WORD",
                            accentColor = AmberGold,
                            badgeText = "DAILY",
                            darkSurface = true,
                            modifier = Modifier.testTag("daily_word_tile_preview")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = { viewModel.startNewGame(GameMode.DAILY_CHALLENGE) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("play_daily_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = CobaltSecondary
                        )
                    ) {
                        Icon(
                            imageVector = if (completedDailyToday) Icons.Rounded.CheckCircle else Icons.Rounded.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (completedDailyToday) "Replay Daily (2 Min)" else "Play Today's Challenge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Word Category Picker
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Category,
                contentDescription = null,
                tint = CobaltSecondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Word Category",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WordCategory.entries.forEach { cat ->
                val isUnlocked = cat.isUnlocked(localStats.challengesCount, localStats.unlockedCategories)
                val clears = localStats.categoryClears[cat.id] ?: 0
                val label = when {
                    !isUnlocked -> "${cat.displayName} (${cat.unlockCostCoins}🪙)"
                    cat != WordCategory.ALL && clears > 0 -> "${cat.displayName} ($clears)"
                    else -> cat.displayName
                }
                FilterChip(
                    selected = selectedCategory == cat && isUnlocked,
                    onClick = {
                        if (isUnlocked) {
                            viewModel.selectCategory(cat)
                        } else {
                            categoryToUnlock = cat
                        }
                    },
                    leadingIcon = if (!isUnlocked) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Locked",
                                tint = AmberGold,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    } else null,
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldTertiary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("category_chip_${cat.id}")
                )
            }
        }

        val pendingUnlock = categoryToUnlock
        if (pendingUnlock != null) {
            val canAfford = localStats.coins >= pendingUnlock.unlockCostCoins
            AlertDialog(
                onDismissRequest = { categoryToUnlock = null },
                title = { Text("Unlock ${pendingUnlock.displayName}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = pendingUnlock.description,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Surface(
                            color = CobaltSecondary.copy(alpha = 0.12f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Task Option: Challenge ${pendingUnlock.requiredChallenges} players on Leaderboard (${localStats.challengesCount}/${pendingUnlock.requiredChallenges})",
                                style = MaterialTheme.typography.labelLarge,
                                color = CobaltSecondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Surface(
                            color = AmberGold.copy(alpha = 0.16f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Coin Option: Unlock early for ${pendingUnlock.unlockCostCoins} coins (You have ${localStats.coins} coins)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    Column(horizontalAlignment = Alignment.End) {
                        Button(
                            onClick = {
                                viewModel.unlockCategoryWithCoins(pendingUnlock)
                                categoryToUnlock = null
                            },
                            enabled = canAfford,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldTertiary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("confirm_unlock_category_coins")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MonetizationOn,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Unlock (${pendingUnlock.unlockCostCoins} Coins)")
                        }
                        if (!canAfford) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    categoryToUnlock = null
                                    onWatchCoinsAd()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isRewardedAdReady) "Watch Ad (+50 Coins)" else "Ad (+50 Coins)")
                            }
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            categoryToUnlock = null
                            onOpenLeaderboardForChallenges()
                        }
                    ) {
                        Text("Go Challenge")
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Solo Category Mode (Unlimited Untimed Levels) Card
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, EmeraldTertiary.copy(alpha = 0.45f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeWordTilePreview(
                        word = soloPreviewWordForCategory(selectedCategory),
                        accentColor = EmeraldTertiary,
                        badgeText = "SOLO",
                        modifier = Modifier.testTag("solo_word_tile_preview")
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Solo Category Mode",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Unlimited levels • No timer",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = EmeraldTertiary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Best $bestSolo",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldTertiary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "${selectedCategory.description} • Cleared: $clearedInSelected",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { viewModel.startNewGame(GameMode.SOLO_CATEGORY, selectedCategory) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("start_solo_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldTertiary,
                        contentColor = Color.White
                    )
                ) {
                    Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Play Solo (${selectedCategory.displayName})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Mega Grid (8x8 to 12x12) Beat-the-Record Card with Minute-Only Time Slider
        MegaGridModeCard(
            selectedCategory = selectedCategory,
            megaDurationSeconds = megaGridDurationSeconds,
            bestWordsMega = bestWordsMega,
            megaRecords = megaRecords,
            currentUserId = viewModel.currentUserId,
            challengesCount = localStats.challengesCount,
            unlockedCategories = localStats.unlockedCategories,
            onMegaMinutesChange = viewModel::setMegaGridDurationMinutes,
            onSelectCategory = { cat ->
                if (cat.isUnlocked(localStats.challengesCount, localStats.unlockedCategories)) {
                    viewModel.selectCategory(cat)
                } else {
                    categoryToUnlock = cat
                }
            },
            onPlayMega = { cat -> viewModel.startNewGame(GameMode.MEGA_GRID, cat) }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Time Killer Mode Selector Card
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeWordTilePreview(
                        word = "RUSH",
                        accentColor = CoralPrimary,
                        badgeText = "2x",
                        modifier = Modifier.testTag("time_killer_word_tile_preview")
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.time_killer_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Timed hunt • ${selectedCategory.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val options = listOf(
                    Triple(GameMode.TIME_KILLER_45S, best45s, "mode_45s"),
                    Triple(GameMode.TIME_KILLER_2M, best2m, "mode_2m"),
                    Triple(GameMode.TIME_KILLER_5M, best5m, "mode_5m")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    options.forEach { (mode, best, tag) ->
                        val isSelected = selectedMode == mode
                        Surface(
                            color = if (isSelected) CoralPrimary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.medium,
                            border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { viewModel.selectTimeKillerMode(mode) }
                                .testTag(tag)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = mode.shortLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Best: $best",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { viewModel.startNewGame(selectedMode, selectedCategory) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("start_time_killer_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralPrimary,
                        contentColor = Color.White
                    )
                ) {
                    Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Start ${selectedMode.shortLabel}",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quick Stats Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiniStatCard(
                title = "Total Score",
                value = "$totalScore",
                accent = CoralPrimary,
                modifier = Modifier.weight(1f)
            )
            MiniStatCard(
                title = "Words",
                value = "$totalWords",
                accent = CobaltSecondary,
                modifier = Modifier.weight(1f)
            )
            MiniStatCard(
                title = "Games",
                value = "$gamesPlayed",
                accent = EmeraldTertiary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ChallengeTasksHomeCard(
    challengesCount: Int,
    coins: Int,
    isRewardedAdReady: Boolean,
    onGoChallenge: () -> Unit,
    onWatchCoinsAd: () -> Unit
) {
    val nextTier = ChallengeTaskTier.entries.firstOrNull { challengesCount < it.targetChallenges }
    val targetTotal = ChallengeTaskTier.TIER_8.targetChallenges
    val progress = (challengesCount.toFloat() / targetTotal.toFloat()).coerceIn(0f, 1f)

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, CobaltSecondary.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_challenge_tasks_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = CobaltSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (nextTier != null) {
                            "Tasks: Challenge Players ($challengesCount/${nextTier.targetChallenges})"
                        } else {
                            "All Challenge Tasks Cleared ($challengesCount/8)!"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "$coins 🪙",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = CoralPrimary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = EmeraldTertiary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ChallengeTaskTier.entries.forEach { tier ->
                    val done = challengesCount >= tier.targetChallenges
                    Surface(
                        color = if (done) EmeraldTertiary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        border = if (done) BorderStroke(1.dp, EmeraldTertiary) else null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (done) "${tier.targetChallenges} ✓" else "${tier.targetChallenges} Players",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (done) EmeraldTertiary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = tier.unlockedCategories.joinToString("/") { it.displayName.take(4) },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onGoChallenge,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("home_go_challenge_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = CoralPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Challenge Players", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Button(
                    onClick = onWatchCoinsAd,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = Color(0xFF1E1B18)
                    ),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("home_watch_ad_coins_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isRewardedAdReady) "+50 Coins Ad" else "Earn +50 Coins",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryHighScoreTopStrip(
    selectedCategory: WordCategory,
    categoryRecords: Map<WordCategory, CategoryRecord>,
    currentUserId: String?,
    onSelectCategory: (WordCategory) -> Unit
) {
    val selectedRecord = categoryRecords[selectedCategory]
    val activeRecords = WordCategory.entries.mapNotNull { category ->
        categoryRecords[category]?.takeIf { it.highScore > 0L }?.let { category to it }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f)),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_category_records_banner")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        tint = AmberGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    if (selectedRecord != null && selectedRecord.highScore > 0L) {
                        val isYou = !currentUserId.isNullOrBlank() && selectedRecord.holderUid == currentUserId
                        val name = if (isYou) "${selectedRecord.holderName} (You)" else selectedRecord.holderName
                        Text(
                            text = "${selectedCategory.displayName} High: $name",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "${selectedCategory.displayName} High Score: Open",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = if (selectedRecord != null && selectedRecord.highScore > 0L) {
                        AmberGold.copy(alpha = 0.22f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (selectedRecord != null && selectedRecord.highScore > 0L) {
                            "${selectedRecord.highScore} pts"
                        } else {
                            "LIVE"
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (selectedRecord != null && selectedRecord.highScore > 0L) {
                            CoralPrimary
                        } else {
                            EmeraldTertiary
                        },
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            if (activeRecords.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeRecords.forEach { (cat, record) ->
                        val isSelected = cat == selectedCategory
                        val isYou = !currentUserId.isNullOrBlank() && record.holderUid == currentUserId
                        Surface(
                            color = if (isSelected) CobaltSecondary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectCategory(cat) }
                        ) {
                            Text(
                                text = "${cat.displayName}: ${if (isYou) "You" else record.holderName.substringBefore(" ")} • ${record.highScore}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MiniStatCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = accent,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MegaGridModeCard(
    selectedCategory: WordCategory,
    megaDurationSeconds: Int,
    bestWordsMega: Int,
    megaRecords: Map<WordCategory, MegaCategoryRecord>,
    currentUserId: String?,
    challengesCount: Int,
    unlockedCategories: Set<String>,
    onMegaMinutesChange: (Int) -> Unit,
    onSelectCategory: (WordCategory) -> Unit,
    onPlayMega: (WordCategory) -> Unit
) {
    val selectedRecord = megaRecords[selectedCategory]
    val activeMegaRecords = WordCategory.entries.mapNotNull { cat ->
        megaRecords[cat]?.takeIf { it.wordsFound > 0L }?.let { cat to it }
    }
    val gridSpec = megaGridSpecForDuration(megaDurationSeconds)
    val gridLabel = "${gridSpec.gridSize}×${gridSpec.gridSize}"

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, IndigoViolet.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mega_grid_mode_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModeWordTilePreview(
                    word = "MEGA",
                    accentColor = IndigoViolet,
                    badgeText = "⚡",
                    modifier = Modifier.testTag("mega_word_tile_preview")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mega Grid ($gridLabel)",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$gridLabel cascade • ${gridSpec.targetWordCount} words",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = IndigoViolet.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (bestWordsMega > 0) "Best ${bestWordsMega}w" else gridLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = IndigoViolet,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Minute-Only Timer Slider (1m - 4m) with Auto-Adjusting Live Grid Preview (8x8 to 12x12)
            Surface(
                color = IndigoViolet.copy(alpha = 0.08f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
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
                            MegaGridLivePreview(
                                gridSize = gridSpec.gridSize,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("mega_grid_live_preview")
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = null,
                                        tint = IndigoViolet,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Timer & Grid Size",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "$gridLabel Grid • ${gridSpec.targetWordCount} words",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CobaltSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("mega_grid_size_label")
                                )
                            }
                        }

                        Surface(
                            color = IndigoViolet,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = formatMegaDurationWords(gridSpec.durationSeconds),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.White,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("mega_timer_value_label")
                            )
                        }
                    }

                    Slider(
                        value = gridSpec.minutes.toFloat(),
                        onValueChange = { raw ->
                            onMegaMinutesChange(kotlin.math.round(raw).toInt())
                        },
                        valueRange = MEGA_MIN_DURATION_MINUTES.toFloat()..MEGA_MAX_DURATION_MINUTES.toFloat(),
                        steps = 2, // Minute-only stops: 1, 2, 3, 4 minutes
                        colors = SliderDefaults.colors(
                            thumbColor = IndigoViolet,
                            activeTrackColor = IndigoViolet,
                            inactiveTrackColor = IndigoViolet.copy(alpha = 0.24f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mega_timer_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        (MEGA_MIN_DURATION_MINUTES..MEGA_MAX_DURATION_MINUTES).forEach { minute ->
                            val tickSpec = megaGridSpecForDuration(minute * 60)
                            val selectedTick = gridSpec.minutes == minute
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onMegaMinutesChange(minute) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${minute}m",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = if (selectedTick) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selectedTick) IndigoViolet else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${tickSpec.gridSize}×${tickSpec.gridSize}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = if (selectedTick) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedTick) CobaltSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Record banner matching: "Player name" found X words in <duration> in Science Category
            Surface(
                color = if (selectedRecord != null && selectedRecord.wordsFound > 0L) {
                    AmberGold.copy(alpha = 0.18f)
                } else {
                    IndigoViolet.copy(alpha = 0.08f)
                },
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selectedRecord != null && selectedRecord.wordsFound > 0L) {
                        AmberGold.copy(alpha = 0.7f)
                    } else {
                        IndigoViolet.copy(alpha = 0.25f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mega_grid_record_callout")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (selectedRecord != null && selectedRecord.wordsFound > 0L) {
                        val isYou = !currentUserId.isNullOrBlank() && selectedRecord.holderUid == currentUserId
                        val displayHolder = if (isYou) "${selectedRecord.holderName} (You)" else selectedRecord.holderName
                        val recDurationText = formatMegaDurationWords(selectedRecord.durationSeconds.toInt())
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "\"$displayHolder\" found ${selectedRecord.wordsFound} words in $recDurationText in ${selectedCategory.displayName} Category",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isYou) {
                                    "You hold this record (${selectedRecord.score} pts) — push it higher!"
                                } else {
                                    "Play and beat the record! (${selectedRecord.score} pts)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = CobaltSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Text(
                            text = "No Mega Grid record yet in ${selectedCategory.displayName} Category — play and set the record!",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (activeMegaRecords.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeMegaRecords.forEach { (cat, rec) ->
                        val isSelected = cat == selectedCategory
                        val unlocked = cat.isUnlocked(challengesCount, unlockedCategories)
                        Surface(
                            color = if (isSelected) IndigoViolet else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectCategory(cat) }
                        ) {
                            Text(
                                text = "${cat.displayName}: ${rec.holderName.substringBefore(" ")} (${rec.wordsFound}w/${formatMegaDurationShort(rec.durationSeconds.toInt())})${if (!unlocked) " 🔒" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val durationChip = formatMegaDurationShort(gridSpec.durationSeconds)
            Button(
                onClick = { onPlayMega(selectedCategory) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("start_mega_grid_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = IndigoViolet,
                    contentColor = Color.White
                )
            ) {
                Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (selectedRecord != null && selectedRecord.wordsFound > 0L) {
                        "Beat ${selectedRecord.wordsFound} Words ($gridLabel • $durationChip • ${selectedCategory.displayName})"
                    } else {
                        "Play Mega $gridLabel ($durationChip • ${selectedCategory.displayName})"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MegaGridLivePreview(
    gridSize: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, IndigoViolet.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val count = gridSize.coerceIn(8, 12)
            val gap = 1.dp.toPx()
            val cellSize = ((minOf(size.width, size.height) - gap * (count - 1)) / count)
                .coerceAtLeast(1f)
            val corner = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            for (r in 0 until count) {
                for (c in 0 until count) {
                    val isHighlightDiagonal = r == c && r in 1 until (count - 1)
                    drawRoundRect(
                        color = if (isHighlightDiagonal) {
                            EmeraldTertiary.copy(alpha = 0.85f)
                        } else {
                            IndigoViolet.copy(alpha = 0.24f)
                        },
                        topLeft = Offset(c * (cellSize + gap), r * (cellSize + gap)),
                        size = Size(cellSize, cellSize),
                        cornerRadius = corner
                    )
                }
            }
        }
    }
}

@Composable
private fun LeftSidePanel(
    navItems: List<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, String>>,
    selectedTab: Int,
    expanded: Boolean,
    showCollapseToggle: Boolean,
    avatarId: String,
    isSignedIn: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onSignInClick: () -> Unit,
    onHelpClick: () -> Unit
) {
    val panelWidth by animateDpAsState(
        targetValue = if (expanded) 168.dp else 72.dp,
        animationSpec = tween(durationMillis = 200),
        label = "leftPanelWidth"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .width(panelWidth)
            .fillMaxHeight()
            .testTag("left_side_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally
        ) {
            if (showCollapseToggle) {
                IconButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("left_panel_toggle")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
                        contentDescription = if (expanded) "Collapse side menu" else "Expand side menu",
                        tint = CobaltSecondary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Profile avatar shortcut
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTab(2) }
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .testTag("home_avatar_button")
            ) {
                PlayerAvatar(
                    avatarId = avatarId,
                    contentDescription = "Open Profile",
                    size = 38.dp,
                    borderColor = CobaltSecondary.copy(alpha = 0.5f),
                    borderWidth = 1.5.dp
                )
                if (expanded) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isSignedIn) "Synced" else "Guest",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(12.dp))

            // Primary 3 navigation items moved from bottom bar to Left Side Panel
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally
            ) {
                navItems.forEachIndexed { index, (label, icon, tag) ->
                    val selected = selectedTab == index
                    val activeColor = when (index) {
                        0 -> CoralPrimary
                        1 -> CobaltSecondary
                        else -> IndigoViolet
                    }
                    Surface(
                        color = if (selected) activeColor.copy(alpha = 0.16f) else Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                        border = if (selected) BorderStroke(1.dp, activeColor.copy(alpha = 0.45f)) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTab(index) }
                            .minimumInteractiveComponentSize()
                            .testTag(tag)
                    ) {
                        if (expanded) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) activeColor else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (label == "Leaderboard") "Ranks" else label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            if (!isSignedIn) {
                Surface(
                    color = CobaltSecondary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSignInClick() }
                        .minimumInteractiveComponentSize()
                        .testTag("left_panel_signin_button")
                ) {
                    if (expanded) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Login,
                                contentDescription = "Sign in with Google",
                                tint = CobaltSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sign In",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = CobaltSecondary,
                                maxLines = 1
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Login,
                                contentDescription = "Sign in with Google",
                                tint = CobaltSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Sign In",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = CobaltSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onHelpClick() }
                    .minimumInteractiveComponentSize()
                    .testTag("left_panel_help_button")
            ) {
                if (expanded) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = "How to Play",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "How to Play",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = "How to Play",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Guide",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun soloPreviewWordForCategory(category: WordCategory): String = when (category) {
    WordCategory.ANIMALS -> "LION"
    WordCategory.GEOGRAPHY -> "PEAK"
    WordCategory.FOOD -> "CAKE"
    WordCategory.SPACE -> "STAR"
    WordCategory.MUSIC -> "JAZZ"
    WordCategory.SPORTS -> "GOAL"
    WordCategory.SCIENCE -> "ATOM"
    WordCategory.BIOLOGY -> "CELL"
    WordCategory.CHEMISTRY -> "GOLD"
    WordCategory.MATH -> "MATH"
    WordCategory.POLITICS -> "VOTE"
    WordCategory.HISTORY -> "KING"
    WordCategory.ALL -> "SOLO"
}

@Composable
private fun ModeWordTilePreview(
    word: String,
    accentColor: Color,
    badgeText: String,
    darkSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    val clean = word.uppercase().take(4).padEnd(4, 'S')
    val fillerRows = listOf(
        listOf('A', 'T', 'E', 'M'),
        clean.toList(),
        listOf('N', 'P', 'X', 'L'),
        listOf('C', 'B', 'K', 'Z')
    )
    Surface(
        color = if (darkSurface) Color.White.copy(alpha = 0.16f) else accentColor.copy(alpha = 0.10f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (darkSurface) Color.White.copy(alpha = 0.35f) else accentColor.copy(alpha = 0.45f)
        ),
        modifier = modifier.size(72.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                fillerRows.forEachIndexed { r, rowChars ->
                    val isWordRow = r == 1
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        rowChars.forEachIndexed { c, ch ->
                            val isPowerCorner = r == 0 && c == 3
                            val tileBg = when {
                                isWordRow -> accentColor
                                isPowerCorner -> AmberGold.copy(alpha = 0.85f)
                                darkSurface -> Color.White.copy(alpha = 0.88f)
                                else -> Color.White
                            }
                            Surface(
                                color = tileBg,
                                shape = RoundedCornerShape(3.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = ch.toString(),
                                        fontFamily = FredokaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.sp,
                                        lineHeight = 9.sp,
                                        color = if (isWordRow) Color.White else Color(0xFF131B2E)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                color = if (darkSurface) Color.White else accentColor,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.align(Alignment.BottomEnd)
            ) {
                Text(
                    text = badgeText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    color = if (darkSurface) IndigoViolet else Color.White,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                )
            }
        }
    }
}
