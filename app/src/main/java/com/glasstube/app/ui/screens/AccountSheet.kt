package com.glasstube.app.ui.screens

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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.account.AccountSession
import com.glasstube.app.ui.AccountUiState
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill

@Composable
fun AccountSheet(
    state: AccountUiState,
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
    var newAvatarUrl by rememberSaveable { mutableStateOf("") }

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
                    text = "Local Account",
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
                        placeholder = "glasstube",
                        onValueChange = { editUsername = it }
                    )
                    LocalTextField(
                        label = "Profile Picture URL (optional)",
                        value = editAvatarUrl,
                        placeholder = "https://...",
                        onValueChange = { editAvatarUrl = it }
                    )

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
                        LocalTextField(
                            label = "Avatar URL (optional)",
                            value = newAvatarUrl,
                            placeholder = "https://...",
                            onValueChange = { newAvatarUrl = it }
                        )
                        MonochromeGlassPill(
                            label = "Create Local Profile",
                            selected = true,
                            onClick = {
                                onCreateProfile(newDisplayName, newUsername, newAvatarUrl)
                                newDisplayName = ""
                                newUsername = ""
                                newAvatarUrl = ""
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
                .firstOrNull()?.uppercaseChar()?.toString() ?: "G"
            Text(
                text = ch,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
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
