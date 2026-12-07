package com.example.spotifyclone

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import com.example.spotifyclone.ui.components.CrankrMotion
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.spotifyclone.service.spotify.SpotifyExtractor
import com.example.spotifyclone.theme.SpotifyCloneTheme
import com.example.spotifyclone.ui.MainSpotifyApp
import com.example.spotifyclone.ui.screens.CrankrSplashScreen
import com.example.spotifyclone.ui.viewmodel.HomeViewModel
import com.example.spotifyclone.ui.viewmodel.PlayerViewModel
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val playerViewModel: PlayerViewModel by viewModels()
    private val homeViewModel: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SpotifyExtractor.init(this)

        // Private Analytics & Crashlytics (active on Release builds)
        runCatching {
            FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)
            FirebaseAnalytics.getInstance(this).setAnalyticsCollectionEnabled(true)
        }

        // Initialize high-performance Coil ImageLoader with hardware memory cache & 200ms crossfade
        val imageLoader = ImageLoader.Builder(this)
            .crossfade(true)
            .crossfade(200)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.05)
                    .build()
            }
            .respectCacheHeaders(false)
            .build()
        Coil.setImageLoader(imageLoader)

        handleIntent(intent)

        enableEdgeToEdge()
        setContent {
            SpotifyCloneTheme {
                var showSplash by remember { mutableStateOf(true) }

                LaunchedEffect(Unit) {
                    delay(1350)
                    showSplash = false
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MainSpotifyApp(
                            viewModel = playerViewModel,
                            homeViewModel = homeViewModel
                        )

                        AnimatedVisibility(
                            visible = showSplash,
                            enter = EnterTransition.None,
                            exit = fadeOut(
                                tween(durationMillis = 340, easing = CrankrMotion.EaseOutStrong)
                            ) + scaleOut(
                                targetScale = 1.04f,
                                animationSpec = tween(durationMillis = 340, easing = CrankrMotion.EaseOutStrong)
                            )
                        ) {
                            CrankrSplashScreen()
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val uri = intent?.data
        if (uri != null && isTrustedMediaUri(uri)) {
            playerViewModel.importPlaylistFromUrl(uri.toString())
        }
        val extraText = intent?.getStringExtra(Intent.EXTRA_TEXT)
        if (!extraText.isNullOrBlank()) {
            val extractedUrl = extractTrustedMediaUrl(extraText)
            if (extractedUrl != null) {
                playerViewModel.importPlaylistFromUrl(extractedUrl)
            }
        }
    }

    private fun isTrustedMediaUri(uri: Uri): Boolean {
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return host == "spotify.com" ||
            host.endsWith(".spotify.com") ||
            host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host == "youtu.be"
    }

    private fun extractTrustedMediaUrl(text: String): String? {
        val candidates = Regex("""https://[^\s]+""", RegexOption.IGNORE_CASE)
            .findAll(text)
            .map { it.value.trimEnd('.', ',', ')', ']', '"', '\'') }
        for (candidate in candidates) {
            val parsed = runCatching { Uri.parse(candidate) }.getOrNull() ?: continue
            if (isTrustedMediaUri(parsed)) return candidate
        }
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing && !playerViewModel.isPlaying.value) {
            com.example.spotifyclone.service.MusicPlaybackService.stop(this)
        }
    }
}
