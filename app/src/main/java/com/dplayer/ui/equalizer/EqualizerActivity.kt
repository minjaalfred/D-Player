/*
 * Copyright (C) 2026 minjaalfred
 *
 * This file is part of D-Player.
 *
 * D-Player is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * D-Player is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with D-Player.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.dplayer.ui.equalizer

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.dplayer.MusicApplication
import com.dplayer.service.MusicService
import com.dplayer.ui.theme.DPlayerTheme
import com.dplayer.util.DspEqualizer
import com.dplayer.util.Reverb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

class EqualizerActivity : ComponentActivity() {

    private var musicService: MusicService? = null
    private var isBound = false
    private val scope = MainScope()
    private val prefs by lazy { (application as MusicApplication).preferences }

    private var gains by mutableStateOf(FloatArray(DspEqualizer.BAND_COUNT))
    private var presetName by mutableStateOf("flat")
    private var savedPresets by mutableStateOf<Map<String, FloatArray>>(emptyMap())
    private var masterEnabled by mutableStateOf(true)
    private var widthPct by mutableIntStateOf(0)
    private var bassPct by mutableIntStateOf(0)
    private var reverbPreset by mutableIntStateOf(0)
    private var limiterOn by mutableStateOf(false)
    private var vocalPct by mutableIntStateOf(0)

    /** The last non-zero virtualizer amount, restored when the virtualizer is switched back on. */
    private var lastWidthPct = 40

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            musicService = (service as? MusicService.LocalBinder)?.getService()
            isBound = true
            musicService?.setEqualizerEnabled(masterEnabled)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
            musicService = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Binding also starts the service, which loads the saved settings itself
        bindService(Intent(this, MusicService::class.java), serviceConnection, Context.BIND_AUTO_CREATE)
        scope.launch { loadState() }

        setContent {
            DPlayerTheme {
                EqualizerScreen(
                    gains = gains,
                    presetName = presetName,
                    savedPresetNames = savedPresets.keys.sorted(),
                    masterEnabled = masterEnabled,
                    widthPct = widthPct,
                    bassPct = bassPct,
                    reverbPreset = reverbPreset,
                    limiterOn = limiterOn,
                    vocalPct = vocalPct,
                    onVocalChanged = ::setVocal,
                    onMasterChanged = ::setMaster,
                    onBandChanged = ::setBand,
                    onPresetSelected = ::selectPreset,
                    onSavePreset = ::saveCurrentAs,
                    onDeletePreset = ::deleteSaved,
                    onVirtualizerChanged = ::setVirtualizer,
                    onWidthChanged = ::setWidth,
                    onBassChanged = ::setBass,
                    onReverbChanged = ::setReverb,
                    onLimiterChanged = ::setLimiter,
                    onReset = { selectPreset("flat") },
                    onBack = ::finish,
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
    }

    /** Reads the saved equalizer and effect settings into the screen state. */
    private suspend fun loadState() {
        val p = prefs
        val stored = p.getEqualizerPreset()
        val parsed = DspEqualizer().apply { fromPreferencesString(stored) }
        gains = parsed.getGainsCopy()
        presetName = if (stored.startsWith("custom:")) "custom" else stored
        savedPresets = parseSaved(p.getEqSavedPresets())
        masterEnabled = p.isEqMasterEnabled()
        widthPct = p.getSfxWidthPercent()
        if (widthPct > 0) lastWidthPct = widthPct
        bassPct = p.getSfxBassPercent()
        reverbPreset = p.getSfxReverb()
        limiterOn = p.isLimiterEnabled()
        vocalPct = p.getSfxVocalPercent()
    }

    // ---- Equalizer bands and presets ----

    private fun setBand(index: Int, value: Float) {
        val updated = gains.copyOf()
        updated[index] = value.coerceIn(DspEqualizer.MIN_GAIN_DB, DspEqualizer.MAX_GAIN_DB)
        gains = updated
        presetName = "custom"
        musicService?.applyCustomGains(updated)
        scope.launch(Dispatchers.IO) {
            prefs.setEqualizerPreset("custom:" + DspEqualizer.formatGains(updated))
        }
    }

    /** Selects a built-in preset (by name) or a saved custom preset. */
    private fun selectPreset(name: String) {
        val values = DspEqualizer.PRESETS[name] ?: savedPresets[name] ?: return
        gains = values.copyOf()
        presetName = name
        musicService?.applyCustomGains(values)
        val stored = if (name in DspEqualizer.PRESETS) name else "custom:" + DspEqualizer.formatGains(values)
        scope.launch(Dispatchers.IO) { prefs.setEqualizerPreset(stored) }
    }

    private fun saveCurrentAs(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed in DspEqualizer.PRESETS) return
        savedPresets = savedPresets + (trimmed to gains.copyOf())
        presetName = trimmed
        persistSaved()
    }

    private fun deleteSaved(name: String) {
        savedPresets = savedPresets - name
        if (presetName == name) presetName = "custom"
        persistSaved()
    }

    private fun persistSaved() {
        val json = JSONObject()
        savedPresets.forEach { (name, values) -> json.put(name, DspEqualizer.formatGains(values)) }
        val text = json.toString()
        scope.launch(Dispatchers.IO) { prefs.setEqSavedPresets(text) }
    }

    // ---- Master switch and sound effects ----

    private fun setMaster(enabled: Boolean) {
        masterEnabled = enabled
        musicService?.setEqualizerEnabled(enabled)
        scope.launch(Dispatchers.IO) { prefs.setEqMasterEnabled(enabled) }
    }

    private fun setVirtualizer(on: Boolean) {
        setWidth(if (on) lastWidthPct else 0)
    }

    private fun setWidth(percent: Int) {
        widthPct = percent
        if (percent > 0) lastWidthPct = percent
        pushEffects()
        scope.launch(Dispatchers.IO) { prefs.setSfxWidthPercent(percent) }
    }

    private fun setBass(percent: Int) {
        bassPct = percent
        pushEffects()
        scope.launch(Dispatchers.IO) { prefs.setSfxBassPercent(percent) }
    }

    private fun setReverb(preset: Int) {
        reverbPreset = preset
        pushEffects()
        scope.launch(Dispatchers.IO) { prefs.setSfxReverb(preset) }
    }

    private fun setLimiter(on: Boolean) {
        limiterOn = on
        pushEffects()
        scope.launch(Dispatchers.IO) { prefs.setLimiterEnabled(on) }
    }

    private fun setVocal(percent: Int) {
        vocalPct = percent
        musicService?.applyVocalBoost(percent)
        scope.launch(Dispatchers.IO) { prefs.setSfxVocalPercent(percent) }
    }

    private fun pushEffects() {
        musicService?.applyEffects(widthPct, bassPct, reverbPreset, limiterOn)
    }

    private fun parseSaved(json: String): Map<String, FloatArray> = try {
        val obj = JSONObject(json)
        obj.keys().asSequence().associateWith { key ->
            DspEqualizer.parseGains(obj.getString(key)) ?: DspEqualizer.PRESETS.getValue("flat")
        }
    } catch (_: Exception) {
        emptyMap()
    }
}

private const val GAIN_RANGE = DspEqualizer.MAX_GAIN_DB - DspEqualizer.MIN_GAIN_DB

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerScreen(
    gains: FloatArray,
    presetName: String,
    savedPresetNames: List<String>,
    masterEnabled: Boolean,
    widthPct: Int,
    bassPct: Int,
    reverbPreset: Int,
    limiterOn: Boolean,
    vocalPct: Int,
    onVocalChanged: (Int) -> Unit,
    onMasterChanged: (Boolean) -> Unit,
    onBandChanged: (Int, Float) -> Unit,
    onPresetSelected: (String) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onVirtualizerChanged: (Boolean) -> Unit,
    onWidthChanged: (Int) -> Unit,
    onBassChanged: (Int) -> Unit,
    onReverbChanged: (Int) -> Unit,
    onLimiterChanged: (Boolean) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    val label = DspEqualizer.PRESET_LABELS[presetName] ?: presetName.replaceFirstChar { it.uppercase() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Equalizer") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Master switch and preset picker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Switch(checked = masterEnabled, onCheckedChange = onMasterChanged)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Master EQ", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        if (masterEnabled) "Active" else "Bypassed",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (masterEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PresetPicker(
                    label = label,
                    savedPresetNames = savedPresetNames,
                    onSelect = onPresetSelected,
                )
            }

            // Frequency curve
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "10-BAND",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "31 Hz – 16 kHz",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                EqCurve(gains = gains, modifier = Modifier.fillMaxWidth().height(120.dp))
            }

            // Ten vertical bands with a dB scale
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(vertical = 10.dp, horizontal = 6.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxHeight().width(26.dp).padding(bottom = 22.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                ) {
                    Text("+12", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("-12", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(4.dp))
                DspEqualizer.BAND_LABELS.forEachIndexed { index, bandLabel ->
                    VerticalBand(
                        label = bandLabel,
                        gainDb = gains[index],
                        onChange = { onBandChanged(index, it) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    showSaveDialog = true
                }) { Text("Save preset") }
                OutlinedButton(
                    onClick = { onDeletePreset(presetName) },
                    enabled = presetName in savedPresetNames,
                ) { Text("Delete") }
                TextButton(onClick = onReset) { Text("Reset") }
            }

            // Sound enhancements
            Text(
                "Sound Enhancements",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BassCard(
                    percent = bassPct,
                    onChange = onBassChanged,
                    modifier = Modifier.weight(1f),
                )
                VirtualizerCard(
                    on = widthPct > 0,
                    percent = widthPct,
                    onToggle = onVirtualizerChanged,
                    onChange = onWidthChanged,
                    modifier = Modifier.weight(1f),
                )
            }

            VocalCard(percent = vocalPct, onChange = onVocalChanged)

            ReverbCard(selected = reverbPreset, onSelect = onReverbChanged)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hard Limiter", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        "Prevents clipping at 0 dBFS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = limiterOn, onCheckedChange = onLimiterChanged)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showSaveDialog) {
        SavePresetDialog(
            onSave = { name ->
                onSavePreset(name)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false },
        )
    }
}

@Composable
private fun PresetPicker(label: String, savedPresetNames: List<String>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) {
            Text(label, maxLines = 1)
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DspEqualizer.PRESETS.keys.forEach { name ->
                DropdownMenuItem(
                    text = { Text(DspEqualizer.PRESET_LABELS[name] ?: name) },
                    onClick = {
                        open = false
                        onSelect(name)
                    },
                )
            }
            if (savedPresetNames.isNotEmpty()) HorizontalDivider()
            savedPresetNames.forEach { name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        open = false
                        onSelect(name)
                    },
                )
            }
        }
    }
}

/** Frequency response drawn as a smooth curve through the 10 band gains. */
@Composable
private fun EqCurve(gains: FloatArray, modifier: Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

        for (fraction in listOf(0f, 0.5f, 1f)) {
            drawLine(
                color = grid,
                start = Offset(0f, height * fraction),
                end = Offset(width, height * fraction),
                strokeWidth = 1f,
                pathEffect = dash,
            )
        }

        val points = gains.mapIndexed { index, gain ->
            Offset(
                width * index / (gains.size - 1),
                (height * (1f - (gain - DspEqualizer.MIN_GAIN_DB) / GAIN_RANGE)).coerceIn(0f, height),
            )
        }

        val curve = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) {
                val from = points[i - 1]
                val to = points[i]
                val midX = (from.x + to.x) / 2f
                cubicTo(midX, from.y, midX, to.y, to.x, to.y)
            }
        }

        val fill = Path().apply {
            addPath(curve)
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        drawPath(fill, brush = Brush.verticalGradient(listOf(primary.copy(alpha = 0.3f), Color.Transparent)))
        drawPath(
            curve,
            brush = Brush.horizontalGradient(listOf(primary, secondary)),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )
        points.forEach { drawCircle(color = primary, radius = 4.dp.toPx(), center = it) }
    }
}

/** One vertical band. Tap or drag to set the gain, in half-dB steps. */
@Composable
private fun VerticalBand(label: String, gainDb: Float, onChange: (Float) -> Unit, modifier: Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val rail = MaterialTheme.colorScheme.surfaceContainerHighest
    val currentOnChange by rememberUpdatedState(onChange)
    var heightPx by remember { mutableFloatStateOf(1f) }

    fun gainAt(y: Float): Float {
        val fraction = 1f - (y / heightPx).coerceIn(0f, 1f)
        val gain = DspEqualizer.MIN_GAIN_DB + fraction * GAIN_RANGE
        return (gain * 2f).roundToInt() / 2f
    }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .width(28.dp)
                .onSizeChanged { heightPx = it.height.coerceAtLeast(1).toFloat() }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { offset -> currentOnChange(gainAt(offset.y)) })
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset -> currentOnChange(gainAt(offset.y)) },
                        onDrag = { change, _ -> currentOnChange(gainAt(change.position.y)) },
                    )
                },
        ) {
            val centerX = size.width / 2f
            val railWidth = 6.dp.toPx()
            val fraction = (gainDb - DspEqualizer.MIN_GAIN_DB) / GAIN_RANGE
            val valueY = size.height * (1f - fraction)
            val zeroY = size.height * 0.5f

            drawRoundRect(
                color = rail,
                topLeft = Offset(centerX - railWidth / 2f, 0f),
                size = Size(railWidth, size.height),
                cornerRadius = CornerRadius(railWidth / 2f),
            )
            drawRoundRect(
                color = primary,
                topLeft = Offset(centerX - railWidth / 2f, min(valueY, zeroY)),
                size = Size(railWidth, abs(zeroY - valueY)),
                cornerRadius = CornerRadius(railWidth / 2f),
            )
            drawCircle(color = primary, radius = 7.dp.toPx(), center = Offset(centerX, valueY))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            String.format(Locale.US, "%+.0f", gainDb),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BassCard(percent: Int, onChange: (Int) -> Unit, modifier: Modifier) {
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val active = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Bass Boost", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Text(
                "$percent%",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Box(modifier = Modifier.size(84.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(84.dp)) {
                val inset = 6.dp.toPx()
                val side = size.width - inset * 2
                val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = track,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(side, side),
                    style = stroke,
                )
                drawArc(
                    color = active,
                    startAngle = 135f,
                    sweepAngle = 270f * percent / 100f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(side, side),
                    style = stroke,
                )
            }
            Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = percent.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 0f..100f,
        )
    }
}

@Composable
private fun VirtualizerCard(
    on: Boolean,
    percent: Int,
    onToggle: (Boolean) -> Unit,
    onChange: (Int) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Virtualizer", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Switch(checked = on, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (on) "$percent% Wide" else "Off",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.secondary,
        )
        Slider(
            value = percent.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 0f..100f,
            enabled = on,
        )
    }
}

@Composable
private fun VocalCard(percent: Int, onChange: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Vocal Boost", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "Brings voices forward, around 2.5 kHz",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                String.format(Locale.US, "+%.1f dB", percent * 4.0 / 100.0),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = percent.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 0f..100f,
        )
    }
}

@Composable
private fun ReverbCard(selected: Int, onSelect: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
    ) {
        Text("Reverb Environment", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Reverb.LABELS.forEachIndexed { index, name ->
                FilterChip(
                    selected = index == selected,
                    onClick = { onSelect(index) },
                    label = { Text(name) },
                )
            }
        }
    }
}

@Composable
private fun SavePresetDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save preset") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Name") },
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
