package com.example.spotifyclone.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.spotifyclone.R
import com.example.spotifyclone.data.model.LyricsData
import com.example.spotifyclone.data.model.Track
import com.example.spotifyclone.service.share.PunkShareCardGenerator
import com.example.spotifyclone.service.share.StoryBackgroundStyle
import com.example.spotifyclone.service.share.StoryColorPalette
import com.example.spotifyclone.theme.*
import com.example.spotifyclone.util.DynamicColorExtractor
import com.example.spotifyclone.util.ExtractedPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ShareCardMode {
    SONG,
    LYRIC
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PunkShareDialog(
    track: Track,
    lyricsData: LyricsData?,
    currentPositionMs: Long,
    initialMode: ShareCardMode = ShareCardMode.SONG,
    initialLyricQuote: String? = null,
    initialBackgroundStyle: StoryBackgroundStyle = StoryBackgroundStyle.GLASS_BLUR,
    onBackgroundStyleChange: ((StoryBackgroundStyle) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedMode by remember { mutableStateOf(initialMode) }
    var selectedBackgroundStyle by remember { mutableStateOf(initialBackgroundStyle) }
    var coverBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var extractedPalette by remember { mutableStateOf<ExtractedPalette?>(null) }
    var storyPalette by remember {
        mutableStateOf(
            StoryColorPalette(
                themeAccentColor = Primary,
                themeBackgroundColor = Background,
                themeGlowColor = HomeTopGlow
            )
        )
    }
    var isGeneratingImage by remember { mutableStateOf(false) }

    val availableLyrics = remember(lyricsData) {
        if (lyricsData?.lines?.isNotEmpty() == true) {
            lyricsData.lines.map { it.text.trim() }.filter { it.isNotBlank() }
        } else if (!lyricsData?.rawPlain.isNullOrBlank()) {
            lyricsData.rawPlain.lines().map { it.trim() }.filter { it.isNotBlank() }
        } else {
            emptyList()
        }
    }

    val initialIndex = remember(availableLyrics, currentPositionMs, initialLyricQuote) {
        if (!initialLyricQuote.isNullOrBlank()) {
            val found = availableLyrics.indexOfFirst { it.equals(initialLyricQuote.trim(), ignoreCase = true) }
            if (found >= 0) found else 0
        } else if (lyricsData != null && lyricsData.isSynced && lyricsData.lines.isNotEmpty()) {
            val active = lyricsData.lines.indexOfLast { it.timestampMs <= currentPositionMs }
            if (active in lyricsData.lines.indices) {
                val activeText = lyricsData.lines[active].text.trim()
                val found = availableLyrics.indexOfFirst { it == activeText }
                if (found >= 0) found else 0
            } else {
                0
            }
        } else {
            0
        }
    }

    var startLineIndex by remember(availableLyrics) {
        mutableIntStateOf(if (availableLyrics.isNotEmpty()) initialIndex.coerceIn(0, availableLyrics.lastIndex) else 0)
    }
    var endLineIndex by remember(availableLyrics) {
        mutableIntStateOf(if (availableLyrics.isNotEmpty()) initialIndex.coerceIn(0, availableLyrics.lastIndex) else 0)
    }
    var feedbackNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedbackNotice) {
        if (feedbackNotice != null) {
            delay(3000)
            feedbackNotice = null
        }
    }

    val pickerScrollState = rememberScrollState()
    LaunchedEffect(initialIndex, availableLyrics.isNotEmpty()) {
        if (availableLyrics.isNotEmpty() && initialIndex > 0) {
            pickerScrollState.animateScrollTo((initialIndex * 75).coerceAtLeast(0))
        }
    }

    val selectedLyrics = remember(availableLyrics, startLineIndex, endLineIndex) {
        if (availableLyrics.isEmpty()) emptyList()
        else {
            val s = startLineIndex.coerceIn(0, availableLyrics.lastIndex)
            val e = endLineIndex.coerceIn(s, (s + 4).coerceAtMost(availableLyrics.lastIndex))
            availableLyrics.subList(s, e + 1)
        }
    }

    fun onLyricLineTapped(tappedIdx: Int) {
        if (availableLyrics.isEmpty()) return
        val currentCount = endLineIndex - startLineIndex + 1

        if (currentCount == 1) {
            if (tappedIdx == startLineIndex) return
            val minIdx = minOf(startLineIndex, tappedIdx)
            val maxIdx = maxOf(startLineIndex, tappedIdx)
            if (maxIdx - minIdx + 1 <= 5) {
                startLineIndex = minIdx
                endLineIndex = maxIdx
                feedbackNotice = null
            } else {
                if (tappedIdx > startLineIndex) {
                    startLineIndex = (tappedIdx - 4).coerceAtLeast(0)
                    endLineIndex = tappedIdx
                } else {
                    startLineIndex = tappedIdx
                    endLineIndex = (tappedIdx + 4).coerceAtMost(availableLyrics.lastIndex)
                }
                feedbackNotice = "Maksimal 5 baris lirik"
            }
        } else {
            if (tappedIdx in startLineIndex..endLineIndex) {
                if (tappedIdx == startLineIndex) {
                    startLineIndex = (startLineIndex + 1).coerceAtMost(endLineIndex)
                } else if (tappedIdx == endLineIndex) {
                    endLineIndex = (endLineIndex - 1).coerceAtLeast(startLineIndex)
                } else {
                    startLineIndex = tappedIdx
                    endLineIndex = tappedIdx
                }
                feedbackNotice = null
            } else if (tappedIdx == endLineIndex + 1) {
                if (currentCount < 5) {
                    endLineIndex = tappedIdx
                    feedbackNotice = null
                } else {
                    startLineIndex += 1
                    endLineIndex = tappedIdx
                    feedbackNotice = "Maksimal 5 baris (baris awal digeser)"
                }
            } else if (tappedIdx == startLineIndex - 1) {
                if (currentCount < 5) {
                    startLineIndex = tappedIdx
                    feedbackNotice = null
                } else {
                    startLineIndex = tappedIdx
                    endLineIndex -= 1
                    feedbackNotice = "Maksimal 5 baris (baris akhir digeser)"
                }
            } else {
                startLineIndex = tappedIdx
                endLineIndex = tappedIdx
                feedbackNotice = null
            }
        }
    }

    LaunchedEffect(track.coverUrl, Primary, Background) {
        coverBitmap = PunkShareCardGenerator.getCoverBitmap(context, track.coverUrl)
        val pal = DynamicColorExtractor.extractColors(context, track.coverUrl)
        extractedPalette = pal
        storyPalette = StoryColorPalette(
            dominantColor = pal.dominantColor,
            secondaryColor = pal.secondaryColor,
            dominantColorInt = pal.dominantColorInt,
            themeAccentColor = Primary,
            themeBackgroundColor = Background,
            themeGlowColor = HomeTopGlow
        )
    }

    suspend fun renderCurrentCard(): Uri? {
        return if (selectedMode == ShareCardMode.SONG) {
            PunkShareCardGenerator.generateSongCard(
                context = context,
                track = track,
                coverBitmap = coverBitmap,
                backgroundStyle = selectedBackgroundStyle,
                palette = extractedPalette
            )
        } else {
            PunkShareCardGenerator.generateLyricCard(
                context = context,
                track = track,
                coverBitmap = coverBitmap,
                lyrics = selectedLyrics,
                backgroundStyle = selectedBackgroundStyle,
                palette = extractedPalette
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Surface,
        scrimColor = Color.Black.copy(alpha = 0.78f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
            )
        },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bagikan Story",
                        fontFamily = CrankrDisplayFont,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        letterSpacing = (-0.3).sp
                    )
                    Text(
                        text = "Kartu 9:16 Glassmorphism untuk Instagram & Medsos",
                        fontFamily = CrankrBodyFont,
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
                GlassIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Tutup",
                    onClick = onDismiss,
                    size = 36.dp,
                    iconSize = 18.dp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Frosted Pill Segmented Mode Switch (Song vs Lyric)
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                containerColor = CardSurface.copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val songSelected = selectedMode == ShareCardMode.SONG
                    val songBg by animateColorAsState(
                        if (songSelected) Primary else Color.Transparent,
                        animationSpec = tween(200), label = "songTabBg"
                    )
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable { selectedMode = ShareCardMode.SONG },
                        shape = CircleShape,
                        color = songBg
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = if (songSelected) OnPrimary else TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Kartu Lagu",
                                fontFamily = CrankrDisplayFont,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (songSelected) OnPrimary else TextSecondary
                            )
                        }
                    }

                    val hasLyrics = availableLyrics.isNotEmpty()
                    val lyricSelected = selectedMode == ShareCardMode.LYRIC
                    val lyricBg by animateColorAsState(
                        if (lyricSelected) Primary else Color.Transparent,
                        animationSpec = tween(200), label = "lyricTabBg"
                    )
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable(enabled = hasLyrics) {
                                if (hasLyrics) selectedMode = ShareCardMode.LYRIC
                            },
                        shape = CircleShape,
                        color = lyricBg
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatQuote,
                                contentDescription = null,
                                tint = if (!hasLyrics) TextMuted else if (lyricSelected) OnPrimary else TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (hasLyrics) "Kutipan Lirik" else "Tanpa Lirik",
                                fontFamily = CrankrDisplayFont,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (!hasLyrics) TextMuted else if (lyricSelected) OnPrimary else TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Scrollable Preview + Style Selector + Lyric Picker
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Live 9:16 Glassmorphism Story Canvas Preview
                Box(
                    modifier = Modifier
                        .width(210.dp)
                        .height(373.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(storyPalette.getBrush(selectedBackgroundStyle))
                        .border(BorderStroke(1.dp, glassHairlineBrush()), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    // Real blurred cover backdrop when GLASS_BLUR is active
                    if (selectedBackgroundStyle == StoryBackgroundStyle.GLASS_BLUR && !track.coverUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = track.coverUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .blur(28.dp)
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0x66050608),
                                            Color(0x8C050608),
                                            Color(0xCC050608)
                                        )
                                    )
                                )
                        )
                    }

                    AnimatedContent(
                        targetState = selectedMode,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                        label = "storyCardPreviewMode"
                    ) { mode ->
                        if (mode == ShareCardMode.SONG) {
                            // Frosted Glass Song Card
                            Column(
                                modifier = Modifier
                                    .width(172.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xCC101218))
                                    .border(BorderStroke(1.dp, glassHairlineBrush()), RoundedCornerShape(18.dp))
                                    .padding(11.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                AsyncImage(
                                    model = track.coverUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                Text(
                                    text = track.title,
                                    fontFamily = CrankrDisplayFont,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    fontFamily = CrankrBodyFont,
                                    fontSize = 9.sp,
                                    color = Color(0xFFA4A8B5),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Minimal accent progress bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.42f)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(Primary)
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.crankr_logo),
                                        contentDescription = null,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "CRANKR",
                                        fontFamily = CrankrDisplayFont,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFB0B4C0),
                                        letterSpacing = 1.6.sp
                                    )
                                }
                            }
                        } else {
                            // Frosted Glass Editorial Lyric Card (Header Cover + Clean Bold Lyrics + Watermark)
                            val lineCount = selectedLyrics.size.coerceIn(1, 5)
                            val maxChars = selectedLyrics.maxOfOrNull { it.length } ?: 0
                            val baseSp = when (lineCount) {
                                1 -> 13.5f
                                2 -> 12f
                                3 -> 10.5f
                                4 -> 9.5f
                                else -> 8.8f
                            }
                            val charScale = when {
                                maxChars > 45 -> 0.85f
                                maxChars > 35 -> 0.92f
                                else -> 1.0f
                            }
                            val dynamicFontSize = (baseSp * charScale).sp
                            val dynamicLineHeight = (baseSp * charScale * 1.32f).sp

                            Column(
                                modifier = Modifier
                                    .width(176.dp)
                                    .heightIn(min = 180.dp, max = 276.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xCC101218))
                                    .border(BorderStroke(1.dp, glassHairlineBrush()), RoundedCornerShape(18.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Top Header: Album Cover + Title & Artist
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = track.coverUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(7.dp))
                                                .border(0.8.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(7.dp))
                                        )
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                fontFamily = CrankrDisplayFont,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = track.artist,
                                                fontFamily = CrankrBodyFont,
                                                fontSize = 7.5.sp,
                                                color = Color(0xFFA4A8B5),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(0.8.dp)
                                            .background(Color.White.copy(alpha = 0.12f))
                                    )
                                }

                                // Middle: Clean Bold Lyrics + Slim Theme Accent Bar
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .height((lineCount * 16).coerceIn(18, 86).dp)
                                            .clip(CircleShape)
                                            .background(Primary)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        selectedLyrics.forEach { line ->
                                            Text(
                                                text = line,
                                                fontFamily = CrankrDisplayFont,
                                                fontSize = dynamicFontSize,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                lineHeight = dynamicLineHeight,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Bottom Watermark
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.crankr_logo),
                                        contentDescription = null,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "CRANKR",
                                        fontFamily = CrankrDisplayFont,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFB0B4C0),
                                        letterSpacing = 1.6.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2. Horizontal Glass Background Style Selector Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoryBackgroundStyle.values().forEach { style ->
                        val isSelected = selectedBackgroundStyle == style
                        val swatchBrush = remember(style, storyPalette) {
                            storyPalette.getBrush(style)
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) Primary.copy(alpha = 0.16f) else CardSurface.copy(alpha = 0.72f),
                            border = BorderStroke(
                                width = if (isSelected) 1.2.dp else 0.8.dp,
                                color = if (isSelected) Primary else Border
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .springPressable(0.95f)
                                .clickable {
                                    selectedBackgroundStyle = style
                                    onBackgroundStyleChange?.invoke(style)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(swatchBrush)
                                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                )
                                Text(
                                    text = style.displayName,
                                    fontFamily = CrankrBodyFont,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) TextPrimary else TextSecondary
                                )
                            }
                        }
                    }
                }

                // 3. Lyric Mode: Glassmorphism Multi-line Lyric Picker
                if (selectedMode == ShareCardMode.LYRIC && availableLyrics.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pilih Baris Lirik",
                                fontFamily = CrankrDisplayFont,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = "Ketuk baris awal & akhir (1–5 baris)",
                                fontFamily = CrankrBodyFont,
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = Primary.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Primary.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "${selectedLyrics.size} / 5",
                                fontFamily = CrankrDisplayFont,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (feedbackNotice != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Primary.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = feedbackNotice!!,
                                fontFamily = CrankrBodyFont,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(168.dp),
                        shape = RoundedCornerShape(18.dp),
                        containerColor = CardSurface.copy(alpha = 0.72f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(pickerScrollState)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            availableLyrics.forEachIndexed { index, lineText ->
                                val isSelected = index in startLineIndex..endLineIndex
                                val isStart = isSelected && index == startLineIndex && startLineIndex != endLineIndex
                                val isEnd = isSelected && index == endLineIndex && startLineIndex != endLineIndex
                                val orderNum = if (isSelected) (index - startLineIndex + 1) else null

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) Primary.copy(alpha = 0.18f) else Color.Transparent,
                                    border = if (isSelected) BorderStroke(1.dp, Primary.copy(alpha = 0.65f)) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onLyricLineTapped(index) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .background(Primary, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "$orderNum",
                                                    fontFamily = CrankrDisplayFont,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = OnPrimary
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "${index + 1}",
                                                fontFamily = CrankrBodyFont,
                                                fontSize = 10.5.sp,
                                                color = TextMuted,
                                                modifier = Modifier.width(20.dp),
                                                textAlign = TextAlign.Center
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(10.dp))

                                        Text(
                                            text = lineText,
                                            fontFamily = CrankrBodyFont,
                                            fontSize = 12.5.sp,
                                            color = if (isSelected) TextPrimary else TextSecondary,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier.weight(1f)
                                        )

                                        if (isStart || isEnd) {
                                            Surface(
                                                color = Primary.copy(alpha = 0.25f),
                                                shape = CircleShape
                                            ) {
                                                Text(
                                                    text = if (isStart) "AWAL" else "AKHIR",
                                                    fontFamily = CrankrDisplayFont,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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

            Spacer(modifier = Modifier.height(14.dp))

            // Action Bar: Primary Instagram Story Pill + Secondary Row (Bagikan Lainnya + Simpan Galeri)
            if (isGeneratingImage) {
                Row(
                    modifier = Modifier.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = Primary, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Menyiapkan kartu 1080×1920...",
                        fontFamily = CrankrBodyFont,
                        fontSize = 12.5.sp,
                        color = TextPrimary
                    )
                }
            } else {
                Surface(
                    onClick = {
                        isGeneratingImage = true
                        coroutineScope.launch {
                            val uri = renderCurrentCard()
                            isGeneratingImage = false
                            if (uri != null) {
                                PunkShareCardGenerator.shareToInstagramStory(context, uri, track)
                            } else {
                                Toast.makeText(context, "Gagal membuat gambar story", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = CircleShape,
                    color = Primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .springPressable(0.96f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = OnPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Bagikan ke Instagram Story",
                            fontFamily = CrankrDisplayFont,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Secondary 1: General Share
                    Surface(
                        onClick = {
                            isGeneratingImage = true
                            coroutineScope.launch {
                                val uri = renderCurrentCard()
                                isGeneratingImage = false
                                if (uri != null) {
                                    val customText = if (selectedMode == ShareCardMode.SONG) {
                                        "Mendengarkan \"${track.title}\" - ${track.artist} di Crankr"
                                    } else {
                                        val quoteLines = selectedLyrics.joinToString("\n")
                                        "“$quoteLines”\n\n— \"${track.title}\" oleh ${track.artist} di Crankr"
                                    }
                                    PunkShareCardGenerator.shareToGeneral(context, uri, track, customText)
                                } else {
                                    Toast.makeText(context, "Gagal membuat gambar share", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        shape = CircleShape,
                        color = CardSurface.copy(alpha = 0.85f),
                        border = BorderStroke(0.8.dp, glassHairlineBrush()),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .springPressable(0.96f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Medsos Lain",
                                fontFamily = CrankrDisplayFont,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                    }

                    // Secondary 2: Save directly to Gallery (Pictures/Crankr)
                    Surface(
                        onClick = {
                            isGeneratingImage = true
                            coroutineScope.launch {
                                val uri = renderCurrentCard()
                                val ok = if (uri != null) {
                                    PunkShareCardGenerator.saveUriToGallery(context, uri, track)
                                } else false
                                isGeneratingImage = false
                                Toast.makeText(
                                    context,
                                    if (ok) "Tersimpan di Galeri (Pictures/Crankr)" else "Gagal menyimpan ke Galeri",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        shape = CircleShape,
                        color = CardSurface.copy(alpha = 0.85f),
                        border = BorderStroke(0.8.dp, glassHairlineBrush()),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .springPressable(0.96f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Simpan Galeri",
                                fontFamily = CrankrDisplayFont,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
