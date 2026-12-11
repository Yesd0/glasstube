package com.glasstube.app.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill

enum class YouTubeWebSheetMode {
    SIGN_IN,
    CHANNEL_SWITCHER
}

private const val YOUTUBE_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fm.youtube.com%2F&hl=en"

private const val YOUTUBE_SWITCHER_URL =
    "https://www.youtube.com/channel_switcher?app=desktop&persist_app=1&next=https%3A%2F%2Fm.youtube.com%2F"

private const val CHROME_MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private const val CHROME_DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeSignInSheet(
    isConnecting: Boolean,
    errorMessage: String?,
    mode: YouTubeWebSheetMode = YouTubeWebSheetMode.SIGN_IN,
    onCookiesCaptured: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val startUrl = if (mode == YouTubeWebSheetMode.CHANNEL_SWITCHER) YOUTUBE_SWITCHER_URL else YOUTUBE_LOGIN_URL
    var pageProgress by remember { mutableIntStateOf(0) }
    var currentUrl by remember(mode) { mutableStateOf(startUrl) }
    var capturedLocally by remember(mode) { mutableStateOf(false) }
    var leftSwitcherOnce by remember(mode) { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun collectMergedYouTubeCookies(): String {
        val cm = CookieManager.getInstance()
        val www = cm.getCookie("https://www.youtube.com").orEmpty()
        val mobile = cm.getCookie("https://m.youtube.com").orEmpty()
        return when {
            www.contains("SAPISID=") || www.contains("__Secure-3PAPISID=") -> www
            mobile.contains("SAPISID=") || mobile.contains("__Secure-3PAPISID=") -> mobile
            www.isNotBlank() -> www
            else -> mobile
        }
    }

    fun hasAuthenticatedSession(cookieStr: String): Boolean {
        val hasSapisid = cookieStr.contains("SAPISID=") || cookieStr.contains("__Secure-3PAPISID=")
        val hasSid = cookieStr.contains("SID=") || cookieStr.contains("__Secure-3PSID=")
        return hasSapisid && hasSid
    }

    fun tryAutoComplete(url: String?) {
        if (capturedLocally || isConnecting) return
        val rawUrl = url.orEmpty()
        val host = runCatching { android.net.Uri.parse(rawUrl).host }.getOrNull().orEmpty()
        if (!host.endsWith("youtube.com")) return

        if (mode == YouTubeWebSheetMode.CHANNEL_SWITCHER) {
            // Stay open while user is actively choosing a channel on /channel_switcher or /signin_passive
            if (rawUrl.contains("channel_switcher") || rawUrl.contains("signin")) {
                return
            }
            if (!leftSwitcherOnce && rawUrl.contains("m.youtube.com") || rawUrl == "https://www.youtube.com/") {
                leftSwitcherOnce = true
            }
            if (!leftSwitcherOnce) return
        }

        val cookies = collectMergedYouTubeCookies()
        if (hasAuthenticatedSession(cookies)) {
            capturedLocally = true
            CookieManager.getInstance().flush()
            onCookiesCaptured(cookies)
        }
    }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack() && !capturedLocally && !isConnecting) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMonochromeBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close sign in",
                        tint = MonochromeColors.PureLight
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MonochromeColors.Silver,
                    modifier = Modifier.size(16.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (mode == YouTubeWebSheetMode.CHANNEL_SWITCHER) {
                            "Switch YouTube Channel"
                        } else {
                            "Sign in with YouTube"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (currentUrl.contains("youtube.com")) "youtube.com" else "accounts.google.com",
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.Silver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                MonochromeGlassPill(
                    label = "Connect",
                    icon = Icons.Rounded.CheckCircle,
                    onClick = {
                        val cookies = collectMergedYouTubeCookies()
                        if (hasAuthenticatedSession(cookies)) {
                            capturedLocally = true
                            CookieManager.getInstance().flush()
                            onCookiesCaptured(cookies)
                        } else {
                            webViewRef?.loadUrl("https://m.youtube.com/")
                        }
                    }
                )
            }

            if (pageProgress in 1..99 || isConnecting || capturedLocally) {
                LinearProgressIndicator(
                    progress = { if (isConnecting || capturedLocally) 1f else pageProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MonochromeColors.PureLight,
                    trackColor = MonochromeColors.Smoke
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MonochromeColors.PureLight,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                setSupportZoom(true)
                                builtInZoomControls = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                userAgentString = if (mode == YouTubeWebSheetMode.CHANNEL_SWITCHER) {
                                    CHROME_DESKTOP_UA
                                } else {
                                    CHROME_MOBILE_UA
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val target = request?.url?.toString().orEmpty()
                                    if (target.isNotBlank()) {
                                        currentUrl = target
                                        tryAutoComplete(target)
                                    }
                                    return false
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        tryAutoComplete(url)
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        tryAutoComplete(url)
                                    }
                                }
                            }

                            loadUrl(startUrl)
                            webViewRef = this
                        }
                    }
                )

                if (isConnecting || capturedLocally) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MonochromeColors.Obsidian.copy(alpha = 0.88f)),
                        contentAlignment = Alignment.Center
                    ) {
                        FrostedGlassCard(modifier = Modifier.padding(24.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    color = MonochromeColors.PureLight,
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = "Connecting Your YouTube Account",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Syncing profile and subscriptions...",
                                        style = MaterialTheme.typography.bodySmall,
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
}
