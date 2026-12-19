package com.glasstube.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import com.glasstube.app.util.Formatters

/**
 * YouTube-style "You" Profile screen showing signed-in profile header, App Settings shortcut,
 * Watch History strip/list, Playlists (Watch Later + custom playlists), and Offline Downloads.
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
    onOpenSettings: () -> Unit,
    onOpenPlaylist: (PlaylistEntity) -> Unit,
    onOpenCreatePlaylist: () -> Unit,
    onPlayOffline: (DownloadEntity) -> Unit,
    onExportDownload: (DownloadEntity) -> Unit = {},
    onDeleteDownload: (DownloadEntity) -> Unit,
    onPlayHistoryVideo: (String) -> Unit,
    onDeleteHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandFullHistory by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = topContentPadding,
            bottom = bottomContentPadding
        )
    ) {
        // Authentic YouTube-style "You" Profile Header
        item(key = "you_profile_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenYourChannel)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .border(1.2.dp, MonochromeColors.SpecularBright, CircleShape)
                            .background(MonochromeColors.Graphite)
                            .clickable(onClick = onOpenAccount),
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
                                val ch = (session.displayName.ifBlank { session.username })
                                    .firstOrNull()?.uppercaseChar()?.toString() ?: "G"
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
                                    contentDescription = "Profile",
                                    tint = MonochromeColors.PureLight,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (session.isSignedIn) {
                                    session.displayName.ifBlank { session.username }
                                } else {
                                    "Guest Profile"
                                },
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isYouTubeConnected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Connected",
                                    tint = MonochromeColors.PureLight,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "@${session.username} • View channel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonochromeColors.Silver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MonochromeColors.Silver,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Horizontal pill bar mirroring YouTube mobile's "You" tab
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MonochromeGlassPill(
                        label = "Switch account",
                        icon = Icons.Rounded.SwitchAccount,
                        selected = isYouTubeConnected,
                        onClick = onOpenAccount
                    )
                    MonochromeGlassPill(
                        label = "Your channel",
                        icon = Icons.Rounded.Tv,
                        onClick = onOpenYourChannel
                    )
                    MonochromeGlassPill(
                        label = "Settings",
                        icon = Icons.Rounded.Settings,
                        onClick = onOpenSettings
                    )
                }
            }
            HorizontalDivider(thickness = 0.6.dp, color = MonochromeColors.SpecularDim)
        }

        // Watch History Carousel / Full List
        item(key = "you_history_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "History (${history.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                if (history.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonochromeGlassPill(
                            label = if (expandFullHistory) "Carousel" else "View all",
                            onClick = { expandFullHistory = !expandFullHistory }
                        )
                        MonochromeGlassPill(
                            label = "Clear",
                            onClick = onClearHistory
                        )
                    }
                }
            }
        }

        if (history.isEmpty()) {
            item(key = "empty_history") {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    EmptyLibraryCard(
                        icon = Icons.Rounded.History,
                        title = "No watch history yet",
                        body = "Videos you play appear here so you can resume anytime."
                    )
                }
            }
        } else if (!expandFullHistory) {
            item(key = "history_carousel") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(history.take(20), key = { "hist_card_${it.videoUrl}" }) { entry ->
                        HistoryCarouselCard(
                            entry = entry,
                            onPlay = { onPlayHistoryVideo(entry.videoUrl) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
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

        // Playlists Section
        item(key = "you_playlists_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Playlists (${playlists.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                MonochromeGlassPill(
                    label = "New",
                    icon = Icons.Rounded.Add,
                    onClick = onOpenCreatePlaylist
                )
            }
        }

        item(key = "you_playlists_row") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(playlists, key = { it.id }) { playlist ->
                    val items = playlistItems.filter { it.playlistId == playlist.id }
                    PlaylistCard(
                        playlist = playlist,
                        items = items,
                        onClick = { onOpenPlaylist(playlist) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
        }

        // Offline Downloads Section
        item(key = "you_downloads_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Downloads (${downloads.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }

        if (!exportStatusMessage.isNullOrBlank()) {
            item(key = "export_status_banner") {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = exportStatusMessage,
                            style = MaterialTheme.typography.bodySmall.copy(color = MonochromeColors.PureLight),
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
                        body = "Open Player Controls on any video and choose Download for offline playback."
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

        // Clean YouTube-style menu shortcuts below Downloads
        item(key = "you_footer_menu") {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.6.dp, color = MonochromeColors.SpecularDim)
            YouTabMenuRow(
                icon = Icons.Rounded.Tv,
                label = "Your channel",
                trailingText = if (isYouTubeConnected) "Connected" else null,
                onClick = onOpenYourChannel
            )
            YouTabMenuRow(
                icon = Icons.Rounded.SwitchAccount,
                label = "Switch account",
                onClick = onOpenAccount
            )
            YouTabMenuRow(
                icon = Icons.Rounded.Settings,
                label = "Settings",
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun YouTabMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    trailingText: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MonochromeColors.PureLight,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.weight(1f)
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelSmall,
                color = MonochromeColors.Silver,
                modifier = Modifier.padding(end = 6.dp)
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MonochromeColors.Ash,
            modifier = Modifier.size(20.dp)
        )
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
            .width(164.dp)
            .clickable(onClick = onPlay)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(MonochromeColors.Smoke)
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
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = entry.title,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = entry.channelName,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlaylistCard(
    playlist: PlaylistEntity,
    items: List<PlaylistItemEntity>,
    onClick: () -> Unit
) {
    val coverUrl = items.firstOrNull()?.thumbnailUrl.orEmpty()
    Column(
        modifier = Modifier
            .width(164.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(MonochromeColors.Graphite)
                .border(0.8.dp, MonochromeColors.SpecularDim, RoundedCornerShape(12.dp)),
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
                    imageVector = Icons.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = MonochromeColors.Silver,
                    modifier = Modifier.size(34.dp)
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .background(Color(0xCC000000), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = MonochromeColors.PureLight,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${items.size}",
                    style = MaterialTheme.typography.labelSmall.copy(color = MonochromeColors.PureLight)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${items.size} video${if (items.size == 1) "" else "s"}",
            style = MaterialTheme.typography.labelSmall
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isReady, onClick = onPlay)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(136.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MonochromeColors.Smoke),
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
                        .padding(4.dp)
                        .background(Color(0xCC000000), RoundedCornerShape(4.dp))
                        .padding(3.dp)
                ) {
                    Icon(
                        imageVector = if (download.isAudioOnly) Icons.Rounded.Headphones else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = MonochromeColors.PureLight,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = download.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                val statusLabel = when (download.status) {
                    DownloadStatus.QUEUED -> "Queued • ${download.qualityLabel}"
                    DownloadStatus.DOWNLOADING -> "${download.progressPercent}% • ${Formatters.formatBytes(download.downloadedBytes)}"
                    DownloadStatus.COMPLETED -> "${download.qualityLabel} • ${Formatters.formatBytes(download.totalBytes)}"
                    DownloadStatus.FAILED -> download.errorMessage ?: "Download failed"
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (download.status == DownloadStatus.DOWNLOADING || download.status == DownloadStatus.QUEUED) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { download.progressPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MonochromeColors.PureLight,
                        trackColor = MonochromeColors.GlassFillLow
                    )
                }
            }

            if (isReady) {
                IconButton(onClick = onExportToDevice) {
                    Icon(
                        imageVector = Icons.Rounded.SaveAlt,
                        contentDescription = "Move to device storage",
                        tint = MonochromeColors.PureLight
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove download",
                    tint = MonochromeColors.Silver
                )
            }
        }
        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(136.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MonochromeColors.Smoke)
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
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = entry.channelName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.positionMs > 0L) {
                    Text(
                        text = "Resume at ${Formatters.formatMillis(entry.positionMs)}",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove from history",
                    tint = MonochromeColors.Silver
                )
            }
        }
        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MonochromeColors.Silver,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
