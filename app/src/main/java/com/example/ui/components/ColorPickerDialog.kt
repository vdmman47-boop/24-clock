package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.WorldCityCatalog
import com.example.model.WorldZone

@Composable
fun ZoneEditorDialog(
    zone: WorldZone,
    onDismiss: () -> Unit,
    onSave: (nameFa: String, shortCode: String, colorArgb: Long) -> Unit,
    onDelete: () -> Unit
) {
    var name by remember(zone.id) { mutableStateOf(zone.cityNameFa) }
    var shortCode by remember(zone.id) { mutableStateOf(zone.shortCode) }
    var selectedColor by remember(zone.id) { mutableLongStateOf(zone.colorArgb) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(selectedColor))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "ویرایش ${zone.cityNameFa}",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("نام شهر") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_zone_name_input")
                )
                OutlinedTextField(
                    value = shortCode,
                    onValueChange = { if (it.length <= 4) shortCode = it },
                    label = { Text("برچسب کوتاه در راهنما و ویجت (حداکثر 4 حرف)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_zone_code_input")
                )
                Text(
                    text = "رنگ عقربه",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HandColorPicker(
                    selectedColorArgb = selectedColor,
                    onColorSelected = { selectedColor = it }
                )
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.tertiary
                    ),
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("delete_zone_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "حذف منطقه",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حذف این منطقه")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, shortCode, selectedColor) },
                modifier = Modifier.testTag("save_zone_button")
            ) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HandColorPicker(
    selectedColorArgb: Long,
    onColorSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val hsv = remember(selectedColorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(selectedColorArgb.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            WorldCityCatalog.HandPalette.forEach { colorArgb ->
                val isSelected = colorArgb == selectedColorArgb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable {
                            val newHsv = FloatArray(3)
                            AndroidColor.colorToHSV(colorArgb.toInt(), newHsv)
                            hue = newHsv[0]
                            onColorSelected(colorArgb)
                        }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(colorArgb))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    Color.White.copy(alpha = 0.25f)
                                },
                                shape = CircleShape
                            )
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "رنگ انتخاب‌شده",
                                tint = Color(0xFF0A0E16),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "یا رنگ دلخواه از طیف:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val hueStops = remember {
                List(13) { i ->
                    val h = (i * 30f).coerceAtMost(359f)
                    Color(AndroidColor.HSVToColor(floatArrayOf(h, 0.85f, 0.96f)))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            hue = fraction * 359f
                            val argb = AndroidColor.HSVToColor(floatArrayOf(hue, 0.85f, 0.96f))
                            onColorSelected(argb.toLong() and 0xFFFFFFFFL)
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                            hue = fraction * 359f
                            val argb = AndroidColor.HSVToColor(floatArrayOf(hue, 0.85f, 0.96f))
                            onColorSelected(argb.toLong() and 0xFFFFFFFFL)
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(hueStops),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                    val thumbX = (hue / 359f).coerceIn(0f, 1f) * size.width
                    val thumbCenter = Offset(thumbX.coerceIn(14f, size.width - 14f), size.height / 2f)
                    drawCircle(
                        color = Color.White,
                        radius = size.height * 0.48f,
                        center = thumbCenter,
                        style = Stroke(width = 5f)
                    )
                    drawCircle(
                        color = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 0.85f, 0.96f))),
                        radius = size.height * 0.36f,
                        center = thumbCenter
                    )
                }
            }
        }
    }
}
