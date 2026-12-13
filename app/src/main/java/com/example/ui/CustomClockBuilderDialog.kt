package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.example.model.TimingStyle
import com.example.ui.components.AppDialog
import com.example.ui.components.ChoiceChips
import com.example.ui.components.DialogTitle
import com.example.ui.components.IconAction
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SheetLabel
import com.example.ui.components.TextAction
import com.example.ui.theme.AppShapes
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Spacing

/** Builds a custom time control: base time, extra time per move, and an optional name. */
@Composable
fun CustomClockBuilderDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, totalTimeMs: Long, style: TimingStyle, incSec: Int, dSec: Int) -> Unit
) {
    AppDialog(onDismiss = onDismiss) {
        CustomClockBuilderContent(onDismiss = onDismiss, onSave = onSave)
    }
}

/** The inside of [CustomClockBuilderDialog], separate so screenshots can show it without a window. */
@Composable
fun ColumnScope.CustomClockBuilderContent(
    onDismiss: () -> Unit,
    onSave: (name: String, totalTimeMs: Long, style: TimingStyle, incSec: Int, dSec: Int) -> Unit,
) {
    val c = AppTheme.colors
    var minutes by remember { mutableStateOf(5f) }
    var seconds by remember { mutableStateOf(0f) }
    var incSecs by remember { mutableStateOf(0f) }
    var delaySecs by remember { mutableStateOf(0f) }
    var timingMode by remember { mutableStateOf(TimingStyle.NONE) }
    var presetName by remember { mutableStateOf("") }
    val totalTimeMs = (minutes.toInt() * 60 + seconds.toInt()) * 1000L

    DialogTitle("Custom time control")

    StepperRow(
        label = "Minutes",
        value = minutes,
        onValueChange = { minutes = it },
        range = 0f..180f,
        unit = "minutes",
        tagPrefix = "minutes",
    )
    StepperRow(
        label = "Seconds",
        value = seconds,
        onValueChange = { seconds = it },
        range = 0f..59f,
        unit = "seconds",
        tagPrefix = "seconds",
    )

    SheetLabel("Extra time per move")
    ChoiceChips(
        options = TimingStyle.entries,
        selected = timingMode,
        label = {
            when (it) {
                TimingStyle.NONE -> "None"
                TimingStyle.INCREMENT -> "Increment"
                TimingStyle.DELAY -> "Delay"
            }
        },
        onSelect = { timingMode = it },
        testTagFor = { "timing_${it.name.lowercase()}" },
    )
    when (timingMode) {
        TimingStyle.INCREMENT -> StepperRow(
            label = "Added after each move",
            value = incSecs,
            onValueChange = { incSecs = it },
            range = 0f..60f,
            unit = "seconds",
            tagPrefix = "increment",
            suffix = "s",
        )
        TimingStyle.DELAY -> StepperRow(
            label = "Free time before the clock runs",
            value = delaySecs,
            onValueChange = { delaySecs = it },
            range = 0f..60f,
            unit = "seconds",
            tagPrefix = "delay",
            suffix = "s",
        )
        TimingStyle.NONE -> Unit
    }

    OutlinedTextField(
        value = presetName,
        onValueChange = { presetName = it },
        label = { Text("Name (optional)", style = AppTheme.type.label) },
        textStyle = AppTheme.type.body,
        shape = AppShapes.control,
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.text,
            unfocusedTextColor = c.text,
            focusedBorderColor = c.blue,
            unfocusedBorderColor = c.outline,
            focusedLabelColor = c.blueText,
            unfocusedLabelColor = c.muted,
            cursorColor = c.blue,
        ),
        modifier = Modifier.fillMaxWidth().testTag("preset_name_input"),
    )

    if (totalTimeMs == 0L) {
        Text("Set at least one second to save.", style = AppTheme.type.caption, color = c.muted)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextAction("Cancel", onClick = onDismiss, color = c.muted)
        PrimaryButton(
            text = "Save and use",
            enabled = totalTimeMs > 0,
            onClick = {
                if (totalTimeMs > 0) {
                    onSave(presetName, totalTimeMs, timingMode, incSecs.toInt(), delaySecs.toInt())
                }
            },
            modifier = Modifier.testTag("apply_preset_submit"),
        )
    }
}

/** A number with a slider between minus and plus buttons, each 48dp. */
@Composable
private fun StepperRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    tagPrefix: String,
    suffix: String = "",
) {
    val c = AppTheme.colors
    val whole = value.toInt()
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = AppTheme.type.label, color = c.muted, modifier = Modifier.weight(1f))
            Text("$whole$suffix", style = AppTheme.type.heading, color = c.text)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(
                Icons.Filled.Remove,
                contentDescription = "Decrease $unit",
                onClick = { onValueChange((value - 1f).coerceAtLeast(range.start)) },
                enabled = value > range.start,
                tint = c.blueText,
                modifier = Modifier.testTag("${tagPrefix}_minus"),
            )
            Slider(
                value = value,
                onValueChange = { onValueChange(it.toInt().toFloat()) },
                valueRange = range,
                colors = SliderDefaults.colors(
                    thumbColor = c.blue,
                    activeTrackColor = c.blue,
                    inactiveTrackColor = c.raised,
                ),
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = label
                        stateDescription = "$whole $unit"
                    }
                    .testTag("${tagPrefix}_slider"),
            )
            IconAction(
                Icons.Filled.Add,
                contentDescription = "Increase $unit",
                onClick = { onValueChange((value + 1f).coerceAtMost(range.endInclusive)) },
                enabled = value < range.endInclusive,
                tint = c.blueText,
                modifier = Modifier.testTag("${tagPrefix}_plus"),
            )
        }
    }
}
