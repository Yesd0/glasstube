package com.glasstube.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.account.AccountSession
import com.glasstube.app.data.local.DownloadEntity
import com.glasstube.app.data.local.DownloadStatus
import com.glasstube.app.data.local.PlaylistEntity
import com.glasstube.app.data.local.PlaylistItemEntity
import com.glasstube.app.data.local.WatchHistoryEntity
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.GlassActionBox
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.util.Formatters
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/**
 * Profile Page modeled directly after the user's paper blueprint + Photo 12.09.13.jpg:
 * - Subtle cool slate-blue radial wash at the top fading cleanly into #0F0F0F
 * - Top bar: Left = "Accounts ⌄" translucent pill, Right = Search + Settings gear icons
 * - Hero row: Circular avatar + bold display name + @handle
 * - Two wide equal rounded pills: "View channel" (soft ice-white #E6ECF8) | "Downloads" (dark #272727)
 * - "History >" horizontal carousel with duration badges, red resume progress bars, 2-line titles, ⋯
 * - "Library" section with layered stacked playlist card thumbnails + corner badge + ⋯
 * - Offline Downloads section directly below (quick-scrolled via "Downloads" pill!)
 */
@Composable
fun LibraryScreen(
    session: AccountSession,
    isYouTubeConnected: Boolean = false,
    downloads: List<DownloadEntity>,
    history: List<WatchHistoryEntity>,
    playlists: List<PlaylistEntity>,
    playlistItems: List<PlaylistItemEntity>,
    exportStatusMessage: String? = null,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onOpenAccount: () -> Unit,
    onOpenYourChannel: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenPlaylist: (PlaylistEntity) -> Unit,
    onOpenCreatePlaylist: () -> Unit,
    onPlayOffline: (DownloadEntity) -> Unit,
    onExportDownload: (DownloadEntity) -> Unit = {},
    onDeleteDownload: (DownloadEntity) -> Unit,
    onPlayHistoryVideo: (String) -> Unit,
    onDeleteHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    var expandFullHistory by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MonochromeColors.Obsidian)
    ) {
        // Subtle cool slate-blue top glow matching Photo 12.09.13.jpg
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MonochromeColors.ProfileGlowTop,
                            Color(0xFF0E131D),
                            MonochromeColors.Obsidian
                        )
                    )
                )
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding)
        ) {
            // Top bar: [Accounts ⌄]  .....  [ Rounded Glass Box: Search | Settings ]
            item(key = "profile_top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassActionBox(
                        hazeState = hazeState,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .clickable(onClick = onOpenAccount)
                                .padding(start = 14.dp, end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Accounts",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Switch account",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    GlassActionBox(
                        hazeState = hazeState,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.height(40.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onOpenSearch, modifier = Modifier.size(42.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(0.8.dp)
                                    .height(18.dp)
                                    .background(Color(0x28FFFFFF))
                            )
                            IconButton(onClick = onOpenSettings, modifier = Modifier.size(42.dp)) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Settings",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Hero Avatar + Name + @handle + Two Wide Pills (View channel | Downloads)
            item(key = "profile_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAccount),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(MonochromeColors.Graphite),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                session.isSignedIn && session.avatarUrl.isNotBlank() -> {
                                    AsyncImage(
                                        model = session.avatarUrl,
                                        contentDescription = session.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                session.isSignedIn -> {
                                    val ch = session.displayName.ifBlank { session.username }
                                        .firstOrNull()?.uppercaseChar()?.toString() ?: "P"
                                    Text(
                                        text = ch,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (session.isSignedIn) {
                                    session.displayName.ifBlank { session.username }
                                } else {
                                    "PixcleTube"
                                },
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "@${session.username}${if (isYouTubeConnected) " • Synced" else ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MonochromeColors.Silver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Two equal wide pill buttons matching Photo 12.09.13.jpg + Blueprint ("View channel" | "Downloads")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MonochromeColors.SoftIcePill)
                                .clickable(onClick = onOpenYourChannel),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "View channel",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = MonochromeColors.Obsidian,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MonochromeColors.Smoke)
                                .clickable {
                                    scope.launch {
                                        val historyItemsCount = if (history.isEmpty() || !expandFullHistory) 1 else history.size
                                        // top_bar(0), hero(1), history_header(2), history items, library_header, playlists -> downloads_header
                                        val downloadsHeaderIndex = 3 + historyItemsCount + 1 + playlists.size
                                        listState.animateScrollToItem(downloadsHeaderIndex)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (downloads.isNotEmpty()) "Downloads (${downloads.size})" else "Downloads",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }

            // History > Header + Horizontal Carousel
            item(key = "history_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = history.isNotEmpty()) { expandFullHistory = !expandFullHistory }
                        .padding(start = 16.dp, end = 14.dp, top = 16.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "History",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MonochromeColors.Silver,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (history.isNotEmpty() && expandFullHistory) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium.copy(color = MonochromeColors.Silver),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onClearHistory)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (history.isEmpty()) {
                item(key = "empty_history") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        EmptyLibraryCard(
                            icon = Icons.Rounded.History,
                            title = "No watch history yet",
                            body = "Videos you watch will show up here."
                        )
                    }
                }
            } else if (!expandFullHistory) {
                item(key = "history_carousel") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(history.take(20), key = { "hist_card_${it.videoUrl}" }) { entry ->
                            HistoryCarouselCard(
                                entry = entry,
                                onPlay = { onPlayHistoryVideo(entry.videoUrl) }
                            )
                        }
                    }
                }
            } else {
                items(history, key = { "hist_row_${it.videoUrl}" }) { entry ->
                    HistoryItemRow(
                        entry = entry,
                        onPlay = { onPlayHistoryVideo(entry.videoUrl) },
                        onDelete = { onDeleteHistoryItem(entry.videoUrl) }
                    )
                }
            }

            // Library Section Header + Layered Stacked Playlist Rows (matching Photo 12.09.13.jpg)
            item(key = "library_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 14.dp, top = 22.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Library",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MonochromeColors.Smoke)
                            .clickable(onClick = onOpenCreatePlaylist)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New playlist",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "New",
                            style = MaterialTheme.typography.labelMedium.copy(color = Color.White)
                        )
                    }
                }
            }

            items(playlists, key = { "lib_pl_${it.id}" }) { playlist ->
                val items = playlistItems.filter { it.playlistId == playlist.id }
                StackedPlaylistRow(
                    playlist = playlist,
                    items = items,
                    isWatchLater = playlist.id == "watch_later",
                    onClick = { onOpenPlaylist(playlist) }
                )
            }

            // Offline Downloads Section
            item(key = "downloads_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Downloads (${downloads.size})",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }
            }

            if (!exportStatusMessage.isNullOrBlank()) {
                item(key = "export_status_banner") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = exportStatusMessage,
                                style = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            if (downloads.isEmpty()) {
                item(key = "empty_downloads") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        EmptyLibraryCard(
                            icon = Icons.Rounded.Download,
                            title = "No offline downloads",
                            body = "Tap Download on any video to save it for offline watching."
                        )
                    }
                }
            } else {
                items(downloads, key = { it.videoUrl }) { download ->
                    DownloadItemRow(
                        download = download,
                        onPlay = { onPlayOffline(download) },
                        onExportToDevice = { onExportDownload(download) },
                        onDelete = { onDeleteDownload(download) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryCarouselCard(
    entry: WatchHistoryEntity,
    onPlay: () -> Unit
) {
    val progress = if (entry.durationSeconds > 0L) {
        (entry.positionMs.toFloat() / (entry.durationSeconds * 1000f)).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .width(156.dp)
            .clickable(onClick = onPlay)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(MonochromeColors.Graphite)
        ) {
            AsyncImage(
                model = entry.thumbnailUrl,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            val dur = Formatters.formatDuration(entry.durationSeconds)
            if (dur.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = dur,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
            if (progress > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color(0x66000000))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .background(MonochromeColors.LiveAccent)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = entry.channelName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MonochromeColors.Silver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = null,
                tint = MonochromeColors.Silver,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
        }
    }
}

/**
 * Stacked layered playlist thumbnail row mirroring Photo 12.09.13.jpg ("Liked videos" / "Watch Later").
 */
@Composable
private fun StackedPlaylistRow(
    playlist: PlaylistEntity,
    items: List<PlaylistItemEntity>,
    isWatchLater: Boolean,
    onClick: () -> Unit
) {
    val coverUrl = items.firstOrNull()?.thumbnailUrl.orEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Layered stacked card visual
        Box(
            modifier = Modifier
                .width(136.dp)
                .height(82.dp)
        ) {
            // Back card peek tab
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .width(114.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .background(Color(0xFF474747))
            )
            // Front rounded cover thumbnail
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MonochromeColors.Graphite),
                contentAlignment = Alignment.Center
            ) {
                if (coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = playlist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (isWatchLater) Icons.Outlined.Schedule else Icons.Rounded.PlaylistPlay,
                        contentDescription = null,
                        tint = MonochromeColors.Silver,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Bottom-right circular badge matching reference screenshot
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC202024))
                        .border(0.8.dp, Color(0x44FFFFFF), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isWatchLater) Icons.Outlined.Schedule else Icons.Rounded.PlaylistPlay,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (items.isEmpty()) "Private" else "Private • ${items.size} video${if (items.size == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = MonochromeColors.Silver
            )
        }

        Icon(
            imageVector = Icons.Rounded.MoreHoriz,
            contentDescription = "Playlist options",
            tint = MonochromeColors.Silver,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun DownloadItemRow(
    download: DownloadEntity,
    onPlay: () -> Unit,
    onExportToDevice: () -> Unit,
    onDelete: () -> Unit
) {
    val isReady = download.status == DownloadStatus.COMPLETED
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isReady, onClick = onPlay)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(136.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(MonochromeColors.Graphite),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = download.thumbnailUrl,
                contentDescription = download.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xCC000000))
                    .padding(3.dp)
            ) {
                Icon(
                    imageVector = if (download.isAudioOnly) Icons.Rounded.Headphones else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = download.title,
                style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            val statusLabel = when (download.status) {
                DownloadStatus.QUEUED -> "Queued • ${download.qualityLabel}"
                DownloadStatus.DOWNLOADING -> "${download.progressPercent}% • ${Formatters.formatBytes(download.downloadedBytes)}"
                DownloadStatus.COMPLETED -> "${download.qualityLabel} • ${Formatters.formatBytes(download.totalBytes)}"
                DownloadStatus.FAILED -> download.errorMessage ?: "Download failed"
            }
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MonochromeColors.Silver,
                maxLines = 1
            )
            if (download.status == DownloadStatus.DOWNLOADING || download.status == DownloadStatus.QUEUED) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { download.progressPercent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MonochromeColors.LiveAccent,
                    trackColor = MonochromeColors.Smoke
                )
            }
        }

        if (isReady) {
            IconButton(onClick = onExportToDevice, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.SaveAlt,
                    contentDescription = "Save to device",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Remove download",
                tint = MonochromeColors.Silver,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun HistoryItemRow(
    entry: WatchHistoryEntity,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    val progress = if (entry.durationSeconds > 0L) {
        (entry.positionMs.toFloat() / (entry.durationSeconds * 1000f)).coerceIn(0f, 1f)
    } else 0f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(136.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(MonochromeColors.Graphite)
        ) {
            AsyncImage(
                model = entry.thumbnailUrl,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (progress > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color(0x66000000))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .background(MonochromeColors.LiveAccent)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall.copy(color = Color.White),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = entry.channelName,
                style = MaterialTheme.typography.labelSmall,
                color = MonochromeColors.Silver,
                maxLines = 1
            )
        }

        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Remove from history",
                tint = MonochromeColors.Silver,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MonochromeColors.Silver,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(3.dp))
            Text(text = body, style = MaterialTheme.typography.bodySmall)
        }
    }
}
