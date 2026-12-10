package com.glasstube.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.local.DownloadEntity
import com.glasstube.app.data.local.DownloadStatus
import com.glasstube.app.data.local.WatchHistoryEntity
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import com.glasstube.app.util.Formatters

private enum class LibrarySection { DOWNLOADS, HISTORY }

@Composable
fun LibraryScreen(
    downloads: List<DownloadEntity>,
    history: List<WatchHistoryEntity>,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onPlayOffline: (DownloadEntity) -> Unit,
    onDeleteDownload: (DownloadEntity) -> Unit,
    onPlayHistoryVideo: (String) -> Unit,
    onDeleteHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var section by rememberSaveable { mutableStateOf(LibrarySection.DOWNLOADS) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = topContentPadding,
            bottom = bottomContentPadding
        )
    ) {
        item(key = "library_controls") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonochromeGlassPill(
                        label = "Downloads (${downloads.size})",
                        icon = Icons.Rounded.DownloadDone,
                        selected = section == LibrarySection.DOWNLOADS,
                        onClick = { section = LibrarySection.DOWNLOADS }
                    )
                    MonochromeGlassPill(
                        label = "History (${history.size})",
                        icon = Icons.Rounded.History,
                        selected = section == LibrarySection.HISTORY,
                        onClick = { section = LibrarySection.HISTORY }
                    )
                }

                if (section == LibrarySection.HISTORY && history.isNotEmpty()) {
                    MonochromeGlassPill(
                        label = "Clear",
                        onClick = onClearHistory
                    )
                }
            }
            HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
        }

        if (section == LibrarySection.DOWNLOADS) {
            if (downloads.isEmpty()) {
                item(key = "empty_downloads") {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyLibraryCard(
                            icon = Icons.Rounded.Download,
                            title = "No offline downloads",
                            body = "Open any video and tap Download to save video or audio for offline playback."
                        )
                    }
                }
            } else {
                items(downloads, key = { it.videoUrl }) { download ->
                    DownloadItemRow(
                        download = download,
                        onPlay = { onPlayOffline(download) },
                        onDelete = { onDeleteDownload(download) }
                    )
                }
            }
        } else {
            if (history.isEmpty()) {
                item(key = "empty_history") {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyLibraryCard(
                            icon = Icons.Rounded.History,
                            title = "Watch history is empty",
                            body = "Videos you play are saved locally so you can resume right where you left off."
                        )
                    }
                }
            } else {
                items(history, key = { it.videoUrl }) { entry ->
                    HistoryItemRow(
                        entry = entry,
                        onPlay = { onPlayHistoryVideo(entry.videoUrl) },
                        onDelete = { onDeleteHistoryItem(entry.videoUrl) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadItemRow(
    download: DownloadEntity,
    onPlay: () -> Unit,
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
                                .background(MonochromeColors.PureLight)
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
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MonochromeColors.Silver,
                modifier = Modifier.size(38.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
