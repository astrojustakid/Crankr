package com.example.spotifyclone.service.share

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.spotifyclone.R
import com.example.spotifyclone.data.db.CrankrRecapData
import com.example.spotifyclone.theme.Background
import com.example.spotifyclone.theme.OnPrimary
import com.example.spotifyclone.theme.Primary
import com.example.spotifyclone.ui.viewmodel.RecapExtendedStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Mengekspor Crankr Recap 2.0 menjadi poster 9:16 (1080x1920) bergaya
 * Underground Perforated Gig Ticket Stub yang otomatis mengikuti 6 tema aktif Crankr.
 */
object RecapShareCardExporter {

    private const val POSTER_WIDTH = 1080
    private const val POSTER_HEIGHT = 1920

    suspend fun generateRecapStoryBitmap(
        context: Context,
        recap: CrankrRecapData,
        extended: RecapExtendedStats = RecapExtendedStats()
    ): Bitmap = withContext(Dispatchers.IO) {
        val bitmap = Bitmap.createBitmap(POSTER_WIDTH, POSTER_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgInt = Background.toArgb()
        val accentInt = Primary.toArgb()
        val onAccentInt = OnPrimary.toArgb()
        val boldFont = loadFont(context, R.font.plus_jakarta_sans_bold, Typeface.BOLD)
        val mediumFont = loadFont(context, R.font.plus_jakarta_sans_medium, Typeface.NORMAL)

        // 1. Deep theme-tinted obsidian canvas
        val bgPaint = Paint().apply { color = bgInt; style = Paint.Style.FILL }
        canvas.drawRect(0f, 0f, POSTER_WIDTH.toFloat(), POSTER_HEIGHT.toFloat(), bgPaint)

        // 2. Subtle Halftone Print Dot Matrix on upper half
        val dotPaint = Paint().apply {
            color = Color.argb(26, 255, 255, 255)
            isAntiAlias = true
        }
        var y = 36f
        while (y < 920f) {
            var x = 36f
            while (x < POSTER_WIDTH - 24f) {
                canvas.drawCircle(x, y, 2.2f, dotPaint)
                x += 34f
            }
            y += 34f
        }

        // 3. Printer registration crop marks (+)
        val cropPaint = Paint().apply {
            color = Color.argb(72, 255, 255, 255)
            textSize = 44f
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
        }
        canvas.drawText("+", 44f, 92f, cropPaint)
        canvas.drawText("+", POSTER_WIDTH - 76f, 92f, cropPaint)
        canvas.drawText("+", 44f, POSTER_HEIGHT - 54f, cropPaint)
        canvas.drawText("+", POSTER_WIDTH - 76f, POSTER_HEIGHT - 54f, cropPaint)

        // 4. Giant Cropped Vertical Outlined Watermark on right edge
        canvas.save()
        canvas.translate(POSTER_WIDTH - 36f, 240f)
        canvas.rotate(90f)
        val outlinePaint = Paint().apply {
            color = Color.argb(28, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 3f
            textSize = 180f
            typeface = boldFont
            isAntiAlias = true
        }
        canvas.drawText("CRANKR ${extended.yearLabel} // PASS", 0f, 0f, outlinePaint)
        canvas.restore()

        // 5. Centered Perforated Gig Ticket Card
        val ticketLeft = 92f
        val ticketTop = 190f
        val ticketRight = POSTER_WIDTH - 92f
        val ticketBottom = POSTER_HEIGHT - 190f
        val ticketWidth = ticketRight - ticketLeft
        val ticketRect = RectF(ticketLeft, ticketTop, ticketRight, ticketBottom)

        // Ticket elevation shadow
        val shadowPaint = Paint().apply {
            color = Color.parseColor("#44000000")
            setShadowLayer(48f, 0f, 24f, Color.parseColor("#AA000000"))
        }
        canvas.drawRoundRect(ticketRect, 42f, 42f, shadowPaint)

        // Ticket body
        val cardPaint = Paint().apply {
            color = Color.parseColor("#14151B")
            isAntiAlias = true
        }
        canvas.drawRoundRect(ticketRect, 42f, 42f, cardPaint)

        // Top Accent Header Band clipped cleanly to top corners
        canvas.save()
        val clipPath = Path().apply { addRoundRect(ticketRect, 42f, 42f, Path.Direction.CW) }
        canvas.clipPath(clipPath)

        val headHeight = 112f
        val headPaint = Paint().apply { color = accentInt; isAntiAlias = true }
        canvas.drawRect(ticketLeft, ticketTop, ticketRight, ticketTop + headHeight, headPaint)

        val headTextPaint = Paint().apply {
            color = onAccentInt
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.14f
            isAntiAlias = true
        }
        canvas.drawText("CRANKR ALL-ACCESS PASS", ticketLeft + 44f, ticketTop + 68f, headTextPaint)
        headTextPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("EDITION ${extended.yearLabel}", ticketRight - 44f, ticketTop + 68f, headTextPaint)

        // 6. Headliner Row (Top Artist Photo + Name + Total Minutes)
        var curY = ticketTop + headHeight + 52f
        val coverSize = 188f
        val topArtist = recap.topArtists.firstOrNull()
        val artUrl = topArtist?.albumArtUrl?.ifBlank { recap.topTrack?.albumArtUrl ?: "" }
            ?: recap.topTrack?.albumArtUrl ?: ""
        val artBmp = loadBitmap(context, artUrl)
        val coverRect = RectF(ticketLeft + 44f, curY, ticketLeft + 44f + coverSize, curY + coverSize)

        if (artBmp != null) {
            canvas.drawBitmap(getRoundedBitmap(artBmp, 24f, coverSize.toInt(), coverSize.toInt()), coverRect.left, coverRect.top, null)
        } else {
            val fb = Paint().apply { color = Color.parseColor("#242630"); isAntiAlias = true }
            canvas.drawRoundRect(coverRect, 24f, 24f, fb)
        }
        val coverStroke = Paint().apply {
            color = Color.argb(60, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            isAntiAlias = true
        }
        canvas.drawRoundRect(coverRect, 24f, 24f, coverStroke)

        val metaLeft = coverRect.right + 32f
        val metaMaxW = ticketRight - 44f - metaLeft

        val kickerPaint = TextPaint().apply {
            color = accentInt
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.12f
            isAntiAlias = true
        }
        canvas.drawText("HEADLINER #1", metaLeft, curY + 34f, kickerPaint)

        val headlinerPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 54f
            typeface = boldFont
            isAntiAlias = true
        }
        val headlinerName = TextUtils.ellipsize(
            (topArtist?.artistName ?: recap.topTrack?.artistName ?: "CRANKR LISTENER").uppercase(Locale.ROOT),
            headlinerPaint,
            metaMaxW,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(headlinerName, metaLeft, curY + 104f, headlinerPaint)

        val subMetaPaint = TextPaint().apply {
            color = Color.parseColor("#9A9EA8")
            textSize = 26f
            typeface = mediumFont
            isAntiAlias = true
        }
        canvas.drawText(
            "${String.format(Locale.US, "%,d", recap.totalMinutes)} menit • ${extended.uniqueTracksCount} lagu",
            metaLeft,
            curY + 152f,
            subMetaPaint
        )

        curY += coverSize + 44f

        // 7. Three-column Architectural Stats Strip inside Ticket
        val divPaint = Paint().apply { color = Color.argb(34, 255, 255, 255); strokeWidth = 2f }
        canvas.drawLine(ticketLeft + 44f, curY, ticketRight - 44f, curY, divPaint)

        val cellW = (ticketWidth - 88f) / 3f
        val statValPaint = Paint().apply {
            color = Color.WHITE
            textSize = 46f
            typeface = boldFont
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val statLblPaint = Paint().apply {
            color = Color.parseColor("#8A8E99")
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
            isAntiAlias = true
        }

        val stats = listOf(
            String.format(Locale.US, "%,d", recap.totalMinutes) to "MENIT",
            "${recap.uniqueArtistsCount}" to "ARTIS",
            extended.peakHourLabel.replace(" WIB", "") to "JAM AKTIF"
        )
        stats.forEachIndexed { idx, (v, l) ->
            val cx = ticketLeft + 44f + cellW * idx + cellW / 2f
            canvas.drawText(v, cx, curY + 62f, statValPaint)
            canvas.drawText(l, cx, curY + 96f, statLblPaint)
            if (idx < 2) {
                val vx = ticketLeft + 44f + cellW * (idx + 1)
                canvas.drawLine(vx, curY + 18f, vx, curY + 108f, divPaint)
            }
        }
        curY += 126f
        canvas.drawLine(ticketLeft + 44f, curY, ticketRight - 44f, curY, divPaint)

        // 8. Two-Column Top 5 Artists & Top 5 Tracks
        curY += 46f
        val colLeftX = ticketLeft + 44f
        val colRightX = ticketLeft + ticketWidth / 2f + 16f
        val colMaxW = ticketWidth / 2f - 68f

        val colHeadPaint = Paint().apply {
            color = accentInt
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.12f
            isAntiAlias = true
        }
        canvas.drawText("TOP 5 ARTIS", colLeftX, curY, colHeadPaint)
        canvas.drawText("TOP 5 LAGU", colRightX, curY, colHeadPaint)

        val itemPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 28f
            typeface = boldFont
            isAntiAlias = true
        }
        val itemSubPaint = TextPaint().apply {
            color = Color.parseColor("#8A8E99")
            textSize = 22f
            typeface = mediumFont
            isAntiAlias = true
        }

        var rowY = curY + 52f
        for (i in 0 until 5) {
            val a = recap.topArtists.getOrNull(i)
            val t = recap.topTracks.getOrNull(i)

            if (a != null) {
                val label = TextUtils.ellipsize("${i + 1}. ${a.artistName}", itemPaint, colMaxW, TextUtils.TruncateAt.END).toString()
                canvas.drawText(label, colLeftX, rowY, itemPaint)
                canvas.drawText("${a.playCount}x putar", colLeftX + 32f, rowY + 30f, itemSubPaint)
            }
            if (t != null) {
                val label = TextUtils.ellipsize("${i + 1}. ${t.trackTitle}", itemPaint, colMaxW, TextUtils.TruncateAt.END).toString()
                canvas.drawText(label, colRightX, rowY, itemPaint)
                val sub = TextUtils.ellipsize(t.artistName, itemSubPaint, colMaxW - 32f, TextUtils.TruncateAt.END).toString()
                canvas.drawText(sub, colRightX + 32f, rowY + 30f, itemSubPaint)
            }
            rowY += 92f
        }

        // 9. Perforated Tear Line + Vector Barcode Footer
        val perfY = ticketBottom - 208f
        val dashPaint = Paint().apply {
            color = Color.argb(64, 255, 255, 255)
            strokeWidth = 3.5f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(16f, 14f), 0f)
        }
        canvas.drawLine(ticketLeft + 36f, perfY, ticketRight - 36f, perfY, dashPaint)

        // Barcode + Serial
        val barTop = perfY + 46f
        val barHeight = 82f
        var bx = ticketLeft + 44f
        val barMaxX = ticketRight - 270f
        val barPaint = Paint().apply { color = Color.argb(215, 255, 255, 255) }
        val pattern = intArrayOf(6, 4, 12, 6, 4, 8, 10, 4, 6, 12, 4, 6)
        var pIdx = 0
        while (bx < barMaxX) {
            val w = pattern[pIdx % pattern.size].toFloat()
            if (pIdx % 2 == 0) {
                canvas.drawRect(bx, barTop, (bx + w).coerceAtMost(barMaxX), barTop + barHeight, barPaint)
            }
            bx += w + 3f
            pIdx++
        }

        val brandRightPaint = Paint().apply {
            color = Color.WHITE
            textSize = 36f
            typeface = boldFont
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.14f
            isAntiAlias = true
        }
        canvas.drawText("CRANKR", ticketRight - 44f, barTop + 44f, brandRightPaint)
        val serialPaint = Paint().apply {
            color = Color.parseColor("#8A8E99")
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        canvas.drawText("RECAP // ${extended.yearLabel}", ticketRight - 44f, barTop + 76f, serialPaint)

        canvas.restore()

        // Ticket outer hairline border
        val borderStroke = Paint().apply {
            color = Color.argb(72, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            isAntiAlias = true
        }
        canvas.drawRoundRect(ticketRect, 42f, 42f, borderStroke)

        // Semi-circle tear notches on left & right of perforated line
        val notchPaint = Paint().apply { color = bgInt; isAntiAlias = true }
        canvas.drawCircle(ticketLeft, perfY, 26f, notchPaint)
        canvas.drawCircle(ticketRight, perfY, 26f, notchPaint)

        bitmap
    }

    private fun loadFont(context: Context, resId: Int, fallback: Int): Typeface {
        return try {
            ResourcesCompat.getFont(context, resId) ?: Typeface.create(Typeface.DEFAULT, fallback)
        } catch (_: Exception) {
            Typeface.create(Typeface.DEFAULT, fallback)
        }
    }

    private suspend fun loadBitmap(context: Context, url: String): Bitmap? {
        if (url.isBlank()) return null
        return try {
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(url)
                .allowHardware(false)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                (result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun getRoundedBitmap(bitmap: Bitmap, radius: Float, w: Int, h: Int): Bitmap {
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint().apply { isAntiAlias = true; color = Color.BLACK }
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        c.drawBitmap(scaled, 0f, 0f, p)
        return out
    }

    fun saveRecapToCache(context: Context, bitmap: Bitmap): Uri? {
        return try {
            val cachePath = File(context.cacheDir, "shared_recaps")
            if (!cachePath.exists()) cachePath.mkdirs()
            val file = File(cachePath, "crankr_recap_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        try {
            val fileName = "Crankr_Recap_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Crankr")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext false
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                true
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Crankr")
                if (!dir.exists()) dir.mkdirs()
                FileOutputStream(File(dir, fileName)).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                true
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun shareToInstagramStory(context: Context, uri: Uri) {
        try {
            val intent = Intent("com.instagram.share.ADD_TO_STORY").apply {
                setDataAndType(uri, "image/png")
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                setPackage("com.instagram.android")
            }
            context.grantUriPermission("com.instagram.android", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                shareGeneral(context, uri)
            }
        } catch (_: Exception) {
            shareGeneral(context, uri)
        }
    }

    fun shareGeneral(context: Context, uri: Uri) {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "Crankr Recap 2026 — Audit Musik Underground di Crankr!")
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            context.startActivity(Intent.createChooser(shareIntent, "Bagikan Crankr Recap"))
        } catch (e: Exception) {
            Toast.makeText(context, "Gagal membagikan poster: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
