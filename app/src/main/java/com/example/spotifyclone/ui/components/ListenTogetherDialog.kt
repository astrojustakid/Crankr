package com.example.spotifyclone.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.spotifyclone.data.model.JamQueueItem
import com.example.spotifyclone.data.model.ListenTogetherRoomState
import com.example.spotifyclone.data.model.RoomRole
import com.example.spotifyclone.data.model.Track
import com.example.spotifyclone.data.repository.SearchRepository
import com.example.spotifyclone.theme.*
import kotlinx.coroutines.delay

@Composable
fun ListenTogetherDialog(
    roomState: ListenTogetherRoomState,
    currentTrack: Track?,
    sharedQueue: List<JamQueueItem> = emptyList(),
    participants: List<String> = emptyList(),
    myClientId: String = "",
    pendingSuggestions: List<Pair<Track, String>>,
    autoApproveSuggestions: Boolean,
    onCreateRoom: (hostName: String) -> Unit,
    onJoinRoom: (roomId: String, guestName: String) -> Unit,
    onLeaveRoom: () -> Unit,
    onToggleAutoApprove: (Boolean) -> Unit,
    onAddTrackToQueue: (Track) -> Unit,
    onRemoveTrackFromQueue: (queueItemId: String) -> Unit,
    onPlayFromQueue: (queueItemId: String) -> Unit,
    onPlayNextInQueue: () -> Unit,
    onApproveSuggestion: (Track) -> Unit,
    onRejectSuggestion: (trackId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val settingsMgr = remember { com.example.spotifyclone.service.AuralysSettingsManager.getInstance(context) }
    val ytAuthMgr = remember { com.example.spotifyclone.service.ytmusic.YouTubeMusicAuthManager.getInstance(context) }
    val defaultPassName = remember {
        settingsMgr.userNickname.value.ifBlank { ytAuthMgr.accountName.value }
    }
    var activeTab by remember { mutableStateOf(0) } // 0: Host, 1: Guest
    var hostNameInput by remember { mutableStateOf(defaultPassName.ifBlank { "Rebel Host" }) }
    var guestNameInput by remember { mutableStateOf(defaultPassName.ifBlank { "Punk Listener" }) }
    var roomCodeInput by remember { mutableStateOf("") }
    var isAddSearchOpen by remember { mutableStateOf(false) }

    val isInActiveRoom = roomState.role != RoomRole.NONE

    Dialog(
        onDismissRequest = {
            if (isAddSearchOpen) {
                isAddSearchOpen = false
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .then(
                    if (isInActiveRoom) Modifier.fillMaxHeight(0.86f)
                    else Modifier.wrapContentHeight()
                )
                .clip(RoundedCornerShape(22.dp))
                .background(PitchBlack.copy(alpha = 0.98f))
                .border(BorderStroke(0.8.dp, glassHairlineBrush()), RoundedCornerShape(22.dp))
                .padding(18.dp)
        ) {
            if (isInActiveRoom && isAddSearchOpen) {
                JamAddTrackSearchView(
                    currentTrack = currentTrack,
                    onAddTrack = { track ->
                        onAddTrackToQueue(track)
                        Toast.makeText(
                            context,
                            "\"${track.title}\" masuk ke Antrean Jam!",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onBack = { isAddSearchOpen = false },
                    onClose = onDismiss
                )
            } else if (isInActiveRoom) {
                ActiveJamRoomContent(
                    roomState = roomState,
                    currentTrack = currentTrack,
                    sharedQueue = sharedQueue,
                    participants = participants,
                    myClientId = myClientId,
                    pendingSuggestions = pendingSuggestions,
                    autoApproveSuggestions = autoApproveSuggestions,
                    onToggleAutoApprove = onToggleAutoApprove,
                    onOpenAddSearch = { isAddSearchOpen = true },
                    onRemoveTrackFromQueue = onRemoveTrackFromQueue,
                    onPlayFromQueue = onPlayFromQueue,
                    onPlayNextInQueue = onPlayNextInQueue,
                    onApproveSuggestion = onApproveSuggestion,
                    onRejectSuggestion = onRejectSuggestion,
                    onLeaveRoom = {
                        isAddSearchOpen = false
                        onLeaveRoom()
                    },
                    onCopyCode = { code ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Crankr Jam Code", code))
                        Toast.makeText(context, "Kode Jam $code disalin!", Toast.LENGTH_SHORT).show()
                    },
                    onDismiss = onDismiss
                )
            } else {
                JamLobbyContent(
                    activeTab = activeTab,
                    onTabChange = { activeTab = it },
                    hostNameInput = hostNameInput,
                    onHostNameChange = { hostNameInput = it },
                    guestNameInput = guestNameInput,
                    onGuestNameChange = { guestNameInput = it },
                    roomCodeInput = roomCodeInput,
                    onRoomCodeChange = { roomCodeInput = it.uppercase() },
                    currentTrack = currentTrack,
                    onCreateRoom = { onCreateRoom(hostNameInput.ifBlank { "Host" }) },
                    onJoinRoom = {
                        if (roomCodeInput.isNotBlank()) {
                            onJoinRoom(roomCodeInput.trim(), guestNameInput.ifBlank { "Guest" })
                        } else {
                            Toast.makeText(context, "Masukkan kode ruangan!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = onDismiss
                )
            }
        }
    }
}

// =============================================================================
// LAYAR 1: RUANG AKTIF CRANKR JAM (PLAYLIST & SHARED QUEUE)
// =============================================================================

@Composable
private fun ActiveJamRoomContent(
    roomState: ListenTogetherRoomState,
    currentTrack: Track?,
    sharedQueue: List<JamQueueItem>,
    participants: List<String>,
    myClientId: String,
    pendingSuggestions: List<Pair<Track, String>>,
    autoApproveSuggestions: Boolean,
    onToggleAutoApprove: (Boolean) -> Unit,
    onOpenAddSearch: () -> Unit,
    onRemoveTrackFromQueue: (String) -> Unit,
    onPlayFromQueue: (String) -> Unit,
    onPlayNextInQueue: () -> Unit,
    onApproveSuggestion: (Track) -> Unit,
    onRejectSuggestion: (String) -> Unit,
    onLeaveRoom: () -> Unit,
    onCopyCode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isHost = roomState.role == RoomRole.HOST
    val liveGreen = Color(0xFF00C853)

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Header Live Jam
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (roomState.isConnected) Color(0x2600C853) else CrimsonRedSoft
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (roomState.isConnected) liveGreen else CrimsonRed)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (roomState.isConnected) "LIVE JAM" else "MENYAMBUNG...",
                            fontFamily = CrankrDisplayFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (roomState.isConnected) liveGreen else CrimsonRed,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "${roomState.memberCount} PENDENGAR",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Tutup",
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2. Kode Ruangan + Peserta Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CardBackground)
                .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHost) "KODE JAM (HOST)" else "KODE JAM (GUEST)",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted,
                    letterSpacing = 1.sp
                )
                Text(
                    text = roomState.roomId,
                    fontFamily = CrankrDisplayFont,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite,
                    letterSpacing = 2.sp
                )
            }

            OutlinedButton(
                onClick = { onCopyCode(roomState.roomId) },
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, CrimsonRed),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonRed),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Salin",
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "SALIN",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Participant chips
        if (participants.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                participants.forEach { name ->
                    val initial = name.trim().firstOrNull()?.uppercase() ?: "?"
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(DarkCharcoal)
                            .border(0.6.dp, BorderSubtle, RoundedCornerShape(50))
                            .padding(start = 4.dp, end = 9.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (name.contains("(Host)")) CrimsonRed else Color(0xFF2B2B2B)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial,
                                fontFamily = CrankrDisplayFont,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = name,
                            fontFamily = CrankrBodyFont,
                            fontSize = 10.5.sp,
                            color = TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3. Kartu SEDANG DIPUTAR
        Text(
            text = "SEDANG DIPUTAR",
            fontFamily = CrankrDisplayFont,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextMuted,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(6.dp))

        val nowTitle = roomState.currentTrackTitle ?: currentTrack?.title ?: "Belum ada lagu diputar"
        val nowArtist = roomState.currentTrackArtist ?: currentTrack?.artist ?: "Pilih atau tambahkan lagu ke antrean"
        val nowCover = roomState.currentTrackCover ?: currentTrack?.coverUrl ?: ""

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CardBackground)
                .border(1.dp, CrimsonRed.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(DarkCharcoal),
                contentAlignment = Alignment.Center
            ) {
                if (nowCover.isNotBlank()) {
                    AsyncImage(
                        model = nowCover,
                        contentDescription = nowTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = CrimsonRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = nowTitle,
                    fontFamily = CrankrBodyFont,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = nowArtist,
                    fontFamily = CrankrBodyFont,
                    fontSize = 11.5.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isHost && sharedQueue.isNotEmpty()) {
                IconButton(
                    onClick = onPlayNextInQueue,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CrimsonRedSoft)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Lagu berikutnya di antrean",
                        tint = CrimsonRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4. CTA Utama: + TAMBAH LAGU KE ANTREAN
        Button(
            onClick = onOpenAddSearch,
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = TextWhite,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "TAMBAH LAGU KE ANTREAN",
                fontFamily = CrankrDisplayFont,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextWhite,
                letterSpacing = 0.8.sp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 5. Header Antrean Bersama + Toggle Host
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ANTREAN BERSAMA (${sharedQueue.size})",
                fontFamily = CrankrDisplayFont,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextWhite,
                letterSpacing = 0.8.sp
            )

            if (isHost) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onToggleAutoApprove(!autoApproveSuggestions) }
                ) {
                    Text(
                        text = "Guest tambah",
                        fontFamily = CrankrBodyFont,
                        fontSize = 10.5.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = autoApproveSuggestions,
                        onCheckedChange = onToggleAutoApprove,
                        modifier = Modifier.height(24.dp),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TextWhite,
                            checkedTrackColor = CrimsonRed,
                            uncheckedThumbColor = TextMuted,
                            uncheckedTrackColor = DarkCharcoal
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Pending Suggestions (hanya jika Host mematikan auto-approve)
        AnimatedVisibility(visible = isHost && pendingSuggestions.isNotEmpty()) {
            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                Text(
                    text = "MENUNGGU PERSETUJUAN (${pendingSuggestions.size})",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CrimsonRed
                )
                Spacer(modifier = Modifier.height(4.dp))
                pendingSuggestions.forEach { (track, sender) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardBackground)
                            .border(1.dp, CrimsonRed.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                fontFamily = CrankrBodyFont,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Saran dari $sender",
                                fontFamily = CrankrBodyFont,
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        }
                        IconButton(
                            onClick = { onApproveSuggestion(track) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Masukkan ke antrean",
                                tint = liveGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onRejectSuggestion(track.id) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tolak",
                                tint = CrimsonRed,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 6. Scrollable Shared Queue Playlist
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (sharedQueue.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DarkCharcoal.copy(alpha = 0.7f))
                        .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.QueueMusic,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Antrean Jam masih kosong",
                        fontFamily = CrankrDisplayFont,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Ketuk \"Tambah Lagu ke Antrean\" di atas untuk mulai bikin playlist bareng.",
                        fontFamily = CrankrBodyFont,
                        fontSize = 11.5.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(sharedQueue, key = { it.queueItemId }) { item ->
                        val canRemove = isHost || (myClientId.isNotBlank() && item.addedByClientId == myClientId)
                        JamQueueTrackRow(
                            item = item,
                            isHost = isHost,
                            canRemove = canRemove,
                            onPlayNow = { onPlayFromQueue(item.queueItemId) },
                            onRemove = { onRemoveTrackFromQueue(item.queueItemId) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 7. Tombol Tutup / Keluar Jam
        Button(
            onClick = onLeaveRoom,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F1F1F)),
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                contentDescription = null,
                tint = CrimsonRed,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isHost) "TUTUP JAM" else "KELUAR JAM",
                fontFamily = CrankrDisplayFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CrimsonRed,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun JamQueueTrackRow(
    item: JamQueueItem,
    isHost: Boolean,
    canRemove: Boolean,
    onPlayNow: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CardBackground)
            .border(0.6.dp, BorderSubtle, RoundedCornerShape(8.dp))
            .clickable(enabled = isHost, onClick = onPlayNow)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(DarkCharcoal),
            contentAlignment = Alignment.Center
        ) {
            if (item.track.coverUrl.isNotBlank()) {
                AsyncImage(
                    model = item.track.coverUrl,
                    contentDescription = item.track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.track.title,
                fontFamily = CrankrBodyFont,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.track.artist,
                    fontFamily = CrankrBodyFont,
                    fontSize = 11.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = " · oleh ${item.addedBy}",
                    fontFamily = CrankrBodyFont,
                    fontSize = 10.sp,
                    color = CrimsonRed.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isHost) {
            IconButton(
                onClick = onPlayNow,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Putar sekarang",
                    tint = Color(0xFF00C853),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (canRemove) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Hapus dari antrean",
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

// =============================================================================
// LAYAR 2: INLINE SEARCH "+ TAMBAH LAGU KE ANTREAN JAM"
// =============================================================================

@Composable
private fun JamAddTrackSearchView(
    currentTrack: Track?,
    onAddTrack: (Track) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val searchRepo = remember { SearchRepository(context) }

    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    var addedTrackIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            results = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(350)
        results = runCatching { searchRepo.searchTracks(trimmed, limit = 15) }
            .getOrDefault(emptyList())
        isSearching = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = TextWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "TAMBAH KE ANTREAN JAM",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite,
                    letterSpacing = 0.8.sp
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Tutup",
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search input
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(
                    "Cari judul lagu atau band...",
                    fontFamily = CrankrBodyFont,
                    fontSize = 13.sp,
                    color = TextMuted
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = CrimsonRed,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Hapus",
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CrimsonRed,
                unfocusedBorderColor = BorderSubtle,
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite,
                focusedContainerColor = CardBackground,
                unfocusedContainerColor = CardBackground
            )
        )

        // Quick Add: Current Track
        if (currentTrack != null) {
            Spacer(modifier = Modifier.height(10.dp))
            val isCurrentAdded = currentTrack.id in addedTrackIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardBackground)
                    .border(0.8.dp, BorderSubtle, RoundedCornerShape(8.dp))
                    .clickable {
                        onAddTrack(currentTrack)
                        addedTrackIds = addedTrackIds + currentTrack.id
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = CrimsonRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Masukkan lagu aktif di HP-mu",
                        fontFamily = CrankrBodyFont,
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                    Text(
                        text = "${currentTrack.title} — ${currentTrack.artist}",
                        fontFamily = CrankrBodyFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isCurrentAdded) Color(0x2600C853) else CrimsonRed
                ) {
                    Text(
                        text = if (isCurrentAdded) "✓ MASUK" else "+ ANTREAN",
                        fontFamily = CrankrDisplayFont,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrentAdded) Color(0xFF00C853) else TextWhite,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Results area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                isSearching -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = CrimsonRed,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                query.trim().length < 2 -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Ketik minimal 2 huruf untuk mencari lagu...",
                            fontFamily = CrankrBodyFont,
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    }
                }
                results.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Tidak ada lagu yang cocok untuk \"$query\"",
                            fontFamily = CrankrBodyFont,
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(results, key = { it.id }) { track ->
                            val isAdded = track.id in addedTrackIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CardBackground)
                                    .border(0.5.dp, BorderSubtle, RoundedCornerShape(8.dp))
                                    .clickable {
                                        onAddTrack(track)
                                        addedTrackIds = addedTrackIds + track.id
                                    }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(DarkCharcoal),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (track.coverUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = track.coverUrl,
                                            contentDescription = track.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.MusicNote,
                                            contentDescription = null,
                                            tint = TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        fontFamily = CrankrBodyFont,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = track.artist,
                                        fontFamily = CrankrBodyFont,
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isAdded) Color(0x2600C853) else CrimsonRed
                                ) {
                                    Text(
                                        text = if (isAdded) "✓ MASUK" else "+ ANTREAN",
                                        fontFamily = CrankrDisplayFont,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAdded) Color(0xFF00C853) else TextWhite,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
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

// =============================================================================
// LOBBY: BUAT RUANGAN / GABUNG SESI CRANKR JAM
// =============================================================================

@Composable
private fun JamLobbyContent(
    activeTab: Int,
    onTabChange: (Int) -> Unit,
    hostNameInput: String,
    onHostNameChange: (String) -> Unit,
    guestNameInput: String,
    onGuestNameChange: (String) -> Unit,
    roomCodeInput: String,
    onRoomCodeChange: (String) -> Unit,
    currentTrack: Track?,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Crankr Jam",
                        fontFamily = CrankrDisplayFont,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite
                    )
                    Text(
                        text = "Dengar & Antre Lagu Bareng Real-time",
                        fontFamily = CrankrBodyFont,
                        fontSize = 11.5.sp,
                        color = TextSecondary
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Tutup",
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Tab Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(CardBackground)
                .padding(3.dp)
        ) {
            TabButton(
                title = "BUAT JAM",
                selected = activeTab == 0,
                modifier = Modifier.weight(1f),
                onClick = { onTabChange(0) }
            )
            TabButton(
                title = "GABUNG JAM",
                selected = activeTab == 1,
                modifier = Modifier.weight(1f),
                onClick = { onTabChange(1) }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (activeTab == 0) {
            Text(
                text = "NAMA HOST",
                fontFamily = CrankrDisplayFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = hostNameInput,
                onValueChange = onHostNameChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CrimsonRed,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = TextWhite,
                    unfocusedTextColor = TextWhite,
                    focusedContainerColor = CardBackground,
                    unfocusedContainerColor = CardBackground
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (currentTrack != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CardBackground)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = CrimsonRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTrack.title,
                            fontFamily = CrankrBodyFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentTrack.artist,
                            fontFamily = CrankrBodyFont,
                            fontSize = 11.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            Button(
                onClick = onCreateRoom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
            ) {
                Icon(
                    imageVector = Icons.Default.Podcasts,
                    contentDescription = null,
                    tint = TextWhite,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "MULAI CRANKR JAM",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite,
                    letterSpacing = 1.sp
                )
            }
        } else {
            Text(
                text = "KODE RUANGAN",
                fontFamily = CrankrDisplayFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = roomCodeInput,
                onValueChange = onRoomCodeChange,
                placeholder = { Text("Contoh: CRK-8X4P", color = TextMuted) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CrimsonRed,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = TextWhite,
                    unfocusedTextColor = TextWhite,
                    focusedContainerColor = CardBackground,
                    unfocusedContainerColor = CardBackground
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "NAMA PENDENGAR (GUEST)",
                fontFamily = CrankrDisplayFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = guestNameInput,
                onValueChange = onGuestNameChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CrimsonRed,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = TextWhite,
                    unfocusedTextColor = TextWhite,
                    focusedContainerColor = CardBackground,
                    unfocusedContainerColor = CardBackground
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onJoinRoom,
                enabled = roomCodeInput.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonRed,
                    disabledContainerColor = CardBackground
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Login,
                    contentDescription = null,
                    tint = TextWhite,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "GABUNG JAM",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@Composable
private fun TabButton(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (selected) CrimsonRed else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            fontFamily = CrankrDisplayFont,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) TextWhite else TextMuted,
            letterSpacing = 0.5.sp
        )
    }
}
