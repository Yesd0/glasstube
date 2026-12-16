package com.glasstube.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.AudioTrackPreferences
import com.glasstube.app.data.extractor.ContentRegions
import com.glasstube.app.data.local.AppIconOption
import com.glasstube.app.data.local.AppSettingsState
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: AppSettingsState,
    onSelectAppIcon: (AppIconOption) -> Unit,
    onUploadCustomIcon: (Uri) -> Unit = {},
    onClearCustomIcon: () -> Unit = {},
    onPinCustomIconShortcut: () -> Unit = {},
    onSelectDefaultQuality: (String) -> Unit,
    onSelectPreferredVideoAudio: (String) -> Unit = {},
    onSelectPreferredShortsAudio: (String) -> Unit = {},
    onSelectContentRegion: (String) -> Unit = {},
    onSelectSkipSeconds: (Int) -> Unit,
    onToggleAutoPip: (Boolean) -> Unit,
    onToggleStartAudioOnly: (Boolean) -> Unit,
    onSetRefractionLevel: (Float) -> Unit,
    onClearHistory: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    extraBottomPadding: Dp = 0.dp
) {
    val qualityChoices = listOf("Auto", "2160p", "1080p", "720p", "480p")
    val skipChoices = listOf(5, 10, 15, 30)
    val customIconPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onUploadCustomIcon(uri)
        }
    }
    var refractionDraft by remember(state.edgeRefractionLevel) {
        mutableFloatStateOf(state.edgeRefractionLevel)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMonochromeBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(1.dp, MonochromeColors.SpecularBright, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MonochromeColors.PureLight
                    )
                }
                Text("App Settings", style = MaterialTheme.typography.headlineSmall)
            }

            // App Icon Switcher
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("App Launcher Icon", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Switch between monochrome pixel-art YT icons. Your launcher may take a few seconds to refresh.",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    AppIconOption.entries.forEach { option ->
                        val selected = option.id == state.selectedIconId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) MonochromeColors.GlassFillLow else Color.Transparent)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) MonochromeColors.SpecularBright else MonochromeColors.SpecularDim,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onSelectAppIcon(option) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelIconPreview(option = option, modifier = Modifier.size(44.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(option.label, style = MaterialTheme.typography.titleMedium)
                                Text(option.description, style = MaterialTheme.typography.labelSmall)
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Active",
                                    tint = MonochromeColors.PureLight
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)

                    Text("Custom App Icon Image", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Upload any image from your device for PixcleTube's logo and pin it as a home-screen shortcut icon.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MonochromeColors.Silver
                    )
                    if (state.customIconPath.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = state.customIconPath,
                                contentDescription = "Custom icon",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, MonochromeColors.SpecularBright, RoundedCornerShape(14.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MonochromeGlassPill(
                                    label = "Add to Home Screen",
                                    icon = Icons.Rounded.AddToHomeScreen,
                                    selected = true,
                                    onClick = onPinCustomIconShortcut
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MonochromeGlassPill(
                                        label = "Change",
                                        icon = Icons.Rounded.PhotoLibrary,
                                        onClick = { customIconPicker.launch("image/*") }
                                    )
                                    MonochromeGlassPill(
                                        label = "Reset",
                                        icon = Icons.Rounded.DeleteOutline,
                                        onClick = onClearCustomIcon
                                    )
                                }
                            }
                        }
                    } else {
                        MonochromeGlassPill(
                            label = "Upload Icon from Device",
                            icon = Icons.Rounded.PhotoLibrary,
                            onClick = { customIconPicker.launch("image/*") }
                        )
                    }
                }
            }

            // Playback Preferences
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Playback", style = MaterialTheme.typography.titleMedium)

                    Text("Preferred Resolution", style = MaterialTheme.typography.labelSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        qualityChoices.take(3).forEach { q ->
                            MonochromeGlassPill(
                                label = q,
                                selected = state.defaultQualityLabel == q,
                                onClick = { onSelectDefaultQuality(q) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        qualityChoices.drop(3).forEach { q ->
                            MonochromeGlassPill(
                                label = q,
                                selected = state.defaultQualityLabel == q,
                                onClick = { onSelectDefaultQuality(q) }
                            )
                        }
                    }

                    HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Preferred Audio (Videos)", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = AudioTrackPreferences.labelForCode(state.preferredVideoAudioCode),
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
                        AudioTrackPreferences.LANGUAGES.forEach { lang ->
                            MonochromeGlassPill(
                                label = lang.label,
                                selected = state.preferredVideoAudioCode == lang.code,
                                onClick = { onSelectPreferredVideoAudio(lang.code) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Preferred Audio (Shorts)", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = AudioTrackPreferences.labelForCode(state.preferredShortsAudioCode),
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
                        AudioTrackPreferences.LANGUAGES.forEach { lang ->
                            MonochromeGlassPill(
                                label = lang.label,
                                selected = state.preferredShortsAudioCode == lang.code,
                                onClick = { onSelectPreferredShortsAudio(lang.code) }
                            )
                        }
                    }

                    HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Content Region", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = ContentRegions.labelForCode(state.contentRegionCode),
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
                                selected = state.contentRegionCode == region.code,
                                onClick = { onSelectContentRegion(region.code) }
                            )
                        }
                    }

                    HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)

                    Text("Double-Tap Seek Step", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        skipChoices.forEach { sec ->
                            MonochromeGlassPill(
                                label = "${sec}s",
                                selected = state.skipSeconds == sec,
                                onClick = { onSelectSkipSeconds(sec) }
                            )
                        }
                    }

                    HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto Picture-in-Picture", style = MaterialTheme.typography.titleMedium)
                            Text("Enter PiP automatically when leaving expanded video", style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(
                            checked = state.autoPip,
                            onCheckedChange = onToggleAutoPip,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MonochromeColors.Obsidian,
                                checkedTrackColor = MonochromeColors.PureLight,
                                uncheckedThumbColor = MonochromeColors.Silver,
                                uncheckedTrackColor = MonochromeColors.Smoke
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Default Audio-Only Mode", style = MaterialTheme.typography.titleMedium)
                            Text("Start streams in Audio-Only saver mode", style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(
                            checked = state.startAudioOnly,
                            onCheckedChange = onToggleStartAudioOnly,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MonochromeColors.Obsidian,
                                checkedTrackColor = MonochromeColors.PureLight,
                                uncheckedThumbColor = MonochromeColors.Silver,
                                uncheckedTrackColor = MonochromeColors.Smoke
                            )
                        )
                    }
                }
            }

            // Liquid Glass Edge Light Bending
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Glass Edge Refraction", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${(refractionDraft * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Slider(
                        value = refractionDraft,
                        onValueChange = { refractionDraft = it.coerceIn(0.4f, 1.4f) },
                        onValueChangeFinished = { onSetRefractionLevel(refractionDraft) },
                        valueRange = 0.4f..1.4f,
                        colors = SliderDefaults.colors(
                            thumbColor = MonochromeColors.PureLight,
                            activeTrackColor = MonochromeColors.PureLight,
                            inactiveTrackColor = MonochromeColors.GlassFillMid
                        )
                    )
                }
            }

            // Data Management
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Storage & History", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonochromeGlassPill(
                            label = "Clear Watch History",
                            icon = Icons.Rounded.DeleteOutline,
                            onClick = onClearHistory
                        )
                        MonochromeGlassPill(
                            label = "Clear Search",
                            icon = Icons.Rounded.DeleteOutline,
                            onClick = onClearSearchHistory
                        )
                    }
                }
            }

            // App Credit
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("PixcleTube", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Crafted by Aditya / Om",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (extraBottomPadding > 0.dp) {
                Spacer(modifier = Modifier.height(extraBottomPadding))
            }
        }
    }
}

@Composable
private fun PixelIconPreview(option: AppIconOption, modifier: Modifier = Modifier) {
    val bgColor = if (option == AppIconOption.INVERTED_LIGHT) Color(0xFFF5F5F7) else Color(0xFF060608)
    val fgColor = if (option == AppIconOption.INVERTED_LIGHT) Color(0xFF08080A) else Color(0xFFF5F5F7)
    val cutColor = if (option == AppIconOption.INVERTED_LIGHT) Color(0xFFF5F5F7) else Color(0xFF000000)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, MonochromeColors.SpecularMid, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val u = size.width / 12f
            when (option) {
                AppIconOption.PIXEL_MONO, AppIconOption.INVERTED_LIGHT -> {
                    drawRect(fgColor, Offset(2f * u, 3f * u), Size(8f * u, 6f * u))
                    drawRect(cutColor, Offset(4.8f * u, 4.3f * u), Size(1f * u, 3.4f * u))
                    drawRect(cutColor, Offset(5.8f * u, 4.8f * u), Size(1f * u, 2.4f * u))
                    drawRect(cutColor, Offset(6.8f * u, 5.4f * u), Size(1f * u, 1.2f * u))
                }
                AppIconOption.OBSIDIAN_OUTLINE -> {
                    drawRect(fgColor, Offset(2f * u, 3f * u), Size(8f * u, 0.8f * u))
                    drawRect(fgColor, Offset(2f * u, 8.2f * u), Size(8f * u, 0.8f * u))
                    drawRect(fgColor, Offset(2f * u, 3f * u), Size(0.8f * u, 6f * u))
                    drawRect(fgColor, Offset(9.2f * u, 3f * u), Size(0.8f * u, 6f * u))
                    drawRect(fgColor, Offset(4.8f * u, 4.5f * u), Size(0.9f * u, 3f * u))
                    drawRect(fgColor, Offset(5.7f * u, 5.0f * u), Size(0.9f * u, 2f * u))
                    drawRect(fgColor, Offset(6.6f * u, 5.5f * u), Size(0.9f * u, 1f * u))
                }
                AppIconOption.DOT_MATRIX -> {
                    val dot = Color(0xFF8C8C96)
                    for (x in listOf(2f, 4f, 6f, 8f, 9.2f)) {
                        drawRect(dot, Offset(x * u, 3f * u), Size(0.8f * u, 0.8f * u))
                        drawRect(dot, Offset(x * u, 8.2f * u), Size(0.8f * u, 0.8f * u))
                    }
                    drawRect(fgColor, Offset(4.8f * u, 4.4f * u), Size(0.8f * u, 0.8f * u))
                    drawRect(fgColor, Offset(4.8f * u, 5.6f * u), Size(0.8f * u, 0.8f * u))
                    drawRect(fgColor, Offset(4.8f * u, 6.8f * u), Size(0.8f * u, 0.8f * u))
                    drawRect(fgColor, Offset(6.0f * u, 5.0f * u), Size(0.8f * u, 0.8f * u))
                    drawRect(fgColor, Offset(6.0f * u, 6.2f * u), Size(0.8f * u, 0.8f * u))
                    drawRect(fgColor, Offset(7.2f * u, 5.6f * u), Size(0.8f * u, 0.8f * u))
                }
            }
        }
    }
}
