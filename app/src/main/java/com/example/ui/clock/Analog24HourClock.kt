package com.example.ui.clock

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import com.example.model.ClockPreferences
import com.example.model.DialBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min

@Composable
fun Analog24HourClock(
    epochMillis: Long,
    preferences: ClockPreferences,
    modifier: Modifier = Modifier,
    includeDateBanner: Boolean = false,
    nightstandMode: Boolean = false,
    enableSmoothSweep: Boolean = true,
    elBacklight: Float = 0f
) {
    val context = LocalContext.current
    val typeface = remember(context) { ClockDialRenderer.getTypeface(context) }

    val customPhotoStamp = remember(preferences.customPhotoPath) {
        preferences.customPhotoPath?.let { path ->
            val file = File(path)
            if (file.exists()) file.lastModified() else 0L
        } ?: 0L
    }

    var bgBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var smoothMillis by remember { mutableLongStateOf(epochMillis) }
    val useSmoothSweep = enableSmoothSweep &&
        !nightstandMode &&
        ((preferences.is12HourMode && preferences.background != DialBackground.RETRO_LCD) ||
            preferences.background == DialBackground.NIXIE_TUBE)

    LaunchedEffect(useSmoothSweep) {
        if (useSmoothSweep) {
            while (isActive) {
                withFrameMillis {
                    smoothMillis = System.currentTimeMillis()
                }
            }
        }
    }

    // Nixie tubes keep warm dim-amber glow in nightstand mode; other themes use native Super-LumiNova green lume
    val nixieNightPaint = remember {
        val cm = ColorMatrix(
            floatArrayOf(
                0.78f, 0.08f, 0.0f, 0f, 0f,
                0.08f, 0.56f, 0.0f, 0f, 0f,
                0.0f,  0.0f,  0.34f, 0f, 0f,
                0.0f,  0.0f,  0.0f,  0.86f, 0f
            )
        )
        Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
    }

    LaunchedEffect(preferences.background, preferences.customPhotoPath, customPhotoStamp) {
        bgBitmap = if (preferences.background == DialBackground.CLEAN ||
            preferences.background == DialBackground.MINIMAL_DISC ||
            preferences.background == DialBackground.NIXIE_TUBE ||
            preferences.background == DialBackground.RETRO_LCD
        ) {
            null
        } else {
            withContext(Dispatchers.IO) {
                ClockDialRenderer.loadBackgroundBitmap(
                    context = context,
                    background = preferences.background,
                    customPhotoPath = preferences.customPhotoPath
                )
            }
        }
    }

    Canvas(modifier = modifier.aspectRatio(1f)) {
        val outerRadius = min(size.width, size.height) * 0.485f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val activeMillis = if (useSmoothSweep) smoothMillis else epochMillis
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val saveCount = if (nightstandMode && preferences.background == DialBackground.NIXIE_TUBE) {
                native.saveLayer(0f, 0f, size.width, size.height, nixieNightPaint)
            } else {
                native.save()
            }
            ClockDialRenderer.drawDial(
                canvas = native,
                cx = cx,
                cy = cy,
                outerRadius = outerRadius,
                epochMillis = activeMillis,
                prefs = preferences,
                typeface = typeface,
                backgroundBitmap = bgBitmap,
                includeDateBanner = includeDateBanner,
                nightstandLume = nightstandMode,
                elBacklight = elBacklight
            )
            native.restoreToCount(saveCount)
        }
    }
}
