package com.example.spotifyclone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.spotifyclone.data.db.CrankrRecapData
import com.example.spotifyclone.data.db.TopArtistStat
import com.example.spotifyclone.theme.*
import com.example.spotifyclone.ui.components.GlassIconButton
import com.example.spotifyclone.ui.components.springPressable
import com.example.spotifyclone.ui.viewmodel.RecapExtendedStats
import com.example.spotifyclone.ui.viewmodel.RecapViewModel
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Crankr Recap 2.0 — 8-Slide Interactive Underground Zine & Gig Poster Experience.
 * Vertical swipe story flow, live 6-theme reactive palette, real local SQLite stats,
 * interactive matte Booster Pack + 3D Flip Artist Collector Cards, and Perforated Gig Ticket export.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CrankrRecapScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecapViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recapData by viewModel.recapData.collectAsState()
    val extended by viewModel.extendedStats.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isExporting by viewModel.isExporting.collectAsState()

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { RecapViewModel.TOTAL_SLIDES })

    LaunchedEffect(pagerState.currentPage) {
        viewModel.setCardIndex(pagerState.currentPage)
    }

    BackHandler {
        if (pagerState.currentPage > 0) {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
        } else {
            onClose()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
    ) {
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Primary, strokeWidth = 3.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "MEMUAT ARSIP CRANKR...",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        letterSpacing = 1.2.sp
                    )
                }
            }
        } else {
            val recap = recapData ?: CrankrRecapData(
                totalMinutes = 0,
                totalHours = 0,
                uniqueArtistsCount = 0,
                topTrack = null,
                topArtists = emptyList(),
                topTracks = emptyList(),
                personaTitle = "GARAGE ROOKIE",
                personaBadge = "ROOKIE",
                personaQuote = "Baru mulai menyetel distorsi amplifier di garasi bawah tanah."
            )

            // Full-bleed Vertical Story Pager (8 distinct graphic slides)
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val goNext: () -> Unit = {
                    if (page < RecapViewModel.TOTAL_SLIDES - 1) {
                        scope.launch { pagerState.animateScrollToPage(page + 1) }
                    }
                }
                val goPrev: () -> Unit = {
                    if (page > 0) {
                        scope.launch { pagerState.animateScrollToPage(page - 1) }
                    }
                }
                val jumpTo: (Int) -> Unit = { target ->
                    scope.launch { pagerState.animateScrollToPage(target.coerceIn(0, RecapViewModel.TOTAL_SLIDES - 1)) }
                }

                when (page) {
                    0 -> SlideFirstTrack(
                        recap = recap,
                        extended = extended,
                        isExporting = isExporting,
                        onNext = goNext,
                        onShare = { viewModel.shareToInstagramStory(context) }
                    )
                    1 -> SlideTotalMinutesColorBlock(
                        recap = recap,
                        extended = extended,
                        isVisible = pagerState.currentPage == 1,
                        isExporting = isExporting,
                        onPrev = goPrev,
                        onNext = goNext,
                        onShare = { viewModel.shareToInstagramStory(context) }
                    )
                    2 -> SlideSonicVibeDuotone(
                        recap = recap,
                        extended = extended,
                        isExporting = isExporting,
                        onPrev = goPrev,
                        onNext = goNext,
                        onShare = { viewModel.shareToInstagramStory(context) }
                    )
                    3 -> SlideTopTracksSetlist(
                        recap = recap,
                        isExporting = isExporting,
                        onPrev = goPrev,
                        onNext = goNext,
                        onShare = { viewModel.shareToInstagramStory(context) }
                    )
                    4 -> SlideTopArtistsBoosterPack(
                        recap = recap,
                        extended = extended,
                        isExporting = isExporting,
                        onPrev = goPrev,
                        onNext = goNext,
                        onShare = { viewModel.shareToInstagramStory(context) }
                    )
                    5 -> SlideMonthlyTimeline(
                        recap = recap,
                        extended = extended,
                        isExporting = isExporting,
                        onPrev = goPrev,
                        onNext = goNext,
                        onShare = { viewModel.shareToInstagramStory(context) }
                    )
                    6 -> SlidePerforatedTicketSummary(
                        recap = recap,
                        extended = extended,
                        isExporting = isExporting,
                        onPrev = goPrev,
                        onNext = goNext,
                        onShare = { viewModel.shareToInstagramStory(context) },
                        onSaveGallery = { viewModel.saveToGallery(context) }
                    )
                    else -> SlideRevisitChapters(
                        extended = extended,
                        onJumpTo = jumpTo
                    )
                }
            }

            // Floating Top Story Chrome (8 tappable progress segments + Brand + Close)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.56f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (i in 0 until RecapViewModel.TOTAL_SLIDES) {
                        val isActive = i == pagerState.currentPage
                        val isDone = i < pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isActive -> Primary
                                        isDone -> Color.White.copy(alpha = 0.65f)
                                        else -> Color.White.copy(alpha = 0.22f)
                                    }
                                )
                                .clickable { scope.launch { pagerState.animateScrollToPage(i) } }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Primary))
                        Text(
                            text = "CRANKR RECAP ${extended.yearLabel}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = 1.4.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = String.format(Locale.US, "%02d / %02d", pagerState.currentPage + 1, RecapViewModel.TOTAL_SLIDES),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        GlassIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Tutup Recap",
                            onClick = onClose,
                            size = 34.dp,
                            iconSize = 16.dp
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// SHARED PURE-VECTOR ZINE / POSTER BACKDROP COMPONENTS (ZERO AI SLOP)
// =========================================================================

@Composable
private fun HalftoneDotBackdrop(modifier: Modifier = Modifier, dotColor: Color = Color.White.copy(alpha = 0.08f)) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val step = 18.dp.toPx()
        val r = 1.3.dp.toPx()
        var y = step
        while (y < size.height * 0.62f) {
            val alphaScale = (1f - (y / (size.height * 0.62f))).coerceIn(0f, 1f)
            var x = step
            while (x < size.width) {
                drawCircle(color = dotColor.copy(alpha = dotColor.alpha * alphaScale), radius = r, center = Offset(x, y))
                x += step
            }
            y += step
        }
    }
}

@Composable
private fun CropRegistrationMarks(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize()) {
        Text(
            text = "+",
            fontFamily = FontFamily.Monospace,
            fontSize = 18.sp,
            color = Color.White.copy(alpha = 0.25f),
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 86.dp, end = 16.dp)
        )
        Text(
            text = "+",
            fontFamily = FontFamily.Monospace,
            fontSize = 18.sp,
            color = Color.White.copy(alpha = 0.25f),
            modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 96.dp, start = 16.dp)
        )
    }
}

@Composable
private fun PunkCheckerboardStrip(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(16.dp)) {
        val sq = 8.dp.toPx()
        val cols = (size.width / sq).toInt() + 1
        for (row in 0..1) {
            for (col in 0 until cols) {
                if ((row + col) % 2 == 0) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.12f),
                        topLeft = Offset(col * sq, row * sq),
                        size = androidx.compose.ui.geometry.Size(sq, sq)
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideFooterBar(
    showPrev: Boolean,
    showNext: Boolean,
    primaryLabel: String,
    isExporting: Boolean,
    inverted: Boolean = false,
    onPrev: () -> Unit = {},
    onNext: () -> Unit = {},
    onPrimaryClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = 12.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showPrev) {
            Surface(
                onClick = onPrev,
                shape = CircleShape,
                color = if (inverted) Color.Black.copy(alpha = 0.22f) else CardSurface.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, if (inverted) Color.Black.copy(alpha = 0.25f) else Border),
                modifier = Modifier.size(44.dp).springPressable(0.92f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Sebelumnya", tint = if (inverted) OnPrimary else TextPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (showNext) {
            Surface(
                onClick = onNext,
                shape = CircleShape,
                color = if (inverted) Color.Black.copy(alpha = 0.22f) else CardSurface.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, if (inverted) Color.Black.copy(alpha = 0.25f) else Border),
                modifier = Modifier.size(44.dp).springPressable(0.92f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Lanjut", tint = if (inverted) OnPrimary else TextPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }

        Surface(
            onClick = onPrimaryClick,
            enabled = !isExporting,
            shape = CircleShape,
            color = if (inverted) Color(0xFF09090B) else Primary,
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
                .springPressable(0.96f)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isExporting) {
                    CircularProgressIndicator(
                        color = if (inverted) Color.White else OnPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        tint = if (inverted) Color.White else OnPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = primaryLabel,
                        fontFamily = CrankrDisplayFont,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (inverted) Color.White else OnPrimary
                    )
                }
            }
        }
    }
}

// =========================================================================
// SLIDE 1 — FIRST SONG PLAYED (HALFTONE + DIAGONAL TAPE + TAPED POLAROID)
// =========================================================================
@Composable
private fun SlideFirstTrack(
    recap: CrankrRecapData,
    extended: RecapExtendedStats,
    isExporting: Boolean,
    onNext: () -> Unit,
    onShare: () -> Unit
) {
    val first = extended.firstTrack
    val title = first?.trackTitle ?: recap.topTrack?.trackTitle ?: "Belum Ada Riwayat"
    val artist = first?.artistName ?: recap.topTrack?.artistName ?: "Putar lagu pertamamu di Crankr"
    val artUrl = first?.albumArtUrl?.ifBlank { recap.topTrack?.albumArtUrl ?: "" } ?: recap.topTrack?.albumArtUrl ?: ""

    Box(modifier = Modifier.fillMaxSize().background(Background)) {
        HalftoneDotBackdrop()
        CropRegistrationMarks()

        // Bold Diagonal Caution Tape Strip
        Box(
            modifier = Modifier
                .fillMaxWidth(1.3f)
                .height(44.dp)
                .align(Alignment.Center)
                .rotate(-7f)
                .background(Primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "FIRST TRACK  •  ${extended.firstTrackDateLabel}  •  CRANKR ARCHIVE  •  FIRST TRACK",
                fontFamily = CrankrDisplayFont,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = OnPrimary,
                letterSpacing = 2.sp,
                maxLines = 1,
                softWrap = false
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 64.dp, start = 22.dp, end = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "01 — PEMBUKA TAHUN",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary,
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "LAGU PERTAMA\nYANG KAMU PUTAR",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    lineHeight = 34.sp
                )
            }

            // Taped Tilted Polaroid Card
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.rotate(-2.5f)) {
                    Column(
                        modifier = Modifier
                            .width(268.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF14151B))
                            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
                            .padding(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CardSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            if (artUrl.isNotBlank()) {
                                AsyncImage(
                                    model = artUrl,
                                    contentDescription = title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = TextMuted, modifier = Modifier.size(48.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    fontFamily = CrankrDisplayFont,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = artist,
                                    fontFamily = CrankrBodyFont,
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = extended.firstTrackDateLabel.take(6),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary
                            )
                        }
                    }

                    // Translucent masking tape at top edge
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-10).dp)
                            .rotate(3f)
                            .width(74.dp)
                            .height(20.dp)
                            .background(Color.White.copy(alpha = 0.22f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.28f))
                    )
                }
            }

            SlideFooterBar(
                showPrev = false,
                showNext = true,
                primaryLabel = "Bagikan Slide Ini",
                isExporting = isExporting,
                onNext = onNext,
                onPrimaryClick = onShare
            )
        }
    }
}

// =========================================================================
// SLIDE 2 — TOTAL MINUTES (FULL-BLEED SOLID ACCENT COLOR-BLOCK + MARQUEE)
// =========================================================================
@Composable
private fun SlideTotalMinutesColorBlock(
    recap: CrankrRecapData,
    extended: RecapExtendedStats,
    isVisible: Boolean,
    isExporting: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onShare: () -> Unit
) {
    val animatedMinutes by animateIntAsState(
        targetValue = if (isVisible) recap.totalMinutes.toInt() else 0,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "minutesRollingCounter"
    )

    Box(modifier = Modifier.fillMaxSize().background(Primary)) {
        // Slanted subtle background typography rows
        Column(
            modifier = Modifier
                .fillMaxSize()
                .rotate(-8f),
            verticalArrangement = Arrangement.Center
        ) {
            repeat(4) { idx ->
                Text(
                    text = if (idx % 2 == 0) "CRANKR • ${recap.totalMinutes} MENIT • NONSTOP • " else "UNDERGROUND • ${recap.totalHours} JAM • ${extended.uniqueTracksCount} LAGU • ",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 62.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = OnPrimary.copy(alpha = 0.09f),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 64.dp, start = 22.dp, end = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "02 — TOTAL WAKTU DENGAR",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnPrimary.copy(alpha = 0.78f),
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "TAHUN YANG\nPENUH DISTORSI.",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = OnPrimary,
                    lineHeight = 34.sp
                )
            }

            Column {
                Text(
                    text = String.format(Locale.US, "%,d", animatedMinutes),
                    fontFamily = CrankrDisplayFont,
                    fontSize = 86.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = OnPrimary,
                    letterSpacing = (-2).sp,
                    maxLines = 1
                )
                Text(
                    text = "MENIT MENDENGARKAN DI CRANKR",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnPrimary.copy(alpha = 0.85f),
                    letterSpacing = 1.4.sp
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Brutalist High-Contrast Dark Stat Box
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF09090B))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                        .padding(vertical = 16.dp)
                ) {
                    StatCell("${recap.totalHours}", "TOTAL JAM", Modifier.weight(1f))
                    Box(modifier = Modifier.width(1.dp).height(42.dp).background(Color.White.copy(alpha = 0.12f)))
                    StatCell("${extended.uniqueTracksCount}", "LAGU UNIK", Modifier.weight(1f))
                    Box(modifier = Modifier.width(1.dp).height(42.dp).background(Color.White.copy(alpha = 0.12f)))
                    StatCell("${recap.uniqueArtistsCount}", "ARTIS", Modifier.weight(1f))
                }
            }

            SlideFooterBar(
                showPrev = true,
                showNext = true,
                primaryLabel = "Bagikan Slide Ini",
                isExporting = isExporting,
                inverted = true,
                onPrev = onPrev,
                onNext = onNext,
                onPrimaryClick = onShare
            )
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, fontFamily = CrankrDisplayFont, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Primary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = Color(0xFF9296A3), letterSpacing = 1.sp)
    }
}

// =========================================================================
// SLIDE 3 — SONIC VIBE (FULL-BLEED DUOTONE RISOGRAPH POSTER)
// =========================================================================
@Composable
private fun SlideSonicVibeDuotone(
    recap: CrankrRecapData,
    extended: RecapExtendedStats,
    isExporting: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onShare: () -> Unit
) {
    val bgArt = recap.topArtists.firstOrNull()?.albumArtUrl?.ifBlank { recap.topTrack?.albumArtUrl ?: "" }
        ?: recap.topTrack?.albumArtUrl ?: ""
    val grayFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF06070A))) {
        if (bgArt.isNotBlank()) {
            AsyncImage(
                model = bgArt,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = grayFilter,
                modifier = Modifier.fillMaxSize()
            )
            // Duotone Theme Multiply Tint
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Primary.copy(alpha = 0.56f))
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.45f),
                            Color.Black.copy(alpha = 0.35f),
                            Color(0xF206070A)
                        )
                    )
                )
        )
        HalftoneDotBackdrop(dotColor = Color.White.copy(alpha = 0.09f))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 64.dp, start = 22.dp, end = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "03 — SONIC VIBE",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = 1.6.sp
            )

            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Primary,
                    modifier = Modifier.rotate(-2f)
                ) {
                    Text(
                        text = "JAM PALING AKTIF • ${extended.peakHourLabel}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnPrimary,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = extended.vibeTitle,
                    fontFamily = CrankrDisplayFont,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    lineHeight = 38.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = extended.vibeSubtitle,
                    fontFamily = CrankrBodyFont,
                    fontSize = 13.5.sp,
                    color = Color.White.copy(alpha = 0.78f),
                    lineHeight = 20.sp
                )
            }

            SlideFooterBar(
                showPrev = true,
                showNext = true,
                primaryLabel = "Bagikan Slide Ini",
                isExporting = isExporting,
                onPrev = onPrev,
                onNext = onNext,
                onPrimaryClick = onShare
            )
        }
    }
}

// =========================================================================
// SLIDE 4 — TOP 5 TRACKS (BACKSTAGE TAPED SETLIST SHEET)
// =========================================================================
@Composable
private fun SlideTopTracksSetlist(
    recap: CrankrRecapData,
    isExporting: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onShare: () -> Unit
) {
    val topTracks = recap.topTracks.take(5)
    val top1 = topTracks.firstOrNull() ?: recap.topTrack

    Box(modifier = Modifier.fillMaxSize().background(Background)) {
        HalftoneDotBackdrop()
        CropRegistrationMarks()

        // Giant cropped watermark behind setlist
        Text(
            text = "SETLIST",
            fontFamily = CrankrDisplayFont,
            fontSize = 128.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White.copy(alpha = 0.045f),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.offset(x = (-10).dp, y = 92.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 64.dp, start = 22.dp, end = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "04 — HEAVY ROTATION",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary,
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SETLIST TERATASMU",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
            }

            // Taped Setlist Sheet
            Box {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF14151B))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    if (top1 != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = top1.albumArtUrl,
                                contentDescription = top1.trackTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CardSurface)
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#1 PALING SERING DIPUTAR",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Primary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = top1.trackTitle,
                                    fontFamily = CrankrDisplayFont,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${top1.artistName} • ${top1.playCount}x putar",
                                    fontFamily = CrankrBodyFont,
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.16f)))
                    }

                    if (topTracks.isEmpty()) {
                        Text(
                            text = "Putar beberapa lagu dulu agar setlist teratasmu muncul di sini.",
                            fontFamily = CrankrBodyFont,
                            fontSize = 13.sp,
                            color = TextSecondary,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    } else {
                        topTracks.forEachIndexed { idx, track ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%02d", idx + 1),
                                    fontFamily = CrankrDisplayFont,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (idx == 0) Primary else TextMuted,
                                    modifier = Modifier.width(26.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.trackTitle,
                                        fontFamily = CrankrBodyFont,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = track.artistName,
                                        fontFamily = CrankrBodyFont,
                                        fontSize = 11.5.sp,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${track.playCount}x",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Primary
                                )
                            }
                            if (idx < topTracks.lastIndex) {
                                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
                            }
                        }
                    }
                }

                // Masking tape accent on top center
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-9).dp)
                        .rotate(-2f)
                        .width(72.dp)
                        .height(18.dp)
                        .background(Color.White.copy(alpha = 0.2f))
                )
            }

            SlideFooterBar(
                showPrev = true,
                showNext = true,
                primaryLabel = "Bagikan Slide Ini",
                isExporting = isExporting,
                onPrev = onPrev,
                onNext = onNext,
                onPrimaryClick = onShare
            )
        }
    }
}

// =========================================================================
// SLIDE 5 — TOP 5 ARTISTS (SPINNING VINYL ARCS + CHECKERBOARD + BOOSTER PACK + 3D FLIP)
// =========================================================================
@Composable
private fun SlideTopArtistsBoosterPack(
    recap: CrankrRecapData,
    extended: RecapExtendedStats,
    isExporting: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onShare: () -> Unit
) {
    val artists = recap.topArtists.take(5)
    var packOpened by remember { mutableStateOf(false) }
    var activeIdx by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "vinylArcSpin")
    val vinylAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Restart),
        label = "vinylSpinDeg"
    )

    val flipRotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "artistCardFlipY"
    )
    val density = LocalDensity.current.density

    Box(modifier = Modifier.fillMaxSize().background(Background)) {
        // Giant Spinning Concentric Vinyl Groove Arcs
        Canvas(
            modifier = Modifier
                .size(460.dp)
                .align(Alignment.Center)
                .graphicsLayer { rotationZ = vinylAngle }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            var r = 64.dp.toPx()
            while (r < size.minDimension / 2f) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
                r += 14.dp.toPx()
            }
        }

        // Punk Checkerboard Strip at very bottom
        PunkCheckerboardStrip(modifier = Modifier.align(Alignment.BottomCenter))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 64.dp, start = 22.dp, end = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "05 — KOLEKSI ARTIS",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary,
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "TOP 5 ARTIS ${extended.yearLabel}",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
            }

            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (artists.isEmpty()) {
                    Text(
                        text = "Belum ada data artis untuk dibuka.",
                        fontFamily = CrankrBodyFont,
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                } else {
                    AnimatedContent(
                        targetState = packOpened,
                        transitionSpec = { (fadeIn(tween(280)) + scaleIn(initialScale = 0.92f)) togetherWith fadeOut(tween(180)) },
                        label = "boosterPackReveal"
                    ) { opened ->
                        if (!opened) {
                            // Sealed Matte Tactile Collector Booster Pack
                            Column(
                                modifier = Modifier
                                    .width(260.dp)
                                    .height(366.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF121318))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                                    .springPressable(0.96f)
                                    .clickable { packOpened = true },
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Primary)
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "— ROBEK BUNGKUS —",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnPrimary,
                                        letterSpacing = 1.4.sp
                                    )
                                    Text(text = "✕", color = OnPrimary, fontWeight = FontWeight.Bold)
                                }

                                Column(modifier = Modifier.padding(22.dp)) {
                                    Text(
                                        text = "CRANKR ARCHIVE",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Primary,
                                        letterSpacing = 1.4.sp
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "TOP ${artists.size}\nARTIS\nPACK",
                                        fontFamily = CrankrDisplayFont,
                                        fontSize = 44.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        lineHeight = 42.sp
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = "Ketuk bungkus untuk membuka kartu kolektor artis teratasmu.",
                                        fontFamily = CrankrBodyFont,
                                        fontSize = 12.5.sp,
                                        color = TextSecondary,
                                        lineHeight = 18.sp
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(0.8.dp, Color.White.copy(alpha = 0.1f))
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("EDISI ${extended.yearLabel}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = TextMuted)
                                    Text("${artists.size} KARTU", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = TextMuted)
                                }
                            }
                        } else {
                            // Opened 3D Flip Collector Artist Deck
                            val currentArtist: TopArtistStat = artists[activeIdx.coerceIn(0, artists.lastIndex)]
                            val artistMinutes = (currentArtist.totalDurationMs / 60000L).coerceAtLeast(1L)
                            val topSong = extended.artistTopTrackMap[currentArtist.artistName.lowercase(Locale.ROOT)]
                                ?: recap.topTracks.firstOrNull { it.artistName.equals(currentArtist.artistName, ignoreCase = true) }?.trackTitle
                                ?: "Lagu Favoritmu"

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(270.dp)
                                        .height(356.dp)
                                        .graphicsLayer {
                                            rotationY = flipRotation
                                            cameraDistance = 12f * density
                                        }
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(Color(0xFF13141A))
                                        .border(1.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                                        .clickable { isFlipped = !isFlipped }
                                ) {
                                    if (flipRotation <= 90f) {
                                        // FRONT FACE
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(216.dp)
                                                    .background(CardSurface)
                                            ) {
                                                if (currentArtist.albumArtUrl.isNotBlank()) {
                                                    AsyncImage(
                                                        model = currentArtist.albumArtUrl,
                                                        contentDescription = currentArtist.artistName,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Primary,
                                                    modifier = Modifier.padding(12.dp).align(Alignment.TopStart)
                                                ) {
                                                    Text(
                                                        text = "#${activeIdx + 1}",
                                                        fontFamily = CrankrDisplayFont,
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = OnPrimary,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text(
                                                        text = currentArtist.artistName.uppercase(Locale.ROOT),
                                                        fontFamily = CrankrDisplayFont,
                                                        fontSize = 24.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "$artistMinutes menit • ${currentArtist.playCount}x putar",
                                                        fontFamily = CrankrBodyFont,
                                                        fontSize = 12.sp,
                                                        color = TextSecondary
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("KETUK UNTUK BALIK ↻", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Primary, fontWeight = FontWeight.Bold)
                                                    Text("CRK-${extended.yearLabel.takeLast(2)}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = TextMuted)
                                                }
                                            }
                                        }
                                    } else {
                                        // BACK FACE (mirrored 180deg so text reads normally)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer { rotationY = 180f }
                                                .padding(20.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(
                                                    text = "DETAIL ARTIS #${activeIdx + 1}",
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Primary,
                                                    letterSpacing = 1.4.sp
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = currentArtist.artistName.uppercase(Locale.ROOT),
                                                    fontFamily = CrankrDisplayFont,
                                                    fontSize = 26.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )

                                                Spacer(modifier = Modifier.height(18.dp))
                                                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.14f)))
                                                Spacer(modifier = Modifier.height(14.dp))

                                                Text("LAGU ANDALAN", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = TextMuted)
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(topSong, fontFamily = CrankrBodyFont, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2)

                                                Spacer(modifier = Modifier.height(14.dp))
                                                Text("TOTAL DENGAR", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = TextMuted)
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text("$artistMinutes menit (${currentArtist.playCount} putaran)", fontFamily = CrankrBodyFont, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("KETUK UNTUK TUTUP", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Primary, fontWeight = FontWeight.Bold)
                                                Text("CRANKR", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = TextMuted)
                                            }
                                        }
                                    }
                                }

                                // Prev / Next Artist Deck Pills
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Surface(
                                        onClick = {
                                            isFlipped = false
                                            activeIdx = (activeIdx + artists.size - 1) % artists.size
                                        },
                                        shape = CircleShape,
                                        color = Color(0xFF13141A),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                        modifier = Modifier.springPressable(0.94f)
                                    ) {
                                        Text(
                                            text = "← Prev",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            isFlipped = false
                                            activeIdx = (activeIdx + 1) % artists.size
                                        },
                                        shape = CircleShape,
                                        color = Color(0xFF13141A),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                        modifier = Modifier.springPressable(0.94f)
                                    ) {
                                        Text(
                                            text = "Next →",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SlideFooterBar(
                showPrev = true,
                showNext = true,
                primaryLabel = "Bagikan Kartu",
                isExporting = isExporting,
                onPrev = onPrev,
                onNext = onNext,
                onPrimaryClick = onShare
            )
        }
    }
}

// =========================================================================
// SLIDE 6 — MONTHLY ANTHEMS (RULER TICKS + GIANT MONTH WATERMARK)
// =========================================================================
@Composable
private fun SlideMonthlyTimeline(
    recap: CrankrRecapData,
    extended: RecapExtendedStats,
    isExporting: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onShare: () -> Unit
) {
    val months = extended.monthlyAnthems
    var selectedIdx by remember(months) { mutableIntStateOf(months.lastIndex.coerceAtLeast(0)) }
    val activeMonth = months.getOrNull(selectedIdx)

    Box(modifier = Modifier.fillMaxSize().background(Background)) {
        // Left Ruler Ticks
        Canvas(modifier = Modifier.fillMaxHeight().width(12.dp).padding(vertical = 84.dp)) {
            var y = 0f
            var i = 0
            while (y < size.height) {
                val len = if (i % 4 == 0) size.width else size.width * 0.5f
                drawLine(Color.White.copy(alpha = 0.22f), Offset(0f, y), Offset(len, y), strokeWidth = 1.2.dp.toPx())
                y += 14.dp.toPx()
                i++
            }
        }

        // Giant Month Background Watermark
        Text(
            text = activeMonth?.monthFull ?: extended.yearLabel,
            fontFamily = CrankrDisplayFont,
            fontSize = 112.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White.copy(alpha = 0.05f),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.offset(x = (-8).dp, y = 152.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 64.dp, start = 22.dp, end = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "06 — JEJAK BULANAN",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary,
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "ANTHEM TIAP BULAN",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )

                if (months.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        months.forEachIndexed { idx, m ->
                            val selected = idx == selectedIdx
                            Surface(
                                onClick = { selectedIdx = idx },
                                shape = CircleShape,
                                color = if (selected) Primary else Color(0xFF13141A),
                                border = BorderStroke(1.dp, if (selected) Primary else Color.White.copy(alpha = 0.22f))
                            ) {
                                Text(
                                    text = m.monthShort,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) OnPrimary else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Monthly Anthem Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xEB13141A))
                    .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                val art = activeMonth?.albumArtUrl?.ifBlank { recap.topTrack?.albumArtUrl ?: "" } ?: recap.topTrack?.albumArtUrl ?: ""
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardSurface),
                    contentAlignment = Alignment.Center
                ) {
                    if (art.isNotBlank()) {
                        AsyncImage(model = art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = TextMuted, modifier = Modifier.size(44.dp))
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (activeMonth != null) "${activeMonth.monthFull} ${extended.yearLabel} • ${activeMonth.playCount}x PUTAR" else "BELUM ADA RIWAYAT BULANAN",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = activeMonth?.trackTitle ?: recap.topTrack?.trackTitle ?: "Mulai dengarkan lagu di Crankr",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activeMonth?.artistName ?: recap.topTrack?.artistName ?: "",
                    fontFamily = CrankrBodyFont,
                    fontSize = 13.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            SlideFooterBar(
                showPrev = true,
                showNext = true,
                primaryLabel = "Bagikan Slide Ini",
                isExporting = isExporting,
                onPrev = onPrev,
                onNext = onNext,
                onPrimaryClick = onShare
            )
        }
    }
}

// =========================================================================
// SLIDE 7 — PERFORATED GIG TICKET SUMMARY POSTER (SHARE + SAVE GALLERY)
// =========================================================================
@Composable
private fun SlidePerforatedTicketSummary(
    recap: CrankrRecapData,
    extended: RecapExtendedStats,
    isExporting: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onShare: () -> Unit,
    onSaveGallery: () -> Unit
) {
    val topArtist = recap.topArtists.firstOrNull()
    val headlinerArt = topArtist?.albumArtUrl?.ifBlank { recap.topTrack?.albumArtUrl ?: "" } ?: recap.topTrack?.albumArtUrl ?: ""

    Box(modifier = Modifier.fillMaxSize().background(Background)) {
        HalftoneDotBackdrop()
        CropRegistrationMarks()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 64.dp, start = 22.dp, end = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "07 — TIKET RINGKASAN ${extended.yearLabel}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary,
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SIAP SHARE KE STORY",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
            }

            // Perforated Gig Ticket Stub Card
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF14151B))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Primary)
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("CRANKR ALL-ACCESS PASS", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnPrimary, letterSpacing = 1.2.sp)
                        Text("ED. ${extended.yearLabel}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnPrimary)
                    }

                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CardSurface)
                                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (headlinerArt.isNotBlank()) {
                                    AsyncImage(model = headlinerArt, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = TextMuted)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("HEADLINER #1", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Primary)
                                Text(
                                    text = (topArtist?.artistName ?: recap.topTrack?.artistName ?: "CRANKR").uppercase(Locale.ROOT),
                                    fontFamily = CrankrDisplayFont,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%,d", recap.totalMinutes)} menit • ${extended.uniqueTracksCount} lagu",
                                    fontFamily = CrankrBodyFont,
                                    fontSize = 11.5.sp,
                                    color = TextSecondary
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("TOP ARTIS", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = TextMuted)
                                Spacer(modifier = Modifier.height(5.dp))
                                recap.topArtists.take(5).forEachIndexed { i, a ->
                                    Text("${i + 1}. ${a.artistName}", fontFamily = CrankrBodyFont, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("TOP LAGU", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = TextMuted)
                                Spacer(modifier = Modifier.height(5.dp))
                                recap.topTracks.take(5).forEachIndexed { i, t ->
                                    Text("${i + 1}. ${t.trackTitle}", fontFamily = CrankrBodyFont, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    // Perforated Dashed Tear Line + Side Notches
                    Box(modifier = Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.22f),
                                start = Offset(16.dp.toPx(), size.height / 2f),
                                end = Offset(size.width - 16.dp.toPx(), size.height / 2f),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                            )
                            drawCircle(color = Background, radius = 10.dp.toPx(), center = Offset(0f, size.height / 2f))
                            drawCircle(color = Background, radius = 10.dp.toPx(), center = Offset(size.width, size.height / 2f))
                        }
                    }

                    // Crisp Vector Barcode Footer
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Canvas(modifier = Modifier.weight(1f).height(26.dp)) {
                            val pattern = intArrayOf(3, 2, 5, 2, 2, 4, 5, 2, 3, 6, 2, 3)
                            var x = 0f
                            var idx = 0
                            while (x < size.width) {
                                val w = pattern[idx % pattern.size].dp.toPx() * 0.65f
                                if (idx % 2 == 0) {
                                    drawRect(Color.White.copy(alpha = 0.82f), Offset(x, 0f), androidx.compose.ui.geometry.Size(w.coerceAtMost(size.width - x), size.height))
                                }
                                x += w + 1.5.dp.toPx()
                                idx++
                            }
                        }
                        Text("CRK-${extended.yearLabel}", fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                    }
                }
            }

            // Dual Action Row: Nav + Save Gallery + Share IG Story
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 12.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onPrev,
                    shape = CircleShape,
                    color = CardSurface.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, Border),
                    modifier = Modifier.size(44.dp).springPressable(0.92f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Sebelumnya", tint = TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
                Surface(
                    onClick = onSaveGallery,
                    enabled = !isExporting,
                    shape = CircleShape,
                    color = CardSurface.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, Border),
                    modifier = Modifier.size(44.dp).springPressable(0.92f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Download, contentDescription = "Simpan Galeri", tint = TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
                Surface(
                    onClick = onShare,
                    enabled = !isExporting,
                    shape = CircleShape,
                    color = Primary,
                    modifier = Modifier.weight(1f).height(46.dp).springPressable(0.96f)
                ) {
                    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        if (isExporting) {
                            CircularProgressIndicator(color = OnPrimary, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(Icons.Default.Share, contentDescription = null, tint = OnPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Bagikan ke IG Story", fontFamily = CrankrDisplayFont, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = OnPrimary)
                        }
                    }
                }
                Surface(
                    onClick = onNext,
                    shape = CircleShape,
                    color = CardSurface.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, Border),
                    modifier = Modifier.size(44.dp).springPressable(0.92f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Arsip Bab", tint = TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// =========================================================================
// SLIDE 8 — REVISIT CHAPTERS GRID (DIAGONAL SLASH + JUMP TO ANY SLIDE)
// =========================================================================
@Composable
private fun SlideRevisitChapters(
    extended: RecapExtendedStats,
    onJumpTo: (Int) -> Unit
) {
    val chapters = listOf(
        Triple("01", "Lagu Pertama", 0),
        Triple("02", "Total Menit", 1),
        Triple("03", "Sonic Vibe", 2),
        Triple("04", "Setlist Top 5", 3),
        Triple("05", "Kartu Artis 3D", 4),
        Triple("07", "Tiket Ringkasan", 6)
    )

    Box(modifier = Modifier.fillMaxSize().background(Background)) {
        // Bold Diagonal Accent Slash
        Box(
            modifier = Modifier
                .width(300.dp)
                .height(480.dp)
                .align(Alignment.CenterEnd)
                .offset(x = 110.dp)
                .rotate(22f)
                .background(Primary.copy(alpha = 0.14f))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 64.dp, start = 22.dp, end = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "08 — ARSIP RECAP ${extended.yearLabel}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary,
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "LOMPAT KE BAB",
                    fontFamily = CrankrDisplayFont,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                chapters.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { (num, title, targetIdx) ->
                            Surface(
                                onClick = { onJumpTo(targetIdx) },
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xE613141A),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier.weight(1f).springPressable(0.96f)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(num, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Primary)
                                    Text(title, fontFamily = CrankrDisplayFont, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                onClick = { onJumpTo(0) },
                shape = CircleShape,
                color = Primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp)
                    .height(48.dp)
                    .springPressable(0.96f)
            ) {
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = OnPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Putar Ulang Recap", fontFamily = CrankrDisplayFont, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OnPrimary)
                }
            }
        }
    }
}
