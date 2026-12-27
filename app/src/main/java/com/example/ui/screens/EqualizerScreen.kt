package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.model.AudioOutputState
import com.example.model.AudioRouteType
import com.example.model.EarphoneType
import com.example.model.EqBandState
import com.example.model.EqPreset
import com.example.model.EqualizerState
import com.example.perf.DevicePerformanceProfile
import com.example.ui.components.icon
import com.example.ui.components.routeAccentColor
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.WarmAmber

@Composable
fun EqualizerScreen(
    outputState: AudioOutputState,
    eqState: EqualizerState,
    genrePresets: List<EqPreset>,
    performanceProfile: DevicePerformanceProfile,
    forceSmoothMode: Boolean,
    onToggleForceSmoothMode: (Boolean) -> Unit,
    onRefreshOutputRoute: () -> Unit,
    onToggleEqualizer: (Boolean) -> Unit,
    onToggleAutoSwitch: (Boolean) -> Unit,
    onSelectEarphoneType: (EarphoneType) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    preferLosslessFloatOutput: Boolean = true,
    onTogglePreferLosslessFloat: (Boolean) -> Unit = {},
    onToggleLosslessBypassEq: (Boolean) -> Unit = {},
    activeQualitySpec: String = "",
    modifier: Modifier = Modifier
) {
    val routeColor = routeAccentColor(outputState.routeType)
    val eqEffectsActive = eqState.isEnabled && !eqState.losslessBypassEq

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item(key = "eq_header", contentType = "eq_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Earphone Equalizer",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Acoustic tuning for every wired & Bluetooth device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = eqState.isEnabled,
                    onCheckedChange = onToggleEqualizer,
                    modifier = Modifier.testTag("eq_master_switch")
                )
            }
        }

        // LIVE OUTPUT DETECTION CARD (Wired vs Bluetooth vs USB vs Speaker)
        item(key = "eq_live_output", contentType = "eq_live_output") {
            val routeBrush = remember(routeColor) {
                Brush.linearGradient(listOf(routeColor.copy(alpha = 0.16f), Color.Transparent))
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, routeColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("eq_live_output_card")
            ) {
                Column(
                    modifier = Modifier
                        .background(routeBrush)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(routeColor.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = outputState.routeType.icon(),
                                contentDescription = outputState.routeType.fullLabel,
                                tint = routeColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (outputState.isExternalConnected) SignalGreen else routeColor)
                                )
                                Text(
                                    text = "LIVE OUTPUT: ${outputState.routeType.fullLabel.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = routeColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = outputState.deviceName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Active Profile: ${eqState.activeEarphoneType.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onRefreshOutputRoute,
                            modifier = Modifier.testTag("refresh_output_route_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh audio output detection",
                                tint = routeColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Switch EQ by Connected Earphone",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Remembers custom curves per wired or Bluetooth device",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = eqState.autoSwitchByOutput,
                            onCheckedChange = onToggleAutoSwitch,
                            modifier = Modifier.testTag("eq_auto_switch")
                        )
                    }
                }
            }
        }

        // LOSSLESS & HI-RES AUDIO CARD
        item(key = "eq_lossless", contentType = "eq_lossless") {
            val losslessColor = if (outputState.supportsLosslessOutput) SignalGreen else WarmAmber
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, losslessColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("eq_lossless_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(losslessColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (outputState.supportsLosslessOutput) {
                                    Icons.Rounded.HighQuality
                                } else {
                                    Icons.Rounded.WarningAmber
                                },
                                contentDescription = "Lossless audio output status",
                                tint = losslessColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lossless & Hi-Res Audio",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = outputState.losslessOutputSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = losslessColor
                            )
                            if (activeQualitySpec.isNotBlank()) {
                                Text(
                                    text = "Current stream: $activeQualitySpec",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Direct Lossless Mode (Bypass EQ)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (eqState.losslessBypassEq) {
                                    "Active — EQ, Bass Boost & Virtualizer bypassed"
                                } else {
                                    "Turn on to skip EQ processing for pure playback"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = eqState.losslessBypassEq,
                            onCheckedChange = onToggleLosslessBypassEq,
                            modifier = Modifier.testTag("eq_lossless_bypass_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "32-bit Float PCM Output",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Uses float AudioTrack sink on compatible DACs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferLosslessFloatOutput,
                            onCheckedChange = onTogglePreferLosslessFloat,
                            modifier = Modifier.testTag("eq_lossless_float_switch")
                        )
                    }
                }
            }
        }

        // EARPHONE TYPE PROFILES (Every type of Wired & Bluetooth)
        item(key = "eq_earphone_type_row", contentType = "eq_earphone_type_row") {
            Column {
                Text(
                    text = "Select Earphone Type",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(EarphoneType.entries, key = { it.name }, contentType = { "earphone_type_card" }) { type ->
                        val isSelected = eqState.activeEarphoneType == type
                        val typeColor = routeAccentColor(type.routeCategory)
                        val typeIcon = when (type.routeCategory) {
                            AudioRouteType.BLUETOOTH_EARBUDS -> Icons.Rounded.Bluetooth
                            AudioRouteType.WIRED_EARPHONES -> Icons.Rounded.Headphones
                            AudioRouteType.USB_AUDIO -> Icons.Rounded.Usb
                            AudioRouteType.PHONE_SPEAKER -> Icons.Rounded.Speaker
                        }

                        Surface(
                            onClick = { onSelectEarphoneType(type) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                typeColor.copy(alpha = 0.18f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) typeColor else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .width(172.dp)
                                .testTag("earphone_type_${type.name.lowercase()}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Icon(
                                    imageVector = typeIcon,
                                    contentDescription = null,
                                    tint = if (isSelected) typeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = type.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = type.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // FREQUENCY RESPONSE CURVE + 5-BAND SLIDERS
        item(key = "eq_curve_card", contentType = "eq_curve_card") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Equalizer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "5-Band Parametric Curve",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = when {
                                eqState.losslessBypassEq -> "Bypassed (Lossless)"
                                eqState.hardwareAttached -> "DSP Active"
                                else -> "Studio Curve"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                eqState.losslessBypassEq -> WarmAmber
                                eqEffectsActive -> SignalGreen
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    EqResponseCurveCanvas(
                        bands = eqState.bands,
                        enabled = eqEffectsActive,
                        lineColor = MaterialTheme.colorScheme.primary,
                        gridColor = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        eqState.bands.forEach { band ->
                            VerticalEqBandColumn(
                                band = band,
                                enabled = eqEffectsActive,
                                onValueChange = { newMb -> onBandLevelChange(band.index, newMb) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // BASS BOOST & 3D VIRTUALIZER
        item(key = "eq_fx_card", contentType = "eq_fx_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Sub-Bass Boost", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "${(eqState.bassBoostStrength / 10)}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Slider(
                            value = eqState.bassBoostStrength.toFloat(),
                            onValueChange = { onBassBoostChange(it.toInt()) },
                            valueRange = 0f..1000f,
                            enabled = eqEffectsActive,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("bass_boost_slider")
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SurroundSound,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("3D Soundstage / Virtualizer", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "${(eqState.virtualizerStrength / 10)}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        Slider(
                            value = eqState.virtualizerStrength.toFloat(),
                            onValueChange = { onVirtualizerChange(it.toInt()) },
                            valueRange = 0f..1000f,
                            enabled = eqEffectsActive,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.tertiary,
                                activeTrackColor = MaterialTheme.colorScheme.tertiary
                            ),
                            modifier = Modifier.testTag("virtualizer_slider")
                        )
                    }
                }
            }
        }

        // GENRE PRESETS
        item(key = "eq_presets_row", contentType = "eq_presets_row") {
            Column {
                Text(
                    text = "Acoustic Presets",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(genrePresets, key = { it.id }, contentType = { "eq_preset_chip" }) { preset ->
                        FilterChip(
                            selected = eqState.activePresetId == preset.id,
                            onClick = { onSelectPreset(preset) },
                            label = { Text(preset.name) },
                            modifier = Modifier.testTag("eq_preset_${preset.id}")
                        )
                    }
                }
            }
        }

        // HARDWARE-ADAPTIVE PERFORMANCE CARD
        item(key = "eq_perf_card", contentType = "eq_perf_card") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hardware_perf_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = "Hardware performance mode",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${performanceProfile.tier.label} • ${performanceProfile.androidVersionLabel}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${performanceProfile.cpuCores} cores • ${performanceProfile.memoryClassMb}MB heap • ${performanceProfile.tier.summary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = forceSmoothMode || performanceProfile.reduceAnimations,
                        onCheckedChange = onToggleForceSmoothMode,
                        modifier = Modifier.testTag("smooth_mode_switch")
                    )
                }
            }
        }
    }
}

private val EqGridFractions = floatArrayOf(0.15f, 0.5f, 0.85f)

@Composable
private fun EqResponseCurveCanvas(
    bands: List<EqBandState>,
    enabled: Boolean,
    lineColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    val activeColor = if (enabled) lineColor else gridColor
    val curvePath = remember { Path() }
    val fillPath = remember { Path() }
    val pointXs = remember { FloatArray(12) }
    val pointYs = remember { FloatArray(12) }
    val curveStroke = remember { Stroke(width = 5f, cap = StrokeCap.Round) }
    val fillBrush = remember(activeColor) {
        Brush.verticalGradient(
            listOf(activeColor.copy(alpha = 0.28f), Color.Transparent)
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        for (i in EqGridFractions.indices) {
            val frac = EqGridFractions[i]
            drawLine(
                color = gridColor.copy(alpha = if (frac == 0.5f) 0.8f else 0.35f),
                start = Offset(0f, h * frac),
                end = Offset(w, h * frac),
                strokeWidth = if (frac == 0.5f) 2f else 1f
            )
        }

        val count = bands.size.coerceAtMost(pointXs.size)
        if (count == 0) return@Canvas

        for (idx in 0 until count) {
            val band = bands[idx]
            val x = if (count == 1) w / 2f else (idx.toFloat() / (count - 1)) * w
            val range = (band.maxMb - band.minMb).coerceAtLeast(1).toFloat()
            val norm = ((band.levelMb - band.minMb) / range).coerceIn(0f, 1f)
            val y = h * (0.85f - norm * 0.70f)
            pointXs[idx] = x
            pointYs[idx] = y
        }

        curvePath.reset()
        curvePath.moveTo(pointXs[0], pointYs[0])
        for (i in 0 until count - 1) {
            val x0 = pointXs[i]
            val y0 = pointYs[i]
            val x1 = pointXs[i + 1]
            val y1 = pointYs[i + 1]
            val cx = (x0 + x1) / 2f
            curvePath.cubicTo(cx, y0, cx, y1, x1, y1)
        }

        fillPath.reset()
        fillPath.addPath(curvePath)
        fillPath.lineTo(pointXs[count - 1], midY)
        fillPath.lineTo(pointXs[0], midY)
        fillPath.close()

        drawPath(path = fillPath, brush = fillBrush)
        drawPath(path = curvePath, color = activeColor, style = curveStroke)

        for (idx in 0 until count) {
            val center = Offset(pointXs[idx], pointYs[idx])
            drawCircle(color = activeColor, radius = 7f, center = center)
            drawCircle(color = Color(0xFF0B0E14), radius = 3.5f, center = center)
        }
    }
}

@Composable
private fun VerticalEqBandColumn(
    band: EqBandState,
    enabled: Boolean,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = band.gainDbText,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .height(144.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Slider(
                value = band.levelMb.toFloat(),
                onValueChange = { onValueChange(it.toInt()) },
                valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                enabled = enabled,
                modifier = Modifier
                    .graphicsLayer {
                        rotationZ = 270f
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            Constraints(
                                minWidth = constraints.minHeight,
                                maxWidth = constraints.maxHeight,
                                minHeight = constraints.minWidth,
                                maxHeight = constraints.maxHeight
                            )
                        )
                        layout(placeable.height, placeable.width) {
                            placeable.place(
                                x = -(placeable.width - placeable.height) / 2,
                                y = (placeable.width - placeable.height) / 2
                            )
                        }
                    }
                    .width(136.dp)
                    .testTag("eq_band_slider_${band.index}")
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = band.labelHz,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
