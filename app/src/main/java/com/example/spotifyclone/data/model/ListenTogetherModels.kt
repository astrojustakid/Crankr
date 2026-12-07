package com.example.spotifyclone.data.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Peran pengguna dalam ruangan Listen Together (Crankr Jam).
 */
enum class RoomRole {
    HOST,
    GUEST,
    NONE
}

/**
 * Item lagu dalam Antrean Bersama (Shared Queue) Crankr Jam.
 */
data class JamQueueItem(
    val queueItemId: String,
    val track: Track,
    val addedBy: String,
    val addedByClientId: String = "",
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toJsonObject(): JSONObject {
        return JSONObject().apply {
            put("queueItemId", queueItemId)
            put("addedBy", addedBy)
            put("addedByClientId", addedByClientId)
            put("addedAt", addedAt)
            put("trackId", track.id)
            put("trackTitle", track.title)
            put("trackArtist", track.artist)
            put("trackAlbum", track.album)
            put("trackDurationSec", track.durationSeconds)
            put("trackCover", track.coverUrl)
            put("youtubeVideoId", track.youtubeVideoId ?: "")
            put("streamUrl", if (track.streamUrl.contains("googlevideo.com", ignoreCase = true)) "" else track.streamUrl)
        }
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): JamQueueItem? {
            val qId = obj.optString("queueItemId", "")
            val tId = obj.optString("trackId", "")
            val tTitle = obj.optString("trackTitle", "")
            if (qId.isBlank() || tTitle.isBlank()) return null
            val track = Track(
                id = tId.ifBlank { "jam_$qId" },
                title = tTitle,
                artist = obj.optString("trackArtist", "Artis"),
                album = obj.optString("trackAlbum", "Crankr Jam"),
                durationSeconds = obj.optInt("trackDurationSec", 210).coerceAtLeast(1),
                streamUrl = obj.optString("streamUrl", ""),
                coverUrl = obj.optString("trackCover", ""),
                genre = "Rock",
                youtubeVideoId = obj.optString("youtubeVideoId", "").takeIf { it.isNotBlank() }
            )
            return JamQueueItem(
                queueItemId = qId,
                track = track,
                addedBy = obj.optString("addedBy", "Guest"),
                addedByClientId = obj.optString("addedByClientId", ""),
                addedAt = obj.optLong("addedAt", System.currentTimeMillis())
            )
        }

        fun listToJson(items: List<JamQueueItem>): String {
            val arr = JSONArray()
            items.forEach { arr.put(it.toJsonObject()) }
            return arr.toString()
        }

        fun listFromJson(jsonStr: String?): List<JamQueueItem> {
            if (jsonStr.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(jsonStr)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        fromJsonObject(obj)?.let { add(it) }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

/**
 * Model status ruangan real-time Crankr Jam.
 */
data class ListenTogetherRoomState(
    val roomId: String = "",
    val role: RoomRole = RoomRole.NONE,
    val isConnected: Boolean = false,
    val hostName: String = "",
    val memberCount: Int = 1,
    val currentTrackId: String? = null,
    val currentTrackTitle: String? = null,
    val currentTrackArtist: String? = null,
    val currentTrackCover: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val lastSyncTimestamp: Long = 0L,
    val autoApproveSuggestions: Boolean = true
)

/**
 * Tipe sinyal sinkronisasi antar perangkat melalui relay WebSocket.
 */
enum class ListenTogetherSignalType {
    JOIN_ROOM,
    LEAVE_ROOM,
    PLAY,
    PAUSE,
    SEEK,
    TRACK_CHANGE,
    STATE_SYNC,
    SUGGEST_TRACK,
    APPROVE_SUGGESTION,
    QUEUE_ADD,
    QUEUE_REMOVE,
    QUEUE_SYNC,
    ROOM_UPDATED,
    HEARTBEAT_PING,
    HEARTBEAT_PONG
}

/**
 * Payload sinyal waktu nyata yang dikirim dan diterima via relay.
 */
data class ListenTogetherSignal(
    val type: ListenTogetherSignalType,
    val roomId: String,
    val senderName: String,
    val senderRole: RoomRole,
    val senderId: String = "",
    val trackId: String? = null,
    val trackTitle: String? = null,
    val trackArtist: String? = null,
    val trackCover: String? = null,
    val trackDurationSec: Int = 0,
    val youtubeVideoId: String? = null,
    val streamUrl: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val memberCount: Int = 1,
    val queueItemId: String? = null,
    val queueJson: String? = null,
    val participantsJson: String? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toJson(): String {
        return JSONObject().apply {
            put("type", type.name)
            put("roomId", roomId)
            put("senderName", senderName)
            put("senderRole", senderRole.name)
            put("senderId", senderId)
            put("trackId", trackId ?: "")
            put("trackTitle", trackTitle ?: "")
            put("trackArtist", trackArtist ?: "")
            put("trackCover", trackCover ?: "")
            put("trackDurationSec", trackDurationSec)
            put("youtubeVideoId", youtubeVideoId ?: "")
            put("streamUrl", streamUrl ?: "")
            put("isPlaying", isPlaying)
            put("positionMs", positionMs)
            put("memberCount", memberCount)
            put("queueItemId", queueItemId ?: "")
            put("queueJson", queueJson ?: "")
            put("participantsJson", participantsJson ?: "")
            put("timestamp", timestamp)
        }.toString()
    }

    companion object {
        fun fromJson(jsonStr: String): ListenTogetherSignal? {
            return try {
                val obj = JSONObject(jsonStr)
                val typeName = obj.optString("type", "")
                val type = ListenTogetherSignalType.valueOf(typeName)
                val roleName = obj.optString("senderRole", "NONE")
                val role = try { RoomRole.valueOf(roleName) } catch (_: Exception) { RoomRole.NONE }

                ListenTogetherSignal(
                    type = type,
                    roomId = obj.optString("roomId", ""),
                    senderName = obj.optString("senderName", "Guest"),
                    senderRole = role,
                    senderId = obj.optString("senderId", ""),
                    trackId = obj.optString("trackId").takeIf { it.isNotBlank() },
                    trackTitle = obj.optString("trackTitle").takeIf { it.isNotBlank() },
                    trackArtist = obj.optString("trackArtist").takeIf { it.isNotBlank() },
                    trackCover = obj.optString("trackCover").takeIf { it.isNotBlank() },
                    trackDurationSec = obj.optInt("trackDurationSec", 0),
                    youtubeVideoId = obj.optString("youtubeVideoId").takeIf { it.isNotBlank() },
                    streamUrl = obj.optString("streamUrl").takeIf { it.isNotBlank() },
                    isPlaying = obj.optBoolean("isPlaying", false),
                    positionMs = obj.optLong("positionMs", 0L),
                    memberCount = obj.optInt("memberCount", 1),
                    queueItemId = obj.optString("queueItemId").takeIf { it.isNotBlank() },
                    queueJson = obj.optString("queueJson").takeIf { it.isNotBlank() },
                    participantsJson = obj.optString("participantsJson").takeIf { it.isNotBlank() },
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
