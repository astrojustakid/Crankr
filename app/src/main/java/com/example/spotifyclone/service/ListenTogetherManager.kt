package com.example.spotifyclone.service

import android.content.Context
import android.util.Log
import com.example.spotifyclone.data.model.JamQueueItem
import com.example.spotifyclone.data.model.ListenTogetherRoomState
import com.example.spotifyclone.data.model.ListenTogetherSignal
import com.example.spotifyclone.data.model.ListenTogetherSignalType
import com.example.spotifyclone.data.model.RoomRole
import com.example.spotifyclone.data.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * ListenTogetherManager (Crankr Jam 2.0):
 * Mengelola sesi sinkronisasi musik bersama (Host & Guest) + Shared Queue ala Spotify Jam
 * menggunakan pub/sub relay ntfy.sh (WebSocket subscribe + HTTPS POST publish).
 */
class ListenTogetherManager(private val context: Context) {

    companion object {
        private const val TAG = "ListenTogetherMgr"
        private const val RELAY_BASE_HTTPS = "https://ntfy.sh"
        private const val RELAY_BASE_WSS = "wss://ntfy.sh"
        private const val TOPIC_PREFIX = "crankr-lt-"
        private const val PING_INTERVAL_MS = 25000L
        private const val RECONNECT_DELAY_MS = 3000L
    }

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    val myClientId: String = UUID.randomUUID().toString().replace("-", "").take(10)

    private val _roomState = MutableStateFlow(ListenTogetherRoomState())
    val roomState: StateFlow<ListenTogetherRoomState> = _roomState.asStateFlow()

    val isListenTogetherGuest: StateFlow<Boolean> = _roomState.map { it.role == RoomRole.GUEST }
        .stateIn(scope, SharingStarted.Eagerly, false)

    val isListenTogetherHost: StateFlow<Boolean> = _roomState.map { it.role == RoomRole.HOST }
        .stateIn(scope, SharingStarted.Eagerly, false)

    val listenTogetherAutoApproveSuggestions: StateFlow<Boolean> = _roomState.map { it.autoApproveSuggestions }
        .stateIn(scope, SharingStarted.Eagerly, true)

    private val _pendingSuggestions = MutableStateFlow<List<Pair<Track, String>>>(emptyList())
    val pendingSuggestions: StateFlow<List<Pair<Track, String>>> = _pendingSuggestions.asStateFlow()

    private val _sharedQueue = MutableStateFlow<List<JamQueueItem>>(emptyList())
    val sharedQueue: StateFlow<List<JamQueueItem>> = _sharedQueue.asStateFlow()

    private val _participants = MutableStateFlow<List<String>>(emptyList())
    val participants: StateFlow<List<String>> = _participants.asStateFlow()

    // Callbacks pemutaran untuk diselaraskan dengan ExoPlayer
    var onRemotePlay: ((trackId: String, positionMs: Long, serverTimestamp: Long) -> Unit)? = null
    var onRemotePause: ((positionMs: Long) -> Unit)? = null
    var onRemoteSeek: ((positionMs: Long) -> Unit)? = null
    var onRemoteTrackChange: ((track: Track, positionMs: Long) -> Unit)? = null
    var onTrackSuggested: ((track: Track, sender: String) -> Unit)? = null

    private var okHttpClient: OkHttpClient? = null
    private var client: HttpClient? = null
    private var webSocketSession: DefaultClientWebSocketSession? = null
    private var connectionJob: Job? = null
    private var heartbeatJob: Job? = null

    private var myUserName: String = "User"
    private var hostCurrentTrack: Track? = null
    private val connectedGuests = linkedMapOf<String, String>() // clientId -> guestName

    private fun getOrCreateOkHttpClient(): OkHttpClient {
        if (okHttpClient == null) {
            okHttpClient = OkHttpClient.Builder()
                .pingInterval(20, TimeUnit.SECONDS)
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .writeTimeout(12, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }
        return okHttpClient!!
    }

    private fun getOrCreateHttpClient(): HttpClient {
        if (client == null) {
            client = HttpClient(OkHttp) {
                engine {
                    preconfigured = getOrCreateOkHttpClient()
                }
                install(WebSockets) {
                    pingIntervalMillis = PING_INTERVAL_MS
                }
            }
        }
        return client!!
    }

    private fun topicForRoom(roomId: String): String {
        val sanitized = roomId.trim().lowercase().replace(Regex("[^a-z0-9-]"), "")
        return "$TOPIC_PREFIX$sanitized"
    }

    private fun broadcastSafeStreamUrl(url: String): String {
        return if (url.contains("googlevideo.com", ignoreCase = true)) "" else url
    }

    private fun buildParticipantsList(): List<String> {
        val list = mutableListOf("$myUserName (Host)")
        list.addAll(connectedGuests.values)
        return list
    }

    private fun participantsToJson(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun participantsFromJson(jsonStr: String?): List<String> {
        if (jsonStr.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val name = arr.optString(i, "")
                    if (name.isNotBlank()) add(name)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Membuat ruangan baru sebagai HOST dan menghasilkan kode ruangan.
     */
    fun createRoom(hostName: String = "Host", initialTrack: Track? = null): String {
        leaveRoom()
        val roomId = generateRoomCode()
        myUserName = hostName.trim().ifBlank { "Host" }
        hostCurrentTrack = initialTrack
        connectedGuests.clear()
        _sharedQueue.value = emptyList()
        _participants.value = listOf("$myUserName (Host)")

        _roomState.value = ListenTogetherRoomState(
            roomId = roomId,
            role = RoomRole.HOST,
            isConnected = false,
            hostName = myUserName,
            memberCount = 1,
            currentTrackId = initialTrack?.id,
            currentTrackTitle = initialTrack?.title,
            currentTrackArtist = initialTrack?.artist,
            currentTrackCover = initialTrack?.coverUrl,
            isPlaying = false,
            positionMs = 0L,
            lastSyncTimestamp = System.currentTimeMillis(),
            autoApproveSuggestions = true
        )

        connectWebSocket(roomId, myUserName, RoomRole.HOST)
        return roomId
    }

    /**
     * Bergabung ke ruangan yang sudah ada sebagai GUEST.
     */
    fun joinRoom(roomId: String, guestName: String = "Guest") {
        leaveRoom()
        val cleanRoomId = roomId.trim().uppercase()
        myUserName = guestName.trim().ifBlank { "Guest" }
        hostCurrentTrack = null
        connectedGuests.clear()
        _sharedQueue.value = emptyList()
        _participants.value = listOf(myUserName)

        _roomState.value = ListenTogetherRoomState(
            roomId = cleanRoomId,
            role = RoomRole.GUEST,
            isConnected = false,
            hostName = "Host",
            memberCount = 1,
            autoApproveSuggestions = true
        )

        connectWebSocket(cleanRoomId, myUserName, RoomRole.GUEST)
    }

    /**
     * Keluar dari ruangan dan memutus koneksi WebSocket.
     */
    fun leaveRoom() {
        val current = _roomState.value
        if (current.role != RoomRole.NONE && current.roomId.isNotBlank()) {
            sendSignal(
                ListenTogetherSignal(
                    type = ListenTogetherSignalType.LEAVE_ROOM,
                    roomId = current.roomId,
                    senderName = myUserName,
                    senderRole = current.role,
                    senderId = myClientId
                )
            )
        }

        connectionJob?.cancel()
        connectionJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null

        scope.launch {
            try {
                webSocketSession?.close()
            } catch (_: Exception) {}
            webSocketSession = null
        }

        hostCurrentTrack = null
        connectedGuests.clear()
        _sharedQueue.value = emptyList()
        _participants.value = emptyList()
        _roomState.value = ListenTogetherRoomState()
        _pendingSuggestions.value = emptyList()
    }

    fun setAutoApproveSuggestions(enable: Boolean) {
        _roomState.update { it.copy(autoApproveSuggestions = enable) }
    }

    // =========================================================================
    // SHARED QUEUE ACTIONS (HOST & GUEST)
    // =========================================================================

    fun addTrackToQueue(track: Track) {
        val current = _roomState.value
        if (current.role == RoomRole.NONE || current.roomId.isBlank()) return

        val queueItemId = UUID.randomUUID().toString().replace("-", "").take(10)
        val item = JamQueueItem(
            queueItemId = queueItemId,
            track = track,
            addedBy = myUserName,
            addedByClientId = myClientId,
            addedAt = System.currentTimeMillis()
        )

        _sharedQueue.update { list ->
            if (list.any { it.queueItemId == queueItemId }) list else list + item
        }

        sendSignal(
            ListenTogetherSignal(
                type = ListenTogetherSignalType.QUEUE_ADD,
                roomId = current.roomId,
                senderName = myUserName,
                senderRole = current.role,
                senderId = myClientId,
                queueItemId = queueItemId,
                trackId = track.id,
                trackTitle = track.title,
                trackArtist = track.artist,
                trackCover = track.coverUrl,
                trackDurationSec = track.durationSeconds,
                youtubeVideoId = track.youtubeVideoId,
                streamUrl = broadcastSafeStreamUrl(track.streamUrl),
                timestamp = item.addedAt
            )
        )
    }

    fun removeTrackFromQueue(queueItemId: String) {
        val current = _roomState.value
        if (current.role == RoomRole.NONE || current.roomId.isBlank()) return

        val target = _sharedQueue.value.find { it.queueItemId == queueItemId } ?: return
        if (current.role == RoomRole.GUEST && target.addedByClientId != myClientId) return

        _sharedQueue.update { list -> list.filterNot { it.queueItemId == queueItemId } }

        sendSignal(
            ListenTogetherSignal(
                type = ListenTogetherSignalType.QUEUE_REMOVE,
                roomId = current.roomId,
                senderName = myUserName,
                senderRole = current.role,
                senderId = myClientId,
                queueItemId = queueItemId,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    fun playFromQueue(queueItemId: String): Boolean {
        val current = _roomState.value
        if (current.role != RoomRole.HOST) return false

        val item = _sharedQueue.value.find { it.queueItemId == queueItemId } ?: return false
        _sharedQueue.update { list -> list.filterNot { it.queueItemId == queueItemId } }

        sendSignal(
            ListenTogetherSignal(
                type = ListenTogetherSignalType.QUEUE_REMOVE,
                roomId = current.roomId,
                senderName = myUserName,
                senderRole = RoomRole.HOST,
                senderId = myClientId,
                queueItemId = queueItemId,
                timestamp = System.currentTimeMillis()
            )
        )

        onRemoteTrackChange?.invoke(item.track, 0L)
        emitTrackChange(item.track, 0L)
        return true
    }

    /**
     * Mengambil lagu teratas dari Shared Queue dan memutarnya di Host + seluruh Guest.
     * Mengembalikan true jika ada lagu yang diputar, false jika antrean kosong.
     */
    fun playNextInQueue(): Boolean {
        if (_roomState.value.role != RoomRole.HOST) return false
        val nextItem = _sharedQueue.value.firstOrNull() ?: return false
        return playFromQueue(nextItem.queueItemId)
    }

    // =========================================================================
    // EVENT EMITTERS (Dipanggil oleh Host saat ExoPlayer Berubah Status)
    // =========================================================================

    fun emitPlay(trackId: String, positionMs: Long) {
        val current = _roomState.value
        if (current.role != RoomRole.HOST) return

        _roomState.update {
            it.copy(
                isPlaying = true,
                positionMs = positionMs,
                lastSyncTimestamp = System.currentTimeMillis()
            )
        }

        sendSignal(
            ListenTogetherSignal(
                type = ListenTogetherSignalType.PLAY,
                roomId = current.roomId,
                senderName = myUserName,
                senderRole = RoomRole.HOST,
                senderId = myClientId,
                trackId = trackId,
                isPlaying = true,
                positionMs = positionMs,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    fun emitPause(positionMs: Long) {
        val current = _roomState.value
        if (current.role != RoomRole.HOST) return

        _roomState.update {
            it.copy(
                isPlaying = false,
                positionMs = positionMs,
                lastSyncTimestamp = System.currentTimeMillis()
            )
        }

        sendSignal(
            ListenTogetherSignal(
                type = ListenTogetherSignalType.PAUSE,
                roomId = current.roomId,
                senderName = myUserName,
                senderRole = RoomRole.HOST,
                senderId = myClientId,
                isPlaying = false,
                positionMs = positionMs,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    fun emitSeek(positionMs: Long) {
        val current = _roomState.value
        if (current.role != RoomRole.HOST) return

        _roomState.update {
            it.copy(
                positionMs = positionMs,
                lastSyncTimestamp = System.currentTimeMillis()
            )
        }

        sendSignal(
            ListenTogetherSignal(
                type = ListenTogetherSignalType.SEEK,
                roomId = current.roomId,
                senderName = myUserName,
                senderRole = RoomRole.HOST,
                senderId = myClientId,
                isPlaying = current.isPlaying,
                positionMs = positionMs,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    fun emitTrackChange(track: Track, positionMs: Long = 0L) {
        val current = _roomState.value
        if (current.role != RoomRole.HOST) return

        hostCurrentTrack = track
        _roomState.update {
            it.copy(
                currentTrackId = track.id,
                currentTrackTitle = track.title,
                currentTrackArtist = track.artist,
                currentTrackCover = track.coverUrl,
                isPlaying = true,
                positionMs = positionMs,
                lastSyncTimestamp = System.currentTimeMillis()
            )
        }

        sendSignal(
            ListenTogetherSignal(
                type = ListenTogetherSignalType.TRACK_CHANGE,
                roomId = current.roomId,
                senderName = myUserName,
                senderRole = RoomRole.HOST,
                senderId = myClientId,
                trackId = track.id,
                trackTitle = track.title,
                trackArtist = track.artist,
                trackCover = track.coverUrl,
                trackDurationSec = track.durationSeconds,
                youtubeVideoId = track.youtubeVideoId,
                streamUrl = broadcastSafeStreamUrl(track.streamUrl),
                isPlaying = true,
                positionMs = positionMs,
                memberCount = current.memberCount,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    // =========================================================================
    // GUEST SUGGESTION ACTIONS
    // =========================================================================

    fun suggestTrack(track: Track) {
        addTrackToQueue(track)
    }

    fun approveSuggestion(track: Track) {
        _pendingSuggestions.update { list -> list.filter { it.first.id != track.id } }
        addTrackToQueue(track)
    }

    fun rejectSuggestion(trackId: String) {
        _pendingSuggestions.update { list -> list.filter { it.first.id != trackId } }
    }

    // =========================================================================
    // REAL-TIME PUB/SUB RELAY (ntfy.sh WebSocket Subscribe + HTTPS Publish)
    // =========================================================================

    private fun connectWebSocket(roomId: String, userName: String, role: RoomRole) {
        connectionJob?.cancel()
        connectionJob = scope.launch {
            val topic = topicForRoom(roomId)
            val wsUrl = "$RELAY_BASE_WSS/$topic/ws"

            while (isActive && _roomState.value.roomId == roomId && _roomState.value.role == role) {
                try {
                    val httpClient = getOrCreateHttpClient()
                    Log.d(TAG, "Menghubungkan relay $wsUrl untuk room $roomId ($role)...")

                    httpClient.webSocket(urlString = wsUrl) {
                        webSocketSession = this
                        _roomState.update { it.copy(isConnected = true) }

                        delay(250)
                        sendSignal(
                            ListenTogetherSignal(
                                type = ListenTogetherSignalType.JOIN_ROOM,
                                roomId = roomId,
                                senderName = userName,
                                senderRole = role,
                                senderId = myClientId,
                                timestamp = System.currentTimeMillis()
                            )
                        )

                        startHeartbeat()

                        for (frame in incoming) {
                            if (frame is Frame.Text) {
                                handleNtfyEnvelope(frame.readText())
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) break
                    Log.w(TAG, "Relay WebSocket terputus: ${e.message}. Mencoba sambung ulang...")
                } finally {
                    webSocketSession = null
                    heartbeatJob?.cancel()
                    if (_roomState.value.roomId == roomId) {
                        _roomState.update { it.copy(isConnected = false) }
                    }
                }

                if (isActive && _roomState.value.roomId == roomId && _roomState.value.role == role) {
                    delay(RECONNECT_DELAY_MS)
                }
            }
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(PING_INTERVAL_MS)
                val state = _roomState.value
                if (state.role == RoomRole.HOST && state.isConnected) {
                    val memberList = buildParticipantsList()
                    sendSignal(
                        ListenTogetherSignal(
                            type = ListenTogetherSignalType.HEARTBEAT_PING,
                            roomId = state.roomId,
                            senderName = myUserName,
                            senderRole = state.role,
                            senderId = myClientId,
                            memberCount = memberList.size,
                            participantsJson = participantsToJson(memberList)
                        )
                    )
                }
            }
        }
    }

    private fun sendSignal(signal: ListenTogetherSignal) {
        if (signal.roomId.isBlank()) return
        scope.launch {
            try {
                val topic = topicForRoom(signal.roomId)
                val publishUrl = "$RELAY_BASE_HTTPS/$topic"
                val jsonBody = signal.toJson()
                    .toRequestBody("text/plain; charset=utf-8".toMediaType())

                val request = Request.Builder()
                    .url(publishUrl)
                    .post(jsonBody)
                    .header("X-Cache", "no")
                    .header("User-Agent", "Crankr-ListenTogether")
                    .build()

                getOrCreateOkHttpClient().newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        Log.w(TAG, "Relay publish HTTP ${resp.code}")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal mengirim sinyal relay: ${e.message}")
            }
        }
    }

    private fun handleNtfyEnvelope(rawFrame: String) {
        try {
            val envelope = JSONObject(rawFrame)
            if (envelope.optString("event") != "message") return
            val payload = envelope.optString("message", "")
            if (payload.isBlank()) return
            handleIncomingSignal(payload)
        } catch (_: Exception) {
            // Abaikan frame non-JSON / keepalive
        }
    }

    private fun handleIncomingSignal(jsonText: String) {
        val signal = ListenTogetherSignal.fromJson(jsonText) ?: return

        // Abaikan sinyal pantulan dari perangkat sendiri
        if (signal.senderId.isNotBlank() && signal.senderId == myClientId) return

        // Abaikan sinyal jika roomId tidak sesuai
        if (signal.roomId != _roomState.value.roomId && signal.roomId.isNotBlank()) return

        when (signal.type) {
            ListenTogetherSignalType.JOIN_ROOM -> {
                if (_roomState.value.role == RoomRole.HOST && signal.senderRole == RoomRole.GUEST) {
                    if (signal.senderId.isNotBlank()) {
                        connectedGuests[signal.senderId] = signal.senderName
                    }
                    val memberList = buildParticipantsList()
                    _participants.value = memberList
                    val updatedCount = memberList.size
                    _roomState.update { it.copy(memberCount = updatedCount) }

                    // Kirim kondisi pemutaran + antrean bersama + daftar peserta ke Guest baru
                    val current = _roomState.value
                    val track = hostCurrentTrack
                    sendSignal(
                        ListenTogetherSignal(
                            type = ListenTogetherSignalType.STATE_SYNC,
                            roomId = current.roomId,
                            senderName = myUserName,
                            senderRole = RoomRole.HOST,
                            senderId = myClientId,
                            trackId = track?.id ?: current.currentTrackId,
                            trackTitle = track?.title ?: current.currentTrackTitle,
                            trackArtist = track?.artist ?: current.currentTrackArtist,
                            trackCover = track?.coverUrl ?: current.currentTrackCover,
                            trackDurationSec = track?.durationSeconds ?: 0,
                            youtubeVideoId = track?.youtubeVideoId,
                            streamUrl = track?.let { broadcastSafeStreamUrl(it.streamUrl) } ?: "",
                            isPlaying = current.isPlaying,
                            positionMs = current.positionMs,
                            memberCount = updatedCount,
                            queueJson = JamQueueItem.listToJson(_sharedQueue.value),
                            participantsJson = participantsToJson(memberList),
                            timestamp = System.currentTimeMillis()
                        )
                    )
                }
            }

            ListenTogetherSignalType.LEAVE_ROOM -> {
                if (_roomState.value.role == RoomRole.HOST) {
                    if (signal.senderId.isNotBlank()) {
                        connectedGuests.remove(signal.senderId)
                    }
                    val memberList = buildParticipantsList()
                    _participants.value = memberList
                    _roomState.update { it.copy(memberCount = memberList.size) }
                }
            }

            ListenTogetherSignalType.QUEUE_ADD -> {
                val qId = signal.queueItemId ?: "q_${signal.timestamp}"
                val title = signal.trackTitle ?: return
                val track = Track(
                    id = signal.trackId ?: "jam_$qId",
                    title = title,
                    artist = signal.trackArtist ?: "Artis",
                    album = "Crankr Jam",
                    durationSeconds = if (signal.trackDurationSec > 0) signal.trackDurationSec else 210,
                    streamUrl = signal.streamUrl ?: "",
                    coverUrl = signal.trackCover ?: "",
                    genre = "Rock",
                    youtubeVideoId = signal.youtubeVideoId
                )

                // Jika Host mematikan izin auto-add dari Guest, masukkan ke daftar saran
                if (_roomState.value.role == RoomRole.HOST &&
                    signal.senderRole == RoomRole.GUEST &&
                    !_roomState.value.autoApproveSuggestions
                ) {
                    _pendingSuggestions.update { it + Pair(track, signal.senderName) }
                    onTrackSuggested?.invoke(track, signal.senderName)
                    return
                }

                val item = JamQueueItem(
                    queueItemId = qId,
                    track = track,
                    addedBy = signal.senderName,
                    addedByClientId = signal.senderId,
                    addedAt = signal.timestamp
                )
                _sharedQueue.update { list ->
                    if (list.any { it.queueItemId == qId }) list else list + item
                }
                if (_roomState.value.role == RoomRole.HOST && signal.senderRole == RoomRole.GUEST) {
                    onTrackSuggested?.invoke(track, signal.senderName)
                }
            }

            ListenTogetherSignalType.QUEUE_REMOVE -> {
                val qId = signal.queueItemId ?: return
                _sharedQueue.update { list -> list.filterNot { it.queueItemId == qId } }
            }

            ListenTogetherSignalType.QUEUE_SYNC -> {
                if (_roomState.value.role == RoomRole.GUEST) {
                    val syncedQueue = JamQueueItem.listFromJson(signal.queueJson)
                    _sharedQueue.value = syncedQueue
                    val syncedMembers = participantsFromJson(signal.participantsJson)
                    if (syncedMembers.isNotEmpty()) {
                        _participants.value = syncedMembers
                    }
                }
            }

            ListenTogetherSignalType.PLAY -> {
                if (_roomState.value.role == RoomRole.GUEST) {
                    val trackId = signal.trackId.orEmpty()
                    val latencyMs = (System.currentTimeMillis() - signal.timestamp).coerceIn(0L, 4000L)
                    val syncedPosition = signal.positionMs + latencyMs

                    _roomState.update {
                        it.copy(
                            isPlaying = true,
                            positionMs = syncedPosition,
                            lastSyncTimestamp = System.currentTimeMillis()
                        )
                    }
                    onRemotePlay?.invoke(trackId, syncedPosition, signal.timestamp)
                }
            }

            ListenTogetherSignalType.PAUSE -> {
                if (_roomState.value.role == RoomRole.GUEST) {
                    _roomState.update {
                        it.copy(
                            isPlaying = false,
                            positionMs = signal.positionMs,
                            lastSyncTimestamp = System.currentTimeMillis()
                        )
                    }
                    onRemotePause?.invoke(signal.positionMs)
                }
            }

            ListenTogetherSignalType.SEEK -> {
                if (_roomState.value.role == RoomRole.GUEST) {
                    _roomState.update {
                        it.copy(
                            positionMs = signal.positionMs,
                            lastSyncTimestamp = System.currentTimeMillis()
                        )
                    }
                    onRemoteSeek?.invoke(signal.positionMs)
                }
            }

            ListenTogetherSignalType.TRACK_CHANGE -> {
                if (_roomState.value.role == RoomRole.GUEST) {
                    val track = Track(
                        id = signal.trackId ?: "lt_${System.currentTimeMillis()}",
                        title = signal.trackTitle ?: "Lagu Bersama",
                        artist = signal.trackArtist ?: "Artis",
                        album = "Crankr Jam",
                        durationSeconds = if (signal.trackDurationSec > 0) signal.trackDurationSec else 210,
                        streamUrl = signal.streamUrl ?: "",
                        coverUrl = signal.trackCover ?: "",
                        genre = "Rock",
                        youtubeVideoId = signal.youtubeVideoId
                    )

                    _roomState.update {
                        it.copy(
                            currentTrackId = track.id,
                            currentTrackTitle = track.title,
                            currentTrackArtist = track.artist,
                            currentTrackCover = track.coverUrl,
                            isPlaying = signal.isPlaying,
                            positionMs = signal.positionMs,
                            memberCount = signal.memberCount.coerceAtLeast(2),
                            lastSyncTimestamp = System.currentTimeMillis()
                        )
                    }
                    onRemoteTrackChange?.invoke(track, signal.positionMs)
                }
            }

            ListenTogetherSignalType.STATE_SYNC -> {
                if (_roomState.value.role == RoomRole.GUEST) {
                    val latencyMs = (System.currentTimeMillis() - signal.timestamp).coerceIn(0L, 4000L)
                    val syncedPosition = if (signal.isPlaying) signal.positionMs + latencyMs else signal.positionMs

                    val syncedQueue = JamQueueItem.listFromJson(signal.queueJson)
                    _sharedQueue.value = syncedQueue

                    val syncedMembers = participantsFromJson(signal.participantsJson)
                    if (syncedMembers.isNotEmpty()) {
                        _participants.value = syncedMembers
                    }

                    _roomState.update {
                        it.copy(
                            hostName = signal.senderName,
                            currentTrackId = signal.trackId,
                            currentTrackTitle = signal.trackTitle,
                            currentTrackArtist = signal.trackArtist,
                            currentTrackCover = signal.trackCover,
                            isPlaying = signal.isPlaying,
                            positionMs = syncedPosition,
                            memberCount = signal.memberCount.coerceAtLeast(2),
                            lastSyncTimestamp = System.currentTimeMillis()
                        )
                    }

                    if (!signal.trackId.isNullOrBlank()) {
                        val track = Track(
                            id = signal.trackId,
                            title = signal.trackTitle ?: "Lagu Bersama",
                            artist = signal.trackArtist ?: "Artis",
                            album = "Crankr Jam",
                            durationSeconds = if (signal.trackDurationSec > 0) signal.trackDurationSec else 210,
                            streamUrl = signal.streamUrl ?: "",
                            coverUrl = signal.trackCover ?: "",
                            genre = "Rock",
                            youtubeVideoId = signal.youtubeVideoId
                        )
                        onRemoteTrackChange?.invoke(track, syncedPosition)
                    }
                }
            }

            ListenTogetherSignalType.SUGGEST_TRACK -> {
                if (_roomState.value.role == RoomRole.HOST) {
                    val suggested = Track(
                        id = signal.trackId ?: "sug_${System.currentTimeMillis()}",
                        title = signal.trackTitle ?: "Saran Lagu",
                        artist = signal.trackArtist ?: "Artis",
                        album = "Saran Pendengar",
                        durationSeconds = if (signal.trackDurationSec > 0) signal.trackDurationSec else 210,
                        streamUrl = signal.streamUrl ?: "",
                        coverUrl = signal.trackCover ?: "",
                        genre = "Rock",
                        youtubeVideoId = signal.youtubeVideoId
                    )

                    if (_roomState.value.autoApproveSuggestions) {
                        onTrackSuggested?.invoke(suggested, signal.senderName)
                        addTrackToQueue(suggested)
                    } else {
                        _pendingSuggestions.update { it + Pair(suggested, signal.senderName) }
                        onTrackSuggested?.invoke(suggested, signal.senderName)
                    }
                }
            }

            ListenTogetherSignalType.APPROVE_SUGGESTION -> {
                // Sinyal konfirmasi
            }

            ListenTogetherSignalType.ROOM_UPDATED,
            ListenTogetherSignalType.HEARTBEAT_PING -> {
                if (_roomState.value.role == RoomRole.GUEST) {
                    val syncedMembers = participantsFromJson(signal.participantsJson)
                    if (syncedMembers.isNotEmpty()) {
                        _participants.value = syncedMembers
                    }
                    if (signal.memberCount > 0) {
                        _roomState.update { it.copy(memberCount = signal.memberCount) }
                    }
                }
            }

            ListenTogetherSignalType.HEARTBEAT_PONG -> {
                // Heartbeat handled
            }
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = SecureRandom()
        val sb = StringBuilder("CRK-")
        for (i in 0 until 4) {
            sb.append(chars[rnd.nextInt(chars.length)])
        }
        return sb.toString()
    }
}
