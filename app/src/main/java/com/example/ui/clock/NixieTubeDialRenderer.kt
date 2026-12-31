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
import com.example.util.PersianCalendarUtil
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Procedural industrial Nixie-tube watch dial inspired by a bolted gunmetal tube wristwatch:
 * - Brushed gunmetal titanium bezel with 4 bolted corner lugs & slotted screws
 * - Dark obsidian chamber with subtle PCB traces
 * - Miniature vintage turquoise-and-brass glass fuse mounted across the top
 * - 4 vertical glass vacuum Nixie tubes with hexagonal wire anode mesh, blue LED underglow,
 *   and fiery multi-layer glowing orange neon cathode digits (Persian or Latin!)
 * - Integrated perimeter second ticks, world timezone glowing beads, and optional market halos
 */
internal object NixieTubeDialRenderer {

    private const val COLOR_ORANGE_GLOW = 0xFFFF5500.toInt()
    private const val COLOR_AMBER_CORE = 0xFFFFA81C.toInt()
    private const val COLOR_HOT_CENTER = 0xFFFFF3C4.toInt()
    private const val COLOR_BLUE_LED = 0xFF1E7BFF.toInt()
    private const val COLOR_BLUE_CORE = 0xFFB8E1FF.toInt()

    fun drawDial(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerRadius: Float,
        epochMillis: Long,
        prefs: ClockPreferences,
        typeface: Typeface,
        includeDateBanner: Boolean,
        showSecondHand: Boolean
    ) {
        val bezelWidth = outerRadius * 0.088f
        val innerRadius = outerRadius - bezelWidth

        // 1. Deep industrial elevation shadow
        canvas.drawCircle(
            cx,
            cy + outerRadius * 0.025f,
            outerRadius * 1.03f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx,
                    cy + outerRadius * 0.03f,
                    outerRadius * 1.03f,
                    intArrayOf(0xAA000000.toInt(), 0x44000000, 0x00000000),
                    floatArrayOf(0.84f, 0.94f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // 2. Gunmetal brushed bezel (tints subtly with custom bezel selection)
        val bezelBase = if (prefs.bezelColorArgb == ClockPreferences.DEFAULT_BEZEL_COLOR) {
            0xFF53585F.toInt()
        } else {
            blendColor(prefs.bezelColorArgb.toInt(), 0xFF3E434A.toInt(), 0.55f)
        }
        val bezelLight = blendColor(bezelBase, 0xFFC8CED6.toInt(), 0.44f)
        val bezelDark = blendColor(bezelBase, 0xFF14171B.toInt(), 0.58f)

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
                    intArrayOf(bezelLight, bezelDark, bezelBase, bezelLight, bezelDark),
                    floatArrayOf(0f, 0.28f, 0.54f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Outer recessed seam ring
        canvas.drawCircle(
            cx,
            cy,
            innerRadius + bezelWidth * 0.22f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111418.toInt() }
        )

        // 3. Clipped obsidian instrument chamber
        canvas.save()
        canvas.clipPath(Path().apply { addCircle(cx, cy, innerRadius, Path.Direction.CW) })

        canvas.drawCircle(
            cx,
            cy,
            innerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx,
                    cy + innerRadius * 0.08f,
                    innerRadius * 1.15f,
                    intArrayOf(0xFF1B1D24.toInt(), 0xFF0E1015.toInt(), 0xFF07080B.toInt()),
                    floatArrayOf(0f, 0.62f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Subtle horizontal dark carbon grill ribbing along the bottom & PCB traces behind tubes
        drawChamberDetails(canvas, cx, cy, innerRadius)

        // 4. Optional subtle market session halos hugging the inner glass edge
        if (prefs.showForexHalos) {
            ClockDialRenderer.drawForexHalos(
                canvas = canvas,
                cx = cx,
                cy = cy,
                radius = innerRadius * 1.02f,
                epochMillis = epochMillis,
                prefs = prefs
            )
        }

        // 5. Miniature vintage turquoise-and-brass fuse mounted horizontally above the tubes
        drawTopFuse(canvas, cx, cy - innerRadius * 0.50f, innerRadius)

        // 6. Compute local time digits for the 4 glowing glass vacuum tubes
        val localTz = TimeZone.getDefault()
        val cal = Calendar.getInstance(localTz).apply { timeInMillis = epochMillis }
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        val s = cal.get(Calendar.SECOND)
        val displayHour = if (prefs.is12HourMode) {
            val h12 = h24 % 12
            if (h12 == 0) 12 else h12
        } else h24

        val hhStr = displayHour.toString().padStart(2, '0')
        val mmStr = m.toString().padStart(2, '0')
        val digits = listOf(hhStr[0], hhStr[1], mmStr[0], mmStr[1]).map {
            PersianCalendarUtil.localizeDigits(it.toString(), prefs.showPersianDigits)
        }

        // Tube geometry (4 tall rounded glass cylinders centered in chamber)
        val tubeW = innerRadius * 0.315f
        val tubeH = innerRadius * 0.80f
        val tubeGap = innerRadius * 0.045f
        val colonGap = innerRadius * 0.095f
        val totalW = tubeW * 4f + tubeGap * 2f + colonGap
        val startX = cx - totalW / 2f
        val tubeTop = cy - tubeH * 0.44f
        val tubeBottom = tubeTop + tubeH

        val xOffsets = floatArrayOf(
            startX,
            startX + tubeW + tubeGap,
            startX + tubeW * 2f + tubeGap + colonGap,
            startX + tubeW * 3f + tubeGap * 2f + colonGap
        )

        // Smoothly breathing neon separator colon glow between hours and minutes
        val secPhase = (epochMillis % 60_000L) / 1000.0
        val colonPulse = if (!showSecondHand) 0.90f else {
            val wave = 0.5 + 0.5 * sin(secPhase * Math.PI * 2.0)
            (0.28 + 0.72 * wave * wave).toFloat()
        }
        drawNixieColon(canvas, cx, (tubeTop + tubeBottom) / 2f, innerRadius, colonPulse)

        // Draw each of the 4 Nixie tubes with independent living neon flicker, honeycomb mesh & ceramic base
        for (i in 0..3) {
            val rect = RectF(xOffsets[i], tubeTop, xOffsets[i] + tubeW, tubeBottom)
            drawNixieTube(
                canvas = canvas,
                rect = rect,
                digit = digits[i],
                typeface = typeface,
                innerRadius = innerRadius,
                tubeIndex = i,
                epochMillis = epochMillis
            )
        }

        // 7. Subtle 12h AM/PM neon dot indicator just beneath the fuse when in 12h mode
        if (prefs.is12HourMode) {
            val amPmText = if (h24 < 12) "AM" else "PM"
            canvas.drawText(
                amPmText,
                cx,
                tubeTop - innerRadius * 0.045f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                    textSize = innerRadius * 0.064f
                    isFakeBoldText = true
                    color = 0xCCFFB347.toInt()
                }
            )
        }

        // 8. Understated Persian date pill resting cleanly beneath the blue LED tube bases
        if (includeDateBanner) {
            val dateText = PersianCalendarUtil.toPersianDate(epochMillis).formatShort(prefs.showPersianDigits)
            val dateY = tubeBottom + innerRadius * 0.165f
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textAlign = Paint.Align.CENTER
                textSize = innerRadius * 0.072f
                color = 0xFFE2E8F0.toInt()
            }
            val bounds = Rect()
            datePaint.getTextBounds(dateText, 0, dateText.length, bounds)
            val pillW = bounds.width() + innerRadius * 0.13f
            val pillH = innerRadius * 0.115f
            val pillRect = RectF(cx - pillW / 2f, dateY - pillH / 2f, cx + pillW / 2f, dateY + pillH / 2f)
            canvas.drawRoundRect(
                pillRect, pillH / 2f, pillH / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA0C1119.toInt() }
            )
            canvas.drawRoundRect(
                pillRect, pillH / 2f, pillH / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = innerRadius * 0.005f
                    color = 0x664DA3FF.toInt()
                }
            )
            canvas.drawText(dateText, cx, dateY + bounds.height() / 2f - bounds.bottom, datePaint)
        }

        // 9. Perimeter micro-LED second ring & colored world timezone jewel indicators
        if (showSecondHand) {
            drawPerimeterSecondLeds(
                canvas = canvas,
                cx = cx,
                cy = cy,
                ringRadius = innerRadius * 0.935f,
                radius = innerRadius,
                currentSecond = s,
                isReverse = prefs.isReverseHands
            )
        }

        val zones = prefs.zones.take(ClockPreferences.MAX_ZONES).filter { it.isVisible }
        zones.forEach { zone ->
            val tz = runCatching { TimeZone.getTimeZone(zone.timeZoneId) }.getOrDefault(localTz)
            val angleDeg = ClockDialRenderer.handAngleDegrees(epochMillis, tz, prefs.is12HourMode, prefs.isReverseHands)
            val rad = Math.toRadians(angleDeg.toDouble())
            val bx = cx + innerRadius * 0.935f * cos(rad).toFloat()
            val by = cy + innerRadius * 0.935f * sin(rad).toFloat()
            val zc = zone.colorArgb.toInt()
            canvas.drawCircle(
                bx, by, innerRadius * 0.036f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(95, Color.red(zc), Color.green(zc), Color.blue(zc))
                }
            )
            canvas.drawCircle(bx, by, innerRadius * 0.020f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = zc })
            canvas.drawCircle(bx, by, innerRadius * 0.009f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        }

        // 10. Curved sapphire dome glass reflection across top-left edge
        val domeRect = RectF(cx - innerRadius, cy - innerRadius, cx + innerRadius, cy + innerRadius)
        canvas.drawArc(
            domeRect,
            195f,
            145f,
            false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.055f
                strokeCap = Paint.Cap.ROUND
                color = 0x22FFFFFF
            }
        )
        canvas.drawArc(
            domeRect,
            180f,
            180f,
            true,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx - innerRadius * 0.6f,
                    cy - innerRadius,
                    cx + innerRadius * 0.4f,
                    cy - innerRadius * 0.1f,
                    intArrayOf(0x20FFFFFF, 0x05FFFFFF, 0x00FFFFFF),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        canvas.restore()

        // 11. Four iconic bolted triangular corner lugs with slotted screws (matching the photo!)
        val screwAngles = floatArrayOf(-135f, -45f, 45f, 135f)
        screwAngles.forEach { angle ->
            drawCornerBoltLug(
                canvas = canvas,
                cx = cx,
                cy = cy,
                outerRadius = outerRadius,
                bezelLight = bezelLight,
                bezelBase = bezelBase,
                bezelDark = bezelDark,
                angleDeg = angle
            )
        }
    }

    private fun drawChamberDetails(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        // Subtle carbon horizontal ribs along lower chamber recess
        val ribPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = radius * 0.010f
            color = 0xFF151921.toInt()
        }
        val ribStartY = cy + radius * 0.54f
        var y = ribStartY
        while (y < cy + radius * 0.96f) {
            canvas.drawLine(cx - radius * 0.72f, y, cx + radius * 0.72f, y, ribPaint)
            y += radius * 0.032f
        }

        // Subtle PCB traces near top
        val tracePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.006f
            color = 0x263B82F6
        }
        canvas.drawLine(cx - radius * 0.45f, cy - radius * 0.56f, cx + radius * 0.45f, cy - radius * 0.56f, tracePaint)
        canvas.drawLine(cx - radius * 0.30f, cy - radius * 0.68f, cx + radius * 0.30f, cy - radius * 0.68f, tracePaint)
    }

    private fun drawTopFuse(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val totalW = radius * 0.86f
        val capW = radius * 0.145f
        val bodyH = radius * 0.125f
        val halfW = totalW / 2f

        // Subtle recess shadow
        canvas.drawRoundRect(
            RectF(cx - halfW, cy - bodyH * 0.44f, cx + halfW, cy + bodyH * 0.62f),
            bodyH * 0.3f, bodyH * 0.3f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }
        )

        // Turquoise glass tube body
        val glassRect = RectF(cx - halfW + capW * 0.8f, cy - bodyH * 0.46f, cx + halfW - capW * 0.8f, cy + bodyH * 0.46f)
        canvas.drawRect(
            glassRect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, glassRect.top, 0f, glassRect.bottom,
                    intArrayOf(0xFF81E6FF.toInt(), 0xFF1CA4C4.toInt(), 0xFF0E5368.toInt()),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Glossy specular strip
        canvas.drawRect(
            RectF(glassRect.left, glassRect.top + bodyH * 0.12f, glassRect.right, glassRect.top + bodyH * 0.28f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF }
        )

        // Brushed brass end caps (left and right)
        val capShader = LinearGradient(
            0f, cy - bodyH * 0.52f, 0f, cy + bodyH * 0.52f,
            intArrayOf(0xFFFFE599.toInt(), 0xFFC59B3F.toInt(), 0xFF6B4E16.toInt()),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = capShader }
        canvas.drawRoundRect(
            RectF(cx - halfW, cy - bodyH * 0.52f, cx - halfW + capW, cy + bodyH * 0.52f),
            bodyH * 0.18f, bodyH * 0.18f, capPaint
        )
        canvas.drawRoundRect(
            RectF(cx + halfW - capW, cy - bodyH * 0.52f, cx + halfW, cy + bodyH * 0.52f),
            bodyH * 0.18f, bodyH * 0.18f, capPaint
        )

        // Thin brass mounting lead
        canvas.drawLine(
            cx - halfW + capW, cy - bodyH * 0.52f - radius * 0.03f,
            cx + halfW - capW, cy - bodyH * 0.52f - radius * 0.03f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = radius * 0.010f
                color = 0x663B82F6
            }
        )
    }

    private fun drawNixieColon(
        canvas: Canvas,
        cx: Float,
        midY: Float,
        radius: Float,
        pulse: Float
    ) {
        val offset = radius * 0.115f
        val dotR = radius * 0.018f
        val glowAlpha = (140 * pulse).roundToInt().coerceIn(0, 255)
        val coreAlpha = (240 * pulse).roundToInt().coerceIn(0, 255)

        listOf(midY - offset, midY + offset).forEach { dy ->
            canvas.drawCircle(
                cx, dy, dotR * 2.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, dy, dotR * 2.5f,
                        intArrayOf(Color.argb(glowAlpha, 255, 110, 10), 0x00FF5500),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
            canvas.drawCircle(
                cx, dy, dotR,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(coreAlpha, 255, 185, 65) }
            )
        }
    }

    private fun drawNixieTube(
        canvas: Canvas,
        rect: RectF,
        digit: String,
        typeface: Typeface,
        innerRadius: Float,
        tubeIndex: Int,
        epochMillis: Long
    ) {
        val corner = rect.width() * 0.36f
        val tubePath = Path().apply { addRoundRect(rect, corner, corner, Path.Direction.CW) }

        // Independent subtle neon gas breathing & high-voltage shimmer per tube
        val t = (epochMillis % 60_000L) / 1000.0
        val flicker = (0.93 +
            0.035 * sin(t * 6.4 + tubeIndex * 1.7) +
            0.025 * sin(t * 17.3 + tubeIndex * 2.9) +
            0.015 * sin(t * 31.1 + tubeIndex * 0.8)
            ).toFloat().coerceIn(0.84f, 1.05f)
        val bluePulse = (0.90 + 0.12 * sin(t * 2.1 + tubeIndex * 0.55)).toFloat().coerceIn(0.80f, 1.08f)

        // Electric blue ceramic base LED underglow radiating BELOW and UP INTO the glass tube
        val ledCx = rect.centerX()
        val ledCy = rect.bottom + innerRadius * 0.015f
        val ledR = rect.width() * 0.78f * bluePulse
        canvas.drawCircle(
            ledCx,
            ledCy,
            ledR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    ledCx, ledCy, ledR,
                    intArrayOf(
                        Color.argb((210 * bluePulse).roundToInt().coerceIn(0, 255), 40, 140, 255),
                        Color.argb((95 * bluePulse).roundToInt().coerceIn(0, 255), 18, 86, 204),
                        0x000A2A66
                    ),
                    floatArrayOf(0f, 0.44f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Top glass vacuum evacuation tip nipple (authentic IN-14 / IN-12 silhouette!)
        val tipW = rect.width() * 0.22f
        val tipH = innerRadius * 0.038f
        canvas.drawRoundRect(
            RectF(rect.centerX() - tipW / 2f, rect.top - tipH * 0.65f, rect.centerX() + tipW / 2f, rect.top + tipH * 0.45f),
            tipW * 0.45f, tipW * 0.45f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.centerX() - tipW / 2f, 0f, rect.centerX() + tipW / 2f, 0f,
                    intArrayOf(0x66475569, 0xCCDFE8F5.toInt(), 0x55334155),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Tube dark curved glass interior fill
        canvas.drawPath(
            tubePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, 0f, rect.right, 0f,
                    intArrayOf(0xFF08090C.toInt(), 0xFF231612.toInt(), 0xFF331B12.toInt(), 0xFF161316.toInt(), 0xFF07080B.toInt()),
                    floatArrayOf(0f, 0.24f, 0.50f, 0.76f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        canvas.save()
        canvas.clipPath(tubePath)

        // Dynamic warm orange plasma chamber cloud radiating behind lit cathode
        val plasmaR = rect.height() * 0.52f * flicker
        canvas.drawCircle(
            rect.centerX(),
            rect.centerY() + innerRadius * 0.01f,
            plasmaR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    rect.centerX(), rect.centerY(), plasmaR,
                    intArrayOf(
                        Color.argb((122 * flicker).roundToInt().coerceIn(0, 255), 255, 80, 0),
                        Color.argb((46 * flicker).roundToInt().coerceIn(0, 255), 185, 36, 0),
                        0x00000000
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Cool electric blue floor reflection climbing curved inner glass walls
        canvas.drawRect(
            RectF(rect.left, rect.bottom - rect.height() * 0.30f, rect.right, rect.bottom),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, rect.bottom, 0f, rect.bottom - rect.height() * 0.30f,
                    intArrayOf(Color.argb((185 * bluePulse).roundToInt().coerceIn(0, 255), 37, 137, 255), 0x001D6BE8),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // True hexagonal honeycomb anode wire mesh inside the tube
        val hexPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(0.75f, innerRadius * 0.0028f)
            color = 0x3D211E24
        }
        val hexR = rect.width() * 0.068f
        val dx = hexR * 1.5f
        val dy = hexR * 1.732f
        val hexPath = Path()
        var col = 0
        var hx = rect.left - hexR
        while (hx < rect.right + hexR) {
            var hy = rect.top - hexR + if (col % 2 == 1) dy * 0.5f else 0f
            while (hy < rect.bottom + hexR) {
                hexPath.reset()
                for (k in 0..5) {
                    val ang = Math.toRadians((k * 60).toDouble())
                    val px = hx + hexR * cos(ang).toFloat()
                    val py = hy + hexR * sin(ang).toFloat()
                    if (k == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
                }
                hexPath.close()
                canvas.drawPath(hexPath, hexPaint)
                hy += dy
            }
            hx += dx
            col++
        }

        // Stacked unlit steel wire ghost cathodes behind the lit digit for real 3D tube depth
        val digitTextSize = rect.height() * 0.54f
        val textPaintBase = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            textSize = digitTextSize
        }
        val bounds = Rect()
        textPaintBase.getTextBounds(digit, 0, digit.length, bounds)
        val baseline = rect.centerY() + bounds.height() / 2f - bounds.bottom

        val ghostDigits = arrayOf("3", "6", "0", "8")
        ghostDigits.forEachIndexed { idx, gChar ->
            canvas.drawText(
                gChar,
                rect.centerX() + (idx - 1.5f) * innerRadius * 0.007f,
                baseline + (idx - 1.5f) * innerRadius * 0.005f,
                Paint(textPaintBase).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = innerRadius * 0.0065f
                    color = Color.argb(18 + idx * 5, 138, 108, 92)
                }
            )
        }

        // Multi-layer dynamic glowing Nixie neon-orange cathode filament digit!
        val outerAlpha = (82 * flicker).roundToInt().coerceIn(0, 255)
        val midAlpha = (242 * flicker).roundToInt().coerceIn(0, 255)
        // Layer 1: Wide outer crimson-orange plasma bloom
        canvas.drawText(
            digit,
            rect.centerX(),
            baseline,
            Paint(textPaintBase).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.052f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = Color.argb(outerAlpha, 255, 58, 0)
            }
        )
        // Layer 2: Mid vivid neon-orange aura
        canvas.drawText(
            digit,
            rect.centerX(),
            baseline,
            Paint(textPaintBase).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.025f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = Color.argb(midAlpha, Color.red(COLOR_ORANGE_GLOW), Color.green(COLOR_ORANGE_GLOW), Color.blue(COLOR_ORANGE_GLOW))
            }
        )
        // Layer 3: Bright amber wire body
        canvas.drawText(
            digit,
            rect.centerX(),
            baseline,
            Paint(textPaintBase).apply {
                style = Paint.Style.FILL_AND_STROKE
                strokeWidth = innerRadius * 0.0115f
                color = COLOR_AMBER_CORE
            }
        )
        // Layer 4: Incandescent golden-white ionized plasma core
        canvas.drawText(
            digit,
            rect.centerX(),
            baseline,
            Paint(textPaintBase).apply {
                style = Paint.Style.FILL
                color = Color.argb((248 * flicker).roundToInt().coerceIn(0, 255), 255, 245, 200)
                textSize = digitTextSize * 0.99f
            }
        )

        // Internal ceramic insulator socket bars & vertical anode lead pins
        val baseSocketY = rect.bottom - rect.height() * 0.105f
        canvas.drawRect(
            RectF(rect.left + rect.width() * 0.14f, baseSocketY, rect.right - rect.width() * 0.14f, baseSocketY + innerRadius * 0.016f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC1E242D.toInt() }
        )
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = maxOf(0.8f, innerRadius * 0.004f)
            color = 0x66A0AAB8
        }
        for (p in 0..4) {
            val px = rect.left + rect.width() * (0.22f + p * 0.14f)
            canvas.drawLine(px, baseSocketY + innerRadius * 0.012f, px, rect.bottom, pinPaint)
        }

        // Glass cylinder vertical specular sheen bars (strong left curved highlight, soft right rim)
        canvas.drawRect(
            RectF(rect.left + rect.width() * 0.10f, rect.top, rect.left + rect.width() * 0.22f, rect.bottom),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left + rect.width() * 0.10f, 0f, rect.left + rect.width() * 0.22f, 0f,
                    intArrayOf(0x00FFFFFF, 0x52FFFFFF, 0x00FFFFFF),
                    floatArrayOf(0f, 0.42f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawRect(
            RectF(rect.right - rect.width() * 0.15f, rect.top, rect.right - rect.width() * 0.06f, rect.bottom),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF }
        )
        // Curved glass meniscus highlight arc along top shoulder
        canvas.drawArc(
            RectF(rect.left + rect.width() * 0.12f, rect.top + rect.width() * 0.08f, rect.right - rect.width() * 0.12f, rect.top + rect.width() * 0.56f),
            200f, 110f, false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.010f
                strokeCap = Paint.Cap.ROUND
                color = 0x55FFFFFF
            }
        )

        canvas.restore()

        // Crisp double glass thickness edge around each tube
        canvas.drawPath(
            tubePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = innerRadius * 0.011f
                color = 0x99A0AAB8.toInt()
            }
        )

        // Bright pulsing blue LED core pin right beneath each tube ceramic base
        canvas.drawCircle(
            ledCx,
            rect.bottom + innerRadius * 0.008f,
            innerRadius * 0.023f * bluePulse,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BLUE_LED }
        )
        canvas.drawCircle(
            ledCx,
            rect.bottom + innerRadius * 0.008f,
            innerRadius * 0.010f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BLUE_CORE }
        )
    }

    private fun drawPerimeterSecondLeds(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        ringRadius: Float,
        radius: Float,
        currentSecond: Int,
        isReverse: Boolean
    ) {
        val activeIdx = ((if (isReverse) (60 - currentSecond) % 60 else currentSecond))
        for (i in 0 until 60) {
            val angleDeg = i * 6f - 90f
            val rad = Math.toRadians(angleDeg.toDouble())
            val dx = cx + ringRadius * cos(rad).toFloat()
            val dy = cy + ringRadius * sin(rad).toFloat()
            val rawDist = if (isReverse) (i - activeIdx + 60) % 60 else (activeIdx - i + 60) % 60
            val isCurrent = rawDist == 0
            val isTrail = rawDist in 1..4
            val isCardinal = i % 5 == 0
            val dotR = when {
                isCurrent -> radius * 0.017f
                isTrail -> radius * (0.012f - rawDist * 0.0012f)
                isCardinal -> radius * 0.010f
                else -> radius * 0.006f
            }
            if (isCurrent) {
                canvas.drawCircle(
                    dx, dy, dotR * 2.4f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            dx, dy, dotR * 2.4f,
                            intArrayOf(0xCCFF6A00.toInt(), 0x00FF5500),
                            floatArrayOf(0f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                )
            }
            canvas.drawCircle(
                dx, dy, dotR,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = when {
                        isCurrent -> COLOR_HOT_CENTER
                        isTrail -> Color.argb((210 - rawDist * 42).coerceIn(40, 220), 255, 115, 20)
                        isCardinal -> 0xAA6EA8FE.toInt()
                        else -> 0x44475569
                    }
                }
            )
        }
    }

    private fun drawCornerBoltLug(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerRadius: Float,
        bezelLight: Int,
        bezelBase: Int,
        bezelDark: Int,
        angleDeg: Float
    ) {
        val lugDist = outerRadius * 0.91f
        val rad = Math.toRadians(angleDeg.toDouble())
        val lx = cx + lugDist * cos(rad).toFloat()
        val ly = cy + lugDist * sin(rad).toFloat()
        val lugW = outerRadius * 0.145f
        val lugH = outerRadius * 0.145f

        canvas.save()
        canvas.translate(lx, ly)
        canvas.rotate(angleDeg + 90f)

        // Bolted clamp plate trapezoid straddling the bezel rim
        val plate = Path().apply {
            moveTo(-lugW * 0.62f, -lugH * 0.34f)
            lineTo(lugW * 0.62f, -lugH * 0.34f)
            lineTo(lugW * 0.44f, lugH * 0.60f)
            lineTo(-lugW * 0.44f, lugH * 0.60f)
            close()
        }
        canvas.drawPath(
            plate,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    -lugW, -lugH, lugW, lugH,
                    intArrayOf(bezelLight, bezelBase, bezelDark),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawPath(
            plate,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = outerRadius * 0.010f
                color = 0xAA101216.toInt()
            }
        )

        // Recessed slotted screw head
        val screwR = outerRadius * 0.044f
        canvas.drawCircle(
            0f, lugH * 0.08f, screwR * 1.15f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1A1D22.toInt() }
        )
        canvas.drawCircle(
            0f, lugH * 0.08f, screwR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    -screwR * 0.3f, lugH * 0.08f - screwR * 0.3f, screwR * 1.3f,
                    intArrayOf(bezelLight, bezelBase, bezelDark),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawLine(
            -screwR * 0.72f, lugH * 0.08f,
            screwR * 0.72f, lugH * 0.08f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = outerRadius * 0.012f
                color = 0xFF101216.toInt()
            }
        )

        canvas.restore()
    }

    private fun blendColor(base: Int, target: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        val r = (Color.red(base) + (Color.red(target) - Color.red(base)) * f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(base) + (Color.green(target) - Color.green(base)) * f).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(base) + (Color.blue(target) - Color.blue(base)) * f).roundToInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }
}
