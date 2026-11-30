package com.example.spotifyclone.service.share

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.spotifyclone.R
import com.example.spotifyclone.data.model.Track
import com.example.spotifyclone.theme.Background
import com.example.spotifyclone.theme.HomeTopGlow
import com.example.spotifyclone.theme.Primary
import com.example.spotifyclone.util.DynamicColorExtractor
import com.example.spotifyclone.util.ExtractedPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object PunkShareCardGenerator {

    suspend fun getCoverBitmap(context: Context, coverUrl: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (coverUrl.isNullOrBlank()) return@withContext null
        try {
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(coverUrl)
                .allowHardware(false)
                .build()
            val result = (loader.execute(request) as? SuccessResult)?.drawable
            if (result is android.graphics.drawable.BitmapDrawable) {
                result.bitmap
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveStoryPalette(coverBitmap: Bitmap?, palette: ExtractedPalette?): StoryColorPalette {
        if (palette != null) {
            return StoryColorPalette(
                dominantColor = palette.dominantColor,
                secondaryColor = palette.secondaryColor,
                dominantColorInt = palette.dominantColorInt,
                themeAccentColor = Primary,
                themeBackgroundColor = Background,
                themeGlowColor = HomeTopGlow
            )
        }
        if (coverBitmap != null) {
            try {
                val p = Palette.from(coverBitmap).generate()
                val swatch = p.dominantSwatch ?: p.vibrantSwatch ?: p.darkVibrantSwatch ?: p.mutedSwatch
                if (swatch != null) {
                    return StoryColorPalette(
                        dominantColor = Color(swatch.rgb),
                        secondaryColor = Color(0xFF1A1A20),
                        dominantColorInt = swatch.rgb,
                        themeAccentColor = Primary,
                        themeBackgroundColor = Background,
                        themeGlowColor = HomeTopGlow
                    )
                }
            } catch (_: Exception) {}
        }
        val def = DynamicColorExtractor.defaultPalette
        return StoryColorPalette(
            dominantColor = def.dominantColor,
            secondaryColor = def.secondaryColor,
            dominantColorInt = def.dominantColorInt,
            themeAccentColor = Primary,
            themeBackgroundColor = Background,
            themeGlowColor = HomeTopGlow
        )
    }

    private fun loadTypeface(context: Context, fontRes: Int, fallbackStyle: Int): Typeface {
        return try {
            ResourcesCompat.getFont(context, fontRes) ?: Typeface.create(Typeface.DEFAULT, fallbackStyle)
        } catch (_: Exception) {
            Typeface.create(Typeface.DEFAULT, fallbackStyle)
        }
    }

    /**
     * Draws a rich 9:16 Story canvas background — including real frosted blurred album cover for GLASS_BLUR.
     */
    private fun drawStoryCanvasBackground(
        canvas: Canvas,
        width: Int,
        height: Int,
        coverBitmap: Bitmap?,
        style: StoryBackgroundStyle,
        storyPalette: StoryColorPalette
    ) {
        if (style == StoryBackgroundStyle.GLASS_BLUR && coverBitmap != null) {
            // Fast silky multi-pass downscale/blur/upscale so blurred artwork has zero banding
            val smallW = 36
            val smallH = 64
            val small = Bitmap.createScaledBitmap(coverBitmap, smallW, smallH, true)
            val blurredSmall = boxBlur(small, radius = 3)
            val scaledBg = Bitmap.createScaledBitmap(blurredSmall, width, height, true)
            canvas.drawBitmap(scaledBg, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))

            // Atmospheric dark radial vignette so frosted glass card pops cleanly
            val scrimPaint = Paint().apply {
                isAntiAlias = true
                shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(
                        android.graphics.Color.parseColor("#66050608"),
                        android.graphics.Color.parseColor("#8C050608"),
                        android.graphics.Color.parseColor("#CC050608")
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
            return
        }

        val bgPaint = storyPalette.createAndroidPaint(style, width.toFloat(), height.toFloat())
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Subtle ambient top radial glow for depth
        if (style != StoryBackgroundStyle.SOLID_BLACK) {
            val glowPaint = Paint().apply {
                isAntiAlias = true
                shader = RadialGradient(
                    width * 0.5f, height * 0.25f, width * 0.85f,
                    intArrayOf(android.graphics.Color.parseColor("#24FFFFFF"), android.graphics.Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glowPaint)
        }
    }

    /**
     * Draws Crankr 2.0 Frosted Glass Card with soft shadow, translucent surface, subtle top sheen, and hairline rim.
     */
    private fun drawGlassCardContainer(canvas: Canvas, rect: RectF, cornerRadius: Float = 48f) {
        // Soft elevation shadow
        val shadowPaint = Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#38000000")
            setShadowLayer(54f, 0f, 26f, android.graphics.Color.parseColor("#99000000"))
        }
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, shadowPaint)

        // Frosted translucent dark obsidian body
        val bodyPaint = Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#CC101218")
        }
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bodyPaint)

        // Subtle top-down glass sheen
        val sheenPaint = Paint().apply {
            isAntiAlias = true
            shader = LinearGradient(
                rect.left, rect.top, rect.left, rect.top + rect.height() * 0.45f,
                intArrayOf(android.graphics.Color.parseColor("#1AFFFFFF"), android.graphics.Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, sheenPaint)

        // Luminous hairline glass rim (matches glassHairlineBrush)
        val borderPaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            shader = LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                intArrayOf(
                    android.graphics.Color.parseColor("#47FFFFFF"),
                    android.graphics.Color.parseColor("#12FFFFFF")
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
    }

    suspend fun generateSongCard(
        context: Context,
        track: Track,
        coverBitmap: Bitmap?,
        backgroundStyle: StoryBackgroundStyle = StoryBackgroundStyle.GLASS_BLUR,
        palette: ExtractedPalette? = null
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val width = 1080
            val height = 1920
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val storyPalette = resolveStoryPalette(coverBitmap, palette)
            val boldFont = loadTypeface(context, R.font.plus_jakarta_sans_bold, Typeface.BOLD)
            val mediumFont = loadTypeface(context, R.font.plus_jakarta_sans_medium, Typeface.NORMAL)

            // 1. Background
            drawStoryCanvasBackground(canvas, width, height, coverBitmap, backgroundStyle, storyPalette)

            // 2. Centered Frosted Glass Song Card
            val cardWidth = 840f
            val cardPadding = 52f
            val coverSize = cardWidth - (cardPadding * 2f) // 736x736

            val titlePaint = TextPaint().apply {
                color = android.graphics.Color.WHITE
                textSize = 48f
                typeface = boldFont
                isAntiAlias = true
            }
            val titleLayout = StaticLayout.Builder.obtain(
                track.title, 0, track.title.length, titlePaint, coverSize.toInt()
            )
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(2)
                .build()

            val artistTextSize = 32f
            val dividerAndLogoH = 92f
            val cardContentHeight = cardPadding + coverSize + 44f + titleLayout.height + 14f +
                    artistTextSize + 36f + dividerAndLogoH + cardPadding

            val cardLeft = (width - cardWidth) / 2f
            val cardTop = (height - cardContentHeight) / 2f
            val cardRect = RectF(cardLeft, cardTop, cardLeft + cardWidth, cardTop + cardContentHeight)

            drawGlassCardContainer(canvas, cardRect, cornerRadius = 48f)

            // 3. Rounded Album Cover inside Glass Card
            val coverLeft = cardLeft + cardPadding
            val coverTop = cardTop + cardPadding
            val coverRect = RectF(coverLeft, coverTop, coverLeft + coverSize, coverTop + coverSize)

            if (coverBitmap != null) {
                val roundCover = getRoundedCornerBitmap(coverBitmap, 30f, coverSize.toInt(), coverSize.toInt())
                canvas.drawBitmap(roundCover, coverLeft, coverTop, null)
            } else {
                val fallbackPaint = Paint().apply {
                    color = android.graphics.Color.parseColor("#20222A")
                    isAntiAlias = true
                }
                canvas.drawRoundRect(coverRect, 30f, 30f, fallbackPaint)
                val notePaint = Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 120f
                    textAlign = Paint.Align.CENTER
                    isAntiAlias = true
                }
                canvas.drawText("♪", coverLeft + coverSize / 2f, coverTop + coverSize / 2f + 40f, notePaint)
            }

            val coverBorderPaint = Paint().apply {
                color = android.graphics.Color.parseColor("#2BFFFFFF")
                style = Paint.Style.STROKE
                strokeWidth = 2f
                isAntiAlias = true
            }
            canvas.drawRoundRect(coverRect, 30f, 30f, coverBorderPaint)

            // 4. Title & Artist (Left-aligned editorial style)
            val textLeft = coverLeft
            val titleY = coverTop + coverSize + 44f
            canvas.save()
            canvas.translate(textLeft, titleY)
            titleLayout.draw(canvas)
            canvas.restore()

            val artistY = titleY + titleLayout.height + 14f + artistTextSize * 0.85f
            val artistPaint = TextPaint().apply {
                color = android.graphics.Color.parseColor("#A4A8B5")
                textSize = artistTextSize
                typeface = mediumFont
                isAntiAlias = true
            }
            val ellipsizedArtist = android.text.TextUtils.ellipsize(
                track.artist, artistPaint, coverSize, android.text.TextUtils.TruncateAt.END
            ).toString()
            canvas.drawText(ellipsizedArtist, textLeft, artistY, artistPaint)

            // 5. Minimal Accent Progress Bar + Crankr Glass Watermark
            val barTop = artistY + 34f
            val trackBarPaint = Paint().apply {
                color = android.graphics.Color.parseColor("#24FFFFFF")
                isAntiAlias = true
            }
            canvas.drawRoundRect(RectF(textLeft, barTop, textLeft + coverSize, barTop + 8f), 4f, 4f, trackBarPaint)
            val activeBarPaint = Paint().apply {
                color = storyPalette.themeAccentInt
                isAntiAlias = true
            }
            canvas.drawRoundRect(RectF(textLeft, barTop, textLeft + coverSize * 0.42f, barTop + 8f), 4f, 4f, activeBarPaint)

            // Bottom Crankr watermark row
            drawCrankrWatermarkRow(
                context = context,
                canvas = canvas,
                centerX = cardLeft + cardWidth / 2f,
                baselineY = cardTop + cardContentHeight - cardPadding - 8f,
                boldFont = boldFont
            )

            saveBitmapToCache(context, bitmap, "crankr_song_${track.id}.png")
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun generateLyricCard(
        context: Context,
        track: Track,
        coverBitmap: Bitmap?,
        lyrics: List<String>,
        backgroundStyle: StoryBackgroundStyle = StoryBackgroundStyle.GLASS_BLUR,
        palette: ExtractedPalette? = null
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val width = 1080
            val height = 1920
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val storyPalette = resolveStoryPalette(coverBitmap, palette)
            val boldFont = loadTypeface(context, R.font.plus_jakarta_sans_bold, Typeface.BOLD)
            val mediumFont = loadTypeface(context, R.font.plus_jakarta_sans_medium, Typeface.NORMAL)

            // 1. Background
            drawStoryCanvasBackground(canvas, width, height, coverBitmap, backgroundStyle, storyPalette)

            // 2. Centered Frosted Glass Editorial Lyric Card
            val cardWidth = 860f
            val cardPadding = 56f
            val innerWidth = (cardWidth - cardPadding * 2f).toInt()

            val safeLyrics = if (lyrics.isEmpty()) listOf("♪ Crankr Music ♪") else lyrics.take(5)
            val lineCount = safeLyrics.size
            val maxChars = safeLyrics.maxOfOrNull { it.length } ?: 0
            val baseSize = when (lineCount) {
                1 -> 60f
                2 -> 52f
                3 -> 46f
                4 -> 40f
                else -> 36f
            }
            val lengthScale = when {
                maxChars > 45 -> 0.84f
                maxChars > 35 -> 0.92f
                else -> 1.0f
            }
            val lyricTextSize = (baseSize * lengthScale).coerceAtLeast(30f)

            val lyricPaint = TextPaint().apply {
                color = android.graphics.Color.WHITE
                textSize = lyricTextSize
                typeface = boldFont
                isAntiAlias = true
            }

            val lyricContentWidth = innerWidth - 36
            val layouts = safeLyrics.map { line ->
                StaticLayout.Builder.obtain(line, 0, line.length, lyricPaint, lyricContentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(10f, 1.24f)
                    .setMaxLines(2)
                    .build()
            }

            val lineGap = lyricTextSize * 0.44f
            val totalLinesHeight = layouts.sumOf { it.height } + ((layouts.size - 1) * lineGap)

            val headerHeight = 116f
            val footerHeight = 70f
            val cardHeight = (cardPadding + headerHeight + 54f + totalLinesHeight + 64f + footerHeight + cardPadding)
                .coerceIn(760f, 1280f)

            val cardLeft = (width - cardWidth) / 2f
            val cardTop = (height - cardHeight) / 2f
            val cardRect = RectF(cardLeft, cardTop, cardLeft + cardWidth, cardTop + cardHeight)

            drawGlassCardContainer(canvas, cardRect, cornerRadius = 48f)

            // 3. TOP HEADER: Album Cover + Title & Artist (Modern Apple Music / Glass Editorial layout!)
            val thumbSize = 104f
            val thumbLeft = cardLeft + cardPadding
            val thumbTop = cardTop + cardPadding
            val thumbRect = RectF(thumbLeft, thumbTop, thumbLeft + thumbSize, thumbTop + thumbSize)

            if (coverBitmap != null) {
                val roundThumb = getRoundedCornerBitmap(coverBitmap, 22f, thumbSize.toInt(), thumbSize.toInt())
                canvas.drawBitmap(roundThumb, thumbLeft, thumbTop, null)
            } else {
                val fbPaint = Paint().apply { color = android.graphics.Color.parseColor("#22242C") }
                canvas.drawRoundRect(thumbRect, 22f, 22f, fbPaint)
            }
            val thumbBorder = Paint().apply {
                color = android.graphics.Color.parseColor("#30FFFFFF")
                style = Paint.Style.STROKE
                strokeWidth = 2f
                isAntiAlias = true
            }
            canvas.drawRoundRect(thumbRect, 22f, 22f, thumbBorder)

            val metaLeft = thumbLeft + thumbSize + 26f
            val metaMaxW = cardWidth - cardPadding * 2f - thumbSize - 26f

            val titlePaint = TextPaint().apply {
                color = android.graphics.Color.WHITE
                textSize = 34f
                typeface = boldFont
                isAntiAlias = true
            }
            val ellipsizedTitle = android.text.TextUtils.ellipsize(
                track.title, titlePaint, metaMaxW, android.text.TextUtils.TruncateAt.END
            ).toString()
            canvas.drawText(ellipsizedTitle, metaLeft, thumbTop + 44f, titlePaint)

            val artistPaint = TextPaint().apply {
                color = android.graphics.Color.parseColor("#A4A8B5")
                textSize = 26f
                typeface = mediumFont
                isAntiAlias = true
            }
            val ellipsizedArtist = android.text.TextUtils.ellipsize(
                track.artist, artistPaint, metaMaxW, android.text.TextUtils.TruncateAt.END
            ).toString()
            canvas.drawText(ellipsizedArtist, metaLeft, thumbTop + 84f, artistPaint)

            // Subtle hairline glass divider below header
            val dividerY = thumbTop + thumbSize + 36f
            val divPaint = Paint().apply {
                color = android.graphics.Color.parseColor("#1FFFFFFF")
                strokeWidth = 2f
            }
            canvas.drawLine(cardLeft + cardPadding, dividerY, cardLeft + cardWidth - cardPadding, dividerY, divPaint)

            // 4. CENTER STAGE: Clean Bold Lyrics + Slim Glowing Theme Accent Bar (No cheesy giant quotes!)
            val footerTop = cardTop + cardHeight - cardPadding - footerHeight
            val lyricAreaCenterY = (dividerY + 24f + footerTop - 24f) / 2f
            var curY = lyricAreaCenterY - (totalLinesHeight / 2f)

            val accentBarPaint = Paint().apply {
                color = storyPalette.themeAccentInt
                isAntiAlias = true
            }
            val barLeft = cardLeft + cardPadding
            canvas.drawRoundRect(
                RectF(barLeft, curY + 6f, barLeft + 8f, curY + totalLinesHeight - 6f),
                4f, 4f, accentBarPaint
            )

            layouts.forEach { layout ->
                canvas.save()
                canvas.translate(barLeft + 34f, curY)
                layout.draw(canvas)
                canvas.restore()
                curY += layout.height + lineGap
            }

            // 5. BOTTOM FOOTER: Crisp Crankr Glass Watermark
            drawCrankrWatermarkRow(
                context = context,
                canvas = canvas,
                centerX = cardLeft + cardWidth / 2f,
                baselineY = cardTop + cardHeight - cardPadding - 10f,
                boldFont = boldFont
            )

            saveBitmapToCache(context, bitmap, "crankr_lyric_${track.id}.png")
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun drawCrankrWatermarkRow(
        context: Context,
        canvas: Canvas,
        centerX: Float,
        baselineY: Float,
        boldFont: Typeface
    ) {
        val logoSize = 34f
        val logoBitmap = try {
            BitmapFactory.decodeResource(context.resources, R.drawable.crankr_logo)
        } catch (_: Exception) {
            null
        }
        val wmPaint = Paint().apply {
            color = android.graphics.Color.parseColor("#B0B4C0")
            textSize = 23f
            typeface = boldFont
            letterSpacing = 0.20f
            isAntiAlias = true
        }
        val label = "CRANKR"
        val bounds = Rect()
        wmPaint.getTextBounds(label, 0, label.length, bounds)

        val totalW = if (logoBitmap != null) (logoSize + 14f + bounds.width()) else bounds.width().toFloat()
        val startX = centerX - totalW / 2f

        if (logoBitmap != null) {
            val scaledLogo = Bitmap.createScaledBitmap(logoBitmap, logoSize.toInt(), logoSize.toInt(), true)
            canvas.drawBitmap(scaledLogo, startX, baselineY - logoSize + 6f, null)
            canvas.drawText(label, startX + logoSize + 14f, baselineY - 2f, wmPaint)
        } else {
            canvas.drawText(label, startX, baselineY, wmPaint)
        }
    }

    suspend fun generateLyricCard(
        context: Context,
        track: Track,
        coverBitmap: Bitmap?,
        lyricQuote: String,
        backgroundStyle: StoryBackgroundStyle = StoryBackgroundStyle.GLASS_BLUR,
        palette: ExtractedPalette? = null
    ): Uri? = generateLyricCard(
        context = context,
        track = track,
        coverBitmap = coverBitmap,
        lyrics = lyricQuote.lines().map { it.trim() }.filter { it.isNotBlank() },
        backgroundStyle = backgroundStyle,
        palette = palette
    )

    private fun boxBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        val out = IntArray(w * h)
        val div = radius * 2 + 1

        // Horizontal pass
        for (y in 0 until h) {
            for (x in 0 until w) {
                var r = 0; var g = 0; var b = 0
                for (dx in -radius..radius) {
                    val sx = (x + dx).coerceIn(0, w - 1)
                    val c = pix[y * w + sx]
                    r += (c shr 16) and 0xFF
                    g += (c shr 8) and 0xFF
                    b += c and 0xFF
                }
                tmp[y * w + x] = (0xFF shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
            }
        }
        // Vertical pass
        for (x in 0 until w) {
            for (y in 0 until h) {
                var r = 0; var g = 0; var b = 0
                for (dy in -radius..radius) {
                    val sy = (y + dy).coerceIn(0, h - 1)
                    val c = tmp[sy * w + x]
                    r += (c shr 16) and 0xFF
                    g += (c shr 8) and 0xFF
                    b += c and 0xFF
                }
                out[y * w + x] = (0xFF shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun getRoundedCornerBitmap(bitmap: Bitmap, cornerRadius: Float, targetW: Int, targetH: Int): Bitmap {
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.BLACK
        }
        val rect = RectF(0f, 0f, targetW.toFloat(), targetH.toFloat())
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        return output
    }

    private fun saveBitmapToCache(context: Context, bitmap: Bitmap, fileName: String): Uri? {
        return try {
            val cacheFolder = File(context.cacheDir, "shared")
            if (!cacheFolder.exists()) cacheFolder.mkdirs()
            val file = File(cacheFolder, fileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun saveUriToGallery(context: Context, sourceUri: Uri, track: Track): Boolean = withContext(Dispatchers.IO) {
        try {
            val safeName = "Crankr_${track.title.replace(Regex("[^A-Za-z0-9]"), "_").take(24)}_${System.currentTimeMillis()}.png"
            val input = context.contentResolver.openInputStream(sourceUri) ?: return@withContext false
            input.use { stream ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Crankr")
                    }
                    val target = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext false
                    context.contentResolver.openOutputStream(target)?.use { out -> stream.copyTo(out) }
                    true
                } else {
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Crankr")
                    if (!dir.exists()) dir.mkdirs()
                    FileOutputStream(File(dir, safeName)).use { out -> stream.copyTo(out) }
                    true
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun shareToInstagramStory(context: Context, imageUri: Uri, track: Track) {
        val intent = Intent("com.instagram.share.ADD_TO_STORY").apply {
            setDataAndType(imageUri, "image/png")
            setPackage("com.instagram.android")
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            putExtra("content_url", "https://crankr.app/track/${track.id}")
        }

        try {
            val packageManager = context.packageManager
            context.grantUriPermission("com.instagram.android", imageUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)

            if (intent.resolveActivity(packageManager) != null) {
                context.startActivity(intent)
            } else {
                Toast.makeText(context, "Instagram tidak terpasang, membuka menu bagikan...", Toast.LENGTH_SHORT).show()
                shareToGeneral(context, imageUri, track)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            shareToGeneral(context, imageUri, track)
        }
    }

    fun shareToGeneral(context: Context, imageUri: Uri, track: Track, customText: String? = null) {
        val text = customText ?: "Mendengarkan \"${track.title}\" oleh ${track.artist} di Crankr"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            putExtra(Intent.EXTRA_SUBJECT, "${track.title} - ${track.artist}")
            putExtra(Intent.EXTRA_TEXT, text)
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        val chooser = Intent.createChooser(sendIntent, "Bagikan via Crankr")
        chooser.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        context.startActivity(chooser)
    }
}
