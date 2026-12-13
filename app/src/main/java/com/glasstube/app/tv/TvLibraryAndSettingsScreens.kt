package com.glasstube.app.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.account.YouTubeChannelOption
import com.glasstube.app.data.extractor.AudioTrackPreferences
import com.glasstube.app.data.extractor.ContentRegions
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.local.AppSettingsState
import com.glasstube.app.data.local.DownloadEntity
import com.glasstube.app.data.local.DownloadStatus
import com.glasstube.app.data.local.PlaylistEntity
import com.glasstube.app.data.local.PlaylistItemEntity
import com.glasstube.app.data.local.WatchHistoryEntity
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.AccountUiState
import com.glasstube.app.ui.ChannelUiState
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.util.Formatters
import kotlin.math.roundToInt

@Composable
fun TvLibraryScreen(
    accountState: AccountUiState,
    downloads: List<DownloadEntity>,
    history: List<WatchHistoryEntity>,
    playlists: List<PlaylistEntity>,
    playlistItems: List<PlaylistItemEntity>,
    onOpenAccount: () -> Unit,
    onOpenYouTubeSignIn: () -> Unit,
    onOpenYourChannel: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPlaylist: (PlaylistEntity) -> Unit,
    onOpenCreatePlaylist: () -> Unit,
    onPlayOffline: (DownloadEntity) -> Unit,
    onPlayHistoryVideo: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 28.dp, end = 36.dp, top = 22.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Profile & YouTube Connection Header Banner
        item {
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(MonochromeColors.Smoke)
                                .border(1.2.dp, MonochromeColors.SpecularBright, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (accountState.session.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = accountState.session.avatarUrl,
                                    contentDescription = accountState.session.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MonochromeColors.PureLight,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = accountState.session.displayName.ifBlank { "Local Profile" },
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (accountState.youtubeAccount.isConnected) {
                                    "YouTube Connected • ${accountState.youtubeAccount.handle.ifBlank { accountState.youtubeAccount.displayName }}"
                                } else {
                                    "On-device Library • Sign in to sync channels & history"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MonochromeColors.Silver
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (accountState.youtubeAccount.isConnected) {
                            TvPillButton(
                                label = "Your Channel",
                                icon = Icons.Rounded.Person,
                                onClick = onOpenYourChannel
                            )
                        } else {
                            TvPillButton(
                                label = "YouTube Sign In",
                                icon = Icons.Rounded.Login,
                                selected = true,
                                onClick = onOpenYouTubeSignIn
                            )
                        }
                        TvPillButton(
                            label = "Profiles & Channels",
                            icon = Icons.Rounded.SwapHoriz,
                            onClick = onOpenAccount
                        )
                        TvPillButton(
                            label = "Settings",
                            icon = Icons.Rounded.Settings,
                            onClick = onOpenSettings
                        )
                    }
                }
            }
        }

        // Watch History Shelf
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Watch History",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                if (history.isNotEmpty()) {
                    TvPillButton(
                        label = "Clear History",
                        icon = Icons.Rounded.DeleteOutline,
                        onClick = onClearHistory
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (history.isEmpty()) {
                Text("Videos you watch will appear here for quick resume.", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(history.take(20), key = { it.videoUrl }) { entry ->
                        TvVideoCard(
                            video = VideoItem(
                                url = entry.videoUrl,
                                title = entry.title,
                                channelName = entry.channelName,
                                channelUrl = entry.channelUrl,
                                thumbnailUrl = entry.thumbnailUrl,
                                channelAvatarUrl = entry.channelAvatarUrl,
                                durationSeconds = entry.durationSeconds,
                                viewCount = -1L,
                                uploadedText = if (entry.positionMs > 3000L) "Resume ${Formatters.formatMillis(entry.positionMs)}" else "",
                                isLive = false
                            ),
                            onClick = { onPlayHistoryVideo(entry.videoUrl) }
                        )
                    }
                }
            }
        }

        // Playlists Shelf
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Playlists",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                TvPillButton(
                    label = "New Playlist",
                    icon = Icons.Rounded.Add,
                    onClick = onOpenCreatePlaylist
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(playlists, key = { it.id }) { pl ->
                    val count = playlistItems.count { it.playlistId == pl.id }
                    TvCardContainer(
                        onClick = { onOpenPlaylist(pl) },
                        modifier = Modifier.width(240.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlaylistPlay,
                                    contentDescription = pl.name,
                                    tint = MonochromeColors.PureLight,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "$count videos",
                                style = MaterialTheme.typography.labelMedium,
                                color = MonochromeColors.Silver
                            )
                        }
                    }
                }
            }
        }

        // Offline Downloads Shelf
        if (downloads.isNotEmpty()) {
            item {
                Text(
                    text = "Downloads",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(downloads, key = { it.videoUrl }) { dl ->
                        TvCardContainer(
                            onClick = {
                                if (dl.status == DownloadStatus.COMPLETED) onPlayOffline(dl)
                            },
                            modifier = Modifier.width(270.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp, 46.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MonochromeColors.Graphite)
                                ) {
                                    AsyncImage(
                                        model = dl.thumbnailUrl,
                                        contentDescription = dl.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = dl.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MonochromeColors.PureLight,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (dl.status == DownloadStatus.COMPLETED) {
                                            "${dl.qualityLabel} • Ready offline"
                                        } else {
                                            "${dl.status.name} • ${dl.progressPercent}%"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MonochromeColors.Silver
                                    )
                                }
                                if (dl.status == DownloadStatus.COMPLETED) {
                                    Icon(
                                        imageVector = Icons.Rounded.DownloadDone,
                                        contentDescription = "Ready",
                                        tint = MonochromeColors.PureLight,
                                        modifier = Modifier.size(18.dp)
                                    )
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
fun TvSettingsScreen(
    state: AppSettingsState,
    onSelectDefaultQuality: (String) -> Unit,
    onSelectPreferredVideoAudio: (String) -> Unit,
    onSelectPreferredShortsAudio: (String) -> Unit,
    onSelectContentRegion: (String) -> Unit = {},
    onSelectSkipSeconds: (Int) -> Unit,
    onToggleStartAudioOnly: (Boolean) -> Unit,
    onToggleAmbientMode: (Boolean) -> Unit,
    onSetRefractionLevel: (Float) -> Unit,
    onClearHistory: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val qualityChoices = listOf("Auto", "2160p", "1080p", "720p", "480p")
    val skipChoices = listOf(5, 10, 15, 30)

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMonochromeBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 42.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TvCircleButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onClose
                    )
                    Text(
                        text = "PixcleTube TV Settings",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            item {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Video & Audio Preferences", style = MaterialTheme.typography.titleLarge)

                        Text("Preferred Resolution", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            qualityChoices.forEach { q ->
                                TvPillButton(
                                    label = q,
                                    selected = state.defaultQualityLabel == q,
                                    onClick = { onSelectDefaultQuality(q) }
                                )
                            }
                        }

                        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                        Text(
                            text = "Preferred Audio (Videos): ${AudioTrackPreferences.labelForCode(state.preferredVideoAudioCode)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MonochromeColors.PureLight
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AudioTrackPreferences.LANGUAGES, key = { "tv_vid_${it.code}" }) { lang ->
                                TvPillButton(
                                    label = lang.label,
                                    selected = state.preferredVideoAudioCode == lang.code,
                                    onClick = { onSelectPreferredVideoAudio(lang.code) }
                                )
                            }
                        }

                        Text(
                            text = "Preferred Audio (Shorts): ${AudioTrackPreferences.labelForCode(state.preferredShortsAudioCode)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MonochromeColors.PureLight
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AudioTrackPreferences.LANGUAGES, key = { "tv_short_${it.code}" }) { lang ->
                                TvPillButton(
                                    label = lang.label,
                                    selected = state.preferredShortsAudioCode == lang.code,
                                    onClick = { onSelectPreferredShortsAudio(lang.code) }
                                )
                            }
                        }

                        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                        Text(
                            text = "Content Region: ${ContentRegions.labelForCode(state.contentRegionCode)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MonochromeColors.PureLight
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ContentRegions.OPTIONS, key = { "tv_reg_${it.code}" }) { region ->
                                TvPillButton(
                                    label = "${region.label} (${region.code})",
                                    selected = state.contentRegionCode == region.code,
                                    onClick = { onSelectContentRegion(region.code) }
                                )
                            }
                        }

                        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                        Text("Remote Forward / Rewind Step", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            skipChoices.forEach { sec ->
                                TvPillButton(
                                    label = "${sec}s",
                                    selected = state.skipSeconds == sec,
                                    onClick = { onSelectSkipSeconds(sec) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    TvCardContainer(
                        onClick = { onToggleAmbientMode(!state.ambientModeEnabled) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Ambient Lighting", style = MaterialTheme.typography.titleMedium)
                                Text("Soft adaptive glow in widescreen video mode", style = MaterialTheme.typography.labelSmall)
                            }
                            Switch(
                                checked = state.ambientModeEnabled,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MonochromeColors.Obsidian,
                                    checkedTrackColor = MonochromeColors.PureLight
                                )
                            )
                        }
                    }

                    TvCardContainer(
                        onClick = { onToggleStartAudioOnly(!state.startAudioOnly) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Default Audio-Only", style = MaterialTheme.typography.titleMedium)
                                Text("Start streams in low-bandwidth audio mode", style = MaterialTheme.typography.labelSmall)
                            }
                            Switch(
                                checked = state.startAudioOnly,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MonochromeColors.Obsidian,
                                    checkedTrackColor = MonochromeColors.PureLight
                                )
                            )
                        }
                    }
                }
            }

            item {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Glass Refraction: ${(state.edgeRefractionLevel * 100).roundToInt()}%",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text("PixcleTube TV • Crafted by Aditya / Om", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvCircleButton(
                                icon = Icons.Rounded.Remove,
                                contentDescription = "Decrease refraction",
                                onClick = { onSetRefractionLevel((state.edgeRefractionLevel - 0.1f).coerceIn(0.4f, 1.4f)) }
                            )
                            TvCircleButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = "Increase refraction",
                                onClick = { onSetRefractionLevel((state.edgeRefractionLevel + 0.1f).coerceIn(0.4f, 1.4f)) }
                            )
                            TvPillButton(
                                label = "Clear Watch History",
                                icon = Icons.Rounded.DeleteOutline,
                                onClick = onClearHistory
                            )
                            TvPillButton(
                                label = "Clear Search",
                                icon = Icons.Rounded.DeleteOutline,
                                onClick = onClearSearchHistory
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TvChannelOverlay(
    state: ChannelUiState,
    isSubscribed: Boolean,
    playlists: List<PlaylistEntity>,
    watchHistory: List<WatchHistoryEntity>,
    onOpenPlaylist: (PlaylistEntity) -> Unit,
    onLoadMoreVideos: () -> Unit,
    onToggleSubscribe: (String, String, String, Long) -> Unit,
    onPlayVideo: (String) -> Unit,
    onOpenShort: (ShortItem) -> Unit,
    onClose: () -> Unit
) {
    var selectedTab by remember { mutableStateOf("Videos") }
    val details = state.details

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientMonochromeBackdrop()
        when {
            state.isLoading && details == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MonochromeColors.PureLight)
                }
            }

            details == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(42.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    TvCircleButton(icon = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", onClick = onClose)
                    Text(state.errorMessage ?: "Channel unavailable", style = MaterialTheme.typography.titleLarge)
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 42.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MonochromeColors.Charcoal)
                                .border(1.dp, MonochromeColors.SpecularMid, RoundedCornerShape(20.dp))
                        ) {
                            if (details.bannerUrl.isNotBlank()) {
                                AsyncImage(
                                    model = details.bannerUrl,
                                    contentDescription = details.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(0.45f)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.horizontalGradient(listOf(Color(0xEB050508), Color(0x88000000))))
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                TvCircleButton(
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    onClick = onClose
                                )
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(MonochromeColors.Smoke)
                                        .border(1.5.dp, MonochromeColors.SpecularBright, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (details.avatarUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = details.avatarUrl,
                                            contentDescription = details.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = details.name,
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    if (details.subscriberCount > 0L) {
                                        Text(
                                            text = Formatters.formatCompactCount(details.subscriberCount, "subscribers"),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MonochromeColors.Silver
                                        )
                                    }
                                }
                                if (!state.isOwnChannel) {
                                    TvPillButton(
                                        label = if (isSubscribed) "Subscribed" else "Subscribe",
                                        icon = if (isSubscribed) Icons.Rounded.Check else null,
                                        selected = !isSubscribed,
                                        onClick = {
                                            onToggleSubscribe(
                                                details.url,
                                                details.name,
                                                details.avatarUrl,
                                                details.subscriberCount
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        val tabs = if (state.isOwnChannel) {
                            listOf("Playlists", "History")
                        } else {
                            listOf("Videos", "Shorts", "Live", "Past Live")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            tabs.forEach { t ->
                                TvPillButton(
                                    label = t,
                                    selected = selectedTab == t,
                                    onClick = { selectedTab = t }
                                )
                            }
                        }
                    }

                    if (state.isOwnChannel) {
                        if (selectedTab == "Playlists" || selectedTab == "Videos") {
                            items(playlists.chunked(3)) { rowPl ->
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowPl.forEach { pl ->
                                        TvCardContainer(onClick = { onOpenPlaylist(pl) }, modifier = Modifier.weight(1f)) {
                                            Text(pl.name, style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                    repeat(3 - rowPl.size) { Spacer(modifier = Modifier.weight(1f)) }
                                }
                            }
                        } else {
                            items(watchHistory.chunked(3)) { rowH ->
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowH.forEach { h ->
                                        TvVideoCard(
                                            video = VideoItem(
                                                url = h.videoUrl,
                                                title = h.title,
                                                channelName = h.channelName,
                                                channelUrl = h.channelUrl,
                                                thumbnailUrl = h.thumbnailUrl,
                                                channelAvatarUrl = h.channelAvatarUrl,
                                                durationSeconds = h.durationSeconds,
                                                viewCount = -1L,
                                                uploadedText = "",
                                                isLive = false
                                            ),
                                            onClick = { onPlayVideo(h.videoUrl) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(3 - rowH.size) { Spacer(modifier = Modifier.weight(1f)) }
                                }
                            }
                        }
                    } else {
                        when (selectedTab) {
                            "Shorts" -> {
                                val sRows = details.shorts.chunked(5)
                                items(sRows) { rowS ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                                        rowS.forEach { s ->
                                            TvShortCard(short = s, onClick = { onOpenShort(s) }, modifier = Modifier.weight(1f))
                                        }
                                        repeat(5 - rowS.size) { Spacer(modifier = Modifier.weight(1f)) }
                                    }
                                }
                            }

                            else -> {
                                val list = when (selectedTab) {
                                    "Live" -> details.liveStreams
                                    "Past Live" -> details.pastLiveStreams
                                    else -> details.videos
                                }
                                items(list.chunked(3)) { rowV ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                                        rowV.forEach { v ->
                                            TvVideoCard(video = v, onClick = { onPlayVideo(v.url) }, modifier = Modifier.weight(1f))
                                        }
                                        repeat(3 - rowV.size) { Spacer(modifier = Modifier.weight(1f)) }
                                    }
                                }
                                if (selectedTab == "Videos" && details.videosNextPage != null) {
                                    item {
                                        TvPillButton(
                                            label = if (state.isLoadingMore) "Loading..." else "Load More Videos",
                                            icon = Icons.Rounded.Add,
                                            onClick = onLoadMoreVideos
                                        )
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
fun TvAccountOverlay(
    state: AccountUiState,
    onOpenYouTubeSignIn: () -> Unit,
    onSyncYouTube: () -> Unit,
    onDisconnectYouTube: () -> Unit,
    onOpenYourChannel: () -> Unit,
    onSwitchYouTubeChannel: (YouTubeChannelOption) -> Unit,
    onSwitchProfile: (String) -> Unit,
    onClose: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AmbientMonochromeBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 42.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TvCircleButton(icon = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", onClick = onClose)
                    Text(
                        text = "Account & YouTube Channels",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            item {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("YouTube Web Account", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (state.youtubeAccount.isConnected) {
                                "Signed in as ${state.youtubeAccount.displayName} ${state.youtubeAccount.handle}"
                            } else {
                                "Not signed in to YouTube yet."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (state.youtubeAccount.isConnected) {
                                TvPillButton(label = "Your Channel", icon = Icons.Rounded.Person, onClick = onOpenYourChannel)
                                TvPillButton(label = "Sync Now", icon = Icons.Rounded.Refresh, onClick = onSyncYouTube)
                                TvPillButton(label = "Disconnect", onClick = onDisconnectYouTube)
                            } else {
                                TvPillButton(label = "Sign in to YouTube", icon = Icons.Rounded.Login, selected = true, onClick = onOpenYouTubeSignIn)
                            }
                        }

                        if (state.youtubeAccount.availableChannels.size > 1) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Switch YouTube Channel", style = MaterialTheme.typography.titleMedium)
                            state.youtubeAccount.availableChannels.forEach { ch ->
                                TvSelectRow(
                                    title = ch.displayName,
                                    subtitle = ch.handle,
                                    selected = ch.isSelected,
                                    onClick = { onSwitchYouTubeChannel(ch) }
                                )
                            }
                        }
                    }
                }
            }

            if (state.profiles.isNotEmpty()) {
                item {
                    FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Local Profiles", style = MaterialTheme.typography.titleLarge)
                            state.profiles.forEach { profile ->
                                TvSelectRow(
                                    title = profile.displayName,
                                    subtitle = "@${profile.username}",
                                    selected = profile.id == state.session.id,
                                    onClick = { onSwitchProfile(profile.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
