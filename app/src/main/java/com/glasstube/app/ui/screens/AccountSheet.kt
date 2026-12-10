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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.ui.AccountUiState
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill

@Composable
fun AccountSheet(
    state: AccountUiState,
    onSignIn: (String, String) -> Unit,
    onRegister: (String, String, String, String, String) -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onSaveConfig: (String, String, String, String, String) -> Unit,
    onClearToken: () -> Unit,
    onSignOut: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    var isRegisterTab by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    var loginId by rememberSaveable { mutableStateOf("") }
    var loginPassword by rememberSaveable { mutableStateOf("") }

    var regUsername by rememberSaveable { mutableStateOf("") }
    var regEmail by rememberSaveable { mutableStateOf("") }
    var regDisplayName by rememberSaveable { mutableStateOf("") }
    var regAvatarUrl by rememberSaveable { mutableStateOf("") }
    var regPassword by rememberSaveable { mutableStateOf("") }

    var editDisplayName by remember(state.session.displayName) {
        mutableStateOf(state.session.displayName)
    }
    var editAvatarUrl by remember(state.session.avatarUrl) {
        mutableStateOf(state.session.avatarUrl)
    }

    var firebaseProjectId by remember(state.config.firebaseProjectId) {
        mutableStateOf(state.config.firebaseProjectId)
    }
    var firebaseApiKey by remember(state.config.firebaseApiKey) {
        mutableStateOf(state.config.firebaseApiKey)
    }
    var websiteUrl by remember(state.config.websiteUrl) {
        mutableStateOf(state.config.websiteUrl)
    }
    var githubRepo by remember(state.config.githubRepo) {
        mutableStateOf(state.config.githubRepo)
    }
    var githubToken by rememberSaveable { mutableStateOf("") }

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
                    text = "GlassTube Account",
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonochromeGlassPill(
                        label = "Website",
                        icon = Icons.Rounded.OpenInNew,
                        onClick = {
                            runCatching { uriHandler.openUri(state.config.websiteUrl) }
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

            if (state.session.isSignedIn) {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, MonochromeColors.SpecularBright, CircleShape)
                                    .background(MonochromeColors.GlassFillLow),
                                contentAlignment = Alignment.Center
                            ) {
                                if (state.session.avatarUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = state.session.avatarUrl,
                                        contentDescription = state.session.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val ch = (state.session.displayName.ifBlank { state.session.username })
                                        .firstOrNull()?.uppercaseChar()?.toString() ?: "G"
                                    Text(
                                        text = ch,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.session.displayName.ifBlank { state.session.username },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "@${state.session.username}" +
                                        if (state.session.email.isNotBlank()) " • ${state.session.email}" else "",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MonochromeGlassPill(
                                label = if (state.isBusy) "Syncing..." else "Sync Now",
                                icon = Icons.Rounded.CloudSync,
                                selected = true,
                                onClick = { if (!state.isBusy) onSyncNow() }
                            )
                            MonochromeGlassPill(
                                label = "Sign Out",
                                onClick = onSignOut
                            )
                        }
                    }
                }

                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Profile Settings",
                            style = MaterialTheme.typography.titleMedium
                        )
                        GlassTextField(
                            label = "Display Name",
                            value = editDisplayName,
                            placeholder = "Display name",
                            onValueChange = { editDisplayName = it }
                        )
                        GlassTextField(
                            label = "Profile Avatar Image URL",
                            value = editAvatarUrl,
                            placeholder = "https://...",
                            onValueChange = { editAvatarUrl = it }
                        )
                        MonochromeGlassPill(
                            label = if (state.isBusy) "Saving..." else "Save & Sync Profile",
                            selected = true,
                            onClick = {
                                if (!state.isBusy) {
                                    onUpdateProfile(editDisplayName, editAvatarUrl)
                                }
                            }
                        )
                    }
                }
            } else {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MonochromeGlassPill(
                                label = "Sign In",
                                icon = Icons.Rounded.Person,
                                selected = !isRegisterTab,
                                onClick = { isRegisterTab = false }
                            )
                            MonochromeGlassPill(
                                label = "Create Account",
                                selected = isRegisterTab,
                                onClick = { isRegisterTab = true }
                            )
                        }

                        if (!isRegisterTab) {
                            Text(
                                text = "Verify your account directly against the GitHub HTML site.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            GlassTextField(
                                label = "Username or Email",
                                value = loginId,
                                placeholder = "aditya or you@example.com",
                                onValueChange = { loginId = it }
                            )
                            GlassTextField(
                                label = "Password",
                                value = loginPassword,
                                placeholder = "Enter password",
                                isPassword = true,
                                onValueChange = { loginPassword = it }
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MonochromeGlassPill(
                                    label = if (state.isBusy) "Checking..." else "Verify & Sign In",
                                    selected = true,
                                    onClick = { if (!state.isBusy) onSignIn(loginId, loginPassword) }
                                )
                                if (state.isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MonochromeColors.PureLight,
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Create an account stored with PBKDF2-HMAC-SHA256 inside your GitHub HTML page.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            GlassTextField(
                                label = "Username",
                                value = regUsername,
                                placeholder = "aditya",
                                onValueChange = { regUsername = it }
                            )
                            GlassTextField(
                                label = "Email",
                                value = regEmail,
                                placeholder = "you@example.com",
                                onValueChange = { regEmail = it }
                            )
                            GlassTextField(
                                label = "Display Name",
                                value = regDisplayName,
                                placeholder = "Aditya",
                                onValueChange = { regDisplayName = it }
                            )
                            GlassTextField(
                                label = "Profile Avatar URL (optional)",
                                value = regAvatarUrl,
                                placeholder = "https://...",
                                onValueChange = { regAvatarUrl = it }
                            )
                            GlassTextField(
                                label = "Password",
                                value = regPassword,
                                placeholder = "At least 4 characters",
                                isPassword = true,
                                onValueChange = { regPassword = it }
                            )
                            MonochromeGlassPill(
                                label = if (state.isBusy) "Creating..." else "Create Account",
                                selected = true,
                                onClick = {
                                    if (!state.isBusy) {
                                        onRegister(
                                            regUsername,
                                            regEmail,
                                            regDisplayName,
                                            regAvatarUrl,
                                            regPassword
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }

            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSettings = !showSettings },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = MonochromeColors.PureLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Website & GitHub Sync Settings",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = if (showSettings) "Hide" else "Edit",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    Text(
                        text = when {
                            state.config.isFirebaseConfigured ->
                                "Backend: Firebase (${state.config.firebaseProjectId}) • Auth + Firestore Sync"
                            state.config.hasWriteToken ->
                                "Backend: GitHub HTML (${state.config.websiteUrl}) • Write token saved"
                            else ->
                                "Backend: GitHub HTML (${state.config.websiteUrl}) • Add Firebase or GitHub token below"
                        },
                        style = MaterialTheme.typography.labelSmall
                    )

                    if (showSettings) {
                        GlassTextField(
                            label = "Firebase Project ID (Recommended for Private Sync)",
                            value = firebaseProjectId,
                            placeholder = "my-glasstube-project",
                            onValueChange = { firebaseProjectId = it }
                        )
                        GlassTextField(
                            label = "Firebase Web API Key",
                            value = firebaseApiKey,
                            placeholder = "AIzaSy...",
                            onValueChange = { firebaseApiKey = it }
                        )
                        GlassTextField(
                            label = "Fallback Website URL",
                            value = websiteUrl,
                            placeholder = "https://yesd0.github.io/glasstube-web/",
                            onValueChange = { websiteUrl = it }
                        )
                        GlassTextField(
                            label = "GitHub Repo (owner/repo)",
                            value = githubRepo,
                            placeholder = "Yesd0/glasstube-web",
                            onValueChange = { githubRepo = it }
                        )
                        GlassTextField(
                            label = "GitHub Fine-Grained Token (optional if using GitHub HTML)",
                            value = githubToken,
                            placeholder = if (state.config.hasWriteToken) "Saved (enter new token to replace)" else "github_pat_...",
                            isPassword = true,
                            onValueChange = { githubToken = it }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MonochromeGlassPill(
                                label = "Save Settings",
                                selected = true,
                                onClick = {
                                    onSaveConfig(
                                        firebaseProjectId,
                                        firebaseApiKey,
                                        websiteUrl,
                                        githubRepo,
                                        githubToken
                                    )
                                    githubToken = ""
                                }
                            )
                            if (state.config.hasWriteToken) {
                                MonochromeGlassPill(
                                    label = "Clear Token",
                                    onClick = onClearToken
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassTextField(
    label: String,
    value: String,
    placeholder: String,
    isPassword: Boolean = false,
    onValueChange: (String) -> Unit
) {
    var reveal by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MonochromeColors.GlassFillLow)
                .border(1.dp, MonochromeColors.SpecularMid, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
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
                    visualTransformation = if (isPassword && !reveal) {
                        PasswordVisualTransformation()
                    } else {
                        VisualTransformation.None
                    },
                    keyboardOptions = if (isPassword) {
                        KeyboardOptions(keyboardType = KeyboardType.Password)
                    } else {
                        KeyboardOptions.Default
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (isPassword) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (reveal) "Hide password" else "Show password",
                    tint = MonochromeColors.Silver,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { reveal = !reveal }
                )
            }
        }
    }
}
