package com.example.spotifyclone.ui.viewmodel

import android.app.Application
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotifyclone.data.db.CrankrRecapData
import com.example.spotifyclone.data.db.ListeningHistoryDatabaseHelper
import com.example.spotifyclone.data.db.ListeningHistoryEntity
import com.example.spotifyclone.service.share.RecapShareCardExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class MonthlyAnthem(
    val monthShort: String,
    val monthFull: String,
    val trackTitle: String,
    val artistName: String,
    val albumArtUrl: String,
    val playCount: Int
)

data class RecapExtendedStats(
    val firstTrack: ListeningHistoryEntity? = null,
    val firstTrackDateLabel: String = "TAHUN INI",
    val uniqueTracksCount: Int = 0,
    val peakHourLabel: String = "22:00 WIB",
    val vibeTitle: String = "PANGGUNG BAWAH TANAH & BASS PEKAT",
    val vibeSubtitle: String = "Energi gigs tengah malam, gitar distorsi, dan eksplorasi rilisan independen.",
    val artistTopTrackMap: Map<String, String> = emptyMap(),
    val monthlyAnthems: List<MonthlyAnthem> = emptyList(),
    val yearLabel: String = Calendar.getInstance().get(Calendar.YEAR).toString()
)

/**
 * ViewModel untuk mengelola Crankr Recap 2.0 (8 slide interaktif bergaya Zine & Gig Poster)
 * serta ekspor poster Tiket Konser 9:16 ke Instagram Story & Galeri.
 */
class RecapViewModel(application: Application) : AndroidViewModel(application) {

    private val dbHelper = ListeningHistoryDatabaseHelper.getInstance(application)

    private val _recapData = MutableStateFlow<CrankrRecapData?>(null)
    val recapData: StateFlow<CrankrRecapData?> = _recapData.asStateFlow()

    private val _extendedStats = MutableStateFlow(RecapExtendedStats())
    val extendedStats: StateFlow<RecapExtendedStats> = _extendedStats.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentCardIndex = MutableStateFlow(0)
    val currentCardIndex: StateFlow<Int> = _currentCardIndex.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    companion object {
        const val TOTAL_SLIDES = 8
    }

    init {
        loadRecap()
    }

    fun loadRecap() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val data = dbHelper.getRecapData()
                val history = withContext(Dispatchers.IO) { dbHelper.getAllHistory(5000) }
                val extended = withContext(Dispatchers.Default) { computeExtendedStats(history, data) }
                _recapData.value = data
                _extendedStats.value = extended
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun computeExtendedStats(
        history: List<ListeningHistoryEntity>,
        recap: CrankrRecapData
    ): RecapExtendedStats {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR).toString()
        if (history.isEmpty()) {
            return RecapExtendedStats(
                uniqueTracksCount = recap.topTracks.size,
                yearLabel = currentYear
            )
        }

        val localeId = Locale.forLanguageTag("id-ID")
        val earliest = history.minByOrNull { it.timestamp }
        val dateLabel = if (earliest != null && earliest.timestamp > 0L) {
            SimpleDateFormat("dd MMM • HH:mm", localeId).format(Date(earliest.timestamp)).uppercase(localeId)
        } else {
            "AWAL SESI"
        }

        val uniqueTracks = history.map { it.trackId.ifBlank { "${it.trackTitle}|${it.artistName}" } }.toSet().size

        // Peak listening hour distribution
        val cal = Calendar.getInstance()
        val hourCounts = IntArray(24)
        history.forEach { entry ->
            if (entry.timestamp > 0L) {
                cal.timeInMillis = entry.timestamp
                hourCounts[cal.get(Calendar.HOUR_OF_DAY)]++
            }
        }
        val peakHour = hourCounts.indices.maxByOrNull { hourCounts[it] } ?: 22
        val peakHourLabel = String.format(Locale.US, "%02d:00 WIB", peakHour)

        val (vibeTitle, vibeSub) = when (peakHour) {
            in 5..10 -> "RITUAL PAGI & DISTORSI SEGAR" to
                "Memulai hari lebih awal bersama anthem favorit sebelum dunia terbangun."
            in 11..15 -> "SESI SIANG & REBELS DI JALAN" to
                "Menjaga fokus dan energi tetap menyala tinggi di tengah padatnya aktivitas."
            in 16..19 -> "SENJA GARASI & SOUNDCHECK SORE" to
                "Waktu emas menjelang malam ditemani riff gitar dan rilisan skena lokal."
            in 20..23 -> "PANGGUNG BAWAH TANAH & BASS PEKAT" to
                "Energi gigs malam hari, volume penuh, dan eksplorasi band independen."
            else -> "PENGHUNI TENGAH MALAM" to
                "Saat semua terlelap, kamu masih tenggelam dalam lirik dan distorsi larut malam."
        }

        // Top song per artist (for 3D flip card back face!)
        val artistTopTrack = history
            .groupBy { it.artistName.lowercase(Locale.ROOT) }
            .mapValues { (_, entries) ->
                entries.groupBy { it.trackTitle }
                    .maxByOrNull { it.value.size }
                    ?.key ?: ""
            }

        // Monthly anthems (up to 6 most recent active months)
        val monthShortNames = arrayOf("JAN", "FEB", "MAR", "APR", "MEI", "JUN", "JUL", "AGU", "SEP", "OKT", "NOV", "DES")
        val monthFullNames = arrayOf("JANUARI", "FEBRUARI", "MARET", "APRIL", "MEI", "JUNI", "JULI", "AGUSTUS", "SEPTEMBER", "OKTOBER", "NOVEMBER", "DESEMBER")

        val byMonth = history
            .filter { it.timestamp > 0L }
            .groupBy { entry ->
                cal.timeInMillis = entry.timestamp
                cal.get(Calendar.YEAR) * 100 + cal.get(Calendar.MONTH)
            }
            .toSortedMap()

        val monthlyAnthems = byMonth.entries.toList().takeLast(6).mapNotNull { (ym, entries) ->
            val monthIdx = (ym % 100).coerceIn(0, 11)
            val topGroup = entries.groupBy { it.trackTitle.ifBlank { it.trackId } }
                .maxByOrNull { it.value.size } ?: return@mapNotNull null
            val rep = topGroup.value.firstOrNull { it.albumArtUrl.isNotBlank() } ?: topGroup.value.first()
            MonthlyAnthem(
                monthShort = monthShortNames[monthIdx],
                monthFull = monthFullNames[monthIdx],
                trackTitle = rep.trackTitle,
                artistName = rep.artistName,
                albumArtUrl = rep.albumArtUrl,
                playCount = topGroup.value.size
            )
        }

        return RecapExtendedStats(
            firstTrack = earliest,
            firstTrackDateLabel = dateLabel,
            uniqueTracksCount = uniqueTracks.coerceAtLeast(recap.topTracks.size),
            peakHourLabel = peakHourLabel,
            vibeTitle = vibeTitle,
            vibeSubtitle = vibeSub,
            artistTopTrackMap = artistTopTrack,
            monthlyAnthems = monthlyAnthems,
            yearLabel = currentYear
        )
    }

    fun setCardIndex(index: Int) {
        _currentCardIndex.value = index.coerceIn(0, TOTAL_SLIDES - 1)
    }

    fun nextCard() {
        if (_currentCardIndex.value < TOTAL_SLIDES - 1) {
            _currentCardIndex.value += 1
        }
    }

    fun prevCard() {
        if (_currentCardIndex.value > 0) {
            _currentCardIndex.value -= 1
        }
    }

    fun shareToInstagramStory(context: Context) {
        val recap = _recapData.value ?: return
        if (_isExporting.value) return

        viewModelScope.launch {
            _isExporting.value = true
            try {
                Toast.makeText(context, "Menyiapkan tiket poster 9:16...", Toast.LENGTH_SHORT).show()
                val bitmap = RecapShareCardExporter.generateRecapStoryBitmap(context, recap, _extendedStats.value)
                val uri = RecapShareCardExporter.saveRecapToCache(context, bitmap)
                if (uri != null) {
                    withContext(Dispatchers.Main) {
                        RecapShareCardExporter.shareToInstagramStory(context, uri)
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Gagal membuat gambar poster", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Gagal mengekspor: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun saveToGallery(context: Context) {
        val recap = _recapData.value ?: return
        if (_isExporting.value) return

        viewModelScope.launch {
            _isExporting.value = true
            try {
                val bitmap = RecapShareCardExporter.generateRecapStoryBitmap(context, recap, _extendedStats.value)
                val ok = RecapShareCardExporter.saveBitmapToGallery(context, bitmap)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        if (ok) "Tiket Recap tersimpan di Galeri (Pictures/Crankr)" else "Gagal menyimpan ke Galeri",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isExporting.value = false
            }
        }
    }
}
