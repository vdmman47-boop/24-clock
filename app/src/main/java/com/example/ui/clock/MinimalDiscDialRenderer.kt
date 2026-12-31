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
import android.graphics.SweepGradient
import android.graphics.Typeface
import com.example.model.ClockPreferences
import com.example.util.PersianCalendarUtil
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * High-detail procedural watch dial faithfully inspired by the matte brushed-silver
 * concentric disc watch (Sinobi architectural aesthetic):
 * - Brushed stainless-steel bezel with circular satin sheen and mineral-glass green-cyan inner edge
 * - Three stepped matte porcelain-silver architectural planes separated by crisp beveled drop grooves
 * - Outer track: 60 fine black minute ticks, slender hollow red triangle at 12, hollow red oval rings at 1..11
 * - Middle track: tangential spelled-out hour labels + 120-division precision radial vernier tick ring
 * - Rotating outer ring carrying the signature bold hollow red triangle hour pointer with inner recess shadow
 * - Sculpted concave inner dish with concentric micro-brushing & crisp centered brand mark
 * - Elevated polished-silver second hand with hollow counterweight circle, join collar, layered cast shadow,
 *   sculpted chrome center cap with recessed black pin, and bright crimson-red outer tip
 */
internal object MinimalDiscDialRenderer {

    private const val COLOR_ACCENT_RED = 0xFFE0201A.toInt()
    private const val COLOR_RED_DEEP = 0xFFB01410.toInt()
    private const val COLOR_INK = 0xFF1D2229.toInt()
    private const val COLOR_TICK_DARK = 0xFF232830.toInt()
    private const val COLOR_MUTED_INK = 0xFF3E4652.toInt()

    private const val COLOR_PORCELAIN_HI = 0xFFFAFAFB.toInt()
    private const val COLOR_PORCELAIN_MID = 0xFFF0F2F4.toInt()
    private const val COLOR_PORCELAIN_LO = 0xFFE4E7EB.toInt()

    private val EnglishHourWords = arrayOf(
        "TWELVE", "ONE", "TWO", "THREE", "FOUR", "FIVE",
        "SIX", "SEVEN", "EIGHT", "NINE", "TEN", "ELEVEN"
    )

    private val PersianHourWords = arrayOf(
        "دوازده", "یک", "دو", "سه", "چهار", "پنج",
        "شش", "هفت", "هشت", "نه", "ده", "یازده"
    )

    private const val COLOR_LUME_CORE = 0xFF8CFFC0.toInt()
    private const val COLOR_LUME_MID = 0xFF42E892.toInt()
    private const val COLOR_LUME_HALO = 0x3A45F59A
    private const val COLOR_LUME_DIM_TEXT = 0x9965C892.toInt()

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
        nightstandLume: Boolean = false
    ) {
        val bezelWidth = outerRadius * 0.068f
        val innerRadius = outerRadius - bezelWidth

        // 1. Soft directional studio drop shadow beneath the steel case
        canvas.drawCircle(
            cx + outerRadius * 0.008f,
            cy + outerRadius * 0.028f,
            outerRadius * 1.028f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx + outerRadius * 0.008f,
                    cy + outerRadius * 0.030f,
                    outerRadius * 1.028f,
                    intArrayOf(0x70000000, 0x2A000000, 0x00000000),
                    floatArrayOf(0.84f, 0.94f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // 2. Satin brushed stainless-steel bezel (darkened gunmetal in nightstand lume mode)
        val rawBezel = prefs.bezelColorArgb.toInt()
        val bezelBase = if (nightstandLume) {
            0xFF1A2420.toInt()
        } else if (prefs.bezelColorArgb == ClockPreferences.DEFAULT_BEZEL_COLOR) {
            0xFFC8CDD4.toInt()
        } else {
            blendColor(rawBezel, 0xFFCFD4DA.toInt(), 0.32f)
        }
        val bezelBright = if (nightstandLume) 0xFF283731.toInt() else blendColor(bezelBase, Color.WHITE, 0.56f)
        val bezelMidDark = if (nightstandLume) 0xFF111815.toInt() else blendColor(bezelBase, 0xFF474E58.toInt(), 0.34f)
        val bezelDeep = if (nightstandLume) 0xFF0A0E0C.toInt() else blendColor(bezelBase, 0xFF2B3139.toInt(), 0.52f)

        // Base angled linear brushed gradient
        canvas.drawCircle(
            cx,
            cy,
            outerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx - outerRadius,
                    cy - outerRadius,
                    cx + outerRadius,
                    cy + outerRadius,
                    intArrayOf(bezelBright, bezelBase, bezelMidDark, bezelBright, bezelDeep),
                    floatArrayOf(0f, 0.28f, 0.55f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Subtle anisotropic circular satin sheen (gives authentic machined steel look)
        canvas.drawCircle(
            cx,
            cy,
            outerRadius - bezelWidth * 0.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = bezelWidth * 0.92f
                shader = SweepGradient(
                    cx,
                    cy,
                    intArrayOf(
                        0x26FFFFFF, 0x05000000, 0x22FFFFFF, 0x1A000000,
                        0x28FFFFFF, 0x0A000000, 0x1EFFFFFF, 0x26FFFFFF
                    ),
                    null
                )
            }
        )

        // Outer polished steel chamfer highlight
        canvas.drawCircle(
            cx,
            cy,
            outerRadius - bezelWidth * 0.06f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(1f, outerRadius * 0.004f)
                color = 0x88FFFFFF.toInt()
            }
        )

        // Inner dark steel bezel recess wall
        canvas.drawCircle(
            cx,
            cy,
            innerRadius + bezelWidth * 0.20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = bezelWidth * 0.40f
                color = 0xFF4F5761.toInt()
            }
        )

        // 3. Clipped porcelain-silver dial interior
        canvas.save()
        canvas.clipPath(Path().apply { addCircle(cx, cy, innerRadius, Path.Direction.CW) })

        // Plane A: Outer elevated chapter ring (0.838r .. 1.00r)
        canvas.drawCircle(
            cx,
            cy,
            innerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx - innerRadius * 0.24f,
                    cy - innerRadius * 0.28f,
                    innerRadius * 1.38f,
                    if (nightstandLume) {
                        intArrayOf(0xFF0E1714.toInt(), 0xFF080E0C.toInt(), 0xFF040807.toInt())
                    } else {
                        intArrayOf(COLOR_PORCELAIN_HI, COLOR_PORCELAIN_MID, 0xFFE3E6EA.toInt())
                    },
                    floatArrayOf(0f, 0.58f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Deep inner shadow cast by the vertical bezel wall onto the outer chapter edge
        canvas.drawCircle(
            cx,
            cy,
            innerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.055f
                shader = RadialGradient(
                    cx + innerRadius * 0.06f,
                    cy + innerRadius * 0.07f,
                    innerRadius * 1.02f,
                    intArrayOf(0x00000000, 0x00000000, 0x1E182028, 0x48162228),
                    floatArrayOf(0f, 0.90f, 0.96f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Subtle authentic mineral-glass seafoam/cyan refraction ring right inside bezel edge
        canvas.drawCircle(
            cx,
            cy,
            innerRadius - innerRadius * 0.008f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.015f
                color = 0x3664A8A4
            }
        )

        // Radial step coordinates measured directly from the reference photograph
        val outerDropR = innerRadius * 0.836f
        val vernierOuterR = innerRadius * 0.688f
        val vernierInnerR = innerRadius * 0.618f
        val rotatingRingOuterR = innerRadius * 0.546f
        val innerDishR = innerRadius * 0.368f

        // Plane B: Middle recessed word & vernier ring (0.546r .. 0.836r)
        canvas.drawCircle(
            cx,
            cy,
            outerDropR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx - outerDropR,
                    cy - outerDropR,
                    cx + outerDropR,
                    cy + outerDropR,
                    if (nightstandLume) {
                        intArrayOf(0xFF060B09.toInt(), 0xFF09110E.toInt(), 0xFF0C1512.toInt())
                    } else {
                        intArrayOf(0xFFE7EAEE.toInt(), 0xFFF2F4F6.toInt(), 0xFFF7F8F9.toInt())
                    },
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Crisp bevel drop-edge shadow separating Plane A (outer ring) from Plane B (word track)
        drawBeveledStep(
            canvas = canvas,
            cx = cx,
            cy = cy,
            radius = outerDropR,
            strokeW = innerRadius * 0.013f,
            isOuterCastingIn = true
        )

        // Subtle market halos (harmonized gracefully without cluttering words or red indices)
        if (prefs.showForexHalos) {
            ClockDialRenderer.drawForexHalos(
                canvas = canvas,
                cx = cx,
                cy = cy,
                radius = innerRadius * 0.90f,
                epochMillis = epochMillis,
                prefs = prefs
            )
        }

        // 4. Outer chapter ring ticks, hollow red oval hour circles & slender red 12-o'clock triangle
        drawOuterTrackAndRedIndices(
            canvas = canvas,
            cx = cx,
            cy = cy,
            innerRadius = innerRadius,
            is12Hour = prefs.is12HourMode,
            showMinor = prefs.showMinuteTicks,
            nightstandLume = nightstandLume
        )

        // 5. Middle ring tangential spelled-out hour labels (exact photo style)
        drawTangentialHourLabels(
            canvas = canvas,
            cx = cx,
            cy = cy,
            labelRadius = innerRadius * 0.764f,
            dialRadius = innerRadius,
            typeface = typeface,
            is12Hour = prefs.is12HourMode,
            usePersianDigits = prefs.showPersianDigits,
            nightstandLume = nightstandLume
        )

        // 6. Signature dense 120-division precision radial vernier tick band inside the hour words
        drawVernierTickBand(
            canvas = canvas,
            cx = cx,
            cy = cy,
            outerR = vernierOuterR,
            innerR = vernierInnerR,
            dialRadius = innerRadius,
            is12Hour = prefs.is12HourMode,
            showMinor = prefs.showMinuteTicks,
            nightstandLume = nightstandLume
        )

        // 7. Plane C: Central rotating disc assembly (0.00r .. 0.546r)
        val localTz = TimeZone.getDefault()
        val localHourAngle = ClockDialRenderer.handAngleDegrees(epochMillis, localTz, prefs.is12HourMode, prefs.isReverseHands)

        // Soft cast drop seam between middle track and rotating disc edge
        canvas.drawCircle(
            cx + innerRadius * 0.003f,
            cy + innerRadius * 0.005f,
            rotatingRingOuterR + innerRadius * 0.006f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x261B2028 }
        )

        // Rotating outer matte-silver ring bearing the hollow red triangle hour pointer
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(localHourAngle)

        canvas.drawCircle(
            0f,
            0f,
            rotatingRingOuterR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = SweepGradient(
                    0f,
                    0f,
                    if (nightstandLume) {
                        intArrayOf(
                            0xFF0E1613.toInt(), 0xFF090F0D.toInt(), 0xFF101916.toInt(),
                            0xFF070C0A.toInt(), 0xFF0E1613.toInt()
                        )
                    } else {
                        intArrayOf(
                            0xFFF1F3F5.toInt(), 0xFFE5E8EC.toInt(), 0xFFF4F6F8.toInt(),
                            0xFFDFE3E8.toInt(), 0xFFF1F3F5.toInt()
                        )
                    },
                    null
                )
            }
        )

        // Fine concentric micro-machined grooves across the rotating ring
        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(0.5f, innerRadius * 0.002f)
            color = 0x0C1D2229
        }
        var gr = innerDishR + innerRadius * 0.015f
        while (gr < rotatingRingOuterR - innerRadius * 0.010f) {
            canvas.drawCircle(0f, 0f, gr, groovePaint)
            gr += innerRadius * 0.012f
        }

        // Crisp hairline rim around rotating disc
        canvas.drawCircle(
            0f,
            0f,
            rotatingRingOuterR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.0055f
                color = 0x4A1D2229
            }
        )
        canvas.drawCircle(
            0f,
            0f,
            rotatingRingOuterR - innerRadius * 0.006f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.0035f
                color = 0xB8FFFFFF.toInt()
            }
        )

        // Signature hollow red triangle pointer integrated directly onto the rotating disc (12h mode only)
        if (prefs.is12HourMode) {
            drawIntegratedRedTriangle(
                canvas = canvas,
                tipR = rotatingRingOuterR - innerRadius * 0.020f,
                innerRadius = innerRadius,
                nightstandLume = nightstandLume
            )
        }

        canvas.restore()

        // 8. World timezone pointers (clean smaller filled colored triangles in 12h, sleek needles in 24h)
        val zones = prefs.zones.take(ClockPreferences.MAX_ZONES).filter { it.isVisible }
        zones.forEach { zone ->
            val tz = runCatching { TimeZone.getTimeZone(zone.timeZoneId) }.getOrDefault(localTz)
            val zoneAngle = ClockDialRenderer.handAngleDegrees(epochMillis, tz, prefs.is12HourMode, prefs.isReverseHands)
            if (prefs.is12HourMode) {
                drawWorldZoneTriangle(
                    canvas = canvas,
                    cx = cx,
                    cy = cy,
                    tipR = rotatingRingOuterR - innerRadius * 0.024f,
                    innerRadius = innerRadius,
                    angleDeg = zoneAngle,
                    color = zone.colorArgb.toInt()
                )
            } else {
                drawWorldZoneNeedle(
                    canvas = canvas,
                    cx = cx,
                    cy = cy,
                    radius = innerRadius,
                    angleDeg = zoneAngle,
                    color = zone.colorArgb.toInt()
                )
            }
        }

        // 9. Plane D: Sculpted inner concave dish (0.00r .. 0.368r)
        canvas.drawCircle(
            cx,
            cy,
            innerDishR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx + innerDishR * 0.24f,
                    cy + innerDishR * 0.26f,
                    innerDishR * 1.40f,
                    if (nightstandLume) {
                        intArrayOf(0xFF0A110E.toInt(), 0xFF070C0A.toInt(), 0xFF040706.toInt())
                    } else {
                        intArrayOf(0xFFF6F7F8.toInt(), 0xFFECEEF1.toInt(), 0xFFDCDFE4.toInt())
                    },
                    floatArrayOf(0f, 0.56f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        drawBeveledStep(
            canvas = canvas,
            cx = cx,
            cy = cy,
            radius = innerDishR,
            strokeW = innerRadius * 0.011f,
            isOuterCastingIn = true
        )
        // Subtle circular brushed texture inside concave dish
        var dr = innerRadius * 0.075f
        while (dr < innerDishR - innerRadius * 0.012f) {
            canvas.drawCircle(cx, cy, dr, groovePaint)
            dr += innerRadius * 0.013f
        }

        // 10. Crisp minimalist brand mark above center + optional subtle Persian date below center
        drawCenterSignature(
            canvas = canvas,
            cx = cx,
            cy = cy,
            innerDishR = innerDishR,
            innerRadius = innerRadius,
            typeface = typeface,
            epochMillis = epochMillis,
            usePersianDigits = prefs.showPersianDigits,
            includeDateBanner = includeDateBanner,
            nightstandLume = nightstandLume
        )

        // 11. Hero silver hand with crimson-red tip:
        // - In 12h mode: acts as the MINUTE hand alongside the rotating red-triangle hour disc (no extra minute bar)
        // - In 24h mode: acts as the ONLY main hand pointing directly to the 24-hour scale
        val heroHandAngle = if (prefs.is12HourMode) {
            ClockDialRenderer.minuteAngleDegrees(epochMillis, localTz, prefs.isReverseHands)
        } else {
            localHourAngle
        }
        drawHeroSilverRedSecondHand(canvas, cx, cy, innerRadius, heroHandAngle, nightstandLume)

        // 12. Sculpted chrome stepped center pinion cap (matching exact photo macro detail!)
        drawSculptedChromeCenterCap(canvas, cx, cy, innerRadius)

        // 13. Delicate flat mineral crystal glass sheen across upper-left hemisphere
        val dialRect = RectF(cx - innerRadius, cy - innerRadius, cx + innerRadius, cy + innerRadius)
        canvas.drawArc(
            dialRect,
            188f,
            165f,
            true,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx - innerRadius * 0.65f,
                    cy - innerRadius,
                    cx + innerRadius * 0.35f,
                    cy - innerRadius * 0.05f,
                    intArrayOf(0x28FFFFFF, 0x06FFFFFF, 0x00FFFFFF),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        canvas.restore()
    }

    private fun drawBeveledStep(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        strokeW: Float,
        isOuterCastingIn: Boolean
    ) {
        val shadowOffset = strokeW * 0.35f
        // Subtle directional ambient shadow crescent (top-left light source)
        canvas.drawCircle(
            cx + (if (isOuterCastingIn) shadowOffset else -shadowOffset),
            cy + (if (isOuterCastingIn) shadowOffset else -shadowOffset),
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = 0x261B222C
            }
        )
        // Bright sunlit opposite rim edge
        canvas.drawCircle(
            cx - (if (isOuterCastingIn) shadowOffset * 0.6f else -shadowOffset * 0.6f),
            cy - (if (isOuterCastingIn) shadowOffset * 0.6f else -shadowOffset * 0.6f),
            radius - strokeW * 0.25f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW * 0.42f
                color = 0xCCFFFFFF.toInt()
            }
        )
        // Razor-fine recessed corner crease line
        canvas.drawCircle(
            cx,
            cy,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(0.8f, strokeW * 0.28f)
                color = 0x3A202630
            }
        )
    }

    private fun drawOuterTrackAndRedIndices(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        innerRadius: Float,
        is12Hour: Boolean,
        showMinor: Boolean,
        nightstandLume: Boolean = false
    ) {
        val tickOuterR = innerRadius * 0.960f
        val tickInnerR = innerRadius * 0.910f
        val redMarkerR = innerRadius * 0.935f

        val lumeHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = innerRadius * 0.022f
            color = COLOR_LUME_HALO
            strokeJoin = Paint.Join.ROUND
        }
        val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = innerRadius * (if (nightstandLume) 0.0095f else 0.0082f)
            color = if (nightstandLume) COLOR_LUME_CORE else COLOR_ACCENT_RED
            strokeJoin = Paint.Join.ROUND
        }
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (nightstandLume) 0x5552DF94 else COLOR_TICK_DARK
            strokeCap = Paint.Cap.BUTT
            strokeWidth = innerRadius * 0.0056f
        }

        val totalTicks = if (is12Hour) 60 else 96
        val hourEvery = if (is12Hour) 5 else 4
        val stepDeg = 360f / totalTicks

        for (i in 0 until totalTicks) {
            val isHour = i % hourEvery == 0
            val angleDeg = i * stepDeg + (if (is12Hour) -90f else 90f)
            val rad = Math.toRadians(angleDeg.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()

            if (isHour) {
                val mx = cx + redMarkerR * cosA
                val my = cy + redMarkerR * sinA
                if (i == 0) {
                    // Slender tall hollow red inverted triangle pointing toward center (exact photo 12!)
                    canvas.save()
                    canvas.translate(mx, my)
                    canvas.rotate(angleDeg + 90f)
                    val h = innerRadius * 0.056f
                    val halfW = innerRadius * 0.022f
                    val tri = Path().apply {
                        moveTo(0f, h * 0.52f)
                        lineTo(-halfW, -h * 0.48f)
                        lineTo(halfW, -h * 0.48f)
                        close()
                    }
                    if (nightstandLume) canvas.drawPath(tri, lumeHaloPaint)
                    canvas.drawPath(tri, redPaint)
                    canvas.restore()
                } else if (is12Hour || (i / hourEvery) % 2 == 0) {
                    // Crisp hollow red elongated oval ring oriented radially (matching the photo!)
                    canvas.save()
                    canvas.translate(mx, my)
                    canvas.rotate(angleDeg + 90f)
                    val rx = if (is12Hour) innerRadius * 0.0155f else innerRadius * 0.012f
                    val ry = if (is12Hour) innerRadius * 0.0205f else innerRadius * 0.016f
                    val oval = RectF(-rx, -ry, rx, ry)
                    if (nightstandLume) canvas.drawOval(oval, lumeHaloPaint)
                    canvas.drawOval(oval, redPaint)
                    canvas.restore()
                } else {
                    // Minor odd hour hairline tick in 24h mode
                    canvas.drawLine(
                        cx + tickInnerR * cosA, cy + tickInnerR * sinA,
                        cx + tickOuterR * cosA, cy + tickOuterR * sinA,
                        tickPaint
                    )
                }
            } else if (showMinor) {
                canvas.drawLine(
                    cx + tickInnerR * cosA, cy + tickInnerR * sinA,
                    cx + tickOuterR * cosA, cy + tickOuterR * sinA,
                    tickPaint
                )
            }
        }
    }

    private fun drawTangentialHourLabels(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        labelRadius: Float,
        dialRadius: Float,
        typeface: Typeface,
        is12Hour: Boolean,
        usePersianDigits: Boolean,
        nightstandLume: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            color = if (nightstandLume) COLOR_LUME_DIM_TEXT else COLOR_INK
        }
        val bounds = Rect()

        if (is12Hour) {
            paint.textSize = dialRadius * (if (usePersianDigits) 0.058f else 0.049f)
            paint.letterSpacing = if (usePersianDigits) 0f else 0.05f
            paint.isFakeBoldText = false
            for (h in 0 until 12) {
                val angleDeg = h * 30f - 90f
                val rad = Math.toRadians(angleDeg.toDouble())
                val tx = cx + labelRadius * cos(rad).toFloat()
                val ty = cy + labelRadius * sin(rad).toFloat()
                val label = if (usePersianDigits) PersianHourWords[h] else EnglishHourWords[h]
                paint.getTextBounds(label, 0, label.length, bounds)

                canvas.save()
                canvas.translate(tx, ty)
                canvas.rotate(angleDeg + 90f)
                canvas.drawText(label, 0f, bounds.height() / 2f - bounds.bottom, paint)
                canvas.restore()
            }
        } else {
            for (h in 1..24) {
                val isCardinal = h % 6 == 0
                val isEven = h % 2 == 0
                val angleDeg = (h % 24) * 15f + 90f
                val rad = Math.toRadians(angleDeg.toDouble())
                val tx = cx + labelRadius * cos(rad).toFloat()
                val ty = cy + labelRadius * sin(rad).toFloat()
                val label = PersianCalendarUtil.localizeDigits(h.toString(), usePersianDigits)
                paint.textSize = when {
                    isCardinal -> dialRadius * 0.072f
                    isEven -> dialRadius * 0.054f
                    else -> dialRadius * 0.042f
                }
                paint.isFakeBoldText = isCardinal
                paint.color = when {
                    nightstandLume && isCardinal -> COLOR_LUME_CORE
                    nightstandLume -> COLOR_LUME_DIM_TEXT
                    isCardinal -> COLOR_ACCENT_RED
                    else -> COLOR_INK
                }
                paint.getTextBounds(label, 0, label.length, bounds)
                canvas.drawText(label, tx, ty + bounds.height() / 2f - bounds.bottom, paint)
            }
        }
    }

    /**
     * Signature 120-division radial precision tick ring between the spelled-out words
     * and the rotating central disc (matching the exact dense hairline track in the photo).
     */
    private fun drawVernierTickBand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerR: Float,
        innerR: Float,
        dialRadius: Float,
        is12Hour: Boolean,
        showMinor: Boolean,
        nightstandLume: Boolean = false
    ) {
        val total = if (showMinor) 120 else (if (is12Hour) 12 else 24)
        val majorEvery = if (showMinor) (if (is12Hour) 10 else 5) else 1
        val midEvery = if (showMinor) (if (is12Hour) 5 else 1) else 1
        val step = 360f / total
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (nightstandLume) 0x4442E892 else COLOR_TICK_DARK
            strokeCap = Paint.Cap.BUTT
        }

        for (i in 0 until total) {
            val isMajor = i % majorEvery == 0
            val isMid = !isMajor && (i % midEvery == 0)
            val angleDeg = i * step + (if (is12Hour) -90f else 90f)
            val rad = Math.toRadians(angleDeg.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val tOuter = when {
                isMajor -> outerR + dialRadius * 0.008f
                isMid -> outerR + dialRadius * 0.002f
                else -> outerR - dialRadius * 0.005f
            }
            val tInner = when {
                isMajor -> innerR - dialRadius * 0.006f
                isMid -> innerR
                else -> innerR + dialRadius * 0.005f
            }
            paint.strokeWidth = when {
                isMajor -> dialRadius * 0.0068f
                isMid -> dialRadius * 0.0046f
                else -> dialRadius * 0.0034f
            }
            canvas.drawLine(
                cx + tInner * cosA, cy + tInner * sinA,
                cx + tOuter * cosA, cy + tOuter * sinA,
                paint
            )
        }
    }

    /**
     * Signature crisp hollow red equilateral triangle painted onto the rotating hour disc,
     * with subtle recessed dark edge depth for realism.
     */
    private fun drawIntegratedRedTriangle(
        canvas: Canvas,
        tipR: Float,
        innerRadius: Float,
        nightstandLume: Boolean = false
    ) {
        val triSize = innerRadius * 0.118f
        val halfBase = triSize * 0.56f
        val path = Path().apply {
            moveTo(tipR, 0f)
            lineTo(tipR - triSize, -halfBase)
            lineTo(tipR - triSize, halfBase)
            close()
        }

        if (nightstandLume) {
            canvas.drawPath(
                path,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = innerRadius * 0.042f
                    strokeJoin = Paint.Join.MITER
                    color = COLOR_LUME_HALO
                }
            )
            canvas.drawPath(
                path,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = innerRadius * 0.020f
                    strokeJoin = Paint.Join.MITER
                    color = COLOR_LUME_CORE
                }
            )
            return
        }

        // Subtle recessed paint thickness shadow
        canvas.save()
        canvas.translate(innerRadius * 0.003f, innerRadius * 0.005f)
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.022f
                strokeJoin = Paint.Join.MITER
                color = 0x22000000
            }
        )
        canvas.restore()

        // Deep bevel under-stroke
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.020f
                strokeJoin = Paint.Join.MITER
                color = COLOR_RED_DEEP
            }
        )
        // Bright crisp crimson top face
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.015f
                strokeJoin = Paint.Join.MITER
                color = COLOR_ACCENT_RED
            }
        )
        // Razor-thin specular inner gloss highlight
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.0035f
                strokeJoin = Paint.Join.MITER
                color = 0x44FFFFFF
            }
        )
    }

    private fun drawWorldZoneTriangle(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        tipR: Float,
        innerRadius: Float,
        angleDeg: Float,
        color: Int
    ) {
        val triSize = innerRadius * 0.072f
        val halfBase = triSize * 0.54f
        val path = Path().apply {
            moveTo(tipR, 0f)
            lineTo(tipR - triSize, -halfBase)
            lineTo(tipR - triSize, halfBase)
            close()
        }
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                this.color = color
            }
        )
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.006f
                strokeJoin = Paint.Join.MITER
                this.color = 0xCCFFFFFF.toInt()
            }
        )
        canvas.restore()
    }

    private fun drawCenterSignature(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        innerDishR: Float,
        innerRadius: Float,
        typeface: Typeface,
        epochMillis: Long,
        usePersianDigits: Boolean,
        includeDateBanner: Boolean,
        nightstandLume: Boolean = false
    ) {
        // Minimalist slanted modern wordmark mirroring the clean upper-center placement
        val brandText = if (usePersianDigits) "۲۴" else "24"
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            color = if (nightstandLume) COLOR_LUME_DIM_TEXT else COLOR_INK
            textSize = innerRadius * 0.078f
            isFakeBoldText = true
            textSkewX = -0.18f
            letterSpacing = 0.08f
        }
        val brandY = cy - innerDishR * 0.34f
        canvas.drawText(brandText, cx, brandY, brandPaint)

        // Signature tiny crimson slash accent echoing the subtle red accent on the photo's logo
        canvas.drawLine(
            cx + innerRadius * 0.068f,
            brandY - innerRadius * 0.056f,
            cx + innerRadius * 0.095f,
            brandY - innerRadius * 0.056f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = innerRadius * 0.011f
                strokeCap = Paint.Cap.ROUND
                color = if (nightstandLume) COLOR_LUME_MID else COLOR_ACCENT_RED
            }
        )

        if (includeDateBanner) {
            val dateText = PersianCalendarUtil.toPersianDate(epochMillis).formatShort(usePersianDigits)
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textAlign = Paint.Align.CENTER
                color = if (nightstandLume) COLOR_LUME_DIM_TEXT else COLOR_MUTED_INK
                textSize = innerRadius * 0.054f
            }
            canvas.drawText(dateText, cx, cy + innerDishR * 0.56f, datePaint)
        }
    }

    /**
     * Sleek minimal colored needle for secondary world timezones in 24-hour mode
     * so they align cleanly with the market halos without crowding the hero red-tipped hand.
     */
    private fun drawWorldZoneNeedle(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        angleDeg: Float,
        color: Int
    ) {
        val tip = radius * 0.87f
        val tail = radius * 0.14f
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)

        canvas.save()
        canvas.translate(radius * 0.005f, radius * 0.008f)
        canvas.drawLine(
            -tail, 0f, tip, 0f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = radius * 0.014f
                strokeCap = Paint.Cap.ROUND
                this.color = 0x26000000
            }
        )
        canvas.restore()

        val path = Path().apply {
            moveTo(-tail, -radius * 0.006f)
            lineTo(0f, -radius * 0.011f)
            lineTo(tip, 0f)
            lineTo(0f, radius * 0.011f)
            lineTo(-tail, radius * 0.006f)
            close()
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        canvas.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(0.8f, radius * 0.003f)
                this.color = 0x88FFFFFF.toInt()
            }
        )
        canvas.restore()
    }

    /**
     * HERO signature second hand modeled down to the micro-bevel details from the reference photo:
     * - Hollow machined circular silver counterweight ring with crisp chamfered inner shadow
     * - Tapered brushed-chrome shaft with upper highlight ridge and lower steel edge
     * - Elevated soft cast shadow dropping cleanly across all concentric dial steps
     * - Crisp bright crimson-red outer painted tip extending straight into the outer minute track
     */
    private fun drawHeroSilverRedSecondHand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        angleDeg: Float,
        nightstandLume: Boolean = false
    ) {
        val tip = radius * 0.942f
        val redStart = radius * 0.702f
        val counterCx = -radius * 0.255f
        val counterR = radius * 0.056f
        val neckStart = counterCx + counterR * 0.96f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)

        if (nightstandLume) {
            // Soft phosphorescent green Super-LumiNova bloom behind the entire hero hand
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_LUME_HALO
                strokeCap = Paint.Cap.ROUND
                style = Paint.Style.STROKE
                strokeWidth = radius * 0.036f
            }
            canvas.drawLine(neckStart, 0f, tip + radius * 0.006f, 0f, haloPaint)
            canvas.drawCircle(counterCx, 0f, counterR, haloPaint)

            // Glowing luminous hand spine & counterweight ring
            canvas.drawCircle(
                counterCx, 0f, counterR,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = radius * 0.015f
                    color = COLOR_LUME_MID
                }
            )
            canvas.drawLine(
                neckStart, 0f, redStart, 0f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = radius * 0.016f
                    strokeCap = Paint.Cap.ROUND
                    color = COLOR_LUME_MID
                }
            )
            // Bright luminous outer tip
            canvas.drawLine(
                redStart, 0f, tip + radius * 0.005f, 0f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = radius * 0.015f
                    strokeCap = Paint.Cap.ROUND
                    color = COLOR_LUME_CORE
                }
            )
            canvas.restore()
            return
        }

        // 1. Elevated realistic cast shadow floating slightly beneath-right across the stepped dial
        canvas.save()
        canvas.translate(radius * 0.011f, radius * 0.016f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x36141A22
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        shadowPaint.strokeWidth = radius * 0.016f
        canvas.drawLine(neckStart, 0f, tip, 0f, shadowPaint)
        shadowPaint.strokeWidth = radius * 0.015f
        canvas.drawCircle(counterCx, 0f, counterR, shadowPaint)
        canvas.restore()

        // 2. Hollow chrome-silver counterweight circle with 3D cylindrical rim shading
        // Outer dark steel underside bevel
        canvas.drawCircle(
            counterCx,
            0f,
            counterR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = radius * 0.019f
                color = 0xFF6B7480.toInt()
            }
        )
        // Brushed metallic silver ring body
        canvas.drawCircle(
            counterCx,
            0f,
            counterR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = radius * 0.013f
                shader = LinearGradient(
                    counterCx - counterR, -counterR, counterCx + counterR, counterR,
                    intArrayOf(0xFFFFFFFF.toInt(), 0xFFB8C0CA.toInt(), 0xFF7B8490.toInt(), 0xFFEAEFF4.toInt()),
                    floatArrayOf(0f, 0.35f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Tiny sculpted collar weld where the ring joins the shaft
        canvas.drawRoundRect(
            RectF(neckStart - radius * 0.016f, -radius * 0.013f, neckStart + radius * 0.022f, radius * 0.013f),
            radius * 0.005f,
            radius * 0.005f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, -radius * 0.013f, 0f, radius * 0.013f,
                    intArrayOf(0xFFEAF0F5.toInt(), 0xFF9EA7B3.toInt(), 0xFF5D6672.toInt()),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // 3. Tapered brushed-chrome main shaft (thick near center, razor-slim approaching red tip)
        val shaftPath = Path().apply {
            moveTo(neckStart + radius * 0.015f, -radius * 0.0115f)
            lineTo(redStart, -radius * 0.0068f)
            lineTo(redStart, radius * 0.0068f)
            lineTo(neckStart + radius * 0.015f, radius * 0.0115f)
            close()
        }
        canvas.drawPath(
            shaftPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, -radius * 0.0115f, 0f, radius * 0.0115f,
                    intArrayOf(0xFFFAFBFD.toInt(), 0xFFC6CDD6.toInt(), 0xFF6B7480.toInt()),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Delicate top chrome edge highlight
        canvas.drawLine(
            neckStart + radius * 0.02f, -radius * 0.0045f,
            redStart, -radius * 0.0028f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = maxOf(0.8f, radius * 0.0032f)
                color = 0xDDFFFFFF.toInt()
            }
        )

        // 4. Signature crisp crimson-red lacquered outer tip extending cleanly across outer ticks!
        val redTipPath = Path().apply {
            moveTo(redStart, -radius * 0.0085f)
            lineTo(tip, -radius * 0.0065f)
            lineTo(tip + radius * 0.006f, 0f)
            lineTo(tip, radius * 0.0065f)
            lineTo(redStart, radius * 0.0085f)
            close()
        }
        canvas.drawPath(
            redTipPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_RED_DEEP }
        )
        canvas.drawLine(
            redStart, -radius * 0.001f, tip + radius * 0.004f, -radius * 0.001f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = radius * 0.012f
                strokeCap = Paint.Cap.ROUND
                color = COLOR_ACCENT_RED
            }
        )
        // Crisp lacquer gloss stripe along top of red tip
        canvas.drawLine(
            redStart + radius * 0.01f, -radius * 0.0035f, tip - radius * 0.01f, -radius * 0.0030f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = maxOf(0.8f, radius * 0.0026f)
                strokeCap = Paint.Cap.ROUND
                color = 0x66FFFFFF
            }
        )

        canvas.restore()
    }

    /**
     * Sculpted multi-ring chrome center pinion cap directly matching the macro center hub in the photo:
     * subtle cast shadow -> brushed outer collar -> dark steel bevel -> polished bright ring -> dark micro-pin.
     */
    private fun drawSculptedChromeCenterCap(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float
    ) {
        // Soft drop shadow
        canvas.drawCircle(
            cx + radius * 0.007f,
            cy + radius * 0.010f,
            radius * 0.056f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3D000000 }
        )
        // Outer dark steel collar
        canvas.drawCircle(
            cx, cy, radius * 0.050f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF474E58.toInt() }
        )
        // Brushed metallic donut ring
        canvas.drawCircle(
            cx, cy, radius * 0.045f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx - radius * 0.014f, cy - radius * 0.016f, radius * 0.056f,
                    intArrayOf(0xFFFFFFFF.toInt(), 0xFFC5CCD4.toInt(), 0xFF6B7480.toInt()),
                    floatArrayOf(0f, 0.54f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Inner dark chamfer ring
        canvas.drawCircle(
            cx, cy, radius * 0.025f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2B3139.toInt() }
        )
        // Bright silver center jewel ring
        canvas.drawCircle(
            cx, cy, radius * 0.019f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx - radius * 0.006f, cy - radius * 0.006f, radius * 0.025f,
                    intArrayOf(0xFFFFFFFF.toInt(), 0xFFB5BDC7.toInt(), 0xFF49515C.toInt()),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Recessed tiny black pinion hole
        canvas.drawCircle(
            cx, cy, radius * 0.010f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF14181E.toInt() }
        )
        // Pinpoint chrome specular glint
        canvas.drawCircle(
            cx - radius * 0.012f, cy - radius * 0.012f, radius * 0.005f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xEEFFFFFF.toInt() }
        )
    }

    private fun blendColor(base: Int, target: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        val r = (Color.red(base) + (Color.red(target) - Color.red(base)) * f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(base) + (Color.green(target) - Color.green(base)) * f).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(base) + (Color.blue(target) - Color.blue(base)) * f).roundToInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }
}
