package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.playback.CustomEqPreset
import com.example.playback.EqCapabilities
import com.example.playback.EqPresets
import com.example.playback.EqualizerConfig
import com.example.playback.formatFreqHz
import com.example.ui.LocalBottomOverlayPadding
import com.example.ui.VelourViewModel
import com.example.ui.components.VelourIconButton
import com.example.ui.theme.Velour
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen(
    config: EqualizerConfig,
    capabilities: EqCapabilities,
    vm: VelourViewModel,
    showBack: Boolean = true,
) {
    val t = Velour.tokens
    val freqs = capabilities.centerFreqsHz.ifEmpty { listOf(60, 230, 910, 3600, 14000) }
    val minMb = capabilities.minLevelMb.toFloat()
    val maxMb = capabilities.maxLevelMb.toFloat().coerceAtLeast(minMb + 100f)
    val bandLevels = remember(config.bandLevelsMb, freqs.size) {
        List(freqs.size) { idx -> config.bandLevelsMb.getOrElse(idx) { 0 } }
    }

    var showSaveDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<CustomEqPreset?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = t.pagePaddingX,
            end = t.pagePaddingX,
            top = 18.dp,
            bottom = 36.dp + LocalBottomOverlayPadding.current,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "eq-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (showBack) {
                        VelourIconButton(
                            contentDescription = stringResource(R.string.cd_back),
                            onClick = vm::back,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column {
                        Text("SOUND STUDIO", style = MaterialTheme.typography.labelSmall, color = t.muted)
                        Text("Equalizer", style = MaterialTheme.typography.headlineLarge, color = t.fg)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    VelourIconButton(
                        contentDescription = "Reset to flat",
                        onClick = { vm.applyBuiltInEqPreset("flat") },
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = t.muted, modifier = Modifier.size(22.dp))
                    }
                    Switch(
                        checked = config.enabled,
                        onCheckedChange = { enabled -> vm.updateEqConfig { it.copy(enabled = enabled) } },
                        modifier = Modifier.testTag("eq_master_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = t.fg,
                            checkedTrackColor = t.accent,
                            uncheckedThumbColor = t.muted,
                            uncheckedTrackColor = t.surface2,
                            uncheckedBorderColor = t.line,
                        ),
                    )
                }
            }
        }

        // Device compatibility pill
        item(key = "eq-status") {
            val statusText = when {
                capabilities.eqSupported -> "${capabilities.bandCount}-band hardware EQ active"
                else -> "Start playing a song to attach hardware EQ bands"
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (capabilities.eqSupported && config.enabled) t.accent.copy(alpha = 0.16f) else t.surface2)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (capabilities.eqSupported && config.enabled) t.accent else t.muted,
                )
            }
        }

        // Live Frequency Response Curve Card
        item(key = "eq-curve") {
            val shape = RoundedCornerShape(t.cardRadius)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(t.panelColor)
                    .border(1.dp, t.panelBorder, shape)
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Frequency response", style = MaterialTheme.typography.labelLarge, color = t.fg)
                    val activeLabel = EqPresets.byKey(config.presetKey)?.label
                        ?: config.customPresets.firstOrNull { it.id == config.presetKey }?.name
                        ?: "Custom"
                    Text(activeLabel, style = MaterialTheme.typography.labelMedium, color = t.accent)
                }
                Spacer(Modifier.height(14.dp))
                FrequencyCurveCanvas(
                    bandLevelsMb = bandLevels,
                    minMb = minMb,
                    maxMb = maxMb,
                    enabled = config.enabled,
                    accent = t.accent,
                    gridColor = t.line,
                )
                Spacer(Modifier.height(14.dp))
                // Band sliders
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    freqs.forEachIndexed { idx, freqHz ->
                        val levelMb = bandLevels[idx]
                        val dbText = formatDb(levelMb)
                        Column(
                            modifier = Modifier.width(56.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = dbText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (config.enabled) t.accent else t.faint,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .height(148.dp)
                                    .width(44.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Slider(
                                    value = levelMb.toFloat().coerceIn(minMb, maxMb),
                                    onValueChange = { v ->
                                        vm.setEqBandLevel(idx, v.roundToInt())
                                    },
                                    valueRange = minMb..maxMb,
                                    enabled = config.enabled,
                                    colors = SliderDefaults.colors(
                                        thumbColor = if (config.enabled) t.fg else t.muted,
                                        activeTrackColor = t.accent,
                                        inactiveTrackColor = t.line,
                                    ),
                                    modifier = Modifier
                                        .width(140.dp)
                                        .graphicsLayer { rotationZ = -90f },
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = formatFreqHz(freqHz),
                                style = MaterialTheme.typography.labelSmall,
                                color = t.muted,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Built-in Presets
        item(key = "eq-presets") {
            val shape = RoundedCornerShape(t.cardRadius)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(t.panelColor)
                    .border(1.dp, t.panelBorder, shape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Presets", style = MaterialTheme.typography.titleMedium, color = t.fg)
                    TextButton(onClick = { showSaveDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save custom", color = t.accent)
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EqPresets.BUILT_IN.forEach { preset ->
                        val active = config.presetKey == preset.key
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) t.accent else t.surface2)
                                .clickable { vm.applyBuiltInEqPreset(preset.key) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) t.accentInk else t.muted,
                            )
                        }
                    }
                }

                if (config.customPresets.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Custom presets", style = MaterialTheme.typography.labelMedium, color = t.muted)
                    config.customPresets.forEach { custom ->
                        val active = config.presetKey == custom.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) t.accent.copy(alpha = 0.16f) else t.surface2)
                                .clickable { vm.applyCustomEqPreset(custom.id) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = custom.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (active) t.accent else t.fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Row {
                                VelourIconButton("Rename preset", onClick = { renameTarget = custom }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = t.muted, modifier = Modifier.size(18.dp))
                                }
                                VelourIconButton("Delete preset", onClick = { vm.deleteCustomEqPreset(custom.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = t.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Spatial & Bass Effects
        item(key = "eq-effects") {
            val shape = RoundedCornerShape(t.cardRadius)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(t.panelColor)
                    .border(1.dp, t.panelBorder, shape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Effects", style = MaterialTheme.typography.titleMedium, color = t.fg)

                EffectSliderRow(
                    label = "Bass Boost",
                    valueLabel = "${config.bassBoost / 10}%",
                    value = config.bassBoost.toFloat(),
                    range = 0f..1000f,
                    enabled = config.enabled,
                    supported = capabilities.bassBoostSupported || !capabilities.eqSupported,
                    onChange = { v -> vm.updateEqConfig { it.copy(bassBoost = v.roundToInt()) } },
                )

                EffectSliderRow(
                    label = "Virtualizer",
                    valueLabel = "${config.virtualizer / 10}%",
                    value = config.virtualizer.toFloat(),
                    range = 0f..1000f,
                    enabled = config.enabled,
                    supported = capabilities.virtualizerSupported || !capabilities.eqSupported,
                    onChange = { v -> vm.updateEqConfig { it.copy(virtualizer = v.roundToInt()) } },
                )

                EffectSliderRow(
                    label = "Loudness Enhancer",
                    valueLabel = "+${formatDb(config.loudnessGainMb).removePrefix("+")}",
                    value = config.loudnessGainMb.toFloat(),
                    range = 0f..1500f,
                    enabled = config.enabled,
                    supported = capabilities.loudnessSupported || !capabilities.eqSupported,
                    onChange = { v -> vm.updateEqConfig { it.copy(loudnessGainMb = v.roundToInt()) } },
                )
            }
        }
    }

    if (showSaveDialog) {
        PresetNameDialog(
            title = "Save custom preset",
            initial = "",
            confirmLabel = "Save",
            onDismiss = { showSaveDialog = false },
            onConfirm = { name ->
                showSaveDialog = false
                vm.saveCustomEqPreset(name)
            },
        )
    }

    renameTarget?.let { target ->
        PresetNameDialog(
            title = "Rename preset",
            initial = target.name,
            confirmLabel = "Rename",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                vm.renameCustomEqPreset(target.id, name)
            },
        )
    }
}

@Composable
private fun FrequencyCurveCanvas(
    bandLevelsMb: List<Int>,
    minMb: Float,
    maxMb: Float,
    enabled: Boolean,
    accent: Color,
    gridColor: Color,
) {
    val lineColor = if (enabled) accent else accent.copy(alpha = 0.35f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.22f)),
    ) {
        val w = size.width
        val h = size.height
        val midY = h * 0.5f

        // Subtle horizontal dB grid lines
        drawLine(gridColor.copy(alpha = 0.35f), Offset(0f, h * 0.2f), Offset(w, h * 0.2f), strokeWidth = 1f)
        drawLine(gridColor.copy(alpha = 0.7f), Offset(0f, midY), Offset(w, midY), strokeWidth = 1.5f)
        drawLine(gridColor.copy(alpha = 0.35f), Offset(0f, h * 0.8f), Offset(w, h * 0.8f), strokeWidth = 1f)

        if (bandLevelsMb.isEmpty()) return@Canvas
        val padX = 16f
        val usableW = (w - padX * 2f).coerceAtLeast(1f)
        val range = (maxMb - minMb).coerceAtLeast(1f)

        val points = bandLevelsMb.mapIndexed { idx, level ->
            val x = if (bandLevelsMb.size == 1) w / 2f else padX + usableW * (idx.toFloat() / bandLevelsMb.lastIndex)
            val norm = ((level - minMb) / range).coerceIn(0f, 1f)
            val y = h * 0.14f + (1f - norm) * (h * 0.72f)
            Offset(x, y)
        }

        val curvePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val cx = (p0.x + p1.x) * 0.5f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.30f), Color.Transparent),
                startY = 0f,
                endY = h,
            ),
        )
        drawPath(
            path = curvePath,
            color = lineColor,
            style = Stroke(width = 3.5f, cap = StrokeCap.Round),
        )
        points.forEach { pt ->
            drawCircle(color = lineColor.copy(alpha = 0.28f), radius = 10f, center = pt)
            drawCircle(color = Color.White, radius = 4.2f, center = pt)
        }
    }
}

@Composable
private fun EffectSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    supported: Boolean,
    onChange: (Float) -> Unit,
) {
    val t = Velour.tokens
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = if (supported) t.fg else t.faint)
            Text(
                text = if (supported) valueLabel else "Unsupported",
                style = MaterialTheme.typography.labelMedium,
                color = if (supported && enabled) t.accent else t.faint,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            enabled = enabled && supported,
            colors = SliderDefaults.colors(
                thumbColor = t.fg,
                activeTrackColor = t.accent,
                inactiveTrackColor = t.line,
            ),
        )
    }
}

private fun formatDb(mb: Int): String {
    val db = mb / 100f
    return when {
        mb > 0 -> "+%.1f dB".format(db).replace(".0 ", " ")
        mb < 0 -> "%.1f dB".format(db).replace(".0 ", " ")
        else -> "0 dB"
    }
}

@Composable
private fun PresetNameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val t = Velour.tokens
    var text by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = t.surface,
        titleContentColor = t.fg,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text("Preset name", color = t.faint) },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = t.accent,
                    unfocusedBorderColor = t.line,
                    focusedTextColor = t.fg,
                    unfocusedTextColor = t.fg,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = t.muted) }
        },
        confirmButton = {
            Button(
                enabled = text.trim().isNotEmpty(),
                onClick = { onConfirm(text.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.accentInk),
                shape = CircleShape,
            ) {
                Text(confirmLabel)
            }
        },
    )
}
