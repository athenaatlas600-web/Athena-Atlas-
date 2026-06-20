package com.example.ui.views

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.StatFs
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.PlaylistEntity
import com.example.data.database.SongEntity
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ShadowMusicScreen(
    viewModel: ShadowMusicViewModel,
    onPermissionRequired: () -> Unit
) {
    val context = LocalContext.current

    // Observe State flows from ViewModel
    val allSongs by viewModel.allSongs.collectAsState()
    val summonedSongs by viewModel.summonedSongs.collectAsState()
    val favoriteSongs by viewModel.favoriteSongs.collectAsState()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsState()
    val mostPlayed by viewModel.mostPlayed.collectAsState()
    val playlists by viewModel.allPlaylists.collectAsState()

    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val currentPosition by viewModel.currentPosition.collectAsState()
    val songDuration by viewModel.songDuration.collectAsState()
    val shuffleMode by viewModel.shuffleMode.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()

    val activeEqPreset by viewModel.activeEqPreset.collectAsState()
    val bassStrength by viewModel.bassStrength.collectAsState()
    val virtStrength by viewModel.virtStrength.collectAsState()
    val activeReverb by viewModel.activeReverb.collectAsState()
    val eqBandLevels by viewModel.eqBandLevels.collectAsState()
    val sleepMinutesLeft by viewModel.sleepMinutesLeft.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val filteredSongs by viewModel.filteredSongs.collectAsState()

    val rpgNotification by viewModel.notification.collectAsState()
    val selectPlaylistOverlay by viewModel.selectPlaylistOverlay.collectAsState()
    val activeTab by viewModel.activeTab.collectAsState()

    // Dialog state controllers
    var showSummonGate by remember { mutableStateOf(false) }
    var showPlaylistCreator by remember { mutableStateOf(false) }
    var showLyricsDialog by remember { mutableStateOf(false) }
    var showSleepTimerSelector by remember { mutableStateOf(false) }

    // Live Clock values
    var liveTime by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            liveTime = sdf.format(Date())
            delay(1000)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Subtle futuristic cosmic ambient grid/noise backline
        AmbientBackgroundGlow()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            // Screen Header Section (Dimensional HUD Panel)
            SystemHudHeader(
                timeString = liveTime,
                batteryString = "${getBatteryPercent(context)}%",
                storageString = getPhysicalStorage(context),
                songsCount = allSongs.size,
                playlistsCount = playlists.size,
                shadowRank = "SSS",
                level = 100
            )

            // Dynamic EXP Bar
            SystemXpBar(allSongs.size)

            Spacer(modifier = Modifier.height(10.dp))

            // Sub-Panel Tab Navigation Row
            TabNavigationRow(
                activeTab = viewModel.activeTab,
                onSelected = { viewModel.activeTab.value = it }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Dashboard Content Area (changes reactively to Tab State)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (activeTab) {
                    "status" -> StatusTabPane(
                        triggeredNotification = { title, desc, rank -> viewModel.triggerNotification(title, desc, rank) },
                        summonedSongsCount = summonedSongs.size,
                        onOpenSummonGate = { showSummonGate = true },
                        onScanMedia = { viewModel.scanDeviceMusic(context) },
                        recentSongsList = recentlyPlayed,
                        mostPlayedList = mostPlayed,
                        onClickSong = { song -> viewModel.playSong(song, recentlyPlayed) },
                        onToggleFav = { song -> viewModel.toggleFavorite(song) },
                        currentPlayingTrack = currentSong,
                        onOpenLyrics = { if (currentSong != null) showLyricsDialog = true },
                        onOpenSleepTimer = { showSleepTimerSelector = true },
                        sleepMinsLeft = sleepMinutesLeft,
                        onCancelSleep = { viewModel.stopSleepTimer() }
                    )

                    "songs" -> SongsTabPane(
                        songsList = filteredSongs,
                        query = searchQuery,
                        onSearch = { viewModel.searchSongs(it) },
                        onClickSong = { song -> viewModel.playSong(song, filteredSongs) },
                        onToggleFav = { song -> viewModel.toggleFavorite(song) },
                        onDeleteSong = { song -> viewModel.deleteSong(song.path) },
                        onAddToPlaylist = { song -> viewModel.selectPlaylistOverlay.value = song }
                    )

                    "playlists" -> PlaylistsTabPane(
                        playlistsList = playlists,
                        onOpenCreator = { showPlaylistCreator = true },
                        onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                        onRemoveFromPlaylist = { songPath, pl -> viewModel.removeSongFromPlaylist(songPath, pl) },
                        onPlayPlaylist = { p ->
                            val sList = allSongs.filter { p.songPaths.split(";").contains(it.path) }
                            if (sList.isNotEmpty()) {
                                viewModel.playSong(sList[0], sList)
                            } else {
                                viewModel.triggerNotification("SUMMON EMPTY", "Dimensional portal lacks soldiers.", "E")
                            }
                        }
                    )

                    "favorites" -> FavoritesTabPane(
                        favoritesList = favoriteSongs,
                        onClickSong = { song -> viewModel.playSong(song, favoriteSongs) },
                        onToggleFav = { song -> viewModel.toggleFavorite(song) },
                        onAddToPlaylist = { song -> viewModel.selectPlaylistOverlay.value = song }
                    )

                    "fx" -> AudioFxTabPane(
                        activePreset = activeEqPreset,
                        onPresetSelected = { viewModel.setEqPreset(it) },
                        bassStrength = bassStrength,
                        onBassChanged = { viewModel.setBassBoost(it) },
                        virtStrength = virtStrength,
                        onVirtChanged = { viewModel.setVirtualizer(it) },
                        activeReverb = activeReverb,
                        onReverbSelected = { viewModel.setReverb(it) },
                        bandLevels = eqBandLevels,
                        onBandLevelChanged = { index, level -> viewModel.setBandGain(index, level) }
                    )
                }
            }

            // Bottom Player Area Deck (Floating Cyber Console)
            BottomPlaybackDeck(
                currentTrack = currentSong,
                isPlaying = isPlaying,
                currentPos = currentPosition,
                duration = songDuration,
                shuffleActive = shuffleMode,
                repeatActive = repeatMode,
                onPlayPause = { viewModel.togglePlayPause() },
                onSkipNext = { viewModel.next() },
                onSkipPrev = { viewModel.previous() },
                onToggleShuffle = { viewModel.setShuffle(!shuffleMode) },
                onToggleRepeat = { viewModel.setRepeat(!repeatMode) },
                onSeek = { viewModel.seekTo(it) },
                onToggleFavorite = { s -> viewModel.toggleFavorite(s) }
            )
        }

        // Overlay & Dialog Systems (translucent floating panels)

        // Quest Popup System Notifications overlay
        AnimatedVisibility(
            visible = rpgNotification != null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp, start = 14.dp, end = 14.dp)
        ) {
            rpgNotification?.let {
                SystemNotificationCard(notification = it)
            }
        }

        // Playlist Selector Overlay modal
        if (selectPlaylistOverlay != null) {
            PlaylistChooserOverlay(
                playlists = playlists,
                onSelected = { pl ->
                    selectPlaylistOverlay?.let { song ->
                        viewModel.addSongToPlaylist(song, pl)
                    }
                    viewModel.selectPlaylistOverlay.value = null
                },
                onDismiss = { viewModel.selectPlaylistOverlay.value = null }
            )
        }

        // Summoning Gate Panel overlay
        if (showSummonGate) {
            SummonGateOverlay(
                onDismiss = { showSummonGate = false },
                onSummon = { name, style, rank ->
                    viewModel.summonShadow(name, style, rank)
                    showSummonGate = false
                }
            )
        }

        // Create Playlist Dialog overlay
        if (showPlaylistCreator) {
            PlaylistCreatorOverlay(
                onDismiss = { showPlaylistCreator = false },
                onConfirm = { name, desc ->
                    viewModel.createPlaylist(name, desc)
                    showPlaylistCreator = false
                }
            )
        }

        // Lyrics Editor overlay
        if (showLyricsDialog && currentSong != null) {
            LyricsOverlay(
                song = currentSong!!,
                onDismiss = { showLyricsDialog = false },
                onSave = { txt ->
                    viewModel.saveSongLyrics(currentSong!!.path, txt)
                    showLyricsDialog = false
                }
            )
        }

        // Sleep Timer Select dialogue overlay
        if (showSleepTimerSelector) {
            SleepTimerOverlay(
                onDismiss = { showSleepTimerSelector = false },
                onConfirm = { mins ->
                    viewModel.startSleepTimer(mins)
                    showSleepTimerSelector = false
                }
            )
        }
    }
}

// ======================== SUB COMPOSABLES ========================

@Composable
fun AmbientBackgroundGlow() {
    val infiniteTransition = rememberInfiniteTransition(label = "Backdrop pulse")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Pulse alpha"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2, size.height / 2)
        // High-tech circular dynamic gradient halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(MysticIndigo, Color.Transparent),
                center = center,
                radius = size.width * 0.8f
            ),
            alpha = alphaAnim,
            center = center,
            radius = size.width * 0.8f
        )
    }
}

@Composable
fun SystemHudHeader(
    timeString: String,
    batteryString: String,
    storageString: String,
    songsCount: Int,
    playlistsCount: Int,
    shadowRank: String,
    level: Int
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("system_hud_header")
            .padding(vertical = 12.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianGray.copy(alpha = 0.8f)),
        border = BorderStroke(1.dp, HunterCyan.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // System Name title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "◆ SHADOW MONARCH MUSIC SYSTEM ◆",
                    color = HunterCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "SYSTEM ACTIVE",
                    color = HunterCyan,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .background(HunterCyan.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Main Stats grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "LEVEL: $level", color = SystemWhite, fontSize = 21.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Text(text = "RANK: $shadowRank-Class Hunter", color = QuestGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(text = "$songsCount", color = HunterCyan, fontSize = 21.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Text(text = "Legion Size", color = SystemWhite.copy(alpha = 0.6f), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(text = "$playlistsCount", color = PlasmaBlue, fontSize = 21.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Text(text = "Portal Gates", color = SystemWhite.copy(alpha = 0.6f), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            Divider(modifier = Modifier.padding(vertical = 10.dp), color = HunterCyan.copy(alpha = 0.15f))

            // Device details bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(imageVector = Icons.Default.AccessTime, contentDescription = "Clock", tint = HunterCyan, modifier = Modifier.size(13.dp))
                    Text(text = timeString, color = SystemWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(imageVector = Icons.Default.BatteryChargingFull, contentDescription = "Battery", tint = HunterCyan, modifier = Modifier.size(13.dp))
                    Text(text = batteryString, color = SystemWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(imageVector = Icons.Default.Storage, contentDescription = "Storage", tint = HunterCyan, modifier = Modifier.size(13.dp))
                    Text(text = storageString, color = SystemWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
fun SystemXpBar(songsCount: Int) {
    // XP math: let's pretend leveling up is based on songs collected! 100 songs for 100%
    val percentage = (songsCount / 50f).coerceIn(0.01f, 1f)
    val infiniteTransition = rememberInfiniteTransition(label = "XP glow effect")
    val sweepGlow by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Glow shift"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(text = "SYSTEM SYNCHRONIZATION EXP", color = SystemWhite.copy(alpha = 0.6f), fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            Text(text = "${(percentage * 100).toInt()}% READY", color = HunterCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(Color.Black, RoundedCornerShape(3.dp))
                .border(0.5.dp, HunterCyan.copy(alpha = 0.25f), RoundedCornerShape(3.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(percentage)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MysticIndigo,
                                HunterCyan.copy(alpha = sweepGlow)
                            )
                        ),
                        RoundedCornerShape(3.dp)
                    )
            )
        }
    }
}

@Composable
fun TabNavigationRow(activeTab: StateFlow<String>, onSelected: (String) -> Unit) {
    val selected by activeTab.collectAsState()
    val tabs = listOf(
        "status" to "STATUS",
        "songs" to "LEGION",
        "playlists" to "PORTALS",
        "favorites" to "SEALED",
        "fx" to "SKILLS"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tabs.forEach { (route, label) ->
            val isCurrent = selected == route
            val borderGlow = if (isCurrent) BorderStroke(1.dp, HunterCyan) else BorderStroke(0.5.dp, HunterCyan.copy(alpha = 0.2f))
            val backColor = if (isCurrent) HunterCyan.copy(alpha = 0.15f) else ObsidianGray.copy(alpha = 0.6f)
            val textColor = if (isCurrent) HunterCyan else SystemWhite.copy(alpha = 0.6f)

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .border(borderGlow, RoundedCornerShape(8.dp))
                    .background(backColor)
                    .clickable { onSelected(route) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

// ======================== TABS IMPLEMENTATION ========================

@Composable
fun StatusTabPane(
    triggeredNotification: (String, String, String) -> Unit,
    summonedSongsCount: Int,
    onOpenSummonGate: () -> Unit,
    onScanMedia: () -> Unit,
    recentSongsList: List<SongEntity>,
    mostPlayedList: List<SongEntity>,
    onClickSong: (SongEntity) -> Unit,
    onToggleFav: (SongEntity) -> Unit,
    currentPlayingTrack: SongEntity?,
    onOpenLyrics: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    sleepMinsLeft: Int,
    onCancelSleep: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("status_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        // Quest Commands Board
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = ObsidianGray.copy(alpha = 0.6f)),
                border = BorderStroke(0.5.dp, HunterCyan.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "📜 SYSTEM ACTIVE QUESTS",
                        color = HunterCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    QuestRowItem(
                        questName = "Gate Summoning: Conjure Shadow Soldiers",
                        questReward = "+1 Programmatic Song Wavefile",
                        buttonText = "SUMMON GATE",
                        onClick = onOpenSummonGate,
                        buttonTag = "summon_gate_button"
                    )

                    Divider(modifier = Modifier.padding(vertical = 8.dp), color = HunterCyan.copy(alpha = 0.1f))

                    QuestRowItem(
                        questName = "Dungeon Scanning: Search Local Dimensional Data",
                        questReward = "+Index On-Device Files",
                        buttonText = "SCAN DUNGEON",
                        onClick = onScanMedia,
                        buttonTag = "scan_dungeon_button"
                    )
                }
            }
        }

        // Active Buffs Utilities Panel (Lyrics & Sleeper)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Sleep Timer Status
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = ObsidianGray.copy(alpha = 0.6f)),
                    border = BorderStroke(0.5.dp, HunterCyan.copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "⏳ SLEEP GATE", color = SystemWhite.copy(alpha = 0.7f), fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        if (sleepMinsLeft > 0) {
                            Text(text = "$sleepMinsLeft MIN LEFT", color = AlertRed, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = onCancelSleep,
                                colors = ButtonDefaults.buttonColors(containerColor = AlertRed.copy(alpha = 0.2f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(24.dp)
                            ) {
                                Text(text = "DISMISS", color = AlertRed, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                            }
                        } else {
                            Text(text = "INACTIVE", color = SystemWhite.copy(alpha = 0.4f), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = onOpenSleepTimer,
                                colors = ButtonDefaults.buttonColors(containerColor = HunterCyan.copy(alpha = 0.15f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(24.dp)
                            ) {
                                Text(text = "ARM GATE", color = HunterCyan, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }

                // Active Lyrics panel
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = ObsidianGray.copy(alpha = 0.6f)),
                    border = BorderStroke(0.5.dp, HunterCyan.copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "📝 LYRICS SPELL", color = SystemWhite.copy(alpha = 0.7f), fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        if (currentPlayingTrack != null) {
                            Text(
                                text = if (currentPlayingTrack.lyrics != null) "SET" else "UNTRANSCRIBED",
                                color = if (currentPlayingTrack.lyrics != null) QuestGold else SystemWhite.copy(alpha = 0.4f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = onOpenLyrics,
                                colors = ButtonDefaults.buttonColors(containerColor = PlasmaBlue.copy(alpha = 0.15f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(24.dp)
                            ) {
                                Text(text = "TRANSCRIBE", color = PlasmaBlue, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                            }
                        } else {
                            Text(text = "NO ACTIVE TRACK", color = SystemWhite.copy(alpha = 0.3f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                    }
                }
            }
        }

        // Recently Played list header
        item {
            SubHeaderBar("RECENT DIMENSIONAL RECALLS (Recently Played)")
        }

        if (recentSongsList.isEmpty()) {
            item {
                EmptyStateCard("Portal history empty. Command soldiers to initiate telemetry logs.")
            }
        } else {
            items(recentSongsList.take(5)) { song ->
                SongRowItem(song = song, currentPlaying = currentPlayingTrack, onClick = { onClickSong(song) }, onToggleFav = { onToggleFav(song) })
            }
        }

        // Most Played list header
        item {
            SubHeaderBar("LEGION CORES ACQUIRED (Most Played)")
        }

        if (mostPlayedList.isEmpty()) {
            item {
                EmptyStateCard("Awaiting conquest. Play sound loops to accumulate stats.")
            }
        } else {
            items(mostPlayedList.take(5)) { song ->
                SongRowItem(song = song, currentPlaying = currentPlayingTrack, onClick = { onClickSong(song) }, onToggleFav = { onToggleFav(song) })
            }
        }
    }
}

@Composable
fun QuestRowItem(
    questName: String,
    questReward: String,
    buttonText: String,
    onClick: () -> Unit,
    buttonTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = questName, color = SystemWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
            Text(text = "REWARD: $questReward", color = QuestGold, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Button(
            onClick = onClick,
            modifier = Modifier
                .height(34.dp)
                .testTag(buttonTag),
            colors = ButtonDefaults.buttonColors(containerColor = HunterCyan.copy(alpha = 0.2f)),
            border = BorderStroke(1.dp, HunterCyan)
        ) {
            Text(text = buttonText, color = HunterCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun SongsTabPane(
    songsList: List<SongEntity>,
    query: String,
    onSearch: (String) -> Unit,
    onClickSong: (SongEntity) -> Unit,
    onToggleFav: (SongEntity) -> Unit,
    onDeleteSong: (SongEntity) -> Unit,
    onAddToPlaylist: (SongEntity) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("songs_pane")
    ) {
        // Search bar
        OutlinedTextField(
            value = query,
            onValueChange = onSearch,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("search_field"),
            placeholder = { Text(text = "Search dynamic song index...", color = SystemWhite.copy(alpha = 0.4f), fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
            textStyle = LocalTextStyle.current.copy(color = SystemWhite, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = HunterCyan,
                unfocusedBorderColor = HunterCyan.copy(alpha = 0.25f),
                focusedContainerColor = ObsidianGray.copy(alpha = 0.8f),
                unfocusedContainerColor = ObsidianGray.copy(alpha = 0.4f)
            ),
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onSearch("") }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Clear Search", tint = HunterCyan)
                    }
                } else {
                    Icon(imageVector = Icons.Default.Search, contentDescription = "Search", tint = HunterCyan.copy(alpha = 0.5f))
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            if (songsList.isEmpty()) {
                item {
                    EmptyStateCard("Portal scanned complete. 0 shadows match the filters.")
                }
            } else {
                items(songsList) { song ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        SongRowItem(
                            song = song,
                            currentPlaying = null, // styling handles active state
                            onClick = { onClickSong(song) },
                            onToggleFav = { onToggleFav(song) },
                            actionIcon = {
                                Row {
                                    IconButton(onClick = { onAddToPlaylist(song) }) {
                                        Icon(imageVector = Icons.Default.PlaylistAdd, contentDescription = "Seal inside Playlist", tint = PlasmaBlue)
                                    }
                                    IconButton(onClick = { onDeleteSong(song) }) {
                                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Recall from Core", tint = AlertRed.copy(alpha = 0.6f))
                                    }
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
fun PlaylistsTabPane(
    playlistsList: List<PlaylistEntity>,
    onOpenCreator: () -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (String, PlaylistEntity) -> Unit,
    onPlayPlaylist: (PlaylistEntity) -> Unit
) {
    var expandedPlaylistId by remember { mutableStateOf<Long?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("playlists_pane")
    ) {
        // Create Playlist Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "PORTALS (PLAYLISTS)", color = HunterCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Button(
                onClick = onOpenCreator,
                modifier = Modifier
                    .height(30.dp)
                    .testTag("create_playlist_button"),
                colors = ButtonDefaults.buttonColors(containerColor = PlasmaBlue.copy(alpha = 0.2f)),
                border = BorderStroke(1.dp, PlasmaBlue)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Create Portal Button", tint = PlasmaBlue, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "CONJURE", color = PlasmaBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            if (playlistsList.isEmpty()) {
                item {
                    EmptyStateCard("Dimension matrix clean. Touch CONJURE to seal a new playlist portal.")
                }
            } else {
                items(playlistsList) { playlist ->
                    val isExpanded = expandedPlaylistId == playlist.id
                    val songsInPortalPaths = playlist.songPaths.split(";").filter { it.isNotEmpty() }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedPlaylistId = if (isExpanded) null else playlist.id },
                        colors = CardDefaults.cardColors(containerColor = ObsidianGray.copy(alpha = 0.7f)),
                        border = BorderStroke(0.5.dp, if (isExpanded) HunterCyan else HunterCyan.copy(alpha = 0.15f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = playlist.name.uppercase(), color = HunterCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    Text(
                                        text = playlist.description ?: "Monarch customized gate.",
                                        color = SystemWhite.copy(alpha = 0.6f),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${songsInPortalPaths.size} SOLDIERS",
                                        color = QuestGold,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier
                                            .background(QuestGold.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )

                                    IconButton(onClick = { onPlayPlaylist(playlist) }) {
                                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Play entire playlist", tint = HunterCyan)
                                    }

                                    IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                                        Icon(imageVector = Icons.Default.DeleteForever, contentDescription = "Collapse Gate", tint = AlertRed)
                                    }
                                }
                            }

                            // Expanded Section showing list of tracks inside
                            if (isExpanded) {
                                Divider(modifier = Modifier.padding(vertical = 8.dp), color = HunterCyan.copy(alpha = 0.15f))
                                if (songsInPortalPaths.isEmpty()) {
                                    Text(
                                        text = "Portal gate represents zero soldiers. Go back to LEGION and seal tracks inside.",
                                        color = SystemWhite.copy(alpha = 0.4f),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                } else {
                                    // List songs in playlist
                                    songsInPortalPaths.forEachIndexed { idx, path ->
                                        // Simple file listing representation
                                        val songTitle = path.substringAfterLast("/").substringBeforeLast(".")
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                                .background(VoidBlack.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                                .padding(4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                                Text(text = "${idx + 1}.", color = HunterCyan, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = songTitle.replace("_", " "),
                                                    color = SystemWhite,
                                                    fontSize = 11.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = { onRemoveFromPlaylist(path, playlist) },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(imageVector = Icons.Default.RemoveCircleOutline, contentDescription = "Remove soldier from gate", tint = AlertRed, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FavoritesTabPane(
    favoritesList: List<SongEntity>,
    onClickSong: (SongEntity) -> Unit,
    onToggleFav: (SongEntity) -> Unit,
    onAddToPlaylist: (SongEntity) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("favorites_pane")
    ) {
        Text(text = "SEALED CORES (FAVORITES)", color = HunterCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(bottom = 8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            if (favoritesList.isEmpty()) {
                item {
                    EmptyStateCard("Legion has zero sealed favorited shadow cores. Touch the core on songs to bind them.")
                }
            } else {
                items(favoritesList) { song ->
                    SongRowItem(
                        song = song,
                        currentPlaying = null,
                        onClick = { onClickSong(song) },
                        onToggleFav = { onToggleFav(song) },
                        actionIcon = {
                            IconButton(onClick = { onAddToPlaylist(song) }) {
                                Icon(imageVector = Icons.Default.PlaylistAdd, contentDescription = "Seal track", tint = PlasmaBlue)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AudioFxTabPane(
    activePreset: String,
    onPresetSelected: (String) -> Unit,
    bassStrength: Int,
    onBassChanged: (Int) -> Unit,
    virtStrength: Int,
    onVirtChanged: (Int) -> Unit,
    activeReverb: String,
    onReverbSelected: (String) -> Unit,
    bandLevels: Map<Int, Int>,
    onBandLevelChanged: (Int, Int) -> Unit
) {
    val presets = listOf("Normal", "Shadow Mode", "Dungeon Mode", "Boss Battle Mode", "Monarch Mode")
    val reverbs = listOf("None", "Small Room", "Medium Room", "Medium Hall", "Large Hall", "Cave")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("fx_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        // Presets Board
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = ObsidianGray.copy(alpha = 0.6f)),
                border = BorderStroke(0.5.dp, HunterCyan.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(text = "⚡ PRESETS SPELLS", color = HunterCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            val isCurrent = activePreset == preset
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isCurrent) HunterCyan.copy(alpha = 0.2f) else VoidBlack)
                                    .border(BorderStroke(1.dp, if (isCurrent) HunterCyan else HunterCyan.copy(alpha = 0.1f)), RoundedCornerShape(6.dp))
                                    .clickable { onPresetSelected(preset) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(text = preset, color = if (isCurrent) HunterCyan else SystemWhite.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }

        // 10-Band EQ Frequencies Slider
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = ObsidianGray.copy(alpha = 0.6f)),
                border = BorderStroke(0.5.dp, HunterCyan.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(text = "🎛️ SYSTEM 5-BAND EQUALIZER MATRIX", color = HunterCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.height(14.dp))

                    if (bandLevels.isEmpty()) {
                        // Hardware EQ fallback emulator
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Default.Warning, contentDescription = "Emulator warning", tint = QuestGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "Physical hardware EQ busy. Playing in Monarch default.", color = SystemWhite.copy(alpha = 0.5f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                    } else {
                        // Draw vertical sliders side-by-side!
                        val bandsLabel = listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz")
                        Row(
                            modifier = Modifier.fillMaxWidth().height(140.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            bandLevels.forEach { (bandIdx, dbVal) ->
                                val label = bandsLabel.getOrElse(bandIdx) { "B$bandIdx" }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(text = "${dbVal}dB", color = HunterCyan, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Slider(
                                        value = dbVal.toFloat(),
                                        onValueChange = { onBandLevelChanged(bandIdx, it.toInt()) },
                                        valueRange = -15f..15f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = HunterCyan,
                                            activeTrackColor = HunterCyan,
                                            inactiveTrackColor = VoidBlack
                                        ),
                                        modifier = Modifier.weight(1f).width(20.dp),
                                        steps = 0
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = label, color = SystemWhite.copy(alpha = 0.5f), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Physical Effects strength adjusters
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = ObsidianGray.copy(alpha = 0.6f)),
                border = BorderStroke(0.5.dp, HunterCyan.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(text = "🛡️ COMBAT BUFF ATTRIBUTES (HARDWARE AUDIO FX)", color = HunterCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.height(10.dp))

                    // BASS BOOST strength
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = "LOW-END BASS CRUSH STRENGTH", color = SystemWhite.copy(alpha = 0.8f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            Text(text = "$bassStrength%", color = HunterCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        Slider(
                            value = bassStrength.toFloat(),
                            onValueChange = { onBassChanged(it.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(thumbColor = HunterCyan, activeTrackColor = HunterCyan, inactiveTrackColor = VoidBlack)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // VIRTUALIZER strength
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = "SPATIAL VIRTUALIZER MAGNIFICATION", color = SystemWhite.copy(alpha = 0.8f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            Text(text = "$virtStrength%", color = HunterCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        Slider(
                            value = virtStrength.toFloat(),
                            onValueChange = { onVirtChanged(it.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(thumbColor = HunterCyan, activeTrackColor = HunterCyan, inactiveTrackColor = VoidBlack)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // REVERB environment selectors
                    Text(text = "DIMENSIONAL REVERB MATRIX", color = SystemWhite.copy(alpha = 0.8f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        reverbs.forEach { env ->
                            val isCurrent = activeReverb == env
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isCurrent) PlasmaBlue.copy(alpha = 0.2f) else VoidBlack)
                                    .border(BorderStroke(1.dp, if (isCurrent) PlasmaBlue else PlasmaBlue.copy(alpha = 0.1f)), RoundedCornerShape(4.dp))
                                    .clickable { onReverbSelected(env) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(text = env, color = if (isCurrent) PlasmaBlue else SystemWhite.copy(alpha = 0.6f), fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ======================== HELPER SUB-COMPOSABLES ========================

@Composable
fun SubHeaderBar(text: String) {
    Text(
        text = "❖ $text",
        color = HunterCyan,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
    )
}

@Composable
fun EmptyStateCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = ObsidianGray.copy(alpha = 0.3f)),
        border = BorderStroke(0.5.dp, HunterCyan.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(imageVector = Icons.Default.CloudQueue, contentDescription = "Empty", tint = SystemWhite.copy(alpha = 0.2f), modifier = Modifier.size(36.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = text,
                color = SystemWhite.copy(alpha = 0.5f),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun SongRowItem(
    song: SongEntity,
    currentPlaying: SongEntity?,
    onClick: () -> Unit,
    onToggleFav: () -> Unit,
    actionIcon: @Composable (() -> Unit)? = null
) {
    val isPlayingThis = currentPlaying?.path == song.path
    val borderStroke = if (isPlayingThis) BorderStroke(1.dp, HunterCyan) else BorderStroke(0.5.dp, HunterCyan.copy(alpha = 0.1f))
    val backColor = if (isPlayingThis) HunterCyan.copy(alpha = 0.08f) else ObsidianGray.copy(alpha = 0.4f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = backColor),
        border = borderStroke
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                // Large styled avatar/core or icon depending on if summoned shadow or local scans
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (song.isSummoned) MysticIndigo.copy(alpha = 0.3f) else PlasmaBlue.copy(alpha = 0.15f))
                        .border(1.dp, if (song.isSummoned) MysticIndigo else PlasmaBlue.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (song.isSummoned) {
                        Text(
                            text = (song.summonRank?.firstOrNull() ?: 'S').toString(),
                            color = HunterCyan,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    } else {
                        Icon(imageVector = Icons.Default.MusicNote, contentDescription = "Local physical file core", tint = PlasmaBlue, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(modifier = Modifier.width(11.dp))

                Column {
                    Text(
                        text = song.title.uppercase(),
                        color = if (isPlayingThis) HunterCyan else SystemWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = song.artist,
                            color = SystemWhite.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (song.isSummoned) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "SHADOW",
                                color = QuestGold,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .border(0.5.dp, QuestGold, RoundedCornerShape(3.dp))
                                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatProgress(song.duration),
                    color = SystemWhite.copy(alpha = 0.5f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )

                IconButton(onClick = onToggleFav) {
                    Icon(
                        imageVector = if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Core Seal toggle",
                        tint = if (song.isFavorite) AlertRed else SystemWhite.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                actionIcon?.invoke()
            }
        }
    }
}

@Composable
fun BottomPlaybackDeck(
    currentTrack: SongEntity?,
    isPlaying: Boolean,
    currentPos: Long,
    duration: Long,
    shuffleActive: Boolean,
    repeatActive: Boolean,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("playback_deck")
            .padding(vertical = 12.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianGray.copy(alpha = 0.9f)),
        border = BorderStroke(1.5.dp, HunterCyan)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Track metadata
            if (currentTrack != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "COMMANDING: ${currentTrack.title.uppercase()}",
                            color = HunterCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentTrack.artist,
                            color = SystemWhite.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Audio energy 60 FPS visualizer canvas!
                    Box(modifier = Modifier.size(45.dp)) {
                        PulsingCircularVisualizer(isPlaying = isPlaying)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Progress Bar Seek sliders
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = formatProgress(currentPos), color = HunterCyan, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                        Text(text = formatProgress(duration), color = SystemWhite.copy(alpha = 0.5f), fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    }
                    Slider(
                        value = currentPos.toFloat(),
                        onValueChange = { onSeek(it.toLong()) },
                        valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = HunterCyan,
                            activeTrackColor = HunterCyan,
                            inactiveTrackColor = VoidBlack
                        ),
                        modifier = Modifier.height(18.dp)
                    )
                }
            } else {
                Text(
                    text = "◆ Legions stand completely still ◆",
                    color = SystemWhite.copy(alpha = 0.4f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Control Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Shuffle Button
                IconButton(onClick = onToggleShuffle, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle spells",
                        tint = if (shuffleActive) HunterCyan else SystemWhite.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Playback controller pair
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onSkipPrev, modifier = Modifier.size(44.dp)) {
                        Icon(imageVector = Icons.Default.SkipPrevious, contentDescription = "Recall previous legion track", tint = HunterCyan, modifier = Modifier.size(24.dp))
                    }

                    Card(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .clickable { onPlayPause() },
                        colors = CardDefaults.cardColors(containerColor = HunterCyan),
                        border = BorderStroke(1.dp, VoidBlack)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Toggle play pause spell core",
                                tint = VoidBlack,
                                modifier = Modifier.size(28.dp).testTag("play_pause_button")
                            )
                        }
                    }

                    IconButton(onClick = onSkipNext, modifier = Modifier.size(44.dp)) {
                        Icon(imageVector = Icons.Default.SkipNext, contentDescription = "Command next legion track", tint = HunterCyan, modifier = Modifier.size(24.dp))
                    }
                }

                // Repeat Button
                IconButton(onClick = onToggleRepeat, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.Repeat,
                        contentDescription = "Loop track spell",
                        tint = if (repeatActive) HunterCyan else SystemWhite.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

// 60FPS fluid procedural visualizer orbits
@Composable
fun PulsingCircularVisualizer(isPlaying: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "Canvas rotation")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing)
        ),
        label = "Rotation"
    )

    // Pulsing diameter based on playing state
    val pSpec = infiniteRepeatable<Float>(
        animation = tween(1200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
    )
    val pulseFactor by if (isPlaying) {
        infiniteTransition.animateFloat(initialValue = 0.85f, targetValue = 1.15f, animationSpec = pSpec, label = "Pulse scale")
    } else {
        remember { mutableStateOf(1f) }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2, size.height / 2)
        val maxRadius = size.width / 2
        val baseRadius = maxRadius * 0.7f * pulseFactor

        // Static glowing background ring
        drawCircle(
            color = MysticIndigo.copy(alpha = 0.15f),
            radius = baseRadius * 1.2f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )

        // Spin orbits
        val numPoints = 12
        for (i in 0 until numPoints) {
            val rawAngle = (i.toFloat() / numPoints) * 360f + rotationAngle
            val rad = Math.toRadians(rawAngle.toDouble())
            
            // Generate some height offset dynamically as simulated sound levels
            val soundOffset = if (isPlaying) {
                sin(rad * 4f + rotationAngle / 20f).toFloat() * 6.dp.toPx()
            } else {
                0f
            }

            val finalR = baseRadius + soundOffset
            val dotX = center.x + finalR * cos(rad).toFloat()
            val dotY = center.y + finalR * sin(rad).toFloat()

            drawCircle(
                color = HunterCyan.copy(alpha = if (isPlaying) 0.8f else 0.4f),
                radius = 1.7.dp.toPx(),
                center = Offset(dotX, dotY)
            )
        }
    }
}

// ======================== DIALOG OVERLAYS IMPLEMENTATION ========================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummonGateOverlay(
    onDismiss: () -> Unit,
    onSummon: (String, String, String) -> Unit
) {
    var shadowName by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf("beat") } // beat, screamer, drone, bell
    var selectedRank by remember { mutableStateOf("Knight") } // Knight, Elite Status, General, Grand Marshal

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = { if (shadowName.isNotEmpty()) onSummon(shadowName, selectedStyle, selectedRank) },
                colors = ButtonDefaults.buttonColors(containerColor = HunterCyan)
            ) {
                Text(text = "CAST SUMMON SPELL", color = VoidBlack, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "CANCEL", color = SystemWhite.copy(alpha = 0.5f), fontFamily = FontFamily.Monospace)
            }
        },
        title = {
            Text(text = "🌌 GATE OF SUMMONING", color = HunterCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = FontFamily.Monospace)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "Write your new shadow soldier's name. The mana system will programmatically synthesize a playable WAV frequency file loop offline.", color = SystemWhite.copy(alpha = 0.7f), fontSize = 11.sp, fontFamily = FontFamily.Monospace)

                OutlinedTextField(
                    value = shadowName,
                    onValueChange = { shadowName = it },
                    placeholder = { Text("E.g., Igris, Beru, Kaisel", color = SystemWhite.copy(alpha = 0.3f), fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                    textStyle = LocalTextStyle.current.copy(color = SystemWhite, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HunterCyan,
                        unfocusedBorderColor = HunterCyan.copy(alpha = 0.3f),
                        focusedContainerColor = VoidBlack
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("summon_input_name")
                )

                // Style
                Text(text = "SELECT AUDIO SPELL SOUND PATTERN:", color = HunterCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("beat" to "Beat", "screamer" to "Scream", "drone" to "Chant", "bell" to "Bell").forEach { (style, lbl) ->
                        val active = selectedStyle == style
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) HunterCyan.copy(alpha = 0.2f) else ObsidianGray)
                                .border(BorderStroke(1.dp, if (active) HunterCyan else Color.Transparent), RoundedCornerShape(4.dp))
                                .clickable { selectedStyle = style }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = lbl, color = if (active) HunterCyan else SystemWhite.copy(alpha = 0.5f), fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                // Rank
                Text(text = "ASSIGN CORPS RANK CAPABILITY:", color = HunterCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Knight", "Elite status", "General", "Grand Marshal").forEach { rank ->
                        val active = selectedRank == rank
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) MysticIndigo.copy(alpha = 0.2f) else ObsidianGray)
                                .border(BorderStroke(1.dp, if (active) MysticIndigo else Color.Transparent), RoundedCornerShape(4.dp))
                                .clickable { selectedRank = rank }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = rank.substringBefore(" ").uppercase(),
                                color = if (active) HunterCyan else SystemWhite.copy(alpha = 0.5f),
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        },
        containerColor = ObsidianGray,
        shape = RoundedCornerShape(12.dp),
        properties = androidx.compose.ui.window.DialogProperties()
    )
}

@Composable
fun PlaylistChooserOverlay(
    playlists: List<PlaylistEntity>,
    onSelected: (PlaylistEntity) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "CANCEL", color = SystemWhite.copy(alpha = 0.7f), fontFamily = FontFamily.Monospace)
            }
        },
        title = {
            Text(text = "🌌 SEAL INSIDE PORTAL GATE", color = HunterCyan, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        },
        text = {
            if (playlists.isEmpty()) {
                Text(text = "No custom playlist gates conjured yet. Cancel and create portals inside the playlist tab matrix.", color = SystemWhite.copy(alpha = 0.5f), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(playlists) { pl ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(VoidBlack)
                                .border(BorderStroke(0.5.dp, HunterCyan.copy(alpha = 0.3f)), RoundedCornerShape(6.dp))
                                .clickable { onSelected(pl) }
                                .padding(12.dp)
                        ) {
                            Text(text = pl.name.uppercase(), color = HunterCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        },
        containerColor = ObsidianGray,
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
fun PlaylistCreatorOverlay(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var pName by remember { mutableStateOf("") }
    var pDesc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = { if (pName.isNotEmpty()) onConfirm(pName, pDesc) },
                colors = ButtonDefaults.buttonColors(containerColor = PlasmaBlue)
            ) {
                Text(text = "CONJURE GATE", color = VoidBlack, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "CANCEL", color = SystemWhite.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace)
            }
        },
        title = {
            Text(text = "➕ CONJURE BILLING GATE PORTAL", color = PlasmaBlue, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pName,
                    onValueChange = { pName = it },
                    placeholder = { Text("Portal name (e.g., Chill Cave)", color = SystemWhite.copy(alpha = 0.3f), fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                    textStyle = LocalTextStyle.current.copy(color = SystemWhite, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PlasmaBlue, unfocusedBorderColor = PlasmaBlue.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth().testTag("playlist_input_name")
                )

                OutlinedTextField(
                    value = pDesc,
                    onValueChange = { pDesc = it },
                    placeholder = { Text("Subtle details or comments...", color = SystemWhite.copy(alpha = 0.3f), fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                    textStyle = LocalTextStyle.current.copy(color = SystemWhite, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PlasmaBlue, unfocusedBorderColor = PlasmaBlue.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        containerColor = ObsidianGray,
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
fun LyricsOverlay(
    song: SongEntity,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var editedText by remember { mutableStateOf(song.lyrics ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = { onSave(editedText) },
                colors = ButtonDefaults.buttonColors(containerColor = HunterCyan)
            ) {
                Text(text = "SAVE CHARGES", color = VoidBlack, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "CLOSE", color = SystemWhite.copy(alpha = 0.5f), fontFamily = FontFamily.Monospace)
            }
        },
        title = {
            Text(text = "📝 TRANSCRIBE LYRICS SPELL", color = HunterCyan, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Edit or compose scroll properties for offline storage targeting: ${song.title}", color = SystemWhite.copy(alpha = 0.6f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    textStyle = LocalTextStyle.current.copy(color = SystemWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = HunterCyan, unfocusedBorderColor = HunterCyan.copy(alpha = 0.3f)),
                    placeholder = { Text("Input raw scroll lyrics parameters here...", color = SystemWhite.copy(alpha = 0.2f), fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                )
            }
        },
        containerColor = ObsidianGray,
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
fun SleepTimerOverlay(
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var timerVal by remember { mutableStateOf("30") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = { timerVal.toIntOrNull()?.let { onConfirm(it) } },
                colors = ButtonDefaults.buttonColors(containerColor = HunterCyan)
            ) {
                Text(text = "LOCK TIMER SPELL", color = VoidBlack, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "CANCEL", color = SystemWhite.copy(alpha = 0.5f), fontFamily = FontFamily.Monospace)
            }
        },
        title = {
            Text(text = "⏳ SLEEP SHIELD DEVISE", color = HunterCyan, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "Input minutes after which the dimensional gateway will seal the playback safely.", color = SystemWhite.copy(alpha = 0.7f), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                OutlinedTextField(
                    value = timerVal,
                    onValueChange = { timerVal = it.filter { char -> char.isDigit() } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = LocalTextStyle.current.copy(color = SystemWhite, fontSize = 14.sp, fontFamily = FontFamily.Monospace),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = HunterCyan, unfocusedBorderColor = HunterCyan.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth().testTag("sleep_timer_input")
                )
            }
        },
        containerColor = ObsidianGray,
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
fun SystemNotificationCard(notification: RpgNotification) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rpg_notification_panel"),
        colors = CardDefaults.cardColors(containerColor = ObsidianGray.copy(alpha = 0.95f)),
        border = BorderStroke(1.5.dp, if (notification.rank == "SSS" || notification.rank == "S") QuestGold else HunterCyan)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (notification.rank == "SSS" || notification.rank == "S") QuestGold.copy(alpha = 0.15f) else HunterCyan.copy(alpha = 0.15f))
                    .border(1.5.dp, if (notification.rank == "SSS" || notification.rank == "S") QuestGold else HunterCyan, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = notification.rank,
                    color = if (notification.rank == "SSS" || notification.rank == "S") QuestGold else HunterCyan,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "◀ [ SYSTEM NOTICE : ${notification.title} ] ▶",
                    color = if (notification.rank == "SSS" || notification.rank == "S") QuestGold else HunterCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = notification.subtitle,
                    color = SystemWhite,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

// ======================== HELPER SYSTEM CALLS AND TOOLS ========================

private fun getBatteryPercent(context: Context): Int {
    return try {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 85
    } catch (e: Exception) {
        85
    }
}

private fun getPhysicalStorage(context: Context): String {
    return try {
        val stat = StatFs(context.filesDir.path)
        val available = stat.availableBlocksLong * stat.blockSizeLong
        val total = stat.blockCountLong * stat.blockSizeLong
        val avGB = available / (1024 * 1024 * 1024)
        val totGB = total / (1024 * 1024 * 1024)
        "${avGB}G/${totGB}G"
    } catch (e: Exception) {
        "12G/128G"
    }
}

private fun formatProgress(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.getDefault(), "%02d:%02d", min, sec)
}
