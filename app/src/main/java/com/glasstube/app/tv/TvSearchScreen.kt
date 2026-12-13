package com.glasstube.app.tv

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.ContentRegions
import com.glasstube.app.data.extractor.SearchDurationFilter
import com.glasstube.app.data.extractor.SearchSortFilter
import com.glasstube.app.data.extractor.SearchTypeFilter
import com.glasstube.app.data.local.SearchHistoryEntity
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.SearchUiState
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.util.Formatters

private val TV_KEY_ROWS = listOf(
    listOf("a", "b", "c", "d", "e", "f", "g"),
    listOf("h", "i", "j", "k", "l", "m", "n"),
    listOf("o", "p", "q", "r", "s", "t", "u"),
    listOf("v", "w", "x", "y", "z", "-", "'"),
    listOf("1", "2", "3", "4", "5", "6", "7"),
    listOf("8", "9", "0", "#", ".", "_", "@")
)

/**
 * YouTube for Android TV split-pane Search layout:
 * Left pane has Voice Mic, On-Screen D-Pad Virtual Keyboard, Recent Queries & Suggestions.
 * Right pane renders matching Channels, Shorts row, and widescreen Video grid.
 */
@Composable
fun TvSearchScreen(
    searchState: SearchUiState,
    recentHistory: List<SearchHistoryEntity>,
    currentRegionCode: String = "US",
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onSelectTypeFilter: (SearchTypeFilter) -> Unit = {},
    onSelectDurationFilter: (SearchDurationFilter) -> Unit = {},
    onSelectSortFilter: (SearchSortFilter) -> Unit = {},
    onSelectRegion: (String) -> Unit = {},
    onResetFilters: () -> Unit = {},
    onLoadMore: () -> Unit,
    onPlayVideo: (String) -> Unit,
    onOpenShort: (ShortItem) -> Unit,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFilterDialog by remember { mutableStateOf(false) }
    val hasActiveFilter = searchState.typeFilter != SearchTypeFilter.ALL ||
        searchState.durationFilter != SearchDurationFilter.ANY ||
        searchState.sortFilter != SearchSortFilter.RELEVANCE
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                onQueryChange(spoken)
                onSubmitSearch(spoken)
            }
        }
    }

    val triggerVoiceSearch = remember(voiceLauncher) {
        {
            runCatching {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search PixcleTube TV")
                }
                voiceLauncher.launch(intent)
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 32.dp, top = 22.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Left Pane: Input Box + D-pad Virtual Keyboard + Suggestions
        Column(
            modifier = Modifier
                .width(380.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MonochromeColors.Charcoal)
                        .border(1.dp, MonochromeColors.SpecularBright, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchState.query.isEmpty()) {
                        Text(
                            text = "Search YouTube...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MonochromeColors.Ash
                        )
                    }
                    BasicTextField(
                        value = searchState.query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MonochromeColors.PureLight,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(MonochromeColors.PureLight),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmitSearch(searchState.query) }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                TvCircleButton(
                    icon = Icons.Rounded.Mic,
                    contentDescription = "Voice search",
                    size = 46.dp,
                    onClick = { triggerVoiceSearch() }
                )
            }

            // Control Key Row (Space, Backspace, Clear, Search)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TvPillButton(
                    label = "Space",
                    icon = Icons.Rounded.SpaceBar,
                    onClick = { onQueryChange(searchState.query + " ") },
                    modifier = Modifier.weight(1.2f)
                )
                TvCircleButton(
                    icon = Icons.Rounded.Backspace,
                    contentDescription = "Backspace",
                    size = 42.dp,
                    onClick = {
                        if (searchState.query.isNotEmpty()) {
                            onQueryChange(searchState.query.dropLast(1))
                        }
                    }
                )
                TvCircleButton(
                    icon = Icons.Rounded.Clear,
                    contentDescription = "Clear",
                    size = 42.dp,
                    onClick = { onQueryChange("") }
                )
                TvCircleButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = "Search",
                    selected = true,
                    size = 42.dp,
                    onClick = { onSubmitSearch(searchState.query) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TvPillButton(
                    label = if (hasActiveFilter) "Filters On" else "Filters",
                    icon = Icons.Rounded.Tune,
                    selected = hasActiveFilter,
                    onClick = { showFilterDialog = true },
                    modifier = Modifier.weight(1f)
                )
                TvPillButton(
                    label = "Region: $currentRegionCode",
                    selected = currentRegionCode != "US",
                    onClick = { showFilterDialog = true },
                    modifier = Modifier.weight(1f)
                )
            }

            // Virtual D-pad Key Matrix
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                TV_KEY_ROWS.forEach { rowChars ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        rowChars.forEach { ch ->
                            TvCardContainer(
                                onClick = { onQueryChange(searchState.query + ch) },
                                shape = RoundedCornerShape(10.dp),
                                padding = PaddingValues(vertical = 8.dp),
                                modifier = Modifier.weight(1f)
                            ) { focused ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = ch.uppercase(),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = MonochromeColors.PureLight,
                                            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live Suggestions OR Recent Searches
            val chips = if (searchState.suggestions.isNotEmpty()) {
                searchState.suggestions.take(8)
            } else {
                recentHistory.map { it.query }.distinct().take(8)
            }
            if (chips.isNotEmpty()) {
                Text(
                    text = if (searchState.suggestions.isNotEmpty()) "Suggestions" else "Recent Searches",
                    style = MaterialTheme.typography.labelMedium,
                    color = MonochromeColors.Silver
                )
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(chips, key = { it }) { term ->
                        TvCardContainer(
                            onClick = {
                                onQueryChange(term)
                                onSubmitSearch(term)
                            },
                            shape = RoundedCornerShape(12.dp),
                            padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MonochromeColors.Silver,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = term,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MonochromeColors.PureLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right Pane: Results (Channels, Shorts, Videos)
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            when {
                searchState.isLoading && searchState.videos.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MonochromeColors.PureLight)
                    }
                }

                searchState.activeQuery == null && searchState.videos.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MonochromeColors.Ash,
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = "Use the keypad or voice mic to search",
                                style = MaterialTheme.typography.titleMedium,
                                color = MonochromeColors.Silver
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        if (searchState.channels.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Channels",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(searchState.channels, key = { it.url }) { ch ->
                                        TvCardContainer(
                                            onClick = { onOpenChannel(ch.url) },
                                            padding = PaddingValues(12.dp),
                                            modifier = Modifier.width(220.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(CircleShape)
                                                        .background(MonochromeColors.Smoke),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (ch.avatarUrl.isNotBlank()) {
                                                        AsyncImage(
                                                            model = ch.avatarUrl,
                                                            contentDescription = ch.name,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        Text(
                                                            text = ch.name.firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                                                            style = MaterialTheme.typography.titleMedium
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = ch.name,
                                                        style = MaterialTheme.typography.titleSmall.copy(
                                                            color = MonochromeColors.PureLight,
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (ch.subscriberCount > 0L) {
                                                        Text(
                                                            text = Formatters.formatCompactCount(ch.subscriberCount, "subs"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MonochromeColors.Silver
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (searchState.shorts.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Shorts",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(searchState.shorts, key = { it.videoId }) { short ->
                                        TvShortCard(
                                            short = short,
                                            cardWidth = 148.dp,
                                            onClick = { onOpenShort(short) }
                                        )
                                    }
                                }
                            }
                        }

                        if (searchState.videos.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Videos for \"${searchState.activeQuery.orEmpty()}\"",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            val rows = searchState.videos.chunked(2)
                            items(rows) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    pair.forEach { video ->
                                        TvVideoCard(
                                            video = video,
                                            onClick = { onPlayVideo(video.url) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                            item {
                                TvPillButton(
                                    label = if (searchState.isLoadingMore) "Loading more..." else "Load More Results",
                                    icon = Icons.Rounded.Add,
                                    onClick = onLoadMore
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterDialog) {
        TvSearchFilterDialog(
            state = searchState,
            currentRegionCode = currentRegionCode,
            onSelectTypeFilter = onSelectTypeFilter,
            onSelectDurationFilter = onSelectDurationFilter,
            onSelectSortFilter = onSelectSortFilter,
            onSelectRegion = onSelectRegion,
            onResetFilters = onResetFilters,
            onDismiss = { showFilterDialog = false }
        )
    }
}

@Composable
private fun TvSearchFilterDialog(
    state: SearchUiState,
    currentRegionCode: String,
    onSelectTypeFilter: (SearchTypeFilter) -> Unit,
    onSelectDurationFilter: (SearchDurationFilter) -> Unit,
    onSelectSortFilter: (SearchSortFilter) -> Unit,
    onSelectRegion: (String) -> Unit,
    onResetFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        FrostedGlassCard(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .width(620.dp)
                .heightIn(max = 560.dp)
                .background(Color(0xF50B0B0F), RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Search Filters & Region", style = MaterialTheme.typography.headlineSmall)
                    TvCircleButton(icon = Icons.Rounded.Close, contentDescription = "Close", size = 38.dp, onClick = onDismiss)
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Text("Result Type", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchTypeFilter.entries.forEach { tf ->
                        TvPillButton(
                            label = tf.label,
                            selected = state.typeFilter == tf,
                            onClick = { onSelectTypeFilter(tf) }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Text("Video Duration", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchDurationFilter.entries.forEach { df ->
                        TvPillButton(
                            label = df.label,
                            selected = state.durationFilter == df,
                            onClick = { onSelectDurationFilter(df) }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Text("Sort Order", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchSortFilter.entries.forEach { sf ->
                        TvPillButton(
                            label = sf.label,
                            selected = state.sortFilter == sf,
                            onClick = { onSelectSortFilter(sf) }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Text(
                    text = "Region: ${ContentRegions.labelForCode(currentRegionCode)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MonochromeColors.PureLight
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ContentRegions.OPTIONS.forEach { reg ->
                        TvPillButton(
                            label = "${reg.label} (${reg.code})",
                            selected = currentRegionCode == reg.code,
                            onClick = { onSelectRegion(reg.code) }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TvPillButton(label = "Reset Filters", onClick = onResetFilters)
                    TvPillButton(label = "Done", selected = true, onClick = onDismiss)
                }
            }
        }
    }
}
