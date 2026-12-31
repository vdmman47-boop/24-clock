package com.example.ui.clock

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
import com.example.model.ClockPreferences
import com.example.util.ForexMarketUtil
import com.example.util.PersianCalendarUtil
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * High-detail procedural retro stainless-steel digital LCD watch dial
 * inspired by the iconic octagonal vintage chrome quartz watch:
 * - Faceted brushed stainless-steel octagonal case with 3 sculpted side pushers & lug stubs
 * - Glossy jet-black acrylic faceplate with silver outer pinstripe & steel-blue inner border
 * - Vintage crisp gold/silver/crimson technical legend, blue "WATER RESIST" banner & crimson "WR" shield
 * - Recessed olive-silver TN LCD window with real beveled 7-segment digits, faint unlit ghost segments,
 *   smaller bottom-aligned seconds, live hourly-chime wave bars, bell icon, AM/PM/24H indicator,
 *   weekday & date readout (Persian or Latin!)
 * - Optional slim live market-session status strip & active world timezone beads along lower bezel
 */
internal object RetroLcdDialRenderer {

    private const val COLOR_LCD_INK = 0xFF151914.toInt()
    private const val COLOR_LCD_GHOST = 0x161E2419
    private const val COLOR_BLUE_STRIPE = 0xFF166387.toInt()
    private const val COLOR_BLUE_BANNER = 0xFF145B7D.toInt()
    private const val COLOR_GOLD = 0xFFC59E36.toInt()
    private const val COLOR_CRIMSON_BAR = 0xFF8C1C32.toInt()
    private const val COLOR_CRIMSON_WR = 0xFFA31D32.toInt()
    private const val COLOR_PLATE_BLACK = 0xFF06080C.toInt()

    // Segment bitmask order: A(top), B(top-right), C(bottom-right), D(bottom), E(bottom-left), F(top-left), G(middle)
    private val DigitMasks = intArrayOf(
        0b1111110, // 0
        0b0110000, // 1
        0b1101101, // 2
        0b1111001, // 3
        0b0110011, // 4
        0b1011011, // 5
        0b1011111, // 6
        0b1110000, // 7
        0b1111111, // 8
        0b1111011  // 9
    )

    // 14/7-segment simplified LCD letter masks for crisp retro weekday abbreviations
    private val TwoCharDays = mapOf(
        Calendar.SUNDAY to "SU",
        Calendar.MONDAY to "MO",
        Calendar.TUESDAY to "TU",
        Calendar.WEDNESDAY to "WE",
        Calendar.THURSDAY to "TH",
        Calendar.FRIDAY to "FR",
        Calendar.SATURDAY to "SA"
    )

    private val PersianDayShort = mapOf(
        Calendar.SATURDAY to "شنبه",
        Calendar.SUNDAY to "۱شنبه",
        Calendar.MONDAY to "۲شنبه",
        Calendar.TUESDAY to "۳شنبه",
        Calendar.WEDNESDAY to "۴شنبه",
        Calendar.THURSDAY to "۵شنبه",
        Calendar.FRIDAY to "جمعه"
    )

    fun drawDial(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerRadius: Float,
        epochMillis: Long,
        prefs: ClockPreferences,
        typeface: Typeface,
        includeDateBanner: Boolean,
        showSecondHand: Boolean,
        elBacklight: Float = 0f,
        nightstandLume: Boolean = false
    ) {
        val r = outerRadius
        val effectiveEl = if (nightstandLume) {
            maxOf(0.42f, elBacklight.coerceIn(0f, 1f))
        } else {
            elBacklight.coerceIn(0f, 1f)
        }
        val rawBezel = prefs.bezelColorArgb.toInt()
        val steelBase = if (nightstandLume) {
            0xFF222A2A.toInt()
        } else if (prefs.bezelColorArgb == ClockPreferences.DEFAULT_BEZEL_COLOR) {
            0xFFC4CCD4.toInt()
        } else {
            blendColor(rawBezel, 0xFFC8CFD6.toInt(), 0.35f)
        }
        val steelBright = if (nightstandLume) 0xFF344040.toInt() else blendColor(steelBase, Color.WHITE, 0.62f)
        val steelMid = if (nightstandLume) 0xFF192020.toInt() else blendColor(steelBase, 0xFF8C97A4.toInt(), 0.25f)
        val steelDark = if (nightstandLume) 0xFF0C1111.toInt() else blendColor(steelBase, 0xFF47505A.toInt(), 0.56f)

        // 1. Subtle studio drop shadow behind the octagonal watch case
        canvas.drawCircle(
            cx,
            cy + r * 0.03f,
            r * 0.98f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx,
                    cy + r * 0.03f,
                    r * 0.98f,
                    intArrayOf(0x66000000, 0x26000000, 0x00000000),
                    floatArrayOf(0.72f, 0.90f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // 2. Integrated brushed stainless-steel top & bottom lug link stubs
        drawSteelLugs(canvas, cx, cy, r, steelBright, steelBase, steelDark)

        // 3. Three iconic cylindrical stainless-steel side pushers
        drawSidePushers(canvas, cx, cy, r, steelBright, steelBase, steelDark)

        // 4. Sculpted octagonal stainless-steel case body
        val caseW = r * 0.90f
        val caseH = r * 0.80f
        val caseChamfer = r * 0.24f
        val casePath = createOctagonPath(cx, cy, caseW, caseH, caseChamfer, r * 0.09f)

        // Case bevel shadow base
        canvas.drawPath(
            casePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx - caseW, cy - caseH, cx + caseW, cy + caseH,
                    intArrayOf(steelBright, steelMid, steelDark, steelBright, steelDark),
                    floatArrayOf(0f, 0.28f, 0.55f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Inner raised brushed steel bezel terrace
        val innerTerrace = createOctagonPath(cx, cy, caseW * 0.935f, caseH * 0.925f, caseChamfer * 0.92f, r * 0.085f)
        canvas.drawPath(
            innerTerrace,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx, cy - caseH * 0.9f, cx, cy + caseH * 0.9f,
                    intArrayOf(steelBright, steelBase, steelMid, steelBright),
                    floatArrayOf(0f, 0.42f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Micro-brushed horizontal stainless-steel grain clipped to the bezel terrace
        canvas.save()
        canvas.clipPath(innerTerrace)
        val brushLight = Paint().apply {
            strokeWidth = maxOf(1f, r * 0.0028f)
            color = 0x1AFFFFFF
        }
        val brushDark = Paint().apply {
            strokeWidth = maxOf(1f, r * 0.0028f)
            color = 0x151D242C
        }
        val brushStep = maxOf(2f, r * 0.0115f)
        var by = cy - caseH * 0.95f
        var bIdx = 0
        while (by <= cy + caseH * 0.95f) {
            canvas.drawLine(cx - caseW, by, cx + caseW, by, if (bIdx % 2 == 0) brushLight else brushDark)
            by += brushStep
            bIdx++
        }
        canvas.restore()
        canvas.drawPath(
            innerTerrace,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = r * 0.008f
                shader = LinearGradient(
                    cx - caseW, cy - caseH, cx + caseW, cy + caseH,
                    intArrayOf(0xCCFFFFFF.toInt(), 0x44FFFFFF, 0x55202830, 0xAAFFFFFF.toInt()),
                    floatArrayOf(0f, 0.35f, 0.70f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Fine dark recessed gasket line hugging the black acrylic crystal
        val plateW = caseW * 0.855f
        val plateH = caseH * 0.835f
        val plateChamfer = caseChamfer * 0.80f
        val platePath = createOctagonPath(cx, cy, plateW, plateH, plateChamfer, r * 0.08f)
        canvas.drawPath(
            platePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = r * 0.022f
                color = 0xFF282E36.toInt()
            }
        )

        // 5. Glossy jet-black acrylic faceplate clipped to rounded octagon
        canvas.save()
        canvas.clipPath(platePath)
        canvas.drawPath(
            platePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx - plateW, cy - plateH, cx + plateW, cy + plateH,
                    intArrayOf(0xFF141820.toInt(), COLOR_PLATE_BLACK, 0xFF0A0D12.toInt()),
                    floatArrayOf(0f, 0.50f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Outer hairline silver pinstripe frame
        val silverFrame = createOctagonPath(cx, cy, plateW * 0.945f, plateH * 0.935f, plateChamfer * 0.88f, r * 0.072f)
        canvas.drawPath(
            silverFrame,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = r * 0.006f
                color = 0xB8DDE4EC.toInt()
            }
        )

        // Iconic retro metallic steel-blue inner pinstripe frame
        val blueFrame = createOctagonPath(cx, cy, plateW * 0.905f, plateH * 0.888f, plateChamfer * 0.82f, r * 0.068f)
        canvas.drawPath(
            blueFrame,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = r * 0.015f
                color = COLOR_BLUE_STRIPE
            }
        )

        // 6. Crisp technical vintage graphics above the LCD window
        val lcdW = plateW * 1.48f
        val lcdH = plateH * 0.78f
        val lcdTop = cy - lcdH * 0.45f
        val lcdBottom = lcdTop + lcdH
        val lcdRect = RectF(cx - lcdW / 2f, lcdTop, cx + lcdW / 2f, lcdBottom)

        drawTopLegendGraphics(canvas, cx, plateW, lcdTop, plateH, r, typeface)

        // 7. Recessed vintage olive-silver TN LCD screen window (with glowing EL backlight)
        drawLcdWindow(canvas, lcdRect, r, effectiveEl, nightstandLume)

        // 8. Live time, status icons, weekday, date & beveled 7-segment LCD digits
        val localTz = TimeZone.getDefault()
        val cal = Calendar.getInstance(localTz).apply { timeInMillis = epochMillis }
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)
        val dow = cal.get(Calendar.DAY_OF_WEEK)

        val displayHour = if (prefs.is12HourMode) {
            val h12 = h24 % 12
            if (h12 == 0) 12 else h12
        } else h24

        drawLcdContent(
            canvas = canvas,
            lcdRect = lcdRect,
            epochMillis = epochMillis,
            displayHour = displayHour,
            h24 = h24,
            minute = minute,
            second = second,
            dayOfWeek = dow,
            gregorianDay = cal.get(Calendar.DAY_OF_MONTH),
            prefs = prefs,
            typeface = typeface,
            includeDateBanner = includeDateBanner,
            showSecondHand = showSecondHand,
            elBacklight = effectiveEl
        )

        // 9. Bottom iconic "WATER RESIST" blue banner + crimson "WR" shield
        drawBottomLegendGraphics(canvas, cx, plateW, lcdBottom, cy + plateH * 0.85f, r, typeface)

        // 10. Optional compact market-session indicator bar & world zone micro-LEDs
        if (prefs.showForexHalos) {
            drawCompactMarketStrip(canvas, cx, lcdBottom + r * 0.036f, lcdW * 0.92f, r, epochMillis, prefs)
        } else {
            val visibleZones = prefs.zones.take(ClockPreferences.MAX_ZONES).filter { it.isVisible }
            if (visibleZones.isNotEmpty()) {
                val dotGap = r * 0.040f
                val startX = cx - (visibleZones.size - 1) * dotGap / 2f
                val dotY = lcdBottom + r * 0.036f
                visibleZones.forEachIndexed { idx, zone ->
                    canvas.drawCircle(
                        startX + idx * dotGap,
                        dotY,
                        r * 0.011f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = zone.colorArgb.toInt() }
                    )
                }
            }
        }

        // 11. Subtle glossy diagonal acrylic crystal reflection
        canvas.drawRect(
            RectF(cx - plateW, cy - plateH, cx + plateW, cy + plateH),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx - plateW * 0.7f, cy - plateH,
                    cx + plateW * 0.3f, cy + plateH * 0.2f,
                    intArrayOf(0x1EFFFFFF, 0x05FFFFFF, 0x00FFFFFF),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        canvas.restore()
    }

    private fun createOctagonPath(
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        chamfer: Float,
        cornerRadius: Float
    ): Path {
        val c = chamfer.coerceAtMost(minOf(halfW, halfH) * 0.55f)
        val raw = Path().apply {
            moveTo(cx - halfW + c, cy - halfH)
            lineTo(cx + halfW - c, cy - halfH)
            lineTo(cx + halfW, cy - halfH + c)
            lineTo(cx + halfW, cy + halfH - c)
            lineTo(cx + halfW - c, cy + halfH)
            lineTo(cx - halfW + c, cy + halfH)
            lineTo(cx - halfW, cy + halfH - c)
            lineTo(cx - halfW, cy - halfH + c)
            close()
        }
        // Subtle corner softening via rounded CornerPathEffect simulated cleanly using quad curves
        val k = (cornerRadius * 0.45f).coerceAtMost(c * 0.35f)
        return if (k <= 0.5f) raw else Path().apply {
            // Top edge -> top-right chamfer
            moveTo(cx - halfW + c + k, cy - halfH)
            lineTo(cx + halfW - c - k, cy - halfH)
            quadTo(cx + halfW - c, cy - halfH, cx + halfW - c + k * 0.7f, cy - halfH + k * 0.7f)
            lineTo(cx + halfW - k * 0.7f, cy - halfH + c - k * 0.7f)
            quadTo(cx + halfW, cy - halfH + c, cx + halfW, cy - halfH + c + k)
            // Right edge -> bottom-right chamfer
            lineTo(cx + halfW, cy + halfH - c - k)
            quadTo(cx + halfW, cy + halfH - c, cx + halfW - k * 0.7f, cy + halfH - c + k * 0.7f)
            lineTo(cx + halfW - c + k * 0.7f, cy + halfH - k * 0.7f)
            quadTo(cx + halfW - c, cy + halfH, cx + halfW - c - k, cy + halfH)
            // Bottom edge -> bottom-left chamfer
            lineTo(cx - halfW + c + k, cy + halfH)
            quadTo(cx - halfW + c, cy + halfH, cx - halfW + c - k * 0.7f, cy + halfH - k * 0.7f)
            lineTo(cx - halfW + k * 0.7f, cy + halfH - c + k * 0.7f)
            quadTo(cx - halfW, cy + halfH - c, cx - halfW, cy + halfH - c - k)
            // Left edge -> top-left chamfer
            lineTo(cx - halfW, cy - halfH + c + k)
            quadTo(cx - halfW, cy - halfH + c, cx - halfW + k * 0.7f, cy - halfH + c - k * 0.7f)
            lineTo(cx - halfW + c - k * 0.7f, cy - halfH + k * 0.7f)
            quadTo(cx - halfW + c, cy - halfH, cx - halfW + c + k, cy - halfH)
            close()
        }
    }

    private fun drawSteelLugs(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        bright: Int,
        base: Int,
        dark: Int
    ) {
        val lugW = r * 0.56f
        val lugTopY = cy - r * 0.94f
        val lugTopEnd = cy - r * 0.76f
        val lugBotStart = cy + r * 0.76f
        val lugBotEnd = cy + r * 0.94f

        val topShader = LinearGradient(
            cx - lugW, 0f, cx + lugW, 0f,
            intArrayOf(dark, base, bright, base, dark),
            floatArrayOf(0f, 0.25f, 0.50f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        val lugPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = topShader }

        val topRect = RectF(cx - lugW, lugTopY, cx + lugW, lugTopEnd)
        val botRect = RectF(cx - lugW, lugBotStart, cx + lugW, lugBotEnd)
        canvas.drawRoundRect(topRect, r * 0.03f, r * 0.03f, lugPaint)
        canvas.drawRoundRect(botRect, r * 0.03f, r * 0.03f, lugPaint)

        // Fine vertical brushed steel grain on integrated top/bottom lug end-links
        val lugGrainLight = Paint().apply {
            strokeWidth = maxOf(1f, r * 0.0025f)
            color = 0x1EFFFFFF
        }
        val lugGrainDark = Paint().apply {
            strokeWidth = maxOf(1f, r * 0.0025f)
            color = 0x1A1E242B
        }
        val gxStep = maxOf(2.5f, r * 0.016f)
        listOf(topRect, botRect).forEach { rect ->
            val clipPath = Path().apply { addRoundRect(rect, r * 0.03f, r * 0.03f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            var gx = rect.left + gxStep * 0.5f
            var gIdx = 0
            while (gx < rect.right) {
                canvas.drawLine(gx, rect.top, gx, rect.bottom, if (gIdx % 2 == 0) lugGrainLight else lugGrainDark)
                gx += gxStep
                gIdx++
            }
            canvas.restore()
        }

        // Subtle horizontal crease lines at spring-bar seams with crisp highlight lip
        val seamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = r * 0.012f
            color = 0xAA262D35.toInt()
        }
        val seamHi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = maxOf(1f, r * 0.005f)
            color = 0x66FFFFFF
        }
        canvas.drawLine(cx - lugW * 0.88f, cy - r * 0.80f, cx + lugW * 0.88f, cy - r * 0.80f, seamPaint)
        canvas.drawLine(cx - lugW * 0.88f, cy - r * 0.812f, cx + lugW * 0.88f, cy - r * 0.812f, seamHi)
        canvas.drawLine(cx - lugW * 0.88f, cy + r * 0.80f, cx + lugW * 0.88f, cy + r * 0.80f, seamPaint)
        canvas.drawLine(cx - lugW * 0.88f, cy + r * 0.812f, cx + lugW * 0.88f, cy + r * 0.812f, seamHi)
    }

    private fun drawSidePushers(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        bright: Int,
        base: Int,
        dark: Int
    ) {
        val pusherShader = LinearGradient(
            0f, -r * 0.08f, 0f, r * 0.08f,
            intArrayOf(bright, base, dark),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )

        fun drawPusher(leftSide: Boolean, yOffset: Float) {
            val py = cy + yOffset
            val sign = if (leftSide) -1f else 1f
            val baseX = cx + sign * r * 0.88f
            val tipX = cx + sign * r * 0.965f
            val stemH = r * 0.050f
            val capH = r * 0.068f

            canvas.save()
            canvas.translate(0f, py)
            // Recessed collar
            canvas.drawRoundRect(
                RectF(minOf(baseX, baseX + sign * r * 0.035f), -stemH, maxOf(baseX, baseX + sign * r * 0.035f), stemH),
                r * 0.015f, r * 0.015f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dark }
            )
            // Chrome button cap
            val capRect = if (leftSide) {
                RectF(tipX, -capH, baseX + sign * r * 0.025f, capH)
            } else {
                RectF(baseX + sign * r * 0.025f, -capH, tipX, capH)
            }
            canvas.drawRoundRect(
                capRect,
                r * 0.024f, r * 0.024f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = pusherShader }
            )
            // Fine machined knurl grip grooves on the side pusher cap
            val knurlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = maxOf(1f, r * 0.0045f)
                color = 0x44262C34
            }
            val knurlHi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = maxOf(1f, r * 0.003f)
                color = 0x55FFFFFF
            }
            val kxStart = capRect.left + capRect.width() * 0.25f
            val kxEnd = capRect.right - capRect.width() * 0.20f
            if (kxEnd > kxStart) {
                for (k in 0..2) {
                    val ky = -capH * 0.50f + k * capH * 0.50f
                    canvas.drawLine(kxStart, ky, kxEnd, ky, knurlPaint)
                    canvas.drawLine(kxStart, ky - maxOf(1f, r * 0.004f), kxEnd, ky - maxOf(1f, r * 0.004f), knurlHi)
                }
            }
            canvas.restore()
        }

        drawPusher(leftSide = true, yOffset = -r * 0.25f)
        drawPusher(leftSide = true, yOffset = r * 0.25f)
        drawPusher(leftSide = false, yOffset = r * 0.25f)
    }

    private fun drawTopLegendGraphics(
        canvas: Canvas,
        cx: Float,
        plateW: Float,
        lcdTop: Float,
        plateH: Float,
        r: Float,
        typeface: Typeface
    ) {
        val row1Y = lcdTop - plateH * 0.245f
        val leftX = cx - plateW * 0.72f
        val rightX = cx + plateW * 0.73f

        // Left bold silver-white brand wordmark ("SAAT 24")
        canvas.drawText(
            "SAAT 24",
            leftX,
            row1Y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textAlign = Paint.Align.LEFT
                isFakeBoldText = true
                textSize = r * 0.088f
                letterSpacing = 0.06f
                color = 0xFFE6ECF2.toInt()
            }
        )

        // Right warm gold "ALARM CHRONO"
        canvas.drawText(
            "ALARM CHRONO",
            rightX,
            row1Y - r * 0.004f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textAlign = Paint.Align.RIGHT
                isFakeBoldText = true
                textSize = r * 0.062f
                letterSpacing = 0.03f
                color = COLOR_GOLD
            }
        )

        // Subtle function row with tiny crimson marker bars
        val funcY1 = lcdTop - plateH * 0.132f
        val funcY2 = lcdTop - plateH * 0.060f
        val barW = r * 0.050f
        val barH = r * 0.022f
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CRIMSON_BAR }
        val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.LEFT
            textSize = r * 0.036f
            letterSpacing = 0.02f
            color = 0xFFD8E0E8.toInt()
        }

        // Left legend bars + labels
        canvas.drawRect(RectF(leftX, funcY1 - barH * 0.85f, leftX + barW, funcY1 + barH * 0.15f), barPaint)
        canvas.drawText("LIGHT/LAP·RESET", leftX + barW + r * 0.020f, funcY1, legendPaint)

        canvas.drawRect(RectF(leftX, funcY2 - barH * 0.85f, leftX + barW, funcY2 + barH * 0.15f), barPaint)
        canvas.drawText("MODE", leftX + barW + r * 0.020f, funcY2, legendPaint)

        // Right "Lithium" + "START·STOP/12·24H" + crimson bar
        canvas.drawText(
            "Lithium",
            rightX - r * 0.08f,
            funcY1,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textAlign = Paint.Align.RIGHT
                textSize = r * 0.052f
                color = COLOR_GOLD
            }
        )
        canvas.drawRect(RectF(rightX - barW, funcY2 - barH * 0.85f, rightX, funcY2 + barH * 0.15f), barPaint)
        canvas.drawText(
            "START·STOP/12·24H",
            rightX - barW - r * 0.018f,
            funcY2,
            Paint(legendPaint).apply { textAlign = Paint.Align.RIGHT }
        )
    }

    private fun drawLcdWindow(
        canvas: Canvas,
        rect: RectF,
        r: Float,
        elBacklight: Float = 0f,
        nightstandLume: Boolean = false
    ) {
        val corner = r * 0.048f

        // Soft emerald-cyan EL backlight glow spilling slightly around the recessed LCD bezel
        if (elBacklight > 0.01f) {
            val glowAlpha = (elBacklight * (if (nightstandLume) 120 else 155)).roundToInt().coerceIn(0, 200)
            canvas.drawRoundRect(
                RectF(rect.left - r * 0.045f, rect.top - r * 0.045f, rect.right + r * 0.045f, rect.bottom + r * 0.045f),
                corner + r * 0.04f,
                corner + r * 0.04f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.centerX(), rect.centerY(),
                        maxOf(rect.width(), rect.height()) * 0.78f,
                        intArrayOf(
                            Color.argb(glowAlpha, 48, 240, 208),
                            Color.argb(glowAlpha / 3, 24, 180, 165),
                            0x00000000
                        ),
                        floatArrayOf(0.45f, 0.78f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
        }

        // Crisp double-step silver & dark bevel framing the recessed LCD cutout
        canvas.drawRoundRect(
            RectF(rect.left - r * 0.018f, rect.top - r * 0.018f, rect.right + r * 0.018f, rect.bottom + r * 0.018f),
            corner + r * 0.016f,
            corner + r * 0.016f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = r * 0.012f
                color = 0xFF1F242B.toInt()
            }
        )
        canvas.drawRoundRect(
            RectF(rect.left - r * 0.011f, rect.top - r * 0.011f, rect.right + r * 0.011f, rect.bottom + r * 0.011f),
            corner + r * 0.010f,
            corner + r * 0.010f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = r * 0.008f
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(
                        blendColor(0xFFF2F6FA.toInt(), 0xFF7AFEE8.toInt(), elBacklight * 0.55f),
                        blendColor(0xFF9BA5AF.toInt(), 0xFF2CC8B4.toInt(), elBacklight * 0.55f),
                        blendColor(0xFFFFFFFF.toInt(), 0xFF8CFFEE.toInt(), elBacklight * 0.55f)
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Classic olive-silver reflective TN LCD backplane smoothly blending into glowing cyan-emerald EL panel
        val lcdPath = Path().apply { addRoundRect(rect, corner, corner, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(lcdPath)
        val elBase0 = if (nightstandLume) 0xFF0A322C.toInt() else 0xFF26B8A8.toInt()
        val elBase1 = if (nightstandLume) 0xFF124D43.toInt() else 0xFF56F0DA.toInt()
        val elBase2 = if (nightstandLume) 0xFF0E4239.toInt() else 0xFF34D2BE.toInt()
        val elBase3 = if (nightstandLume) 0xFF072621.toInt() else 0xFF1CA89B.toInt()
        val mix = if (nightstandLume) (0.76f + elBacklight * 0.24f).coerceIn(0f, 1f) else elBacklight
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(
                        blendColor(0xFFB3BBA1.toInt(), elBase0, mix),
                        blendColor(0xFFC9D0B9.toInt(), elBase1, mix),
                        blendColor(0xFFB8C0A6.toInt(), elBase2, mix),
                        blendColor(0xFFA6AE93.toInt(), elBase3, mix)
                    ),
                    floatArrayOf(0f, 0.38f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Luminous EL center phosphor bloom when illuminated
        if (elBacklight > 0.01f) {
            val bloomA = (elBacklight * (if (nightstandLume) 95 else 135)).roundToInt().coerceIn(0, 180)
            canvas.drawRect(
                rect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.centerX(), rect.centerY(),
                        rect.width() * 0.62f,
                        intArrayOf(
                            Color.argb(bloomA, 130, 255, 232),
                            Color.argb(bloomA / 2, 42, 218, 196),
                            0x00000000
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
        }

        // Subtle satin horizontal polarizer micro-texture
        val grainStep = maxOf(2f, rect.height() * 0.022f)
        val grainPaint = Paint().apply {
            strokeWidth = 1f
            color = 0x0A1C2217
        }
        var gy = rect.top + grainStep
        while (gy < rect.bottom) {
            canvas.drawLine(rect.left, gy, rect.right, gy, grainPaint)
            gy += grainStep
        }

        // Faint horizontal LCD layout hairline separating top calendar row from main time readout
        canvas.drawLine(
            rect.left + rect.width() * 0.255f,
            rect.top + rect.height() * 0.34f,
            rect.right - rect.width() * 0.055f,
            rect.top + rect.height() * 0.34f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = maxOf(1f, rect.height() * 0.008f)
                color = 0x22161D14
            }
        )

        // Soft recessed bezel drop shadow cast from top/left/right edges onto the LCD plane
        canvas.drawRect(
            RectF(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.16f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, rect.top, 0f, rect.top + rect.height() * 0.16f,
                    intArrayOf(0x5210150E, 0x1810150E, 0x0010150E),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawRect(
            RectF(rect.left, rect.top, rect.left + rect.width() * 0.05f, rect.bottom),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, 0f, rect.left + rect.width() * 0.05f, 0f,
                    intArrayOf(0x3E10150E, 0x0010150E),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawRect(
            RectF(rect.right - rect.width() * 0.05f, rect.top, rect.right, rect.bottom),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.right, 0f, rect.right - rect.width() * 0.05f, 0f,
                    intArrayOf(0x3610150E, 0x0010150E),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Subtle lower-edge glass bounce sheen
        canvas.drawRect(
            RectF(rect.left, rect.bottom - rect.height() * 0.06f, rect.right, rect.bottom),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, rect.bottom - rect.height() * 0.06f, 0f, rect.bottom,
                    intArrayOf(0x00FFFFFF, 0x24FFFFFF),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Soft diagonal polarizer glass glint
        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.left + rect.width() * 0.65f, rect.bottom * 0.92f,
                    intArrayOf(0x16FFFFFF, 0x06FFFFFF, 0x00FFFFFF),
                    floatArrayOf(0f, 0.38f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.restore()
    }

    private fun drawLcdContent(
        canvas: Canvas,
        lcdRect: RectF,
        epochMillis: Long,
        displayHour: Int,
        h24: Int,
        minute: Int,
        second: Int,
        dayOfWeek: Int,
        gregorianDay: Int,
        prefs: ClockPreferences,
        typeface: Typeface,
        includeDateBanner: Boolean,
        showSecondHand: Boolean,
        elBacklight: Float = 0f
    ) {
        val w = lcdRect.width()
        val h = lcdRect.height()
        val padX = w * 0.055f
        val activeInk = if (elBacklight > 0.05f) {
            blendColor(COLOR_LCD_INK, 0xFF041412.toInt(), elBacklight)
        } else {
            COLOR_LCD_INK
        }

        // 1. Top status icon row (Chime wave icon, Alarm bell, Weekday, Day of Month)
        val iconY = lcdRect.top + h * 0.19f
        val chimeColor = if (prefs.hourlyChimeEnabled) activeInk else COLOR_LCD_GHOST
        val bellColor = if (prefs.marketAlertsEnabled) activeInk else COLOR_LCD_GHOST

        drawHourlyChimeIcon(canvas, lcdRect.left + padX + w * 0.045f, iconY, h * 0.13f, chimeColor)
        drawAlarmBellIcon(canvas, lcdRect.left + padX + w * 0.145f, iconY, h * 0.13f, bellColor)

        // Left-side AM / PM / 24H indicator directly under chime icon
        val modeTag = if (prefs.is12HourMode) {
            if (h24 < 12) "AM" else "PM"
        } else {
            "24H"
        }
        val modeShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.LEFT
            isFakeBoldText = true
            textSize = h * 0.155f
            color = 0x2910160E
        }
        val modeOffsetX = maxOf(1f, h * 0.012f)
        val modeOffsetY = maxOf(1f, h * 0.010f)
        canvas.drawText(
            modeTag,
            lcdRect.left + padX + w * 0.008f + modeOffsetX,
            lcdRect.top + h * 0.405f + modeOffsetY,
            modeShadowPaint
        )
        canvas.drawText(
            modeTag,
            lcdRect.left + padX + w * 0.008f,
            lcdRect.top + h * 0.405f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textAlign = Paint.Align.LEFT
                isFakeBoldText = true
                textSize = h * 0.155f
                color = COLOR_LCD_INK
            }
        )

        // Center-top weekday & right-top date day number
        val dayNumber = if (prefs.showPersianDigits) {
            PersianCalendarUtil.toPersianDate(epochMillis).day
        } else {
            gregorianDay
        }
        val dayLabel = if (prefs.showPersianDigits) {
            PersianDayShort[dayOfWeek] ?: ""
        } else {
            TwoCharDays[dayOfWeek] ?: "SU"
        }

        val dayTextSize = h * (if (prefs.showPersianDigits) 0.175f else 0.23f)
        val daySpacing = if (prefs.showPersianDigits) 0f else 0.08f
        canvas.drawText(
            dayLabel,
            lcdRect.left + w * 0.43f + modeOffsetX,
            lcdRect.top + h * 0.275f + modeOffsetY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
                textSize = dayTextSize
                letterSpacing = daySpacing
                color = 0x2910160E
            }
        )
        canvas.drawText(
            dayLabel,
            lcdRect.left + w * 0.43f,
            lcdRect.top + h * 0.275f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
                textSize = dayTextSize
                letterSpacing = daySpacing
                color = COLOR_LCD_INK
            }
        )

        // Right-top day number using true 7-segment LCD digits (or Persian glyphs)
        val dStr = dayNumber.toString().padStart(2, '0')
        if (prefs.showPersianDigits) {
            canvas.drawText(
                PersianCalendarUtil.localizeDigits(dayNumber.toString(), true),
                lcdRect.right - padX,
                lcdRect.top + h * 0.285f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.typeface = typeface
                    textAlign = Paint.Align.RIGHT
                    isFakeBoldText = true
                    textSize = h * 0.23f
                    color = COLOR_LCD_INK
                }
            )
        } else {
            val sdW = w * 0.072f
            val sdH = h * 0.21f
            val sdTop = lcdRect.top + h * 0.095f
            val sdGap = w * 0.016f
            drawSevenSegDigit(canvas, lcdRect.right - padX - sdW * 2 - sdGap, sdTop, sdW, sdH, dStr[0].digitToInt(), true, elBacklight)
            drawSevenSegDigit(canvas, lcdRect.right - padX - sdW, sdTop, sdW, sdH, dStr[1].digitToInt(), true, elBacklight)
        }

        // 2. Main digital time display: HH:MM (large) + SS (smaller, bottom-aligned)
        val hhStr = displayHour.toString().padStart(2, '0')
        val mmStr = minute.toString().padStart(2, '0')
        val ssStr = second.toString().padStart(2, '0')

        if (prefs.showPersianDigits) {
            val mainText = PersianCalendarUtil.localizeDigits(
                "${if (displayHour < 10 && prefs.is12HourMode) " $displayHour" else hhStr}:$mmStr",
                true
            )
            val secText = PersianCalendarUtil.localizeDigits(ssStr, true)
            val baseY = lcdRect.bottom - h * 0.14f
            val pOffX = maxOf(1f, h * 0.015f)
            val pOffY = maxOf(1f, h * 0.013f)
            canvas.drawText(
                mainText,
                lcdRect.left + w * 0.42f + pOffX,
                baseY + pOffY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                    isFakeBoldText = true
                    textSize = h * 0.56f
                    color = 0x2B10160E
                }
            )
            canvas.drawText(
                mainText,
                lcdRect.left + w * 0.42f,
                baseY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                    isFakeBoldText = true
                    textSize = h * 0.56f
                    color = COLOR_LCD_INK
                }
            )
            if (showSecondHand) {
                canvas.drawText(
                    secText,
                    lcdRect.right - padX + pOffX,
                    baseY + pOffY,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.typeface = typeface
                        textAlign = Paint.Align.RIGHT
                        isFakeBoldText = true
                        textSize = h * 0.36f
                        color = 0x2B10160E
                    }
                )
                canvas.drawText(
                    secText,
                    lcdRect.right - padX,
                    baseY,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.typeface = typeface
                        textAlign = Paint.Align.RIGHT
                        isFakeBoldText = true
                        textSize = h * 0.36f
                        color = COLOR_LCD_INK
                    }
                )
            }
        } else {
            val bigW = w * 0.128f
            val bigH = h * 0.485f
            val bigTop = lcdRect.bottom - h * 0.115f - bigH
            val dGap = w * 0.025f
            val colonW = w * 0.055f

            val xH1 = lcdRect.left + w * 0.072f
            val xH2 = xH1 + bigW + dGap
            val colonX = xH2 + bigW + colonW * 0.5f
            val xM1 = xH2 + bigW + colonW
            val xM2 = xM1 + bigW + dGap

            // Leading blank zero in 12h mode (just like real digital LCD " 8:44" or "10:58"!)
            if (prefs.is12HourMode && hhStr[0] == '0') {
                drawSevenSegDigit(canvas, xH1, bigTop, bigW, bigH, null, showGhost = true, elBacklight = elBacklight)
            } else {
                drawSevenSegDigit(canvas, xH1, bigTop, bigW, bigH, hhStr[0].digitToInt(), showGhost = true, elBacklight = elBacklight)
            }
            drawSevenSegDigit(canvas, xH2, bigTop, bigW, bigH, hhStr[1].digitToInt(), showGhost = true, elBacklight = elBacklight)

            // Crisp angled LCD colon squares with polarizer drop shadow
            val colonActive = !showSecondHand || (second % 2 == 0)
            val colonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (colonActive) activeInk else COLOR_LCD_GHOST
            }
            val sq = bigW * 0.22f
            val cShX = bigW * 0.036f
            val cShY = bigH * 0.022f
            if (colonActive) {
                val colonShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2C10160E }
                canvas.drawRect(colonX - sq / 2f + cShX, bigTop + bigH * 0.26f + cShY, colonX + sq / 2f + cShX, bigTop + bigH * 0.26f + sq + cShY, colonShadow)
                canvas.drawRect(colonX - sq / 2f + cShX, bigTop + bigH * 0.64f + cShY, colonX + sq / 2f + cShX, bigTop + bigH * 0.64f + sq + cShY, colonShadow)
            }
            canvas.drawRect(colonX - sq / 2f, bigTop + bigH * 0.26f, colonX + sq / 2f, bigTop + bigH * 0.26f + sq, colonPaint)
            canvas.drawRect(colonX - sq / 2f, bigTop + bigH * 0.64f, colonX + sq / 2f, bigTop + bigH * 0.64f + sq, colonPaint)

            drawSevenSegDigit(canvas, xM1, bigTop, bigW, bigH, mmStr[0].digitToInt(), showGhost = true, elBacklight = elBacklight)
            drawSevenSegDigit(canvas, xM2, bigTop, bigW, bigH, mmStr[1].digitToInt(), showGhost = true, elBacklight = elBacklight)

            // Smaller bottom-aligned seconds digits on the right
            val secW = w * 0.088f
            val secH = h * 0.34f
            val secTop = (bigTop + bigH) - secH
            val sGap = w * 0.019f
            val xS1 = xM2 + bigW + w * 0.036f
            val xS2 = xS1 + secW + sGap

            if (showSecondHand) {
                drawSevenSegDigit(canvas, xS1, secTop, secW, secH, ssStr[0].digitToInt(), showGhost = true, elBacklight = elBacklight)
                drawSevenSegDigit(canvas, xS2, secTop, secW, secH, ssStr[1].digitToInt(), showGhost = true, elBacklight = elBacklight)
            } else {
                drawSevenSegDigit(canvas, xS1, secTop, secW, secH, null, showGhost = true, elBacklight = elBacklight)
                drawSevenSegDigit(canvas, xS2, secTop, secW, secH, null, showGhost = true, elBacklight = elBacklight)
            }
        }
    }

    /**
     * Authentic beveled trapezoidal 7-segment LCD digit with crisp hair-gap separation
     * and faint unlit ghost segments behind the lit strokes for genuine TN glass realism.
     */
    private fun drawSevenSegDigit(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        digit: Int?,
        showGhost: Boolean,
        elBacklight: Float = 0f
    ) {
        val t = width * 0.21f
        val gap = width * 0.045f
        val midY = top + height * 0.5f
        val right = left + width
        val bottom = top + height

        val mask = digit?.let { DigitMasks.getOrNull(it.coerceIn(0, 9)) } ?: 0
        val segPaths = arrayOf(
            // A - top
            Path().apply {
                moveTo(left + gap + t * 0.3f, top)
                lineTo(right - gap - t * 0.3f, top)
                lineTo(right - gap - t * 0.95f, top + t)
                lineTo(left + gap + t * 0.95f, top + t)
                close()
            },
            // B - top right
            Path().apply {
                moveTo(right, top + gap + t * 0.3f)
                lineTo(right, midY - gap - t * 0.15f)
                lineTo(right - t * 0.5f, midY - gap)
                lineTo(right - t, midY - gap - t * 0.4f)
                lineTo(right - t, top + gap + t * 0.95f)
                close()
            },
            // C - bottom right
            Path().apply {
                moveTo(right - t * 0.5f, midY + gap)
                lineTo(right, midY + gap + t * 0.15f)
                lineTo(right, bottom - gap - t * 0.3f)
                lineTo(right - t, bottom - gap - t * 0.95f)
                lineTo(right - t, midY + gap + t * 0.4f)
                close()
            },
            // D - bottom
            Path().apply {
                moveTo(left + gap + t * 0.95f, bottom - t)
                lineTo(right - gap - t * 0.95f, bottom - t)
                lineTo(right - gap - t * 0.3f, bottom)
                lineTo(left + gap + t * 0.3f, bottom)
                close()
            },
            // E - bottom left
            Path().apply {
                moveTo(left + t * 0.5f, midY + gap)
                lineTo(left + t, midY + gap + t * 0.4f)
                lineTo(left + t, bottom - gap - t * 0.95f)
                lineTo(left, bottom - gap - t * 0.3f)
                lineTo(left, midY + gap + t * 0.15f)
                close()
            },
            // F - top left
            Path().apply {
                moveTo(left, top + gap + t * 0.3f)
                lineTo(left + t, top + gap + t * 0.95f)
                lineTo(left + t, midY - gap - t * 0.4f)
                lineTo(left + t * 0.5f, midY - gap)
                lineTo(left, midY - gap - t * 0.15f)
                close()
            },
            // G - center
            Path().apply {
                moveTo(left + t * 0.62f, midY)
                lineTo(left + t * 1.12f, midY - t * 0.48f)
                lineTo(right - t * 1.12f, midY - t * 0.48f)
                lineTo(right - t * 0.62f, midY)
                lineTo(right - t * 1.12f, midY + t * 0.48f)
                lineTo(left + t * 1.12f, midY + t * 0.48f)
                close()
            }
        )

        val onPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (elBacklight > 0.05f) blendColor(COLOR_LCD_INK, 0xFF041412.toInt(), elBacklight) else COLOR_LCD_INK
        }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (elBacklight > 0.05f) 0x22003028 else 0x2C10160E
        }
        val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (elBacklight > 0.05f) 0x1A0B2F28 else COLOR_LCD_GHOST
        }
        val shadowDx = width * 0.036f
        val shadowDy = height * 0.022f

        // Slight classic italic slant (~4°) gives unmistakably authentic vintage digital rhythm
        canvas.save()
        canvas.skew(-0.075f, 0f)
        val skewShift = midY * 0.075f
        canvas.translate(skewShift, 0f)

        // Pass 1: Ghost segments & TN polarizer drop shadows cast onto the silver backplane
        for (i in 0..6) {
            val isOn = (mask and (1 shl (6 - i))) != 0
            if (isOn) {
                canvas.save()
                canvas.translate(shadowDx, shadowDy)
                canvas.drawPath(segPaths[i], shadowPaint)
                canvas.restore()
            } else if (showGhost) {
                canvas.drawPath(segPaths[i], ghostPaint)
            }
        }
        // Pass 2: Crisp dark liquid-crystal segments above the shadow layer
        for (i in 0..6) {
            val isOn = (mask and (1 shl (6 - i))) != 0
            if (isOn) {
                canvas.drawPath(segPaths[i], onPaint)
            }
        }
        canvas.restore()
    }

    private fun drawHourlyChimeIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val isLit = color == COLOR_LCD_INK
        val stroke = maxOf(1f, size * 0.14f)
        if (isLit) {
            val shPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                this.color = 0x2610160E
            }
            for (i in 0..4) {
                val barH = size * (0.30f + i * 0.16f)
                val x = cx - size * 0.55f + i * size * 0.25f + maxOf(1f, size * 0.06f)
                val oval = RectF(x - barH * 0.25f, cy - barH / 2f + maxOf(1f, size * 0.05f), x + barH * 0.25f, cy + barH / 2f + maxOf(1f, size * 0.05f))
                canvas.drawArc(oval, -52f, 104f, false, shPaint)
            }
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            this.color = color
        }
        for (i in 0..4) {
            val barH = size * (0.30f + i * 0.16f)
            val x = cx - size * 0.55f + i * size * 0.25f
            val oval = RectF(x - barH * 0.25f, cy - barH / 2f, x + barH * 0.25f, cy + barH / 2f)
            canvas.drawArc(oval, -52f, 104f, false, paint)
        }
    }

    private fun drawAlarmBellIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val isLit = color == COLOR_LCD_INK
        val stroke = maxOf(1f, size * 0.13f)
        val path = Path().apply {
            moveTo(cx - size * 0.36f, cy + size * 0.32f)
            lineTo(cx - size * 0.24f, cy - size * 0.22f)
            quadTo(cx, cy - size * 0.52f, cx + size * 0.24f, cy - size * 0.22f)
            lineTo(cx + size * 0.36f, cy + size * 0.32f)
            close()
        }
        if (isLit) {
            val offX = maxOf(1f, size * 0.06f)
            val offY = maxOf(1f, size * 0.05f)
            canvas.save()
            canvas.translate(offX, offY)
            canvas.drawPath(
                path,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = stroke
                    strokeJoin = Paint.Join.ROUND
                    this.color = 0x2610160E
                }
            )
            canvas.drawCircle(cx, cy + size * 0.44f, size * 0.09f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0x2610160E })
            canvas.restore()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeJoin = Paint.Join.ROUND
            this.color = color
        }
        canvas.drawPath(path, paint)
        canvas.drawCircle(cx, cy + size * 0.44f, size * 0.09f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun drawBottomLegendGraphics(
        canvas: Canvas,
        cx: Float,
        plateW: Float,
        lcdBottom: Float,
        plateBottom: Float,
        r: Float,
        typeface: Typeface
    ) {
        val rowY = (lcdBottom + plateBottom) * 0.50f + r * 0.022f
        val barH = r * 0.082f

        // Left iconic blue trapezoidal "WATER RESIST" banner
        val bannerLeft = cx - plateW * 0.72f
        val bannerRight = cx + plateW * 0.16f
        val bannerPath = Path().apply {
            moveTo(bannerLeft, rowY - barH * 0.5f)
            lineTo(bannerRight, rowY - barH * 0.5f)
            lineTo(bannerRight, rowY + barH * 0.5f)
            lineTo(bannerLeft + r * 0.032f, rowY + barH * 0.5f)
            close()
        }
        canvas.drawPath(bannerPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BLUE_BANNER })
        val wrBounds = Rect()
        val wrTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            textSize = r * 0.056f
            letterSpacing = 0.06f
            color = COLOR_GOLD
        }
        wrTextPaint.getTextBounds("WATER RESIST", 0, 12, wrBounds)
        canvas.drawText(
            "WATER RESIST",
            (bannerLeft + bannerRight) * 0.51f,
            rowY + wrBounds.height() / 2f - wrBounds.bottom,
            wrTextPaint
        )

        // Right iconic crimson chamfered "WR" shield badge
        val shLeft = cx + plateW * 0.23f
        val shRight = cx + plateW * 0.73f
        val shH = r * 0.105f
        val shCut = r * 0.038f
        val shield = Path().apply {
            moveTo(shLeft, rowY - shH * 0.5f)
            lineTo(shRight, rowY - shH * 0.5f)
            lineTo(shRight, rowY + shH * 0.5f - shCut)
            lineTo(shRight - shCut, rowY + shH * 0.5f)
            lineTo(shLeft + shCut, rowY + shH * 0.5f)
            lineTo(shLeft, rowY + shH * 0.5f - shCut)
            close()
        }
        canvas.drawPath(
            shield,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = r * 0.011f
                strokeJoin = Paint.Join.ROUND
                color = COLOR_CRIMSON_WR
            }
        )
        val wBounds = Rect()
        val wPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            textSkewX = -0.22f
            textSize = r * 0.072f
            color = COLOR_CRIMSON_WR
        }
        wPaint.getTextBounds("WR", 0, 2, wBounds)
        canvas.drawText(
            "WR",
            (shLeft + shRight) * 0.5f,
            rowY + wBounds.height() / 2f - wBounds.bottom,
            wPaint
        )
    }

    private fun drawCompactMarketStrip(
        canvas: Canvas,
        cx: Float,
        y: Float,
        stripWidth: Float,
        r: Float,
        epochMillis: Long,
        prefs: ClockPreferences
    ) {
        val sessions = ForexMarketUtil.getSessionsForZones(epochMillis, prefs.zones)
            .filter { it.drawsHaloToday }
        if (sessions.isEmpty()) return

        val segW = stripWidth / sessions.size
        val h = r * 0.016f
        val startX = cx - stripWidth / 2f
        sessions.forEachIndexed { i, session ->
            val left = startX + i * segW + r * 0.008f
            val right = startX + (i + 1) * segW - r * 0.008f
            val zc = session.colorArgb.toInt()
            val alpha = when (session.state) {
                ForexMarketUtil.SessionState.OPEN_NOW -> 235
                ForexMarketUtil.SessionState.UPCOMING_TODAY -> 145
                else -> 70
            }
            canvas.drawRoundRect(
                RectF(left, y - h / 2f, right, y + h / 2f),
                h / 2f, h / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(alpha, Color.red(zc), Color.green(zc), Color.blue(zc))
                }
            )
        }
    }

    private fun blendColor(base: Int, target: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        val r = (Color.red(base) + (Color.red(target) - Color.red(base)) * f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(base) + (Color.green(target) - Color.green(base)) * f).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(base) + (Color.blue(target) - Color.blue(base)) * f).roundToInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }
}
