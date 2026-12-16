package com.glasstube.app.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.account.AccountSession
import com.glasstube.app.data.account.YouTubeChannelOption
import com.glasstube.app.ui.AccountUiState
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Authentic YouTube-style Account & Channel Switcher screen with monochrome liquid-glass styling.
 * Keeps edit/create profile forms neatly collapsed until requested so the view stays clean and fluid.
 */
@Composable
fun AccountSheet(
    state: AccountUiState,
    onOpenYouTubeSignIn: () -> Unit,
    onOpenYouTubeChannelSwitcher: () -> Unit = {},
    onSyncYouTube: () -> Unit,
    onDisconnectYouTube: () -> Unit,
    onOpenYourChannel: () -> Unit,
    onSwitchYouTubeChannel: (YouTubeChannelOption) -> Unit = {},
    onUpdateProfile: (String, String, String) -> Unit,
    onCreateProfile: (String, String, String) -> Unit,
    onSwitchProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    extraBottomPadding: Dp = 0.dp
) {
    var editDisplayName by remember(state.session.id, state.session.displayName) {
        mutableStateOf(state.session.displayName)
    }
    var editUsername by remember(state.session.id, state.session.username) {
        mutableStateOf(state.session.username)
    }
    var editAvatarUrl by remember(state.session.id, state.session.avatarUrl) {
        mutableStateOf(state.session.avatarUrl)
    }

    var showEditActiveForm by rememberSaveable { mutableStateOf(false) }
    var showNewForm by rememberSaveable { mutableStateOf(false) }
    var newDisplayName by rememberSaveable { mutableStateOf("") }
    var newUsername by rememberSaveable { mutableStateOf("") }
    var newAvatarPath by rememberSaveable { mutableStateOf("") }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { pickedUri: Uri? ->
        if (pickedUri != null) {
            scope.launch {
                val savedUri = copyPickedImageToAppStorage(context, pickedUri)
                if (savedUri.isNotBlank()) {
                    editAvatarUrl = savedUri
                    onUpdateProfile(editDisplayName, editUsername, savedUri)
                }
            }
        }
    }

    val newProfilePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { pickedUri: Uri? ->
        if (pickedUri != null) {
            scope.launch {
                val savedUri = copyPickedImageToAppStorage(context, pickedUri)
                if (savedUri.isNotBlank()) {
                    newAvatarPath = savedUri
                }
            }
        }
    }

    val yt = state.youtubeAccount
    val headerAvatar = if (yt.isConnected && yt.avatarUrl.isNotBlank()) yt.avatarUrl else state.session.avatarUrl
    val headerName = if (yt.isConnected && yt.displayName.isNotBlank()) yt.displayName else state.session.displayName
    val headerHandle = if (yt.isConnected && yt.handle.isNotBlank()) yt.handle else "@${state.session.username}"

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMonochromeBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Minimal YouTube-style top sheet bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = MonochromeColors.PureLight,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = "Accounts",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                IconButton(
                    onClick = {
                        onClose()
                        onOpenSettings()
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MonochromeColors.PureLight,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = MonochromeColors.SpecularDim)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (state.statusMessage != null) {
                    FrostedGlassCard(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.statusMessage,
                            style = MaterialTheme.typography.bodySmall.copy(color = MonochromeColors.PureLight),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                // Active Identity Hero Card (mimics YouTube mobile signed-in header)
                FrostedGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (yt.isConnected) onOpenYourChannel() else showEditActiveForm = !showEditActiveForm
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(MonochromeColors.Graphite)
                                    .border(1.2.dp, MonochromeColors.SpecularBright, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (headerAvatar.isNotBlank()) {
                                    AsyncImage(
                                        model = headerAvatar,
                                        contentDescription = headerName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val ch = headerName.firstOrNull()?.uppercaseChar()?.toString() ?: "P"
                                    Text(
                                        text = ch,
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = headerName.ifBlank { "PixcleTube User" },
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (yt.isConnected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Connected",
                                            tint = MonochromeColors.PureLight,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = headerHandle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MonochromeColors.Silver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (yt.isConnected) "View your channel" else "Local profile • Tap to edit",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = MonochromeColors.PureLight.copy(alpha = 0.88f)
                                    )
                                )
                            }

                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MonochromeColors.Silver
                            )
                        }

                        if (!yt.isConnected) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MonochromeGlassPill(
                                    label = "Sign in with YouTube",
                                    icon = Icons.Rounded.Login,
                                    selected = true,
                                    onClick = onOpenYouTubeSignIn
                                )
                                MonochromeGlassPill(
                                    label = if (showEditActiveForm) "Hide edit" else "Edit profile",
                                    icon = Icons.Rounded.Edit,
                                    onClick = { showEditActiveForm = !showEditActiveForm }
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MonochromeGlassPill(
                                    label = if (state.isConnectingYouTube) "Syncing..." else "Sync",
                                    icon = Icons.Rounded.Refresh,
                                    selected = true,
                                    onClick = { if (!state.isConnectingYouTube) onSyncYouTube() }
                                )
                                MonochromeGlassPill(
                                    label = "Sign out",
                                    icon = Icons.Rounded.Logout,
                                    onClick = onDisconnectYouTube
                                )
                                MonochromeGlassPill(
                                    label = "Edit",
                                    icon = Icons.Rounded.Edit,
                                    onClick = { showEditActiveForm = !showEditActiveForm }
                                )
                            }
                        }
                    }
                }

                // YouTube Channel Switcher Group
                if (yt.isConnected) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (yt.availableChannels.size > 1) {
                                "Your YouTube channels (${yt.availableChannels.size})"
                            } else {
                                "YouTube channel"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MonochromeColors.Silver,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )

                        FrostedGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                yt.availableChannels.forEachIndexed { idx, channel ->
                                    val isCurrent = channel.isSelected ||
                                        (yt.selectedPageId.isNotBlank() && channel.pageId == yt.selectedPageId)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isCurrent) MonochromeColors.GlassFillLow else Color.Transparent)
                                            .clickable { onSwitchYouTubeChannel(channel) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MonochromeColors.Graphite)
                                                .border(
                                                    width = if (isCurrent) 1.2.dp else 0.7.dp,
                                                    color = if (isCurrent) MonochromeColors.SpecularBright else MonochromeColors.SpecularDim,
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (channel.avatarUrl.isNotBlank()) {
                                                AsyncImage(
                                                    model = channel.avatarUrl,
                                                    contentDescription = channel.displayName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.AccountCircle,
                                                    contentDescription = null,
                                                    tint = MonochromeColors.PureLight,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = channel.displayName,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (channel.handle.isNotBlank()) {
                                                Text(
                                                    text = channel.handle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MonochromeColors.Silver,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (isCurrent) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Active channel",
                                                tint = MonochromeColors.PureLight,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    if (idx < yt.availableChannels.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 0.6.dp,
                                            color = MonochromeColors.SpecularDim,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        )
                                    }
                                }

                                HorizontalDivider(thickness = 0.6.dp, color = MonochromeColors.SpecularDim)
                                AccountMenuRow(
                                    icon = Icons.Rounded.SwitchAccount,
                                    title = "Find or switch all YouTube channels",
                                    subtitle = "Refresh brand & secondary channels",
                                    onClick = onOpenYouTubeChannelSwitcher
                                )
                            }
                        }
                    }
                }

                // Local Profiles Switcher (clean grouped list + collapsible Create/Edit drawers)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Device profiles (${state.profiles.size})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MonochromeColors.Silver
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { showNewForm = !showNewForm }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (showNewForm) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MonochromeColors.PureLight,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (showNewForm) "Cancel" else "Add",
                                style = MaterialTheme.typography.labelMedium.copy(color = MonochromeColors.PureLight)
                            )
                        }
                    }

                    FrostedGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            state.profiles.forEachIndexed { idx, profile ->
                                val active = profile.id == state.session.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (active) MonochromeColors.GlassFillLow else Color.Transparent)
                                        .clickable { onSwitchProfile(profile.id) }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ProfileAvatarBadge(session = profile, sizeDp = 38)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profile.displayName,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "@${profile.username}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MonochromeColors.Silver
                                        )
                                    }
                                    if (active) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Active",
                                            tint = MonochromeColors.PureLight,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else if (profile.id != AccountSession.DEFAULT_PROFILE_ID) {
                                        IconButton(
                                            onClick = { onDeleteProfile(profile.id) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete profile",
                                                tint = MonochromeColors.Silver,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                if (idx < state.profiles.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.6.dp,
                                        color = MonochromeColors.SpecularDim,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Collapsible "Edit active profile" drawer
                AnimatedVisibility(
                    visible = showEditActiveForm,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    FrostedGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showEditActiveForm = false },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Edit active profile", style = MaterialTheme.typography.titleSmall)
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Collapse",
                                    tint = MonochromeColors.Silver
                                )
                            }
                            LocalTextField(
                                label = "Display Name",
                                value = editDisplayName,
                                placeholder = "Your Name",
                                onValueChange = { editDisplayName = it }
                            )
                            LocalTextField(
                                label = "Handle (@username)",
                                value = editUsername,
                                placeholder = "pixcletube",
                                onValueChange = { editUsername = it }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MonochromeGlassPill(
                                    label = if (editAvatarUrl.isBlank()) "Upload photo" else "Change photo",
                                    icon = Icons.Rounded.PhotoLibrary,
                                    onClick = { activePhotoPicker.launch("image/*") }
                                )
                                if (editAvatarUrl.isNotBlank()) {
                                    MonochromeGlassPill(
                                        label = "Remove",
                                        icon = Icons.Rounded.DeleteOutline,
                                        onClick = {
                                            editAvatarUrl = ""
                                            onUpdateProfile(editDisplayName, editUsername, "")
                                        }
                                    )
                                }
                            }
                            MonochromeGlassPill(
                                label = "Save changes",
                                icon = Icons.Rounded.Check,
                                selected = true,
                                onClick = {
                                    onUpdateProfile(editDisplayName, editUsername, editAvatarUrl)
                                    showEditActiveForm = false
                                }
                            )
                        }
                    }
                }

                // Collapsible "Create new profile" drawer
                AnimatedVisibility(
                    visible = showNewForm,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    FrostedGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("New device profile", style = MaterialTheme.typography.titleSmall)
                            LocalTextField(
                                label = "Profile Name",
                                value = newDisplayName,
                                placeholder = "Personal",
                                onValueChange = { newDisplayName = it }
                            )
                            LocalTextField(
                                label = "Handle",
                                value = newUsername,
                                placeholder = "personal",
                                onValueChange = { newUsername = it }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MonochromeGlassPill(
                                    label = if (newAvatarPath.isBlank()) "Upload photo" else "Photo selected",
                                    icon = Icons.Rounded.PhotoLibrary,
                                    selected = newAvatarPath.isNotBlank(),
                                    onClick = { newProfilePhotoPicker.launch("image/*") }
                                )
                                if (newAvatarPath.isNotBlank()) {
                                    MonochromeGlassPill(
                                        label = "Clear",
                                        icon = Icons.Rounded.DeleteOutline,
                                        onClick = { newAvatarPath = "" }
                                    )
                                }
                            }
                            MonochromeGlassPill(
                                label = "Create profile",
                                icon = Icons.Rounded.Add,
                                selected = true,
                                onClick = {
                                    onCreateProfile(newDisplayName, newUsername, newAvatarPath)
                                    newDisplayName = ""
                                    newUsername = ""
                                    newAvatarPath = ""
                                    showNewForm = false
                                }
                            )
                        }
                    }
                }

                // YouTube-style clean footer action list
                FrostedGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        AccountMenuRow(
                            icon = Icons.Rounded.Tv,
                            title = "Your channel",
                            subtitle = if (yt.isConnected) "Videos, playlists & uploads" else "Connect YouTube to sync channel",
                            onClick = onOpenYourChannel
                        )
                        HorizontalDivider(
                            thickness = 0.6.dp,
                            color = MonochromeColors.SpecularDim,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        AccountMenuRow(
                            icon = Icons.Rounded.Edit,
                            title = "Edit local profile",
                            subtitle = "${state.session.displayName} (@${state.session.username})",
                            trailingIcon = if (showEditActiveForm) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            onClick = { showEditActiveForm = !showEditActiveForm }
                        )
                        HorizontalDivider(
                            thickness = 0.6.dp,
                            color = MonochromeColors.SpecularDim,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        AccountMenuRow(
                            icon = Icons.Rounded.Settings,
                            title = "Settings",
                            subtitle = "Quality, audio tracks, region, app icon",
                            onClick = {
                                onClose()
                                onOpenSettings()
                            }
                        )
                    }
                }

                if (extraBottomPadding > 0.dp) {
                    Spacer(modifier = Modifier.height(extraBottomPadding))
                }
            }
        }
    }
}

@Composable
private fun AccountMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailingIcon: ImageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MonochromeColors.PureLight,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MonochromeColors.Silver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = trailingIcon,
            contentDescription = null,
            tint = MonochromeColors.Ash,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ProfileAvatarBadge(session: AccountSession, sizeDp: Int) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .border(1.dp, MonochromeColors.SpecularBright, CircleShape)
            .background(MonochromeColors.Graphite),
        contentAlignment = Alignment.Center
    ) {
        if (session.avatarUrl.isNotBlank()) {
            AsyncImage(
                model = session.avatarUrl,
                contentDescription = session.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val ch = session.displayName.ifBlank { session.username }
                .firstOrNull()?.uppercaseChar()?.toString() ?: "P"
            Text(
                text = ch,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

private suspend fun copyPickedImageToAppStorage(context: Context, uri: Uri): String =
    withContext(Dispatchers.IO) {
        runCatching {
            val avatarsDir = File(context.filesDir, "avatars").apply { mkdirs() }
            val dest = File(avatarsDir, "avatar_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (dest.exists() && dest.length() > 0L) Uri.fromFile(dest).toString() else ""
        }.getOrDefault("")
    }

@Composable
private fun LocalTextField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MonochromeColors.Silver)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MonochromeColors.GlassFillLow)
                .border(1.dp, MonochromeColors.SpecularMid, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium.copy(color = MonochromeColors.Ash)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MonochromeColors.PureLight
                ),
                cursorBrush = SolidColor(MonochromeColors.PureLight),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
