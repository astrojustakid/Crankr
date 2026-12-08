package com.example.spotifyclone.ui.components

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.spotifyclone.service.ytmusic.YouTubeMusicAuthManager
import com.example.spotifyclone.theme.*

private const val YTM_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fmusic.youtube.com%2F"

/**
 * YouTubeMusicLoginDialog:
 * Dialog WebView bergaya Crankr untuk login resmi ke YouTube Music.
 * Cookie sesi hanya disimpan lokal & terenkripsi di perangkat pengguna.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeMusicLoginDialog(
    onConnected: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val authManager = remember { YouTubeMusicAuthManager.getInstance(context) }
    var isLoading by remember { mutableStateOf(true) }
    var hasCapturedSession by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PitchBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Crankr Styled Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkCharcoal)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = CrimsonRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "HUBUNGKAN YOUTUBE MUSIC",
                            fontFamily = CrankrDisplayFont,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = TextWhite
                        )
                        Text(
                            text = "Sesi disimpan lokal & terenkripsi di HP ini",
                            fontFamily = CrankrBodyFont,
                            fontSize = 10.5.sp,
                            color = TextSecondary
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (isLoading) {
                LinearProgressIndicator(
                    color = CrimsonRed,
                    trackColor = DarkCharcoal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }

            // Official Google / YouTube Music WebView
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.userAgentString = YouTubeMusicAuthManager.CHROME_MOBILE_UA
                        settings.setSupportMultipleWindows(false)

                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                return false
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                isLoading = false

                                if (!hasCapturedSession && url != null && url.contains("music.youtube.com")) {
                                    val cookie = CookieManager.getInstance()
                                        .getCookie("https://music.youtube.com")
                                    if (authManager.hasValidAuthCookie(cookie)) {
                                        hasCapturedSession = true
                                        authManager.saveSessionCookie(cookie!!)
                                        Toast.makeText(
                                            ctx,
                                            "YouTube Music terhubung! Menyinkronkan library...",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        onConnected()
                                    }
                                }
                            }
                        }

                        loadUrl(YTM_LOGIN_URL)
                    }
                }
            )
        }
    }
}
