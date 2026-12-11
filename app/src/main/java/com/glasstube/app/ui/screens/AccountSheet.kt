package com.glasstube.app.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
    modifier: Modifier = Modifier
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Account",
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonochromeGlassPill(
                        label = "Settings",
                        icon = Icons.Rounded.Settings,
                        onClick = {
                            onClose()
                            onOpenSettings()
                        }
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.dp, MonochromeColors.SpecularBright, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MonochromeColors.PureLight
                        )
                    }
                }
            }

            if (state.statusMessage != null) {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodyMedium.copy(color = MonochromeColors.PureLight),
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Connected YouTube Account Card (WebView Cookie Sign-In)
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                val yt = state.youtubeAccount
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(MonochromeColors.Graphite)
                                .border(1.dp, MonochromeColors.SpecularBright, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (yt.isConnected && yt.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = yt.avatarUrl,
                                    contentDescription = yt.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = MonochromeColors.PureLight,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (yt.isConnected) yt.displayName.ifBlank { "YouTube Connected" } else "YouTube Account",
                                    style = MaterialTheme.typography.titleMedium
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
                                text = if (yt.isConnected) {
                                    "${yt.handle.ifBlank { "Signed in" }} • Likes, Subs & Live Chat synced"
                                } else {
                                    "Sign in inside PixcleTube to sync subscriptions, like videos, open Your Channel, and chat live."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MonochromeColors.Silver
                            )
                        }
                    }

                    if (!yt.isConnected) {
                        MonochromeGlassPill(
                            label = "Sign in with YouTube",
                            icon = Icons.Rounded.Login,
                            selected = true,
                            onClick = onOpenYouTubeSignIn
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MonochromeGlassPill(
                                label = "Your Channel",
                                icon = Icons.Rounded.Tv,
                                selected = true,
                                onClick = onOpenYourChannel
                            )
                            MonochromeGlassPill(
                                label = if (state.isConnectingYouTube) "Syncing..." else "Sync",
                                icon = Icons.Rounded.Refresh,
                                onClick = { if (!state.isConnectingYouTube) onSyncYouTube() }
                            )
                            MonochromeGlassPill(
                                label = "Sign out",
                                icon = Icons.Rounded.Logout,
                                onClick = onDisconnectYouTube
                            )
                        }

                        Text(
                            text = if (yt.availableChannels.size > 1) {
                                "Switch YouTube Channel (${yt.availableChannels.size})"
                            } else {
                                "Your YouTube Channels"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MonochromeColors.Silver
                        )

                        yt.availableChannels.forEach { channel ->
                            val isCurrent = channel.isSelected ||
                                (yt.selectedPageId.isNotBlank() && channel.pageId == yt.selectedPageId)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isCurrent) MonochromeColors.GlassFillLow else Color.Transparent)
                                    .border(
                                        width = 1.dp,
                                        color = if (isCurrent) MonochromeColors.SpecularBright else MonochromeColors.SpecularDim,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSwitchYouTubeChannel(channel) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MonochromeColors.Graphite),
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
                                            tint = MonochromeColors.PureLight
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = channel.displayName,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    if (channel.handle.isNotBlank()) {
                                        Text(
                                            text = channel.handle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MonochromeColors.Silver
                                        )
                                    }
                                }
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Active channel",
                                        tint = MonochromeColors.PureLight
                                    )
                                }
                            }
                        }

                        MonochromeGlassPill(
                            label = "Switch / Find All Channels (YouTube)",
                            icon = Icons.Rounded.Refresh,
                            onClick = onOpenYouTubeChannelSwitcher
                        )
                    }
                }
            }

            // Active Profile Header + Edit
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ProfileAvatarBadge(session = state.session, sizeDp = 56)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.session.displayName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "@${state.session.username} • Local Account",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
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
                            label = if (editAvatarUrl.isBlank()) "Upload Profile Pic" else "Change Photo",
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
                        label = "Save Local Profile",
                        icon = Icons.Rounded.Check,
                        selected = true,
                        onClick = {
                            onUpdateProfile(editDisplayName, editUsername, editAvatarUrl)
                        }
                    )
                }
            }

            // Switch / Create Local Profiles
            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Local Profiles (${state.profiles.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        MonochromeGlassPill(
                            label = if (showNewForm) "Cancel" else "New",
                            icon = if (showNewForm) Icons.Rounded.Close else Icons.Rounded.Add,
                            onClick = { showNewForm = !showNewForm }
                        )
                    }

                    if (showNewForm) {
                        LocalTextField(
                            label = "New Profile Name",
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
                                label = if (newAvatarPath.isBlank()) "Upload Photo" else "Photo Selected",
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
                            label = "Create Local Profile",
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

                    state.profiles.forEach { profile ->
                        val active = profile.id == state.session.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) MonochromeColors.GlassFillLow else Color.Transparent)
                                .border(
                                    width = 1.dp,
                                    color = if (active) MonochromeColors.SpecularBright else MonochromeColors.SpecularDim,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onSwitchProfile(profile.id) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileAvatarBadge(session = profile, sizeDp = 40)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
                                Text("@${profile.username}", style = MaterialTheme.typography.labelSmall)
                            }
                            if (active) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Active",
                                    tint = MonochromeColors.PureLight
                                )
                            } else if (profile.id != AccountSession.DEFAULT_PROFILE_ID) {
                                IconButton(onClick = { onDeleteProfile(profile.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete profile",
                                        tint = MonochromeColors.Silver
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
        Text(text = label, style = MaterialTheme.typography.labelSmall)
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
