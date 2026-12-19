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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.glasstube.app.data.extractor.ContentRegions
import com.glasstube.app.data.extractor.SearchDurationFilter
import com.glasstube.app.data.extractor.SearchSortFilter
import com.glasstube.app.data.extractor.SearchTypeFilter
import com.glasstube.app.data.local.SearchHistoryEntity
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.SearchUiState
import com.glasstube.app.ui.components.ChannelResultCard
import com.glasstube.app.ui.components.CompactVideoRow
import com.glasstube.app.ui.components.LoadingGlassSkeleton
import com.glasstube.app.ui.components.ShortThumbnailCard
import com.glasstube.app.ui.components.SlidingUnderlineTabItem
import com.glasstube.app.ui.components.VideoFeedCard
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun SearchScreen(
    state: SearchUiState,
    searchHistory: List<SearchHistoryEntity>,
    currentRegionCode: String = "US",
    onQueryChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onClearQuery: () -> Unit,
    onDeleteHistory: (String) -> Unit,
    onSelectTypeFilter: (SearchTypeFilter) -> Unit = {},
    onSelectDurationFilter: (SearchDurationFilter) -> Unit = {},
    onSelectSortFilter: (SearchSortFilter) -> Unit = {},
    onSelectRegion: (String) -> Unit = {},
    onResetFilters: () -> Unit = {},
    onVideoClick: (String) -> Unit,
    onShortClick: (ShortItem) -> Unit = {},
    onChannelClick: (String) -> Unit,
    onLoadMore: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    extraBottomPadding: Dp = 0.dp,
    hazeSourceState: HazeState? = null,
    onSaveToPlaylist: ((com.glasstube.app.data.extractor.VideoItem) -> Unit)? = null
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val resultsListState = rememberLazyListState()
    var showFilterDialog by remember { mutableStateOf(false) }
    val hasActiveFilter = state.typeFilter != SearchTypeFilter.ALL ||
        state.durationFilter != SearchDurationFilter.ANY ||
        state.sortFilter != SearchSortFilter.RELEVANCE

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = resultsListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = resultsListState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 5
        }
    }

    LaunchedEffect(Unit) {
        if (state.activeQuery == null) {
            focusRequester.requestFocus()
        }
    }

    LaunchedEffect(shouldLoadMore, state.videos.size, state.nextPage, state.isLoading, state.isLoadingMore) {
        if (shouldLoadMore && !state.activeQuery.isNullOrBlank() && !state.isLoading && !state.isLoadingMore) {
            onLoadMore()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (hazeSourceState != null) Modifier.hazeSource(hazeSourceState) else Modifier)
    ) {
        AmbientMonochromeBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Concept Explore Top Bar: <  Explore  ⋮
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MonochromeColors.PureLight
                    )
                }
                Text(
                    text = "Explore",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = { showFilterDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Filters",
                        tint = if (hasActiveFilter) MonochromeColors.LiveAccent else MonochromeColors.PureLight
                    )
                }
            }

            // Rounded outlined Search input + square outlined filter button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MonochromeColors.Obsidian)
                        .border(1.dp, MonochromeColors.BorderHairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MonochromeColors.Silver,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (state.query.isEmpty()) {
                            Text(
                                text = "Search",
                                style = MaterialTheme.typography.bodyLarge.copy(color = MonochromeColors.Silver)
                            )
                        }
                        BasicTextField(
                            value = state.query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MonochromeColors.PureLight),
                            cursorBrush = SolidColor(MonochromeColors.LiveAccent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                    onSubmit(state.query)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }
                    if (state.query.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onClearQuery()
                                focusRequester.requestFocus()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = MonochromeColors.Silver,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (hasActiveFilter) MonochromeColors.LiveAccent else MonochromeColors.Obsidian)
                        .border(
                            1.dp,
                            if (hasActiveFilter) MonochromeColors.LiveAccent else MonochromeColors.BorderHairline,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { showFilterDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Search Filters",
                        tint = MonochromeColors.PureLight,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Icon + Label Explore Category Tabs with gliding red underline
            val exploreCategories = listOf(
                Triple("Trend", Icons.Rounded.LocalFireDepartment, "trending"),
                Triple("Music", Icons.Rounded.MusicNote, "music"),
                Triple("Gaming", Icons.Rounded.SportsEsports, "gaming"),
                Triple("Learning", Icons.Rounded.School, "science coding learning")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                exploreCategories.forEach { (label, icon, q) ->
                    val isSelected = state.activeQuery?.equals(q, ignoreCase = true) == true
                    SlidingUnderlineTabItem(
                        label = label,
                        icon = icon,
                        selected = isSelected,
                        onClick = {
                            focusManager.clearFocus()
                            onSubmit(q)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Inline Concept Dropdown Triggers: Date/Type & Sort by & Region
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.clickable { showFilterDialog = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Type : ${state.typeFilter.label}",
                        style = MaterialTheme.typography.labelLarge.copy(color = MonochromeColors.PureLight)
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MonochromeColors.Silver,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Row(
                    modifier = Modifier.clickable { showFilterDialog = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Sort by : ${state.sortFilter.label}",
                        style = MaterialTheme.typography.labelLarge.copy(color = MonochromeColors.PureLight)
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MonochromeColors.Silver,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Row(
                    modifier = Modifier.clickable { showFilterDialog = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = MonochromeColors.Silver,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = currentRegionCode,
                        style = MaterialTheme.typography.labelLarge.copy(color = MonochromeColors.Silver)
                    )
                }
            }

            HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)

            val showSuggestionsMode = state.activeQuery == null ||
                (state.query.trim() != state.activeQuery && !state.isLoading)

            if (showSuggestionsMode) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp + extraBottomPadding)
                ) {
                    if (state.suggestions.isNotEmpty()) {
                        items(state.suggestions, key = { "sug_$it" }) { suggestion ->
                            SuggestionRow(
                                text = suggestion,
                                isHistory = false,
                                onSearchClick = {
                                    focusManager.clearFocus()
                                    onSubmit(suggestion)
                                },
                                onFillClick = { onQueryChange(suggestion) },
                                onDeleteClick = null
                            )
                        }
                    }

                    val matchingHistory = if (state.query.isBlank()) {
                        searchHistory
                    } else {
                        searchHistory.filter {
                            it.query.contains(state.query.trim(), ignoreCase = true)
                        }
                    }

                    items(matchingHistory, key = { "hist_${it.query}" }) { entry ->
                        SuggestionRow(
                            text = entry.query,
                            isHistory = true,
                            onSearchClick = {
                                focusManager.clearFocus()
                                onSubmit(entry.query)
                            },
                            onFillClick = { onQueryChange(entry.query) },
                            onDeleteClick = { onDeleteHistory(entry.query) }
                        )
                    }
                }
            } else if (state.isLoading) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(4, key = { "search_skeleton_$it" }) {
                        LoadingGlassSkeleton()
                    }
                }
            } else if (state.errorMessage != null && state.videos.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Search failed",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            MonochromeGlassPill(
                                label = "Retry",
                                icon = Icons.Rounded.Refresh,
                                selected = true,
                                onClick = { onSubmit(state.activeQuery ?: state.query) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = resultsListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp + extraBottomPadding)
                ) {
                    if (state.channels.isNotEmpty()) {
                        items(state.channels, key = { "search_channel_${it.url}" }) { channel ->
                            ChannelResultCard(
                                channel = channel,
                                onClick = { onChannelClick(channel.url) }
                            )
                        }
                    }

                    if (state.shorts.isNotEmpty()) {
                        item(key = "search_shorts_shelf") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayCircle,
                                        contentDescription = null,
                                        tint = MonochromeColors.PureLight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Shorts",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(state.shorts, key = { "search_short_${it.videoId}" }) { shortItem ->
                                        ShortThumbnailCard(
                                            short = shortItem,
                                            onClick = { onShortClick(shortItem) }
                                        )
                                    }
                                }
                                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                            }
                        }
                    }

                    items(state.videos, key = { "search_video_${it.url}" }) { video ->
                        CompactVideoRow(
                            video = video,
                            onClick = { onVideoClick(video.url) },
                            onMoreClick = onSaveToPlaylist?.let { cb -> { cb(video) } }
                        )
                    }

                    if (state.isLoadingMore) {
                        item(key = "search_loading_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MonochromeColors.PureLight)
                            }
                        }
                    }
                }
            }
        }

        if (showFilterDialog) {
            SearchFilterDialog(
                state = state,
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
}

@Composable
private fun SuggestionRow(
    text: String,
    isHistory: Boolean,
    onSearchClick: () -> Unit,
    onFillClick: () -> Unit,
    onDeleteClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSearchClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isHistory) Icons.Rounded.History else Icons.Rounded.Search,
            contentDescription = null,
            tint = MonochromeColors.Silver,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (onDeleteClick != null) {
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove",
                    tint = MonochromeColors.Ash,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        IconButton(
            onClick = onFillClick,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.NorthWest,
                contentDescription = "Fill query",
                tint = MonochromeColors.Silver,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SearchFilterDialog(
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
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .background(Color(0xF20B0B0F), RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Search Filters & Region", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MonochromeColors.Silver
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Text("Result Type", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchTypeFilter.entries.forEach { tf ->
                        MonochromeGlassPill(
                            label = tf.label,
                            selected = state.typeFilter == tf,
                            onClick = { onSelectTypeFilter(tf) }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Text("Video Duration", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchDurationFilter.entries.forEach { df ->
                        MonochromeGlassPill(
                            label = df.label,
                            selected = state.durationFilter == df,
                            onClick = { onSelectDurationFilter(df) }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Text("Sort Order", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchSortFilter.entries.forEach { sf ->
                        MonochromeGlassPill(
                            label = sf.label,
                            selected = state.sortFilter == sf,
                            onClick = { onSelectSortFilter(sf) }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Search & Content Region", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                    Text(
                        text = ContentRegions.labelForCode(currentRegionCode),
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.PureLight
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ContentRegions.OPTIONS.forEach { region ->
                        MonochromeGlassPill(
                            label = "${region.label} (${region.code})",
                            selected = currentRegionCode == region.code,
                            onClick = { onSelectRegion(region.code) }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MonochromeGlassPill(
                        label = "Reset Filters",
                        onClick = onResetFilters
                    )
                    MonochromeGlassPill(
                        label = "Apply",
                        selected = true,
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}
