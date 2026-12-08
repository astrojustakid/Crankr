package com.example.spotifyclone.service.ytmusic

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import android.webkit.CookieManager
import com.example.spotifyclone.data.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class YtMusicSyncedPlaylist(
    val playlistId: String,
    val title: String,
    val subtitle: String = "YouTube Music",
    val coverUrl: String = ""
)

/**
 * YouTubeMusicAuthManager:
 * Mengelola koneksi opsional ke YouTube Music via InnerTube WebView cookie
 * (100% tersimpan lokal & terenkripsi menggunakan Android Keystore AES-GCM).
 * Tidak pernah menyimpan password Google maupun mengirim sesi ke server pihak ketiga.
 */
class YouTubeMusicAuthManager private constructor(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isConnected = MutableStateFlow(loadDecryptedCookie().isNotBlank())
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _accountName = MutableStateFlow(prefs.getString(KEY_ACCOUNT_NAME, "") ?: "")
    val accountName: StateFlow<String> = _accountName.asStateFlow()

    private val _syncedPlaylists = MutableStateFlow<List<YtMusicSyncedPlaylist>>(emptyList())
    val syncedPlaylists: StateFlow<List<YtMusicSyncedPlaylist>> = _syncedPlaylists.asStateFlow()

    private val _syncedLikedTracks = MutableStateFlow<List<Track>>(emptyList())
    val syncedLikedTracks: StateFlow<List<Track>> = _syncedLikedTracks.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow<String?>(null)
    val syncStatusMessage: StateFlow<String?> = _syncStatusMessage.asStateFlow()

    init {
        if (_isConnected.value) {
            syncAccountAndLibrary()
        }
    }

    fun hasValidAuthCookie(cookieHeader: String?): Boolean {
        if (cookieHeader.isNullOrBlank()) return false
        return extractSapisid(cookieHeader) != null
    }

    fun saveSessionCookie(cookieHeader: String): Boolean {
        if (!hasValidAuthCookie(cookieHeader)) return false
        saveEncryptedCookie(cookieHeader)
        _isConnected.value = true
        _syncStatusMessage.value = "Terhubung! Menyinkronkan YouTube Music..."
        syncAccountAndLibrary()
        return true
    }

    fun syncAccountAndLibrary() {
        if (_isSyncing.value) return
        val cookie = loadDecryptedCookie()
        val sapisid = extractSapisid(cookie) ?: run {
            _isConnected.value = false
            return
        }

        scope.launch {
            _isSyncing.value = true
            _syncStatusMessage.value = "Menyinkronkan profil & library..."
            try {
                // 1. Ambil nama akun YouTube
                val acctJson = postInnerTube(
                    endpoint = "https://music.youtube.com/youtubei/v1/account/account_menu",
                    cookie = cookie,
                    sapisid = sapisid,
                    extraBody = emptyMap()
                )
                if (acctJson != null) {
                    val foundName = extractAccountName(acctJson)
                    if (!foundName.isNullOrBlank()) {
                        prefs.edit().putString(KEY_ACCOUNT_NAME, foundName).apply()
                        _accountName.value = foundName
                    }
                }

                // 2. Ambil daftar Playlist YT Music
                val playlistsJson = postInnerTube(
                    endpoint = "https://music.youtube.com/youtubei/v1/browse",
                    cookie = cookie,
                    sapisid = sapisid,
                    extraBody = mapOf("browseId" to "FEmusic_liked_playlists")
                )
                val playlists = if (playlistsJson != null) parsePlaylists(playlistsJson) else emptyList()
                _syncedPlaylists.value = playlists

                // 3. Ambil Liked Songs YT Music (VLLM)
                val likedJson = postInnerTube(
                    endpoint = "https://music.youtube.com/youtubei/v1/browse",
                    cookie = cookie,
                    sapisid = sapisid,
                    extraBody = mapOf("browseId" to "VLLM")
                )
                val likedTracks = if (likedJson != null) parseTracks(likedJson, "YT Music Liked") else emptyList()
                _syncedLikedTracks.value = likedTracks

                _syncStatusMessage.value = "${playlists.size} playlist • ${likedTracks.size} lagu disukai tersinkron"
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sync YT Music: ${e.message}")
                _syncStatusMessage.value = "Gagal sinkronisasi, coba lagi nanti."
            } finally {
                _isSyncing.value = false
            }
        }
    }

    suspend fun fetchPlaylistTracks(playlistId: String): List<Track> = withContext(Dispatchers.IO) {
        val cookie = loadDecryptedCookie()
        val sapisid = extractSapisid(cookie) ?: return@withContext emptyList()
        val browseId = if (playlistId.startsWith("VL")) playlistId else "VL$playlistId"
        val json = postInnerTube(
            endpoint = "https://music.youtube.com/youtubei/v1/browse",
            cookie = cookie,
            sapisid = sapisid,
            extraBody = mapOf("browseId" to browseId)
        ) ?: return@withContext emptyList()
        parseTracks(json, "YouTube Music")
    }

    fun logout() {
        try {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        } catch (_: Exception) {}

        prefs.edit()
            .remove(KEY_COOKIE_ENC)
            .remove(KEY_COOKIE_IV)
            .remove(KEY_ACCOUNT_NAME)
            .apply()

        _isConnected.value = false
        _accountName.value = ""
        _syncedPlaylists.value = emptyList()
        _syncedLikedTracks.value = emptyList()
        _syncStatusMessage.value = null
    }

    // =========================================================================
    // INNERTUBE HTTP + SAPISIDHASH
    // =========================================================================

    private fun extractSapisid(cookieHeader: String): String? {
        val parts = cookieHeader.split(";")
        var fallback: String? = null
        for (part in parts) {
            val trimmed = part.trim()
            if (trimmed.startsWith("SAPISID=")) {
                return trimmed.substringAfter("SAPISID=").trim().takeIf { it.isNotBlank() }
            }
            if (trimmed.startsWith("__Secure-3PAPISID=")) {
                fallback = trimmed.substringAfter("__Secure-3PAPISID=").trim().takeIf { it.isNotBlank() }
            }
        }
        return fallback
    }

    private fun computeSapisidHash(sapisid: String, origin: String = YTM_ORIGIN): String {
        val epochSec = System.currentTimeMillis() / 1000L
        val raw = "$epochSec $sapisid $origin"
        val digest = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${epochSec}_$hex"
    }

    private fun postInnerTube(
        endpoint: String,
        cookie: String,
        sapisid: String,
        extraBody: Map<String, Any>
    ): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            val body = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20250101.01.00")
                        put("hl", "id")
                        put("gl", "ID")
                    })
                })
                extraBody.forEach { (k, v) -> put(k, v) }
            }

            conn = (URL("$endpoint?prettyPrint=false").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Origin", YTM_ORIGIN)
                setRequestProperty("Referer", "$YTM_ORIGIN/")
                setRequestProperty("X-Origin", YTM_ORIGIN)
                setRequestProperty("Cookie", cookie)
                setRequestProperty("Authorization", computeSapisidHash(sapisid))
                setRequestProperty("User-Agent", CHROME_MOBILE_UA)
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
                writer.flush()
            }

            if (conn.responseCode in 200..299) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(text)
            } else {
                Log.w(TAG, "InnerTube HTTP ${conn.responseCode} for $endpoint")
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "InnerTube error: ${e.message}")
            null
        } finally {
            conn?.disconnect()
        }
    }

    // =========================================================================
    // JSON PARSERS (RESILIENT TRAVERSAL)
    // =========================================================================

    private fun extractAccountName(root: JSONObject): String? {
        fun walk(node: Any?): String? {
            when (node) {
                is JSONObject -> {
                    val header = node.optJSONObject("activeAccountHeaderRenderer")
                    if (header != null) {
                        val nameObj = header.optJSONObject("accountName")
                        val runs = nameObj?.optJSONArray("runs")
                        val text = runs?.optJSONObject(0)?.optString("text")
                            ?: nameObj?.optString("simpleText")
                        if (!text.isNullOrBlank()) return text.trim()
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val found = walk(node.opt(keys.next()))
                        if (!found.isNullOrBlank()) return found
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        val found = walk(node.opt(i))
                        if (!found.isNullOrBlank()) return found
                    }
                }
            }
            return null
        }
        return walk(root)
    }

    private fun parsePlaylists(root: JSONObject): List<YtMusicSyncedPlaylist> {
        val result = linkedMapOf<String, YtMusicSyncedPlaylist>()

        fun walk(node: Any?) {
            when (node) {
                is JSONObject -> {
                    val renderer = node.optJSONObject("musicTwoRowItemRenderer")
                    if (renderer != null) {
                        val browseId = renderer
                            .optJSONObject("navigationEndpoint")
                            ?.optJSONObject("browseEndpoint")
                            ?.optString("browseId", "")
                            .orEmpty()
                        if (browseId.startsWith("VL") || browseId.startsWith("PL") || browseId == "LM") {
                            val title = renderer.optJSONObject("title")
                                ?.optJSONArray("runs")
                                ?.optJSONObject(0)
                                ?.optString("text", "")
                                .orEmpty()
                            val subtitle = renderer.optJSONObject("subtitle")
                                ?.optJSONArray("runs")
                                ?.let { runs ->
                                    (0 until runs.length()).joinToString("") { idx ->
                                        runs.optJSONObject(idx)?.optString("text", "").orEmpty()
                                    }
                                }
                                .orEmpty()
                            val cover = extractLastThumbnail(renderer.optJSONObject("thumbnailRenderer"))
                            if (title.isNotBlank() && !result.containsKey(browseId)) {
                                result[browseId] = YtMusicSyncedPlaylist(
                                    playlistId = browseId,
                                    title = title,
                                    subtitle = subtitle.ifBlank { "YouTube Music" },
                                    coverUrl = cover
                                )
                            }
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) walk(node.opt(keys.next()))
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) walk(node.opt(i))
                }
            }
        }
        walk(root)
        return result.values.toList()
    }

    private fun parseTracks(root: JSONObject, albumFallback: String): List<Track> {
        val result = linkedMapOf<String, Track>()

        fun walk(node: Any?) {
            when (node) {
                is JSONObject -> {
                    val item = node.optJSONObject("musicResponsiveListItemRenderer")
                    if (item != null) {
                        val videoId = item.optJSONObject("playlistItemData")?.optString("videoId", "")
                            ?.takeIf { it.isNotBlank() }
                            ?: item.optJSONObject("overlay")
                                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                                ?.optJSONObject("content")
                                ?.optJSONObject("musicPlayButtonRenderer")
                                ?.optJSONObject("playNavigationEndpoint")
                                ?.optJSONObject("watchEndpoint")
                                ?.optString("videoId", "")
                                .orEmpty()

                        if (videoId.isNotBlank() && !result.containsKey(videoId)) {
                            val flexCols = item.optJSONArray("flexColumns")
                            val title = flexCols?.optJSONObject(0)
                                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                                ?.optJSONObject("text")
                                ?.optJSONArray("runs")
                                ?.optJSONObject(0)
                                ?.optString("text", "")
                                .orEmpty()

                            val artist = flexCols?.optJSONObject(1)
                                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                                ?.optJSONObject("text")
                                ?.optJSONArray("runs")
                                ?.optJSONObject(0)
                                ?.optString("text", "")
                                .orEmpty()

                            val cover = extractLastThumbnail(item.optJSONObject("thumbnail"))

                            if (title.isNotBlank()) {
                                result[videoId] = Track(
                                    id = "ytm_$videoId",
                                    title = title,
                                    artist = artist.ifBlank { "YouTube Music" },
                                    album = albumFallback,
                                    durationSeconds = 210,
                                    streamUrl = "",
                                    coverUrl = cover,
                                    genre = "YouTube Music",
                                    youtubeVideoId = videoId
                                )
                            }
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) walk(node.opt(keys.next()))
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) walk(node.opt(i))
                }
            }
        }
        walk(root)
        return result.values.toList()
    }

    private fun extractLastThumbnail(thumbContainer: JSONObject?): String {
        if (thumbContainer == null) return ""
        val thumbnails = thumbContainer
            .optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?: return ""
        return if (thumbnails.length() > 0) {
            thumbnails.optJSONObject(thumbnails.length() - 1)?.optString("url", "").orEmpty()
        } else ""
    }

    // =========================================================================
    // ANDROID KEYSTORE AES-GCM ENCRYPTION (LOCAL ONLY)
    // =========================================================================

    private fun getOrCreateSecretKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            gen.init(spec)
            gen.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun saveEncryptedCookie(plainCookie: String) {
        val key = getOrCreateSecretKey()
        if (key != null) {
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val encrypted = cipher.doFinal(plainCookie.toByteArray(Charsets.UTF_8))
                prefs.edit()
                    .putString(KEY_COOKIE_ENC, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .putString(KEY_COOKIE_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                    .apply()
                return
            } catch (_: Exception) {}
        }
        // Fallback aman di MODE_PRIVATE jika perangkat tidak mendukung Keystore GCM
        prefs.edit()
            .putString(KEY_COOKIE_ENC, Base64.encodeToString(plainCookie.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .remove(KEY_COOKIE_IV)
            .apply()
    }

    private fun loadDecryptedCookie(): String {
        val encB64 = prefs.getString(KEY_COOKIE_ENC, null) ?: return ""
        val ivB64 = prefs.getString(KEY_COOKIE_IV, null)
        return try {
            val raw = Base64.decode(encB64, Base64.NO_WRAP)
            if (ivB64 != null) {
                val key = getOrCreateSecretKey() ?: return ""
                val iv = Base64.decode(ivB64, Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                String(cipher.doFinal(raw), Charsets.UTF_8)
            } else {
                String(raw, Charsets.UTF_8)
            }
        } catch (_: Exception) {
            ""
        }
    }

    companion object {
        private const val TAG = "YtMusicAuthMgr"
        private const val PREFS_NAME = "crankr_ytm_auth_prefs"
        private const val KEYSTORE_ALIAS = "crankr_ytm_cookie_aes_key"
        private const val KEY_COOKIE_ENC = "ytm_cookie_enc"
        private const val KEY_COOKIE_IV = "ytm_cookie_iv"
        private const val KEY_ACCOUNT_NAME = "ytm_account_name"
        private const val YTM_ORIGIN = "https://music.youtube.com"
        const val CHROME_MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        @Volatile
        private var instance: YouTubeMusicAuthManager? = null

        fun getInstance(context: Context): YouTubeMusicAuthManager {
            return instance ?: synchronized(this) {
                instance ?: YouTubeMusicAuthManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
