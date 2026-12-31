package com.example.ui.clock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.ClockPreferences
import com.example.model.DialBackground
import com.example.util.PersianCalendarUtil
import com.example.util.SolarTimesUtil
import java.io.File
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Shared high-precision 24-hour / 12-hour single-hand analog clock dial renderer.
 * - 24h mode: 24 at TOP, 6 right, 12 bottom, 18 left (angle = hours24 * 15 - 90).
 * - 12h mode: 12 at TOP, 3 right, 6 bottom, 9 left (angle = hours12 * 30 - 90).
 * - Clean dial: warm cream upper half, soft gray lower half, crisp bold black ticks & numerals.
 * - Theme backgrounds: pure unobstructed artwork ONLY, with bold black ticks & numerals
 *   framed by a delicate hairline bright contour so every mark stays razor-sharp over any photo.
 * - All hands share the EXACT same sculpted sword shape; only their color differs (main local = RED).
 * - Zero text labels drawn on any hand.
 */
object ClockDialRenderer {
    private const val COLOR_CRIMSON = 0xFFE53935.toInt()
    private const val COLOR_GOLD_LIGHT = 0xFFE8CE92.toInt()
    private const val COLOR_GOLD_MID = 0xFFCBA352.toInt()
    private const val COLOR_GOLD_DARK = 0xFF7B5D22.toInt()
    private const val COLOR_INK_BLACK = 0xFF0A0D12.toInt()
    private const val COLOR_LUME_CORE = 0xFF8CFFC0.toInt()
    private const val COLOR_LUME_MID = 0xFF42E892.toInt()
    private const val COLOR_LUME_HALO = 0x3D46F59C

    private var cachedTypeface: Typeface? = null
    private var cachedBgKey: String? = null
    private var cachedBgBitmap: Bitmap? = null

    fun getTypeface(context: Context): Typeface {
        cachedTypeface?.let { return it }
        val loaded = runCatching {
            ResourcesCompat.getFont(context, R.font.vazirmatn)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        cachedTypeface = loaded
        return loaded
    }

    @Synchronized
    fun loadBackgroundBitmap(
        context: Context,
        background: DialBackground,
        customPhotoPath: String?
    ): Bitmap? {
        if (background == DialBackground.CLEAN ||
            background == DialBackground.MINIMAL_DISC ||
            background == DialBackground.NIXIE_TUBE ||
            background == DialBackground.RETRO_LCD
        ) return null
        val key = when (background) {
            DialBackground.CUSTOM_PHOTO -> {
                val f = customPhotoPath?.let(::File)
                if (f != null && f.exists()) "photo:${f.absolutePath}:${f.lastModified()}" else return null
            }
            else -> "res:${background.key}"
        }
        val cached = cachedBgBitmap
        if (key == cachedBgKey && cached != null && !cached.isRecycled) {
            return cached
        }
        val decoded = when (background) {
            DialBackground.CARPET -> decodeSampledResource(context, R.drawable.img_bg_carpet, 900)
            DialBackground.IRAN_MAP -> decodeSampledResource(context, R.drawable.img_bg_iran, 900)
            DialBackground.LION_SUN -> decodeSampledResource(context, R.drawable.img_bg_lion_sun, 900)
            DialBackground.FARAVAHAR -> decodeSampledResource(context, R.drawable.img_bg_faravahar, 900)
            DialBackground.CUSTOM_PHOTO -> {
                customPhotoPath?.let { path ->
                    runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                }
            }
            DialBackground.CLEAN, DialBackground.MINIMAL_DISC, DialBackground.NIXIE_TUBE, DialBackground.RETRO_LCD -> null
        }
        if (decoded != null) {
            cachedBgKey = key
            cachedBgBitmap = decoded
        }
        return decoded
    }

    private fun decodeSampledResource(context: Context, resId: Int, targetPx: Int): Bitmap? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, opts)
            var sample = 1
            val minSide = min(opts.outWidth, opts.outHeight)
            while (minSide / sample > targetPx * 2) sample *= 2
            val finalOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeResource(context.resources, resId, finalOpts)
        }.getOrNull()
    }

    fun drawDial(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerRadius: Float,
        epochMillis: Long,
        prefs: ClockPreferences,
        typeface: Typeface,
        backgroundBitmap: Bitmap?,
        includeDateBanner: Boolean = false,
        showSecondHand: Boolean = true,
        nightstandLume: Boolean = false,
        elBacklight: Float = 0f
    ) {
        when (prefs.background) {
            DialBackground.MINIMAL_DISC -> {
                MinimalDiscDialRenderer.drawDial(
                    canvas = canvas,
                    cx = cx,
                    cy = cy,
                    outerRadius = outerRadius,
                    epochMillis = epochMillis,
                    prefs = prefs,
                    typeface = typeface,
                    includeDateBanner = includeDateBanner,
                    showSecondHand = showSecondHand,
                    nightstandLume = nightstandLume
                )
                return
            }
            DialBackground.NIXIE_TUBE -> {
                NixieTubeDialRenderer.drawDial(
                    canvas = canvas,
                    cx = cx,
                    cy = cy,
                    outerRadius = outerRadius,
                    epochMillis = epochMillis,
                    prefs = prefs,
                    typeface = typeface,
                    includeDateBanner = includeDateBanner,
                    showSecondHand = showSecondHand
                )
                return
            }
            DialBackground.RETRO_LCD -> {
                RetroLcdDialRenderer.drawDial(
                    canvas = canvas,
                    cx = cx,
                    cy = cy,
                    outerRadius = outerRadius,
                    epochMillis = epochMillis,
                    prefs = prefs,
                    typeface = typeface,
                    includeDateBanner = includeDateBanner,
                    showSecondHand = showSecondHand,
                    elBacklight = elBacklight,
                    nightstandLume = nightstandLume
                )
                return
            }
            else -> Unit
        }

        val bezelWidth = outerRadius * 0.045f
        val innerRadius = outerRadius - bezelWidth
        val hasArt = backgroundBitmap != null && prefs.background != DialBackground.CLEAN

        // 1. Subtle outer elevation shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy + outerRadius * 0.03f,
                outerRadius * 1.02f,
                intArrayOf(0x90000000.toInt(), 0x40000000, 0x00000000),
                floatArrayOf(0.84f, 0.94f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy + outerRadius * 0.025f, outerRadius * 1.02f, shadowPaint)

        // 2. Customizable brushed metallic bezel (darkened obsidian gunmetal in nightstand lume mode)
        val bezelBase = if (nightstandLume) 0xFF1A2521.toInt() else prefs.bezelColorArgb.toInt()
        val bezelLight = if (nightstandLume) 0xFF283933.toInt() else blendToward(bezelBase, Color.WHITE, 0.44f)
        val bezelDark = if (nightstandLume) 0xFF0A100E.toInt() else blendToward(bezelBase, Color.BLACK, 0.46f)
        val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - outerRadius,
                cy - outerRadius,
                cx + outerRadius,
                cy + outerRadius,
                intArrayOf(bezelLight, bezelDark, bezelBase, bezelLight, bezelDark),
                floatArrayOf(0f, 0.28f, 0.55f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, outerRadius, bezelPaint)

        // Thin dark recess ring inside bezel
        val recessPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_BLACK
        }
        canvas.drawCircle(cx, cy, innerRadius + bezelWidth * 0.16f, recessPaint)

        // 3. Clipped dial interior
        canvas.save()
        val clipPath = Path().apply {
            addCircle(cx, cy, innerRadius, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)

        val dialRect = RectF(cx - innerRadius, cy - innerRadius, cx + innerRadius, cy + innerRadius)

        val artBitmap = backgroundBitmap?.takeIf { !it.isRecycled && prefs.background != DialBackground.CLEAN }
        if (artBitmap == null) {
            if (nightstandLume) {
                val nightDialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx,
                        cy,
                        innerRadius * 1.05f,
                        intArrayOf(0xFF0A1411.toInt(), 0xFF050A08.toInt(), 0xFF020403.toInt()),
                        floatArrayOf(0f, 0.65f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(cx, cy, innerRadius, nightDialPaint)
            } else if (prefs.is12HourMode) {
                // Classic understated warm-ivory sunburst face for 12-hour dress watch mode
                val ivoryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx,
                        cy - innerRadius * 0.16f,
                        innerRadius * 1.12f,
                        intArrayOf(0xFFFFFDF8.toInt(), 0xFFF5EFE3.toInt(), 0xFFE9E0CE.toInt()),
                        floatArrayOf(0f, 0.62f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(cx, cy, innerRadius, ivoryPaint)
            } else {
                // Clean 24h dial: upper half WARM CREAM (day), lower half SOFT GRAY (night)
                drawCleanCreamAndGrayHalf(canvas, dialRect, cx, cy, innerRadius)
                // Subtle crisp midline divider
                val midlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = innerRadius * 0.006f
                    color = 0x55202630
                }
                canvas.drawLine(cx - innerRadius, cy, cx + innerRadius, cy, midlinePaint)
            }
        } else {
            // Theme background: ONLY the pure theme image fills the entire dial!
            drawCenterCroppedBitmap(canvas, artBitmap, dialRect)
            if (nightstandLume) {
                canvas.drawCircle(cx, cy, innerRadius, Paint().apply { color = 0xCC030806.toInt() })
            }
        }

        // 4. Bold crisp ticks (phosphorescent Super-LumiNova green glow in nightstand mode)
        drawTicks(
            canvas = canvas,
            cx = cx,
            cy = cy,
            radius = innerRadius,
            is12Hour = prefs.is12HourMode,
            showMinorTicks = prefs.showMinuteTicks,
            hasArt = hasArt,
            nightstandLume = nightstandLume
        )

        // 5. Bold crisp hour numerals (glowing green lume in nightstand mode)
        drawHourNumerals(
            canvas = canvas,
            cx = cx,
            cy = cy,
            radius = innerRadius,
            typeface = typeface,
            is12Hour = prefs.is12HourMode,
            usePersianDigits = prefs.showPersianDigits,
            hasArt = hasArt,
            nightstandLume = nightstandLume
        )

        // 5b. Live Sunrise / Sunset arc inside 24h dial showing seasonal day vs. night ratio
        if (!prefs.is12HourMode && prefs.showSunArc) {
            drawSunriseSunsetArc(
                canvas = canvas,
                cx = cx,
                cy = cy,
                radius = innerRadius,
                epochMillis = epochMillis,
                hasArt = hasArt
            )
        }

        // 5c. Financial market session halos (harmonized across both 24h and 12h modes)
        if (prefs.showForexHalos) {
            drawForexHalos(
                canvas = canvas,
                cx = cx,
                cy = cy,
                radius = innerRadius,
                epochMillis = epochMillis,
                prefs = prefs
            )
        }

        // 6. Persian weekday/date complication window directly ON the dial face (no digital time on face)
        drawInDialReadout(
            canvas = canvas,
            cx = cx,
            cy = cy,
            radius = innerRadius,
            epochMillis = epochMillis,
            typeface = typeface,
            usePersianDigits = prefs.showPersianDigits,
            includeDate = includeDateBanner,
            nightstandLume = nightstandLume
        )

        // 7. World timezone hands — sculpted sword shape in 24h, slim classic hour hand in 12h
        val localTz = TimeZone.getDefault()
        val zones = prefs.zones.take(ClockPreferences.MAX_ZONES).filter { it.isVisible }
        zones.forEach { zone ->
            val tz = runCatching { TimeZone.getTimeZone(zone.timeZoneId) }.getOrDefault(localTz)
            val angleDeg = handAngleDegrees(epochMillis, tz, prefs.is12HourMode, prefs.isReverseHands)
            drawUnifiedSwordHand(
                canvas = canvas,
                cx = cx,
                cy = cy,
                radius = innerRadius,
                angleDeg = angleDeg,
                baseColor = zone.colorArgb.toInt(),
                lengthScale = if (prefs.is12HourMode) 0.56f else 1.0f,
                widthScale = if (prefs.is12HourMode) 0.80f else 1.0f,
                nightstandLume = nightstandLume
            )
        }

        // 8. Main local time hand — sculpted bold RED sword in 24h, refined classic hour hand in 12h
        val localAngleDeg = handAngleDegrees(epochMillis, localTz, prefs.is12HourMode, prefs.isReverseHands)
        drawUnifiedSwordHand(
            canvas = canvas,
            cx = cx,
            cy = cy,
            radius = innerRadius,
            angleDeg = localAngleDeg,
            baseColor = COLOR_CRIMSON,
            lengthScale = if (prefs.is12HourMode) 0.56f else 1.0f,
            widthScale = if (prefs.is12HourMode) 0.84f else 1.0f,
            nightstandLume = nightstandLume
        )

        // 8b. Classic slim minute & smooth sweeping second hands exclusively in 12-hour mode
        if (prefs.is12HourMode) {
            val minuteAngle = minuteAngleDegrees(epochMillis, localTz, prefs.isReverseHands)
            drawMinuteHand(canvas, cx, cy, innerRadius, minuteAngle, nightstandLume)
            if (showSecondHand) {
                val secondAngle = secondAngleDegrees(epochMillis, localTz, prefs.isReverseHands)
                drawSecondHand(canvas, cx, cy, innerRadius, secondAngle, nightstandLume)
            }
        }

        // 9. Center metallic & ruby pinion cap matching the chosen bezel color
        drawCenterCap(canvas, cx, cy, innerRadius, bezelBase, bezelLight, bezelDark)

        // 10. Delicate sapphire crystal glass sheen across top arc
        val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - innerRadius * 0.6f,
                cy - innerRadius,
                cx + innerRadius * 0.4f,
                cy - innerRadius * 0.1f,
                intArrayOf(0x1EFFFFFF, 0x04FFFFFF, 0x00FFFFFF),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawArc(dialRect, 180f, 180f, true, glassPaint)

        canvas.restore()
    }

    fun renderWidgetBitmap(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        epochMillis: Long,
        prefs: ClockPreferences,
        nextAlarmText: String? = null
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val typeface = getTypeface(context)
        val bgBitmap = loadBackgroundBitmap(context, prefs.background, prefs.customPhotoPath)
        val isDark = prefs.isDarkTheme

        // Rounded luxury or frosted glass card backdrop
        val isGlass = prefs.widgetGlassBackground
        val cardRadius = min(widthPx, heightPx) * 0.068f
        val cardRect = RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat())
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                heightPx.toFloat(),
                when {
                    isGlass && isDark -> intArrayOf(0x66121A28.toInt(), 0x4D0A0F18.toInt())
                    isGlass -> intArrayOf(0x70FFFFFF.toInt(), 0x4DF3EDE0.toInt())
                    isDark -> intArrayOf(0xF0141B29.toInt(), 0xF50A0E16.toInt())
                    else -> intArrayOf(0xF5FCF9F2.toInt(), 0xF5EDE5D6.toInt())
                },
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(2f, min(widthPx, heightPx) * 0.004f)
            color = when {
                isGlass -> 0x99FFFFFF.toInt()
                isDark -> 0x66D4AF63
                else -> 0x808C6720.toInt()
            }
        }
        canvas.drawRoundRect(
            RectF(2f, 2f, widthPx - 2f, heightPx - 2f),
            cardRadius,
            cardRadius,
            borderPaint
        )

        val padX = widthPx * 0.042f
        val textPrimary = if (isDark) 0xFFF3EEE3.toInt() else 0xFF181E2B.toInt()
        val textMuted = if (isDark) 0xFFD0DAE8.toInt() else 0xFF3E4859.toInt()
        val goldAccent = if (isDark) COLOR_GOLD_LIGHT else 0xFF8C6720.toInt()
        val pillBg = when {
            isGlass && isDark -> 0x55121B2B.toInt()
            isGlass -> 0x66FFFFFF.toInt()
            isDark -> 0xCC1B2435.toInt()
            else -> 0xCCECE4D4.toInt()
        }
        val bounds = Rect()

        // 1. Top status strip: mode pill (left) + app label + next alarm pill (right)
        val headerH = heightPx * 0.088f
        val headerCy = headerH * 0.56f
        val chipH = headerH * 0.62f

        // Mode pill (24H / 12H)
        val modeLabel = if (prefs.is12HourMode) "12H" else "24H"
        val modePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = heightPx * 0.028f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            color = if (isDark) 0xFF14110A.toInt() else 0xFFFFFFFF.toInt()
        }
        val modeW = widthPx * 0.135f
        val modeRect = RectF(padX, headerCy - chipH / 2f, padX + modeW, headerCy + chipH / 2f)
        canvas.drawRoundRect(
            modeRect,
            chipH / 2f,
            chipH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = goldAccent }
        )
        modePaint.getTextBounds(modeLabel, 0, modeLabel.length, bounds)
        canvas.drawText(
            modeLabel,
            modeRect.centerX(),
            headerCy + bounds.height() / 2f - bounds.bottom,
            modePaint
        )

        // Next alarm badge (right)
        val alarmLabel = if (nextAlarmText != null) {
            PersianCalendarUtil.localizeDigits(nextAlarmText, prefs.showPersianDigits)
        } else {
            "بدون زنگ"
        }
        val alarmTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = heightPx * 0.025f
            isFakeBoldText = nextAlarmText != null
            color = if (nextAlarmText != null) goldAccent else textMuted
        }
        val alarmTw = alarmTextPaint.measureText(alarmLabel)
        val bellR = heightPx * 0.012f
        val alarmW = alarmTw + bellR * 3.8f + widthPx * 0.04f
        val alarmRect = RectF(
            widthPx - padX - alarmW,
            headerCy - chipH / 2f,
            widthPx - padX,
            headerCy + chipH / 2f
        )
        canvas.drawRoundRect(
            alarmRect,
            chipH / 2f,
            chipH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillBg }
        )
        // Small geometric bell icon inside alarm pill
        val bellCx = alarmRect.left + widthPx * 0.025f + bellR
        val bellColor = if (nextAlarmText != null) goldAccent else textMuted
        val bellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bellColor }
        canvas.drawCircle(bellCx, headerCy - bellR * 0.25f, bellR * 0.72f, bellPaint)
        canvas.drawRoundRect(
            RectF(bellCx - bellR * 1.0f, headerCy - bellR * 0.15f, bellCx + bellR * 1.0f, headerCy + bellR * 0.65f),
            bellR * 0.28f,
            bellR * 0.28f,
            bellPaint
        )
        canvas.drawCircle(bellCx, headerCy + bellR * 0.85f, bellR * 0.26f, bellPaint)
        alarmTextPaint.getTextBounds(alarmLabel, 0, alarmLabel.length, bounds)
        canvas.drawText(
            alarmLabel,
            bellCx + bellR * 1.65f,
            headerCy + bounds.height() / 2f - bounds.bottom,
            alarmTextPaint
        )

        // Subtle center title "ساعت 24"
        val titleText = "ساعت 24"
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = heightPx * 0.032f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            color = textPrimary
        }
        titlePaint.getTextBounds(titleText, 0, titleText.length, bounds)
        canvas.drawText(titleText, widthPx / 2f, headerCy + bounds.height() / 2f - bounds.bottom, titlePaint)

        // 2. Main large analog clock dial with Persian weekday/date complication directly on face
        val nextEvent = if (prefs.showForexHalos) {
            com.example.util.ForexMarketUtil.nextMarketEvent(epochMillis, prefs.zones)
        } else null
        val dialTop = headerH + heightPx * 0.008f
        val dialBottom = if (nextEvent != null) heightPx * 0.662f else heightPx * 0.705f
        val dialAvailH = dialBottom - dialTop
        val dialAvailW = widthPx - padX * 1.6f
        val dialRadius = min(dialAvailW, dialAvailH) / 2f
        val cx = widthPx / 2f
        val cy = dialTop + dialAvailH / 2f

        drawDial(
            canvas = canvas,
            cx = cx,
            cy = cy,
            outerRadius = dialRadius,
            epochMillis = epochMillis,
            prefs = prefs,
            typeface = typeface,
            backgroundBitmap = bgBitmap,
            includeDateBanner = true,
            showSecondHand = false
        )

        // 2b. Compact market countdown pill when forex mode is enabled
        if (nextEvent != null) {
            val cdLabel = "${nextEvent.marketNameFa}: ${nextEvent.formatCountdownHm(epochMillis, prefs.showPersianDigits)}"
            val cdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = heightPx * 0.022f
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
                color = if (nextEvent.isOpen) goldAccent else 0xFF10B981.toInt()
            }
            val cdW = minOf(widthPx - padX * 2f, cdPaint.measureText(cdLabel) + widthPx * 0.08f)
            val cdTop = heightPx * 0.672f
            val cdBot = heightPx * 0.712f
            val cdRect = RectF(cx - cdW / 2f, cdTop, cx + cdW / 2f, cdBot)
            val cdAccent = if (nextEvent.isOpen) 0xFFF59E0B.toInt() else 0xFF10B981.toInt()
            canvas.drawRoundRect(
                cdRect, (cdBot - cdTop) * 0.5f, (cdBot - cdTop) * 0.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillBg }
            )
            canvas.drawRoundRect(
                cdRect, (cdBot - cdTop) * 0.5f, (cdBot - cdTop) * 0.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = maxOf(1.5f, heightPx * 0.0025f)
                    color = Color.argb(165, Color.red(cdAccent), Color.green(cdAccent), Color.blue(cdAccent))
                }
            )
            cdPaint.getTextBounds(cdLabel, 0, cdLabel.length, bounds)
            canvas.drawText(cdLabel, cx, cdRect.centerY() + bounds.height() / 2f - bounds.bottom, cdPaint)
        }

        // 3. Compact Persian weekday strip (Saturday شنبه -> Friday جمعه)
        val persianDate = PersianCalendarUtil.toPersianDate(epochMillis)
        val stripTop = heightPx * 0.722f
        val stripBottom = heightPx * 0.788f
        val stripRect = RectF(padX, stripTop, widthPx - padX, stripBottom)
        canvas.drawRoundRect(
            stripRect,
            (stripBottom - stripTop) * 0.42f,
            (stripBottom - stripTop) * 0.42f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillBg }
        )

        val dayOrder = listOf(
            Calendar.SATURDAY to "شنبه",
            Calendar.SUNDAY to "۱ش",
            Calendar.MONDAY to "۲ش",
            Calendar.TUESDAY to "۳ش",
            Calendar.WEDNESDAY to "۴ش",
            Calendar.THURSDAY to "۵ش",
            Calendar.FRIDAY to "جمعه"
        )
        // RTL order: Saturday on the right, Friday on the left
        val slotW = stripRect.width() / dayOrder.size
        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = heightPx * 0.025f
            textAlign = Paint.Align.CENTER
        }
        dayOrder.forEachIndexed { idx, (calDay, label) ->
            val slotRight = stripRect.right - idx * slotW
            val slotLeft = slotRight - slotW
            val isToday = calDay == persianDate.dayOfWeekIndex
            if (isToday) {
                val activeRect = RectF(
                    slotLeft + slotW * 0.08f,
                    stripTop + (stripBottom - stripTop) * 0.12f,
                    slotRight - slotW * 0.08f,
                    stripBottom - (stripBottom - stripTop) * 0.12f
                )
                canvas.drawRoundRect(
                    activeRect,
                    activeRect.height() * 0.42f,
                    activeRect.height() * 0.42f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = goldAccent }
                )
            }
            dayPaint.isFakeBoldText = isToday
            dayPaint.color = if (isToday) {
                if (isDark) 0xFF14110A.toInt() else 0xFFFFFFFF.toInt()
            } else {
                textMuted
            }
            dayPaint.getTextBounds(label, 0, label.length, bounds)
            canvas.drawText(
                label,
                (slotLeft + slotRight) / 2f,
                stripRect.centerY() + bounds.height() / 2f - bounds.bottom,
                dayPaint
            )
        }

        // 4. Full Persian date + digital local time summary line
        val dateRowY = heightPx * 0.838f
        val fullDateText = persianDate.formatLong(prefs.showPersianDigits)
        val localTimeText = formatDigitalForMode(
            epochMillis = epochMillis,
            timeZone = TimeZone.getDefault(),
            is12Hour = prefs.is12HourMode,
            usePersianDigits = prefs.showPersianDigits
        )
        val fullDatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = heightPx * 0.036f
            textAlign = Paint.Align.RIGHT
            isFakeBoldText = true
            color = textPrimary
        }
        val localTimePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = heightPx * 0.038f
            textAlign = Paint.Align.LEFT
            isFakeBoldText = true
            color = COLOR_CRIMSON
        }
        fullDatePaint.getTextBounds(fullDateText, 0, fullDateText.length, bounds)
        canvas.drawText(fullDateText, widthPx - padX - widthPx * 0.01f, dateRowY + bounds.height() / 2f - bounds.bottom, fullDatePaint)
        localTimePaint.getTextBounds(localTimeText, 0, localTimeText.length, bounds)
        canvas.drawText(localTimeText, padX + widthPx * 0.01f, dateRowY + bounds.height() / 2f - bounds.bottom, localTimePaint)

        // 5. Detailed visible world timezone pills row (color dot + city + live time + offset)
        val zones = prefs.zones.take(ClockPreferences.MAX_ZONES).filter { it.isVisible }
        val zTop = heightPx * 0.882f
        val zBottom = heightPx * 0.968f
        if (zones.isNotEmpty()) {
            val gap = widthPx * 0.016f
            val totalGap = gap * (zones.size - 1)
            val cardW = (widthPx - padX * 2f - totalGap) / zones.size
            val showFullCity = zones.size <= 3
            val zRadius = (zBottom - zTop) * 0.28f

            zones.forEachIndexed { idx, zone ->
                val tz = runCatching { TimeZone.getTimeZone(zone.timeZoneId) }.getOrDefault(TimeZone.getDefault())
                val left = padX + idx * (cardW + gap)
                val rect = RectF(left, zTop, left + cardW, zBottom)
                val handColor = zone.colorArgb.toInt()

                canvas.drawRoundRect(rect, zRadius, zRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillBg })
                canvas.drawRoundRect(
                    rect,
                    zRadius,
                    zRadius,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = maxOf(1.5f, widthPx * 0.0028f)
                        color = Color.argb(140, Color.red(handColor), Color.green(handColor), Color.blue(handColor))
                    }
                )

                val zTime = PersianCalendarUtil.formatTime(
                    epochMillis = epochMillis,
                    timeZone = tz,
                    includeSeconds = false,
                    usePersianDigits = prefs.showPersianDigits
                )
                val zLabel = if (showFullCity) zone.cityNameFa else zone.shortCode

                // Colored indicator dot next to city name
                val dotR = heightPx * 0.0085f
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.typeface = typeface
                    textSize = heightPx * (if (showFullCity) 0.023f else 0.020f)
                    color = textMuted
                    textAlign = Paint.Align.CENTER
                }
                val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.typeface = typeface
                    textSize = heightPx * (if (zones.size <= 4) 0.029f else 0.024f)
                    isFakeBoldText = true
                    color = handColor
                    textAlign = Paint.Align.CENTER
                }
                val topLineY = zTop + (zBottom - zTop) * 0.34f
                val labelW = labelPaint.measureText(zLabel)
                val dotCx = (rect.centerX() - labelW / 2f - dotR * 1.4f).coerceAtLeast(left + dotR * 2f)
                canvas.drawCircle(dotCx, topLineY - dotR * 0.3f, dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = handColor })
                labelPaint.getTextBounds(zLabel, 0, zLabel.length, bounds)
                canvas.drawText(
                    zLabel,
                    (rect.centerX() + dotR * 0.8f).coerceAtMost(rect.right - labelW / 2f - 4f),
                    topLineY + bounds.height() / 2f - bounds.bottom,
                    labelPaint
                )

                val botLineY = zTop + (zBottom - zTop) * 0.74f
                timePaint.getTextBounds(zTime, 0, zTime.length, bounds)
                canvas.drawText(zTime, rect.centerX(), botLineY + bounds.height() / 2f - bounds.bottom, timePaint)
            }
        } else {
            val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = heightPx * 0.024f
                textAlign = Paint.Align.CENTER
                color = textMuted
            }
            canvas.drawText("Vahidrum v1.2.2", cx, (zTop + zBottom) / 2f, hintPaint)
        }

        return bitmap
    }

    /**
     * Compact 2x2 home screen widget showing ONLY the crisp analog clock (with optional glass card).
     */
    fun renderWidget2x2Bitmap(
        context: Context,
        sizePx: Int,
        epochMillis: Long,
        prefs: ClockPreferences
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val typeface = getTypeface(context)
        val bgBitmap = loadBackgroundBitmap(context, prefs.background, prefs.customPhotoPath)
        val isDark = prefs.isDarkTheme
        val isGlass = prefs.widgetGlassBackground

        if (isGlass) {
            val radius = sizePx * 0.16f
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0x44101622.toInt() else 0x55FFFFFF.toInt()
            }
            canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radius, radius, bgPaint)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(2f, sizePx * 0.008f)
                color = 0x88FFFFFF.toInt()
            }
            canvas.drawRoundRect(RectF(2f, 2f, sizePx - 2f, sizePx - 2f), radius, radius, strokePaint)
        }

        val pad = sizePx * (if (isGlass) 0.06f else 0.025f)
        drawDial(
            canvas = canvas,
            cx = sizePx / 2f,
            cy = sizePx / 2f,
            outerRadius = (sizePx - pad * 2f) / 2f,
            epochMillis = epochMillis,
            prefs = prefs,
            typeface = typeface,
            backgroundBitmap = bgBitmap,
            includeDateBanner = true,
            showSecondHand = false
        )
        return bitmap
    }

    /**
     * Wide 4x2 horizontal home screen widget: analog dial on left + Persian date, sun times,
     * alarm, and up to 3 world zone readouts on the right.
     */
    fun renderWidget4x2Bitmap(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        epochMillis: Long,
        prefs: ClockPreferences,
        nextAlarmText: String? = null
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val typeface = getTypeface(context)
        val bgBitmap = loadBackgroundBitmap(context, prefs.background, prefs.customPhotoPath)
        val isDark = prefs.isDarkTheme
        val isGlass = prefs.widgetGlassBackground

        val cardRadius = heightPx * 0.13f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                heightPx.toFloat(),
                when {
                    isGlass && isDark -> intArrayOf(0x66121A28.toInt(), 0x4D0A0F18.toInt())
                    isGlass -> intArrayOf(0x70FFFFFF.toInt(), 0x4DF3EDE0.toInt())
                    isDark -> intArrayOf(0xF0141B29.toInt(), 0xF50A0E16.toInt())
                    else -> intArrayOf(0xF5FCF9F2.toInt(), 0xF5EDE5D6.toInt())
                },
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), cardRadius, cardRadius, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(2f, heightPx * 0.008f)
            color = when {
                isGlass -> 0x99FFFFFF.toInt()
                isDark -> 0x66D4AF63
                else -> 0x808C6720.toInt()
            }
        }
        canvas.drawRoundRect(RectF(2f, 2f, widthPx - 2f, heightPx - 2f), cardRadius, cardRadius, borderPaint)

        // Analog dial on left side
        val dialPad = heightPx * 0.06f
        val dialR = (heightPx - dialPad * 2f) / 2f
        val dialCx = dialPad + dialR
        val dialCy = heightPx / 2f
        drawDial(
            canvas = canvas,
            cx = dialCx,
            cy = dialCy,
            outerRadius = dialR,
            epochMillis = epochMillis,
            prefs = prefs,
            typeface = typeface,
            backgroundBitmap = bgBitmap,
            includeDateBanner = false,
            showSecondHand = false
        )

        // Right panel info
        val panelLeft = dialCx + dialR + widthPx * 0.04f
        val panelRight = widthPx - widthPx * 0.04f
        val textPrimary = if (isDark) 0xFFF3EEE3.toInt() else 0xFF181E2B.toInt()
        val textMuted = if (isDark) 0xFFD0DAE8.toInt() else 0xFF3E4859.toInt()
        val goldAccent = if (isDark) COLOR_GOLD_LIGHT else 0xFF8C6720.toInt()
        val pillBg = when {
            isGlass && isDark -> 0x55121B2B.toInt()
            isGlass -> 0x66FFFFFF.toInt()
            isDark -> 0xCC1B2435.toInt()
            else -> 0xCCECE4D4.toInt()
        }

        val persianDate = PersianCalendarUtil.toPersianDate(epochMillis)
        val weekdayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = heightPx * 0.13f
            textAlign = Paint.Align.RIGHT
            isFakeBoldText = true
            color = goldAccent
        }
        canvas.drawText(persianDate.weekdayName, panelRight, heightPx * 0.24f, weekdayPaint)

        val dateStr = persianDate.formatLong(prefs.showPersianDigits)
            .removePrefix("${persianDate.weekdayName}، ")
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = heightPx * 0.088f
            textAlign = Paint.Align.RIGHT
            color = textPrimary
        }
        canvas.drawText(dateStr, panelRight, heightPx * 0.37f, datePaint)

        // Sunrise / Sunset compact line
        val sun = SolarTimesUtil.computeForDate(epochMillis)
        val sunText = "طلوع ${sun.formatSunrise(prefs.showPersianDigits)}  •  غروب ${sun.formatSunset(prefs.showPersianDigits)}"
        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = heightPx * 0.072f
            textAlign = Paint.Align.RIGHT
            color = textMuted
        }
        canvas.drawText(sunText, panelRight, heightPx * 0.50f, sunPaint)

        // Optional next alarm badge & market countdown line
        val nextEvent4x2 = if (prefs.showForexHalos) {
            com.example.util.ForexMarketUtil.nextMarketEvent(epochMillis, prefs.zones)
        } else null
        if (nextAlarmText != null) {
            val aText = "زنگ: ${PersianCalendarUtil.localizeDigits(nextAlarmText, prefs.showPersianDigits)}"
            val aPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = heightPx * 0.070f
                textAlign = Paint.Align.RIGHT
                isFakeBoldText = true
                color = goldAccent
            }
            canvas.drawText(aText, panelRight, heightPx * 0.62f, aPaint)
        }
        if (nextEvent4x2 != null) {
            val cd4x2 = "${nextEvent4x2.cityNameFa}: ${nextEvent4x2.formatCountdownHm(epochMillis, prefs.showPersianDigits)}"
            val cdPaint4x2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = heightPx * 0.064f
                textAlign = if (nextAlarmText != null) Paint.Align.LEFT else Paint.Align.RIGHT
                isFakeBoldText = true
                color = if (nextEvent4x2.isOpen) 0xFFF59E0B.toInt() else 0xFF10B981.toInt()
            }
            canvas.drawText(
                cd4x2,
                if (nextAlarmText != null) panelLeft else panelRight,
                heightPx * 0.62f,
                cdPaint4x2
            )
        }

        // Up to 3 visible world timezone mini-cards along the bottom
        val zones = prefs.zones.filter { it.isVisible }.take(3)
        if (zones.isNotEmpty()) {
            val gap = widthPx * 0.015f
            val totalGap = gap * (zones.size - 1)
            val cardW = (panelRight - panelLeft - totalGap) / zones.size
            val zTop = heightPx * 0.69f
            val zBot = heightPx * 0.92f
            val zR = (zBot - zTop) * 0.28f
            val b = Rect()

            zones.forEachIndexed { idx, zone ->
                val tz = runCatching { TimeZone.getTimeZone(zone.timeZoneId) }.getOrDefault(TimeZone.getDefault())
                val left = panelLeft + idx * (cardW + gap)
                val rect = RectF(left, zTop, left + cardW, zBot)
                val c = zone.colorArgb.toInt()
                canvas.drawRoundRect(rect, zR, zR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillBg })
                canvas.drawRoundRect(
                    rect,
                    zR,
                    zR,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 2f
                        color = Color.argb(150, Color.red(c), Color.green(c), Color.blue(c))
                    }
                )
                val zTime = PersianCalendarUtil.formatTime(epochMillis, tz, false, prefs.showPersianDigits)
                val lPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.typeface = typeface
                    textSize = heightPx * 0.062f
                    color = textMuted
                    textAlign = Paint.Align.CENTER
                }
                val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.typeface = typeface
                    textSize = heightPx * 0.078f
                    isFakeBoldText = true
                    color = c
                    textAlign = Paint.Align.CENTER
                }
                lPaint.getTextBounds(zone.cityNameFa, 0, zone.cityNameFa.length, b)
                canvas.drawText(zone.cityNameFa, rect.centerX(), zTop + (zBot - zTop) * 0.36f + b.height() / 2f - b.bottom, lPaint)
                tPaint.getTextBounds(zTime, 0, zTime.length, b)
                canvas.drawText(zTime, rect.centerX(), zTop + (zBot - zTop) * 0.74f + b.height() / 2f - b.bottom, tPaint)
            }
        }
        return bitmap
    }

    /**
     * Upper half: warm cream.
     * Lower half: soft neutral gray.
     */
    private fun drawCleanCreamAndGrayHalf(
        canvas: Canvas,
        dialRect: RectF,
        cx: Float,
        cy: Float,
        radius: Float
    ) {
        val creamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy - radius * 0.42f,
                radius * 1.15f,
                intArrayOf(0xFFFFFBF0.toInt(), 0xFFF5ECD6.toInt(), 0xFFE9DBC0.toInt()),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawArc(dialRect, 180f, 180f, true, creamPaint)

        val softGrayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy + radius * 0.42f,
                radius * 1.15f,
                intArrayOf(0xFF9EA6B3.toInt(), 0xFF838C9A.toInt(), 0xFF6C7584.toInt()),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawArc(dialRect, 0f, 180f, true, softGrayPaint)
    }

    private fun drawCenterCroppedBitmap(canvas: Canvas, bitmap: Bitmap, dest: RectF) {
        if (bitmap.isRecycled) return
        val srcW = bitmap.width
        val srcH = bitmap.height
        val side = min(srcW, srcH)
        if (side <= 0) return
        val left = (srcW - side) / 2
        val top = (srcH - side) / 2
        val src = Rect(left, top, left + side, top + side)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, src, dest, paint)
    }

    private fun drawTicks(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        is12Hour: Boolean,
        showMinorTicks: Boolean,
        hasArt: Boolean,
        nightstandLume: Boolean = false
    ) {
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            color = if (nightstandLume) COLOR_LUME_HALO else 0xE6FFFFFF.toInt()
        }
        val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            color = if (nightstandLume) COLOR_LUME_CORE else COLOR_INK_BLACK
        }
        val dimLumeTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            color = 0x5552DF94
        }

        val hoursTotal = if (is12Hour) 12 else 24
        val subPerHour = if (!showMinorTicks) 1 else if (is12Hour) 5 else 4
        val totalTicks = hoursTotal * subPerHour
        val degreesPerTick = 360f / totalTicks

        for (i in 0 until totalTicks) {
            val isHour = i % subPerHour == 0
            val hourIndex = i / subPerHour
            val isCardinal = isHour && (if (is12Hour) hourIndex % 3 == 0 else hourIndex % 6 == 0)
            val isHalfHour = showMinorTicks && !is12Hour && i % 4 == 2

            val angleDeg = if (is12Hour) {
                i * degreesPerTick - 90f
            } else {
                i * degreesPerTick + 90f
            }
            val angleRad = Math.toRadians(angleDeg.toDouble())

            val outerR = radius * 0.968f
            val innerR = when {
                isCardinal -> radius * 0.875f
                isHour -> radius * 0.902f
                isHalfHour -> radius * 0.925f
                else -> radius * 0.938f
            }
            val mainWidth = when {
                isCardinal -> radius * 0.025f
                isHour -> radius * 0.017f
                isHalfHour -> radius * 0.010f
                else -> radius * 0.0065f
            }

            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()
            val x1 = cx + innerR * cosA
            val y1 = cy + innerR * sinA
            val x2 = cx + outerR * cosA
            val y2 = cy + outerR * sinA

            if (nightstandLume) {
                if (isHour) {
                    haloPaint.strokeWidth = mainWidth + radius * 0.020f
                    canvas.drawLine(x1, y1, x2, y2, haloPaint)
                    blackPaint.strokeWidth = mainWidth
                    blackPaint.color = if (isCardinal) COLOR_LUME_CORE else COLOR_LUME_MID
                    canvas.drawLine(x1, y1, x2, y2, blackPaint)
                } else {
                    dimLumeTickPaint.strokeWidth = mainWidth
                    canvas.drawLine(x1, y1, x2, y2, dimLumeTickPaint)
                }
            } else {
                // On photo/theme artwork, draw a razor-thin bright ivory edge behind the bold black tick
                if (hasArt) {
                    haloPaint.strokeWidth = mainWidth + radius * 0.011f
                    canvas.drawLine(x1, y1, x2, y2, haloPaint)
                }
                blackPaint.strokeWidth = mainWidth
                canvas.drawLine(x1, y1, x2, y2, blackPaint)
            }
        }
    }

    private fun drawHourNumerals(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        typeface: Typeface,
        is12Hour: Boolean,
        usePersianDigits: Boolean,
        hasArt: Boolean,
        nightstandLume: Boolean = false
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            style = Paint.Style.FILL
            isFakeBoldText = true
            color = if (nightstandLume) COLOR_LUME_CORE else COLOR_INK_BLACK
        }
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            isFakeBoldText = true
            color = if (nightstandLume) 0x3546F59C else 0xE6FFFDF8.toInt()
        }

        val hoursTotal = if (is12Hour) 12 else 24
        val stepDeg = if (is12Hour) 30f else 15f
        val numRadius = radius * 0.785f
        val bounds = Rect()

        for (hour in 1..hoursTotal) {
            val isCardinal = if (is12Hour) hour % 3 == 0 else hour % 6 == 0
            val isEven = hour % 2 == 0
            val label = PersianCalendarUtil.localizeDigits(hour.toString(), usePersianDigits)

            // 24 at BOTTOM (+90°) in 24h mode; 12 at TOP (-90°) in 12h mode
            val angleDeg = if (is12Hour) {
                (hour % hoursTotal) * stepDeg - 90f
            } else {
                (hour % hoursTotal) * stepDeg + 90f
            }
            val angleRad = Math.toRadians(angleDeg.toDouble())
            val x = cx + numRadius * cos(angleRad).toFloat()
            val y = cy + numRadius * sin(angleRad).toFloat()

            val textSize = when {
                is12Hour && isCardinal -> radius * 0.145f
                is12Hour -> radius * 0.105f
                isCardinal -> radius * 0.125f
                isEven -> radius * 0.088f
                else -> radius * 0.072f
            }
            fillPaint.textSize = textSize
            fillPaint.getTextBounds(label, 0, label.length, bounds)
            val baseline = y + bounds.height() / 2f - bounds.bottom

            if (nightstandLume) {
                fillPaint.color = if (isCardinal) COLOR_LUME_CORE else 0xBB5AE89D.toInt()
                haloPaint.textSize = textSize
                haloPaint.strokeWidth = textSize * (if (isCardinal) 0.28f else 0.18f)
                canvas.drawText(label, x, baseline, haloPaint)
            } else if (hasArt) {
                haloPaint.textSize = textSize
                haloPaint.strokeWidth = textSize * 0.22f
                canvas.drawText(label, x, baseline, haloPaint)
            }
            canvas.drawText(label, x, baseline, fillPaint)
        }
    }

    /**
     * Draws an understated horological day/night ring inside the 24h dial using computed
     * sunrise and sunset hours (24 at bottom -> noon at top).
     */
    private fun drawSunriseSunsetArc(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        epochMillis: Long,
        hasArt: Boolean
    ) {
        val sun = SolarTimesUtil.computeForDate(epochMillis)
        if (sun.isPolarDay || sun.isPolarNight) return

        val arcRadius = radius * 0.655f
        val strokeW = radius * 0.020f
        val oval = RectF(cx - arcRadius, cy - arcRadius, cx + arcRadius, cy + arcRadius)

        val sunriseAngle = (sun.sunriseHour * 15f) + 90f
        val sunsetAngle = (sun.sunsetHour * 15f) + 90f
        val daySweep = ((sunsetAngle - sunriseAngle) % 360f + 360f) % 360f
        val nightSweep = 360f - daySweep

        // Subtle backing track for instant legibility over patterned backgrounds
        if (hasArt) {
            canvas.drawCircle(
                cx,
                cy,
                arcRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = strokeW + radius * 0.012f
                    color = 0x770A0D12
                }
            )
        }

        // Night arc (soft slate-indigo)
        canvas.drawArc(
            oval,
            sunsetAngle,
            nightSweep,
            false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW * 0.85f
                strokeCap = Paint.Cap.ROUND
                color = if (hasArt) 0xBB3B5998.toInt() else 0x802E4168.toInt()
            }
        )

        // Day arc (warm amber-gold)
        canvas.drawArc(
            oval,
            sunriseAngle,
            daySweep,
            false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = Paint.Cap.ROUND
                color = 0xE6F59E0B.toInt()
            }
        )

        // Delicate sunrise & sunset endpoint jewels
        val srRad = Math.toRadians(sunriseAngle.toDouble())
        val ssRad = Math.toRadians(sunsetAngle.toDouble())
        val srX = cx + arcRadius * cos(srRad).toFloat()
        val srY = cy + arcRadius * sin(srRad).toFloat()
        val ssX = cx + arcRadius * cos(ssRad).toFloat()
        val ssY = cy + arcRadius * sin(ssRad).toFloat()
        val dotR = radius * 0.020f

        canvas.drawCircle(srX, srY, dotR + 1.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawCircle(srX, srY, dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFC107.toInt() })

        canvas.drawCircle(ssX, ssY, dotR + 1.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawCircle(ssX, ssY, dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEA580C.toInt() })
    }

    internal fun drawForexHalos(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        epochMillis: Long,
        prefs: ClockPreferences
    ) {
        val activeSessions = com.example.util.ForexMarketUtil
            .getSessionsForZones(epochMillis, prefs.zones)
            .filter { it.drawsHaloToday }
        if (activeSessions.isEmpty()) return

        val overlap = com.example.util.ForexMarketUtil.computeLondonNewYorkOverlap(activeSessions, epochMillis)

        val count = activeSessions.size
        // Keep clean radial lanes inside the numerals in both 24h and 12h modes
        val maxRadius = when {
            prefs.is12HourMode -> radius * 0.640f
            prefs.showSunArc -> radius * 0.616f
            else -> radius * 0.665f
        }
        val minRadius = radius * 0.436f
        val rawStrokeW = when {
            count <= 1 -> radius * 0.036f
            count == 2 -> radius * 0.030f
            count == 3 -> radius * 0.027f
            count == 4 -> radius * 0.024f
            else -> radius * 0.021f
        }
        val desiredStep = when {
            count <= 1 -> 0f
            count == 2 -> radius * 0.046f
            count == 3 -> radius * 0.041f
            count == 4 -> radius * 0.037f
            else -> radius * 0.034f
        }
        val step = if (count <= 1) 0f else minOf(desiredStep, (maxRadius - minRadius) / (count - 1))
        val strokeW = if (count <= 1) rawStrokeW else minOf(rawStrokeW, step * 0.66f)

        fun hourToAngle(h: Float): Float = if (prefs.is12HourMode) {
            val sweep = (h % 12f) * 30f
            (if (prefs.isReverseHands) -sweep else sweep) - 90f
        } else {
            val sweep = h * 15f
            (if (prefs.isReverseHands) -sweep else sweep) + 90f
        }

        activeSessions.forEachIndexed { index, session ->
            val arcRadius = maxRadius - index * step
            val oval = RectF(cx - arcRadius, cy - arcRadius, cx + arcRadius, cy + arcRadius)
            val zoneColor = session.colorArgb.toInt()
            val r = Color.red(zoneColor)
            val g = Color.green(zoneColor)
            val b = Color.blue(zoneColor)

            val startAng = hourToAngle(session.startHourLocal)
            val endAng = hourToAngle(session.endHourLocal)
            val rawSweep = if (prefs.isReverseHands) {
                -(((startAng - endAng) % 360f + 360f) % 360f)
            } else {
                ((endAng - startAng) % 360f + 360f) % 360f
            }
            if (kotlin.math.abs(rawSweep) <= 0.1f) return@forEachIndexed

            val isOpenNow = session.state == com.example.util.ForexMarketUtil.SessionState.OPEN_NOW
            val isUpcoming = session.state == com.example.util.ForexMarketUtil.SessionState.UPCOMING_TODAY

            // Harmonized multi-layer light halo glow across 12h & 24h dials
            if (isOpenNow) {
                canvas.drawArc(
                    oval, startAng, rawSweep, false,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokeW * 1.55f
                        strokeCap = Paint.Cap.ROUND
                        color = Color.argb(40, r, g, b)
                    }
                )
                canvas.drawArc(
                    oval, startAng, rawSweep, false,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokeW * 1.18f
                        strokeCap = Paint.Cap.ROUND
                        color = Color.argb(72, r, g, b)
                    }
                )
            } else if (isUpcoming) {
                canvas.drawArc(
                    oval, startAng, rawSweep, false,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokeW * 1.28f
                        strokeCap = Paint.Cap.ROUND
                        color = Color.argb(28, r, g, b)
                    }
                )
            }

            // Main translucent session arc in the exact hand color
            val mainAlpha = when {
                isOpenNow -> 156
                isUpcoming -> 112
                else -> 62
            }
            val mainWidth = when {
                isOpenNow -> strokeW
                isUpcoming -> strokeW * 0.88f
                else -> strokeW * 0.72f
            }
            canvas.drawArc(
                oval, startAng, rawSweep, false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = mainWidth
                    strokeCap = Paint.Cap.ROUND
                    color = Color.argb(mainAlpha, r, g, b)
                }
            )

            // Crisp luminous filament core for actively trading markets
            if (isOpenNow) {
                val coreColor = adjustBrightness(zoneColor, 1.20f)
                canvas.drawArc(
                    oval, startAng, rawSweep, false,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokeW * 0.28f
                        strokeCap = Paint.Cap.ROUND
                        color = Color.argb(225, Color.red(coreColor), Color.green(coreColor), Color.blue(coreColor))
                    }
                )
            }

            // Golden highlight over the exact London–New York overlap interval on BOTH arcs
            if (overlap != null && (session.cityTimeZoneId == "Europe/London" || session.cityTimeZoneId == "America/New_York")) {
                val oStart = if (session.cityTimeZoneId == "Europe/London") overlap.londonStartHour else overlap.nyStartHour
                val oEnd = if (session.cityTimeZoneId == "Europe/London") overlap.londonEndHour else overlap.nyEndHour
                val oStartAng = hourToAngle(oStart)
                val oEndAng = hourToAngle(oEnd)
                val oSweep = if (prefs.isReverseHands) {
                    -(((oStartAng - oEndAng) % 360f + 360f) % 360f)
                } else {
                    ((oEndAng - oStartAng) % 360f + 360f) % 360f
                }
                if (kotlin.math.abs(oSweep) > 0.1f) {
                    val goldAlpha = if (overlap.isLiveNow) 232 else 170
                    canvas.drawArc(
                        oval, oStartAng, oSweep, false,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = mainWidth * 0.48f
                            strokeCap = Paint.Cap.ROUND
                            color = Color.argb(goldAlpha, 250, 204, 21)
                        }
                    )
                    // Subtle golden jewel endpoints marking overlap start & end
                    val oDotR = maxOf(mainWidth * 0.34f, radius * 0.008f)
                    val osRad = Math.toRadians(oStartAng.toDouble())
                    val oeRad = Math.toRadians(oEndAng.toDouble())
                    val goldDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(goldAlpha, 253, 224, 71) }
                    canvas.drawCircle(cx + arcRadius * cos(osRad).toFloat(), cy + arcRadius * sin(osRad).toFloat(), oDotR, goldDot)
                    canvas.drawCircle(cx + arcRadius * cos(oeRad).toFloat(), cy + arcRadius * sin(oeRad).toFloat(), oDotR, goldDot)
                }
            }

            // Open & close endpoint markers so exact start/end times read cleanly on both dials
            val dotR = maxOf(mainWidth * 0.56f, radius * 0.011f)
            val startRad = Math.toRadians(startAng.toDouble())
            val endRad = Math.toRadians(endAng.toDouble())
            val sx = cx + arcRadius * cos(startRad).toFloat()
            val sy = cy + arcRadius * sin(startRad).toFloat()
            val ex = cx + arcRadius * cos(endRad).toFloat()
            val ey = cy + arcRadius * sin(endRad).toFloat()
            val dotAlpha = when {
                isOpenNow -> 245
                isUpcoming -> 205
                else -> 130
            }

            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(dotAlpha, 255, 255, 255) }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(dotAlpha, r, g, b) }

            canvas.drawCircle(sx, sy, dotR + radius * 0.004f, rimPaint)
            canvas.drawCircle(sx, sy, dotR, fillPaint)

            canvas.drawCircle(ex, ey, dotR + radius * 0.004f, rimPaint)
            canvas.drawCircle(ex, ey, dotR * 0.85f, fillPaint)
        }
    }

    private fun drawInDialReadout(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        epochMillis: Long,
        typeface: Typeface,
        usePersianDigits: Boolean,
        includeDate: Boolean,
        nightstandLume: Boolean = false
    ) {
        if (!includeDate) return
        val b = Rect()

        // Upper complication capsule: Persian weekday & Jalali date directly ON the dial face
        val dateText = PersianCalendarUtil.toPersianDate(epochMillis).formatShort(usePersianDigits)
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = radius * 0.068f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            color = if (nightstandLume) 0xAA6FE8A8.toInt() else COLOR_GOLD_LIGHT
        }
        val textW = datePaint.measureText(dateText)
        val pillW = maxOf(textW + radius * 0.14f, radius * 0.56f)
        val pillH = radius * 0.132f
        val pillCy = cy - radius * 0.34f
        val dateRect = RectF(cx - pillW / 2f, pillCy - pillH / 2f, cx + pillW / 2f, pillCy + pillH / 2f)

        canvas.drawRoundRect(
            dateRect,
            pillH * 0.5f,
            pillH * 0.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (nightstandLume) 0x99040C09.toInt() else 0xD60C111B.toInt() }
        )
        canvas.drawRoundRect(
            dateRect,
            pillH * 0.5f,
            pillH * 0.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = radius * 0.006f
                color = if (nightstandLume) 0x5542E892 else 0x88D4AF63.toInt()
            }
        )
        datePaint.getTextBounds(dateText, 0, dateText.length, b)
        canvas.drawText(dateText, cx, pillCy + b.height() / 2f - b.bottom, datePaint)
    }

    /**
     * Unified sculpted horology sword hand used identically for BOTH the local RED hand
     * and every world timezone hand — only the color differs! No text is written on hands.
     */
    private fun drawUnifiedSwordHand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        angleDeg: Float,
        baseColor: Int,
        lengthScale: Float = 1.0f,
        widthScale: Float = 1.0f,
        nightstandLume: Boolean = false
    ) {
        val tipLength = radius * 0.88f * lengthScale
        val tailLength = radius * 0.18f * lengthScale.coerceAtLeast(0.82f)
        val baseHalf = radius * 0.030f * widthScale
        val tailHalf = radius * 0.020f * widthScale

        val effectiveBase = if (nightstandLume) blendToward(baseColor, COLOR_LUME_CORE, 0.72f) else baseColor
        val brightColor = adjustBrightness(effectiveBase, 1.24f)
        val darkColor = adjustBrightness(effectiveBase, 0.70f)

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)

        val handPath = Path().apply {
            moveTo(-tailLength, -tailHalf)
            lineTo(0f, -baseHalf)
            lineTo(tipLength, 0f)
            lineTo(0f, baseHalf)
            lineTo(-tailLength, tailHalf)
            close()
        }

        if (nightstandLume) {
            // Soft outer phosphorescent bloom around the entire sword hand
            canvas.drawPath(
                handPath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = radius * 0.034f
                    strokeJoin = Paint.Join.ROUND
                    color = Color.argb(62, Color.red(effectiveBase), Color.green(effectiveBase), Color.blue(effectiveBase))
                }
            )
            canvas.drawPath(handPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, Color.red(effectiveBase), Color.green(effectiveBase), Color.blue(effectiveBase)) })
            // Bright luminous center Super-LumiNova inlay
            canvas.drawLine(
                radius * 0.06f, 0f, tipLength * 0.88f, 0f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_LUME_CORE
                    strokeWidth = maxOf(2f, baseHalf * 0.58f)
                    strokeCap = Paint.Cap.ROUND
                }
            )
            canvas.restore()
            return
        }

        // Subtle drop shadow
        canvas.save()
        canvas.translate(radius * 0.011f, radius * 0.013f)
        canvas.drawPath(handPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 })
        canvas.restore()

        // Crisp dark outline so light-colored hands remain distinct against the cream half
        canvas.drawPath(
            handPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = radius * 0.008f
                color = 0x660A0D12
            }
        )

        // Upper beveled facet
        val upperPath = Path().apply {
            moveTo(-tailLength, -tailHalf)
            lineTo(0f, -baseHalf)
            lineTo(tipLength, 0f)
            lineTo(-tailLength, 0f)
            close()
        }
        canvas.drawPath(upperPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brightColor })

        // Lower beveled facet
        val lowerPath = Path().apply {
            moveTo(-tailLength, 0f)
            lineTo(tipLength, 0f)
            lineTo(0f, baseHalf)
            lineTo(-tailLength, tailHalf)
            close()
        }
        canvas.drawPath(lowerPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkColor })

        // Center spine line
        canvas.drawLine(
            -tailLength * 0.88f,
            0f,
            tipLength * 0.94f,
            0f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                strokeWidth = radius * 0.008f
            }
        )

        canvas.restore()
    }

    private fun drawCenterCap(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        bezelBase: Int,
        bezelLight: Int,
        bezelDark: Int
    ) {
        canvas.drawCircle(
            cx,
            cy,
            radius * 0.054f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bezelDark }
        )
        canvas.drawCircle(
            cx,
            cy,
            radius * 0.042f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx - radius * 0.014f,
                    cy - radius * 0.014f,
                    radius * 0.052f,
                    intArrayOf(bezelLight, bezelBase, bezelDark),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawCircle(
            cx,
            cy,
            radius * 0.017f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CRIMSON }
        )
    }

    private fun drawMinuteHand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        angleDeg: Float,
        nightstandLume: Boolean = false
    ) {
        val tipLength = radius * 0.80f
        val tailLength = radius * 0.14f
        val baseHalf = radius * 0.017f
        val tailHalf = radius * 0.011f

        val handPath = Path().apply {
            moveTo(-tailLength, -tailHalf)
            lineTo(0f, -baseHalf)
            lineTo(tipLength, 0f)
            lineTo(0f, baseHalf)
            lineTo(-tailLength, tailHalf)
            close()
        }

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)

        if (nightstandLume) {
            canvas.drawPath(
                handPath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = radius * 0.030f
                    color = COLOR_LUME_HALO
                }
            )
            canvas.drawPath(handPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_LUME_MID })
            canvas.drawLine(
                radius * 0.05f, 0f, tipLength * 0.90f, 0f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = maxOf(1.5f, baseHalf * 0.56f)
                    strokeCap = Paint.Cap.ROUND
                    color = COLOR_LUME_CORE
                }
            )
            canvas.restore()
            return
        }

        // Subtle crisp drop shadow
        canvas.save()
        canvas.translate(radius * 0.008f, radius * 0.010f)
        canvas.drawPath(handPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44000000 })
        canvas.restore()

        // Classic slim charcoal-slate blade
        canvas.drawPath(
            handPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1E293B.toInt()
            }
        )

        // Delicate hairline bevel edge for definition on dark & artwork backgrounds
        canvas.drawPath(
            handPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = radius * 0.0045f
                color = 0xAAE2E8F0.toInt()
            }
        )

        canvas.restore()
    }

    private fun drawSecondHand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        angleDeg: Float,
        nightstandLume: Boolean = false
    ) {
        val tipLength = radius * 0.86f
        val tailLength = radius * 0.20f
        val counterCx = -tailLength * 0.62f
        val counterR = radius * 0.022f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)

        if (nightstandLume) {
            canvas.drawLine(
                -tailLength, 0f, tipLength, 0f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = radius * 0.020f
                    strokeCap = Paint.Cap.ROUND
                    color = COLOR_LUME_HALO
                }
            )
            canvas.drawLine(
                -tailLength, 0f, tipLength, 0f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = radius * 0.0065f
                    strokeCap = Paint.Cap.ROUND
                    color = COLOR_LUME_MID
                }
            )
            canvas.drawCircle(
                tipLength * 0.88f, 0f, radius * 0.015f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_LUME_CORE }
            )
            canvas.restore()
            return
        }

        // Delicate shadow beneath the sweeping needle
        canvas.save()
        canvas.translate(radius * 0.006f, radius * 0.008f)
        canvas.drawLine(
            -tailLength,
            0f,
            tipLength,
            0f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = radius * 0.007f
                strokeCap = Paint.Cap.ROUND
                color = 0x38000000
            }
        )
        canvas.restore()

        // Classic ultra-fine sweeping crimson needle
        canvas.drawLine(
            -tailLength,
            0f,
            tipLength,
            0f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = radius * 0.0065f
                strokeCap = Paint.Cap.ROUND
                color = COLOR_CRIMSON
            }
        )

        // Refined hollow counterweight ring
        canvas.drawCircle(
            counterCx,
            0f,
            counterR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = radius * 0.006f
                color = COLOR_CRIMSON
            }
        )

        // Subtle balanced needle tip accent
        canvas.drawCircle(
            tipLength * 0.88f,
            0f,
            radius * 0.0075f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CRIMSON }
        )

        canvas.restore()
    }

    internal fun minuteAngleDegrees(
        epochMillis: Long,
        timeZone: TimeZone,
        isReverse: Boolean
    ): Float {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val m = cal.get(Calendar.MINUTE)
        val s = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
        val sweep = (m + s / 60f) * 6f
        return (if (isReverse) -sweep else sweep) - 90f
    }

    internal fun secondAngleDegrees(
        epochMillis: Long,
        timeZone: TimeZone,
        isReverse: Boolean
    ): Float {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val s = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
        val sweep = s * 6f
        return (if (isReverse) -sweep else sweep) - 90f
    }

    internal fun handAngleDegrees(
        epochMillis: Long,
        timeZone: TimeZone,
        is12Hour: Boolean,
        isReverse: Boolean
    ): Float {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        val s = cal.get(Calendar.SECOND)
        return if (is12Hour) {
            val h12 = (h24 % 12) + (m / 60f) + (s / 3600f)
            val sweep = h12 * 30f
            (if (isReverse) -sweep else sweep) - 90f
        } else {
            val h = h24 + (m / 60f) + (s / 3600f)
            val sweep = h * 15f
            (if (isReverse) -sweep else sweep) + 90f
        }
    }

    private fun formatDigitalForMode(
        epochMillis: Long,
        timeZone: TimeZone,
        is12Hour: Boolean,
        usePersianDigits: Boolean
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        val raw = if (is12Hour) {
            val h12 = if (h24 % 12 == 0) 12 else h24 % 12
            val suffix = if (h24 < 12) "AM" else "PM"
            "${h12.toString().padStart(2, '0')}:$m $suffix"
        } else {
            "${h24.toString().padStart(2, '0')}:$m"
        }
        return PersianCalendarUtil.localizeDigits(raw, usePersianDigits)
    }

    private fun blendToward(base: Int, target: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        val r = (Color.red(base) + (Color.red(target) - Color.red(base)) * f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(base) + (Color.green(target) - Color.green(base)) * f).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(base) + (Color.blue(target) - Color.blue(base)) * f).roundToInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }

    private fun adjustBrightness(color: Int, factor: Float): Int {
        val a = Color.alpha(color)
        val r = (Color.red(color) * factor).roundToInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).roundToInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }
}
